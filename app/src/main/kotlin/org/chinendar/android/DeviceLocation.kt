package org.chinendar.android

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.LocationListener
import android.location.LocationManager
import android.os.*
import androidx.core.content.ContextCompat
import chinendar.Location
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*

enum class FixState { MANUAL, PERMISSION, DISABLED, SEARCHING, UNAVAILABLE, APPROXIMATE, PRECISE }
data class DeviceFix(val state: FixState, val point: Location? = null)

fun Context.hasLocationPermission() =
    checkSelfPermission(ACCESS_COARSE_LOCATION)==PERMISSION_GRANTED ||
        checkSelfPermission(ACCESS_FINE_LOCATION)==PERMISSION_GRANTED

// Restart on changes to Android's location switch, including while the screen is open.
@OptIn(ExperimentalCoroutinesApi::class)
fun Context.deviceLocations(): Flow<DeviceFix> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { trySend(Unit) }
    }
    ContextCompat.registerReceiver(this@deviceLocations,receiver,
        IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),ContextCompat.RECEIVER_NOT_EXPORTED)
    trySend(Unit)
    awaitClose { unregisterReceiver(receiver) }
}.flatMapLatest { fixes() }.distinctUntilChanged()

@SuppressLint("MissingPermission")
private fun Context.fixes(): Flow<DeviceFix> = callbackFlow {
    if (!hasLocationPermission()) {
        trySend(DeviceFix(FixState.PERMISSION))
        close()
        return@callbackFlow
    }
    val manager = getSystemService(LocationManager::class.java)
    if (manager==null) {
        trySend(DeviceFix(FixState.UNAVAILABLE))
        close()
        return@callbackFlow
    }
    val precise = checkSelfPermission(ACCESS_FINE_LOCATION)==PERMISSION_GRANTED
    val providers = buildList {
        if (precise) add(LocationManager.GPS_PROVIDER)
        if (Build.VERSION.SDK_INT>=31) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.filter { manager.isProviderEnabled(it) }
    if (providers.isEmpty()) {
        trySend(DeviceFix(FixState.DISABLED))
        close()
        return@callbackFlow
    }
    trySend(DeviceFix(FixState.SEARCHING))
    var latest: android.location.Location? = null
    val listener = object : LocationListener {
        override fun onLocationChanged(value: android.location.Location) {
            val age = SystemClock.elapsedRealtimeNanos()-value.elapsedRealtimeNanos
            if (age !in 0L..300_000_000_000L) return
            val previous = latest
            if (previous!=null) {
                val elapsed = value.elapsedRealtimeNanos-previous.elapsedRealtimeNanos
                if (elapsed<0 || (elapsed<60_000_000_000L && value.accuracy>previous.accuracy)) return
            }
            if (value.latitude !in -90.0..90.0 || value.longitude !in -180.0..180.0) return
            latest=value
            trySend(DeviceFix(if (precise) FixState.PRECISE else FixState.APPROXIMATE,
                Location(value.latitude,value.longitude)))
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Required before API 30")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }
    var registered = false
    for (provider in providers) {
        try {
            manager.requestLocationUpdates(provider,10_000L,0f,listener,Looper.getMainLooper())
            registered=true
            manager.getLastKnownLocation(provider)?.let(listener::onLocationChanged)
        } catch (_: SecurityException) {
            if (!hasLocationPermission()) break
        } catch (_: IllegalArgumentException) {
            // A provider can disappear between enumeration and registration.
        }
    }
    if (!registered) trySend(DeviceFix(if (hasLocationPermission()) FixState.UNAVAILABLE else FixState.PERMISSION))
    val watchdog = launch {
        while (registered) {
            delay(30_000)
            val last = latest
            if (last==null || SystemClock.elapsedRealtimeNanos()-last.elapsedRealtimeNanos>300_000_000_000L) {
                latest=null
                trySend(DeviceFix(FixState.UNAVAILABLE))
            }
        }
    }
    awaitClose {
        watchdog.cancel()
        manager.removeUpdates(listener)
    }
}.flowOn(Dispatchers.Main.immediate)
