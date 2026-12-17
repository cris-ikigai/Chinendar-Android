package org.chinendar.android

// Original palette adapted from Leo Liu's Chinendar iOS/layout.json (GPLv3).
data class Stop(val percent: Float, val rgb: Int) {
    constructor(position:Int,rgb:Int):this(position.toFloat(),rgb)
    val position get() = percent.toInt()
    val coordinate get() = if (position.toFloat()==percent) position.toString() else percent.toString()
}

data class Gradient(val stops: List<Stop>, val loop: Boolean = false, val continuous: Boolean = false) {
    init {
        require(stops.size in 2..(if (continuous) 41 else 14) && stops.first().percent == 0f && stops.last().percent == 100f)
        require(stops.zipWithNext().all { (a,b) -> if (continuous) a.percent < b.percent else a.position < b.position })
    }

    val visible get() = if (loop) stops.dropLast(1) + Stop(100,stops.first().rgb) else stops

    fun change(index: Int, stop: Stop) = copy(stops=stops.toMutableList().apply { set(index,stop) })

    fun insert(): Pair<Gradient,Int> {
        val i = (1..stops.lastIndex).maxBy { stops[it].position-stops[it-1].position }
        val left = visible[i-1]
        val right = visible[i]
        val position = (left.position+right.position)/2
        val rgb = (left.rgb and right.rgb) + (((left.rgb xor right.rgb) and 0xfefefe) ushr 1)
        return copy(stops=stops.toMutableList().apply { add(i,Stop(position,rgb)) }) to i
    }
}

private fun gradient(vararg colors: Int) = Gradient(colors.mapIndexed { i,c ->
    Stop(i*100/colors.lastIndex,c or 0xff000000.toInt())
},true)

enum class Pigment(val initial: Int) {
    BACK(0x110F19), CENTER(0x110F19), ACTIVE(0x100E18), INACTIVE(0xFFF4E3),
    MAJOR(0x100E18), MINOR(0x100E18), EVEN(0xFFF4E3), ODD(0xC2ACCF),
    HAND(0xFFF4E3), MOON(0xFFF4E3), DARK(0x4B405E), NEW(0x100E18), FULL(0xFFF4E3), TERM(0xFFCB60),
    LUNAR(0xE7E952), MERCURY(0x0A1E3C), VENUS(0xFFF6FF), MARS(0xD23028),
    JUPITER(0x3CB45A), SATURN(0xDC985E), MIDNIGHT(0x000000), SUNRISE(0xFFADAA),
    NOON(0xB1360A), SUNSET(0xD3BC6E), MOONRISE(0xAFB8E6), HIGH_MOON(0x7265E5), MOONSET(0x671E9E)
}

// Swift reverses the stops at phase zero. The end repeats the first colour.
internal fun annualColors(elements:Boolean):Gradient {
    val colors = if(elements) listOf(0x173B67,0x399962,0xDA494C,0xEDB934,0x999FA9)
        else listOf(0x814F99,0xFF4673,0xFFA100,0xF95D6A,0xCA5992)
    val points = if(elements) listOf(0f,25f,50f,62.5f,75f,100f)
        else listOf(0f,12.5f,25f,50f,75f,100f)
    return Gradient(points.mapIndexed { i,x ->
        Stop(x,colors[i%5] or 0xff000000.toInt())
    },true)
}

enum class AnnualMode { ORIGINAL, SEASONAL, CUSTOM }

private fun Gradient.record() = loop.toString()+","+stops.joinToString(",") { "${it.coordinate}:${it.rgb}" }

private fun readGradient(record:String):Gradient {
    val fields = record.split(',')
    return Gradient(fields.drop(1).map {
        Stop(it.substringBefore(':').toFloat(),it.substringAfter(':').toInt())
    },fields.first().toBooleanStrict())
}

data class Appearance(
    val gradients: List<Gradient> = listOf(
        annualColors(false),
        gradient(0xC55886,0xE7686E,0xEF8352,0xE7686E,0xC55886),
        gradient(0x63528D,0xB05292,0xEF5675,0xB05292,0x63528D),
        gradient(0xB05292,0xFC8F89,0xB05292),
        gradient(0xFFF4E3,0xE6AFD7).copy(loop=false)
    ),
    val colors: List<Int> = Pigment.entries.map { it.initial or 0xff000000.toInt() },
    val autoHour: Boolean = true,
    val shade: Int = 37,
    val shadow: Int = 0,
    val geometry: Geometry = Geometry(),
    val iconTint: Int? = null,
    val annualMode: AnnualMode = AnnualMode.ORIGINAL,
    val originalYear: Gradient? = null,
    val customYear: Gradient? = null
) {
    init {
        require(gradients.size==5 && colors.size==Pigment.entries.size)
        require(shade in 0..100 && shadow in 0..100)
    }
    operator fun get(p: Pigment) = colors[p.ordinal]
    fun selectYear(mode: AnnualMode): Appearance {
        if (mode == annualMode) return this
        val current = gradients.first()
        val original = originalYear ?: current
        val custom = if (annualMode == AnnualMode.CUSTOM) current else customYear
        val next = when(mode) {
            AnnualMode.ORIGINAL -> original
            AnnualMode.SEASONAL -> annualColors(true)
            AnnualMode.CUSTOM -> custom ?: current
        }
        return copy(annualMode=mode, originalYear=original.takeUnless { mode==AnnualMode.ORIGINAL },
            customYear=custom.takeUnless { mode==AnnualMode.CUSTOM }, gradients=listOf(next)+gradients.drop(1))
    }

    fun encode() = listOf("2",autoHour,shade,shadow,colors.joinToString(","),
        gradients.joinToString(";") { it.record() },geometry.encode()).let { fields ->
            when {
                annualMode != AnnualMode.ORIGINAL || customYear != null ->
                    listOf("4") + fields.drop(1) + listOf(iconTint ?: "auto",annualMode.name,
                        originalYear?.record().orEmpty(), customYear?.record().orEmpty())
                iconTint != null -> listOf("3") + fields.drop(1) + iconTint
                else -> fields
            }
        }.joinToString("|")

    companion object {
        fun decode(raw: String?): Appearance {
            if (raw==null) return Appearance()
            return try {
                val parts = raw.split('|')
                val geometry = when {
                    parts.size==6 && parts[0]=="1" -> Geometry()
                    (parts.size==7 && parts[0]=="2") || (parts.size==8 && parts[0]=="3") ||
                        (parts.size==11 && parts[0]=="4") -> Geometry.decode(parts[6])
                    else -> return Appearance()
                }
                val gradients = parts[5].split(';').map(::readGradient)
                val saved = parts[4].split(',').map(String::toInt)
                // Themes saved before the sky markers had fourteen colors.
                val palette = if (saved.size==14) saved + Appearance().colors.drop(14) else saved
                // Earlier previews stored animal, planet and rim separately.
                val iconTint = parts.getOrNull(7)?.split(',')?.let { values ->
                    require(values.size == 1 || values.size == 3)
                    values.firstOrNull { it != "auto" }?.toInt()
                }
                Appearance(gradients,palette,
                    parts[1].toBooleanStrict(),parts[2].toInt(),parts[3].toInt(),geometry,iconTint,
                    parts.getOrNull(8)?.let { AnnualMode.valueOf(it) } ?: AnnualMode.ORIGINAL,
                    parts.getOrNull(9)?.takeIf { it.isNotEmpty() }?.let(::readGradient),
                    parts.getOrNull(10)?.takeIf { it.isNotEmpty() }?.let(::readGradient))
            } catch (_: IllegalArgumentException) { Appearance() }
        }
    }
}

// Tint only card surfaces. Preserve custom backgrounds and the saved palette.
internal fun Appearance.infoCard(): Appearance {
    val back = this[Pigment.BACK]
    val light = back == -1
    if (!light && back != 0xff000000.toInt() && palettes.none { it[Pigment.BACK] == back }) return this
    val accent = gradients.last().visible.last().rgb
    val ring = gradients.first().visible.first().rgb
    fun channel(shift:Int):Int {
        val tone = (accent ushr shift) and 255
        val base = (ring ushr shift) and 255
        val surface = (back ushr shift) and 255
        return (surface * 68 + tone * 22 + base * 10 + 50) / 100
    }
    val paper = (255 shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    return copy(colors=colors.toMutableList().apply { set(Pigment.BACK.ordinal,paper) })
}
