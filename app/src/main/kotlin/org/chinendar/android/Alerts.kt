package org.chinendar.android

import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.os.Build
import androidx.datastore.preferences.core.*
import chinendar.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.*
import org.json.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID

data class Alert(val name:String, val date:LunarDate, val term:Int, val minute:Int, val advance:Int,
                 val enabled:Boolean=true, val id:String=UUID.randomUUID().toString(), val due:Long=0) {
    fun json() = JSONObject().put("id",id).put("name",name).put("month",date.month)
        .put("day",date.day).put("leap",date.leap).put("term",term).put("minute",minute)
        .put("advance",advance).put("enabled",enabled).put("due",due)

    fun label(c: Context) = if (term<0) c.getString(R.string.alert_date,date.month,
        if(date.leap) c.getString(R.string.leap) else "", date.day) else c.solarName(term)
}

internal fun Context.solarName(index:Int):String {
    val name=resources.getStringArray(R.array.solar_names)[index]
    return if (resources.configuration.locales[0].language=="zh") name else termNames[index]+" · "+name
}
val alertFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")

object Alerts {
    private const val channel = "calendar"
    private val key = stringPreferencesKey("alerts_v1")
    private val lock = Mutex()
    private val scope = CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private fun read(p:Preferences): List<Alert> {
        val array = JSONArray(p[key] ?: "[]")
        return List(array.length()) { i ->
            with(array.getJSONObject(i)) {
                Alert(getString("name"),LunarDate(getInt("month"),getInt("day"),getBoolean("leap")),
                    getInt("term"),getInt("minute"),getInt("advance"),getBoolean("enabled"),getString("id"),getLong("due"))
            }
        }
    }
    fun entries(c:Context) = c.settings.data.map(::read)
    fun allowed(c:Context):Boolean {
        val manager = c.getSystemService(NotificationManager::class.java)!!
        return manager.areNotificationsEnabled() && manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
    }
    fun exact(c:Context) = Build.VERSION.SDK_INT<31 || c.getSystemService(AlarmManager::class.java)!!.canScheduleExactAlarms()

    fun refresh(c:Context, change:(List<Alert>)->List<Alert> = { it }) {
        val app = c.applicationContext
        scope.launch { sync(app,change=change) }
    }

    @SuppressLint("MissingPermission")
    suspend fun sync(c:Context, reset:Boolean=false, change:(List<Alert>)->List<Alert> = { it }) = lock.withLock {
        val alarms = c.getSystemService(AlarmManager::class.java)!!
        val manager = c.getSystemService(NotificationManager::class.java)!!
        val pending = PendingIntent.getBroadcast(c,0,Intent(c,AlertReceiver::class.java),PendingIntent.FLAG_IMMUTABLE)
        val p = c.settings.data.first()
        val previous = read(p)
        val items = change(previous)
        val zone = p[zoneKey]?.takeIf { it.isNotEmpty() }?.let(ZoneId::of) ?: ZoneId.systemDefault()
        val engine = ChineseCalendar(CalendarConfig(zone,globalMonth=p[globalKey] ?: false))
        val now = Instant.now()
        val enabled = allowed(c)
        val next = items.map { a ->
            val due = if (a.enabled) engine.nextAlert(now,a.date,a.term,a.minute,a.advance)?.toEpochMilli() else null
            a.copy(due=due ?: 0)
        }
        if (previous != next) c.settings.edit { it[key]=JSONArray(next.map(Alert::json)).toString() }
        previous.filter { old -> next.none { it.id==old.id && it.enabled } }.forEach { manager.cancel(it.id,0) }
        val first = next.map { it.due }.filter { it>0 }.minOrNull()
        if (!enabled || first==null) alarms.cancel(pending)
        else {
            // One stable PendingIntent replaces the previous alarm, including on edits.
            try {
                if (exact(c)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,first,pending)
                else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,first,pending)
            } catch (_:SecurityException) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,first,pending)
            }
        }
        if (enabled && !reset) {
            val localized=c.inAppLanguage()
            manager.createNotificationChannel(NotificationChannel(channel,localized.getString(R.string.alert_channel),NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
            for (a in items.filter { it.enabled && it.due in (now.toEpochMilli()-86400000)..now.toEpochMilli() }) {
                val body = a.label(localized) + when(a.advance) {
                    0 -> ""
                    1 -> " · "+localized.getString(R.string.widget_tomorrow)
                    else -> " · "+localized.getString(R.string.widget_days,a.advance)
                }
                try {
                    manager.notify(a.id,0,Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_alert)
                        .setContentTitle(a.name).setContentText(body).setAutoCancel(true).setContentIntent(open).build())
                } catch (_:SecurityException) { /* Permission changed during delivery. */ }
            }
        }
    }
}

class AlertReceiver: BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Alerts.sync(context.applicationContext,intent.action in listOf(Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED))
            } finally { result.finish() }
        }
    }
}
