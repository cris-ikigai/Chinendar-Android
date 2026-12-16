package org.chinendar.android

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import chinendar.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*

private val Context.themeStore by preferencesDataStore("themes")
internal val Context.settings by preferencesDataStore("calendar")
internal val appearanceKey = stringPreferencesKey("appearance")
internal val zoneKey = stringPreferencesKey("zone")
private val placeKey = booleanPreferencesKey("resolve_place")
private val autoKey = booleanPreferencesKey("automatic_location")
private val latKey = doublePreferencesKey("latitude")
private val lonKey = doublePreferencesKey("longitude")
internal val globalKey = booleanPreferencesKey("global")
private val apparentKey = booleanPreferencesKey("apparent")
private val largeKey = booleanPreferencesKey("large")

data class Options(val zone: String = "", val location: Location? = null,
                   val global: Boolean = false, val apparent: Boolean = false, val large: Boolean = false,
                   val automatic: Boolean = false, val resolvePlace: Boolean = false) {
    fun config(fix: DeviceFix) = CalendarConfig(if (zone.isEmpty()) ZoneId.systemDefault() else ZoneId.of(zone),
        if (automatic) fix.point else location,global,apparent && (if (automatic) fix.point else location) != null,large)
}
data class Screen(val options: Options, val zone: ZoneId, val dial: Dial, val live: Boolean, val fix: DeviceFix, val official:Boolean=false) {
    val site = if (options.automatic) fix.point else options.location
    val dateTime = dial.reading.instant.atZone(zone)
}

internal fun Preferences.calendarOptions(): Options {
        val p = this
        val location = p[latKey]?.let { lat -> p[lonKey]?.let { Location(lat,it) } }
        return Options(p[zoneKey].orEmpty(),location,p[globalKey] ?: false,p[apparentKey] ?: false,p[largeKey] ?: false,p[autoKey] ?: false,p[placeKey] ?: false)
    }

class CalendarModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val store = app.settings
    val visuals = store.data.map { it.visuals() }.distinctUntilChanged()
        .stateIn(viewModelScope,SharingStarted.WhileSubscribed(0),Visuals())

    suspend fun applyVisuals(v:Visuals, palette:Appearance?) {
        store.edit {
            it.storeVisuals(v)
            if (palette!=null) it[appearanceKey]=palette.encode()
        }
        EventWidget.refresh(getApplication())
    }

    val appearance = store.data.map { Appearance.decode(it[appearanceKey]) }
        .stateIn(viewModelScope,SharingStarted.WhileSubscribed(0),null)

    suspend fun applyAppearance(style: Appearance) {
        store.edit { it[appearanceKey] = style.encode() }
        EventWidget.refresh(getApplication())
    }

    private val library = app.themeStore
    val themes = library.data.map { preferences ->
        preferences.asMap().map { (key,value) -> NamedTheme(key.name,Appearance.decode(value as String)) }
            .sortedBy { it.name.lowercase() }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope,SharingStarted.WhileSubscribed(0),emptyList())

    suspend fun writeTheme(name: String, style: Appearance?, previous: String? = null) {
        library.edit { prefs ->
            val names = prefs.asMap().keys.map { it.name }
            require(previous==null || previous in names)
            require(validThemeName(name,names,previous))
            if (previous!=null) prefs.remove(stringPreferencesKey(previous))
            if (style!=null) prefs[stringPreferencesKey(name)] = style.encode()
        }
    }

    private val selection = saved.getStateFlow<Long?>("instant",null)
    fun select(t: Instant?) {
        saved["instant"] = t?.coerceIn(ChineseCalendar.MIN,ChineseCalendar.MAX)?.toEpochMilli()
    }
    fun save(o: Options) = viewModelScope.launch {
        store.edit { p ->
            p[zoneKey] = o.zone
            p[globalKey] = o.global
            p[largeKey] = o.large
            p[autoKey] = o.automatic
            p[placeKey] = o.resolvePlace
            p[apparentKey] = o.apparent && (o.automatic || o.location != null)
            if (o.location != null) {
                p[latKey] = o.location.latitude
                p[lonKey] = o.location.longitude
            } else {
                p.remove(latKey)
                p.remove(lonKey)
            }
        }
        EventWidget.refresh(getApplication())
        Alerts.sync(getApplication())
    }

    private val options = store.data.map { it.calendarOptions() }

    private val refresh = MutableStateFlow(0)
    fun refreshLocation() { refresh.update { it+1 } }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val located = options.distinctUntilChanged().flatMapLatest { o ->
        if (o.automatic) refresh.flatMapLatest { app.deviceLocations() }.map { o to it }
        else flowOf(o to DeviceFix(FixState.MANUAL))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(located.onEach { (_,fix) -> EventWidget.updateFix(app,fix) },selection) { (o,fix),t -> Triple(o,fix,t) }.flatMapLatest { (o,fix,t) ->
        flow {
            var engine = ChineseCalendar(o.config(fix))
            do {
                val config = o.config(fix)
                if (engine.config != config) engine = ChineseCalendar(config)
                val instant = t?.let(Instant::ofEpochMilli) ?: Instant.now()
                emit(Screen(o,config.zone,engine.dial(instant),t==null,fix))
                if (t != null) break
                delay(1000)
            } while (true)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope,SharingStarted.WhileSubscribed(0),null)
}
