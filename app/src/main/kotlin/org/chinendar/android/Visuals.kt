package org.chinendar.android

import androidx.datastore.preferences.core.*
import chinendar.*
import java.time.Duration

enum class Lettering { SYSTEM, SERIF, BOLD }
enum class ScreenMode {
    LIGHT, DARK, SYSTEM;
    fun dark(systemDark:Boolean) = this == DARK || (this == SYSTEM && systemDark)
}

data class Visuals(
    val font: Lettering = Lettering.SYSTEM,
    val size: Int = 100,
    val simplified: Boolean = false,
    val animate: Boolean = true,
    val mode: ScreenMode = ScreenMode.LIGHT
) {
    fun resolve(base: Appearance,dial: Dial): Appearance = base.seasonal(dial)
}

private val fontKey=intPreferencesKey("dial_font")
private val sizeKey=intPreferencesKey("dial_size")
private val scriptKey=booleanPreferencesKey("dial_simplified")
private val legacyNightKey=intPreferencesKey("night_palette")
private val modeKey=stringPreferencesKey("screen_mode")
private val motionKey=booleanPreferencesKey("dial_motion")

fun Preferences.visuals()=Visuals(Lettering.entries.getOrNull(this[fontKey] ?: 0) ?: Lettering.SYSTEM,
    (this[sizeKey] ?: 100).coerceIn(85,115),this[scriptKey] ?: false,
    this[motionKey] ?: true,
    if ((this[legacyNightKey] ?: -1) in palettes.indices) ScreenMode.SYSTEM
    else ScreenMode.entries.find { it.name == this[modeKey] } ?: ScreenMode.LIGHT)

fun MutablePreferences.storeVisuals(v:Visuals) {
    this[fontKey]=v.font.ordinal
    this[sizeKey]=v.size
    this[scriptKey]=v.simplified
    remove(legacyNightKey)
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

// Keep the original stored template as an identifier for existing Armonía themes.
private fun opaqueRgb(rgb:Int) = rgb or 0xff000000.toInt()
private val harmony = palette(0x101C29,0x142536,0x508AD9,0xA8CAFF,0xE5AD45,0x42BA87).let {
    val old = listOf(0x508AD9,0xE5AD45,0x42BA87,0xE5AD45,0xF16759,0xE5AD45,0xE2E6EF,0xE5AD45,0x508AD9,0x508AD9)
    val stops = listOf(0,2,3,8,9,14,15,20,21,24).zip(old) { n,c -> Stop(n*100/24,opaqueRgb(c)) }
    it.copy(gradients=listOf(Gradient(stops,true))+it.gradients.drop(1))
}

private fun mix(a:Int,b:Int,amount:Float):Int {
    fun channel(shift:Int):Int {
        val x=(a ushr shift) and 255
        val y=(b ushr shift) and 255
        return (x+(y-x)*amount+.5f).toInt() shl shift
    }
    return opaqueRgb(channel(16) or channel(8) or channel(0))
}

internal fun Appearance.seasonal(dial:Dial):Appearance {
    if ((originalYear ?: gradients.first())!=harmony.gradients.first() || dial.terms.size!=24) return this
    val year = dial.rings.first()
    val duration = Duration.between(year.from,year.until).toMillis().toDouble()
    // Five equal visual sectors, centred on winter at the solstice.
    // Blend adjacent colours directly over 18 days at each boundary.
    val halfBlend = (100 * Duration.ofDays(9).toMillis()/duration).toFloat()
    val tones = listOf(0x78B5F1,0x76D8B3,0xFA9987,0xFAD476,0xC2CCD8).map(::opaqueRgb)
    // Deepen only the midpoint of each season, keeping the crossover palette.
    val peaks = listOf(0x619FF0,0x60D2A6,0xFF8474,0xFFC653,0xAFBDCC).map(::opaqueRgb)
    val stops = mutableListOf(Stop(0,peaks.first()))
    for ((index,tone) in tones.withIndex()) {
        val next=tones[(index+1)%tones.size]
        val boundary=index*20f+10f
        // A shared pastel at the boundary, independent of the screen background.
        fun tint(offset:Float, color:Int, white:Float) {
            stops += Stop(boundary+offset,mix(color,0xffffff,white))
        }
        tint(-6.4f,tone,0f)
        tint(-4.4f,tone,.12f)
        tint(-halfBlend,tone,.38f)
        tint(0f,mix(tone,next,.5f),.55f)
        tint(halfBlend,next,.38f)
        tint(4.4f,next,.12f)
        tint(6.4f,next,0f)
        tint(10f,peaks[(index+1)%peaks.size],0f)
    }

    // Interior colours retain the original timing, independent of the outer ring.
    val anchors=listOf(0,2,3,8,9,14,15,20,21,24)
    val hues=listOf(0,3,1,3,2,3,4,3,0,0).map { tones[it] }
    val positions=anchors.map { if(it==24) 1f else dial.terms[it].fraction }
    val now=year.progress
    val i=positions.indexOfLast { it<=now }.coerceIn(0,positions.lastIndex-1)
    val start=if (hues[i+1]==tones[3]) dial.terms[anchors[i+1]-1].fraction else positions[i]
    val weight=((now-start)/(positions[i+1]-start)).coerceIn(0f,1f)
    val hue=mix(hues[i],hues[i+1],weight*weight*(3f-2f*weight))
    val ramps=gradients.toMutableList()
    if (annualMode==AnnualMode.ORIGINAL) ramps[0]=Gradient(stops,true,continuous=true)
    for (ring in 1..4) {
        if (ramps[ring]!=harmony.gradients[ring]) continue
        val colours=when(ring) {
            1 -> listOf(mix(hue,0x152039,.22f),hue,mix(hue,0xffffff,.25f),hue)
            2 -> listOf(hue,mix(hue,0xffffff,.33f),hue,mix(hue,0x152039,.15f))
            3 -> listOf(mix(hue,0xffffff,.3f),hue,mix(hue,0xffffff,.15f),hue)
            else -> listOf(hue,mix(hue,0xffffff,.5f))
        }
        ramps[ring]=Gradient(ramps[ring].stops.mapIndexed { j,stop -> stop.copy(rgb=colours[j%colours.size]) },ramps[ring].loop)
    }
    return copy(gradients=ramps)
}

val palettes=listOf(
    Appearance(),
    palette(0x071918,0x0B2220,0x44796E,0xBCE7C8,0xF5D487,0x54BFA3),
    palette(0x091126,0x111931,0x5169AC,0xAFD8FF,0x83CDE4,0xAB8CDF),
    palette(0x201119,0x301924,0xA04D65,0xFFC9BA,0xE98D9A,0xEFAD72),
    palette(0x17130F,0x241F17,0xA27444,0xF8DB9D,0xFFF3CF,0xDFA455),
    palette(0x10141A,0x191E24,0x687685,0xE3E8EE,0xAFBCC4,0x8795A7),
    harmony
)
