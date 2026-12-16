package org.chinendar.android

import androidx.datastore.preferences.core.*
import chinendar.*
import java.time.Instant

enum class Lettering { SYSTEM, SERIF, BOLD }
enum class ScreenMode {
    LIGHT, DARK, SYSTEM;
    fun dark(systemDark:Boolean) = this == DARK || (this == SYSTEM && systemDark)
}

data class Visuals(
    val font: Lettering = Lettering.SYSTEM,
    val size: Int = 100,
    val simplified: Boolean = false,
    val night: Int = -1,
    val animate: Boolean = true,
    val mode: ScreenMode = ScreenMode.LIGHT
) {
    fun resolve(base: Appearance,dial: Dial): Appearance {
        val sky = dial.astronomy
        return if (night in palettes.indices && daylight(sky,dial.reading.instant)==false)
            palettes[night].copy(geometry=base.geometry,iconTint=base.iconTint) else base
    }
}

internal fun daylight(sky: Astronomy, now: Instant): Boolean? {
    sky.polar?.let { return it==PolarState.DAY }
    val edges=sky.times.filter { it.event==SkyEvent.SUNRISE || it.event==SkyEvent.SUNSET }
    val last=edges.lastOrNull { it.instant<=now }
    return if (last!=null) last.event==SkyEvent.SUNRISE
        else edges.firstOrNull()?.let { it.event==SkyEvent.SUNSET }
}

private val fontKey=intPreferencesKey("dial_font")
private val sizeKey=intPreferencesKey("dial_size")
private val scriptKey=booleanPreferencesKey("dial_simplified")
private val nightKey=intPreferencesKey("night_palette")
private val modeKey=stringPreferencesKey("screen_mode")
private val motionKey=booleanPreferencesKey("dial_motion")

fun Preferences.visuals()=Visuals(Lettering.entries.getOrNull(this[fontKey] ?: 0) ?: Lettering.SYSTEM,
    (this[sizeKey] ?: 100).coerceIn(85,115),this[scriptKey] ?: false,
    (this[nightKey] ?: -1).takeIf { it in palettes.indices } ?: -1,this[motionKey] ?: true,
    ScreenMode.entries.find { it.name == this[modeKey] } ?: ScreenMode.LIGHT)

fun MutablePreferences.storeVisuals(v:Visuals) {
    this[fontKey]=v.font.ordinal
    this[sizeKey]=v.size
    this[scriptKey]=v.simplified
    this[nightKey]=v.night
    this[motionKey]=v.animate
    this[modeKey]=v.mode.name
}

internal fun simplifiedLabel(label:String)=label.replace('閏','闰').replace('時','时')
    .replace('臘','腊').replace('驚','惊').replace('蟄','蛰').replace('穀','谷')
    .replace('滿','满').replace('種','种').replace('處','处').replace('陽','阳')

private fun palette(bg:Int, center:Int, vararg tones:Int):Appearance {
    fun opaque(color:Int)=color or 0xff000000.toInt()
    val base=Appearance()
    val colors=base.colors.toMutableList()
    colors[Pigment.BACK.ordinal]=opaque(bg)
    colors[Pigment.CENTER.ordinal]=opaque(center)
    colors[Pigment.ODD.ordinal]=opaque(tones[1])
    colors[Pigment.TERM.ordinal]=opaque(tones[2])
    colors[Pigment.DARK.ordinal]=opaque(tones[0])
    val rings=List(4) { i ->
        Gradient(List(5) { j -> Stop(j*25,opaque(tones[(j+i)%4])) },true)
    }
    return base.copy(colors=colors,gradients=rings+Gradient(listOf(
        Stop(0,opaque(0xFFF9E9)),Stop(100,opaque(tones[1])))),shade=32)
}

// Append only. The saved night selection uses these positions.
val palettes=listOf(
    Appearance(),
    palette(0x071918,0x0B2220,0x44796E,0xBCE7C8,0xF5D487,0x54BFA3),
    palette(0x091126,0x111931,0x5169AC,0xAFD8FF,0x83CDE4,0xAB8CDF),
    palette(0x201119,0x301924,0xA04D65,0xFFC9BA,0xE98D9A,0xEFAD72),
    palette(0x17130F,0x241F17,0xA27444,0xF8DB9D,0xFFF3CF,0xDFA455),
    palette(0x10141A,0x191E24,0x687685,0xE3E8EE,0xAFBCC4,0x8795A7)
)
