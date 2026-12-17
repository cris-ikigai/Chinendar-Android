package org.chinendar.android

import kotlinx.serialization.json.*
import kotlin.math.*

/** WatchLayout / BaseLayout in Chinendar's iOS/Layout.swift and Shared/DataModel/DataStructs.swift. */
object ThemeJson {
    const val LIMIT = 256 * 1024
    private val rings = listOf("zeroRing","firstRing","secondRing","thirdRing","fourthRing")
    private val ramps = mapOf("firstRing" to 0,"secondRing" to 1,"thirdRing" to 2,"centerFontColor" to 4)
    private val inks = mapOf("backColor" to Pigment.BACK,"innerColor" to Pigment.CENTER,
        "fontColor" to Pigment.ACTIVE,"majorTickColor" to Pigment.MAJOR,"minorTickColor" to Pigment.MINOR,
        "evenSolarTermTickColor" to Pigment.EVEN,"oddSolarTermTickColor" to Pigment.ODD)
    private val indicators = mapOf("newMoon" to Pigment.NEW,"fullMoon" to Pigment.FULL,
        "evenSolarTerm" to Pigment.TERM,"oddSolarTerm" to Pigment.TERM)

    private val skyColors = mapOf(
        "planetIndicator" to mapOf("moon" to Pigment.LUNAR,"mercury" to Pigment.MERCURY,
            "venus" to Pigment.VENUS,"mars" to Pigment.MARS,"jupiter" to Pigment.JUPITER,"saturn" to Pigment.SATURN),
        "sunPositionIndicator" to mapOf("midnight" to Pigment.MIDNIGHT,"sunrise" to Pigment.SUNRISE,
            "noon" to Pigment.NOON,"sunset" to Pigment.SUNSET),
        "moonPositionIndicator" to mapOf("moonrise" to Pigment.MOONRISE,
            "highMoon" to Pigment.HIGH_MOON,"moonset" to Pigment.MOONSET)
    )

    private fun rgb(color: Int) = buildJsonObject {
        put("colorSpace","kCGColorSpaceSRGB")
        put("components",buildJsonArray {
            for (shift in listOf(16,8,0)) add(((color ushr shift) and 255)/255.0)
            add(1)
        })
    }

    private fun pair(x: Number,y: Number) = buildJsonArray { add(x); add(y) }

    private fun layout(style: Appearance) = buildJsonObject {
        val g = style.geometry
        put("type","BaseLayout")
        put("nativeLanguage",false)
        put("offsets",buildJsonObject {
            put("watchSize",pair(g.width,g.height))
            put("cornerRadiusRatio",g.rounding/200.0)
            put("centerTextOffset",pair(.05+g.centerX/1000.0,.05+g.centerY/1000.0))
            put("textOffset",pair(g.labelX/1000.0,g.labelY/1000.0))
        })
        put("startingPhase",buildJsonObject {
            rings.forEachIndexed { index,name ->
                val o = g.orientations[index]
                put(name,o.degrees/360.0 - if (o.reversed) 1 else 0)
            }
        })
        put("colors",buildJsonObject {
            put("shadeAlpha",style.shade/100.0)
            put("shadowSize",style.shadow/1000.0)
            for ((name,index) in ramps) {
                val gradient = style.gradients[index]
                val stops = if (index==4) gradient.visible else gradient.visible.reversed().map {
                    Stop(100-it.percent,it.rgb)
                }
                // Swift appends the first color at 1 for circular gradients.
                val trimmed = if (gradient.loop && stops.size>2) stops.dropLast(1) else stops
                put(name,buildJsonObject {
                    put("isLoop",trimmed.size<stops.size)
                    put("locations",buildJsonArray { trimmed.forEach { add(it.percent/100.0) } })
                    put("colors",buildJsonArray { trimmed.forEach { add(rgb(it.rgb)) } })
                })
            }
            for ((name,pigment) in inks) put(name,buildJsonObject {
                put("dark",rgb(style[pigment]))
                put("light",rgb(style[pigment]))
            })
            for ((group,keys) in skyColors) put(group,buildJsonObject {
                for ((name,pigment) in keys) put(name,rgb(style[pigment]))
            })
            put("monthlyIndicators",buildJsonObject {
                for ((name,pigment) in indicators) put(name,rgb(style[pigment]))
            })
        })
    }

    fun export(style: Appearance): String = buildJsonObject {
        put("baseLayout",layout(style))
        // Swift ignores this extension. No location, date or account information is included.
        put("chinendarAndroid",style.encode())
    }.toString()

    private fun JsonElement.number(): Double {
        val p = jsonPrimitive
        require(!p.isString)
        return p.double.also { require(it.isFinite()) }
    }

    private fun JsonElement.color(): Int {
        val c = jsonObject.getValue("components").jsonArray.map { it.number() }
        val space = jsonObject.getValue("colorSpace").jsonPrimitive.content
        require((c.size==2 && ("Gray" in space || "White" in space)) ||
            (c.size==4 && ("RGB" in space || "P3" in space)))
        // Android's editor uses opaque sRGB. Convert P3 primaries before clipping.
        fun linear(v: Double) = if (v<=.04045) v/12.92 else ((v+.055)/1.055).pow(2.4)
        fun gamma(v: Double) = if (v<=.0031308) 12.92*v else 1.055*v.pow(1/2.4)-.055
        val channels = when {
            c.size==2 -> List(3) { c.first() }
            "P3" in space -> {
                val (r,g,b) = c.take(3).map(::linear)
                listOf(1.22494*r-.22494*g,-.042057*r+1.042057*g,-.019638*r-.078636*g+1.098274*b).map(::gamma)
            }
            else -> c.take(3)
        }
        return channels.fold(255) { acc,v -> (acc shl 8) or (255*v.coerceIn(0.0,1.0)).roundToInt() }
    }

    private fun gradient(data: JsonObject,reverse: Boolean): Gradient {
        val locations = data.getValue("locations").jsonArray
        val colors = data.getValue("colors").jsonArray
        val loop = data.getValue("isLoop").jsonPrimitive.boolean
        require(locations.size==colors.size && colors.isNotEmpty())
        val points = sortedMapOf<Int,Int>()
        for (i in colors.indices) {
            val x = locations[i].number()
            require(x in 0.0..1.0)
            points[(200*x).roundToInt()] = colors[i].color()
        }
        points[0] = points.getValue(points.firstKey())
        points[200] = if (loop) points.getValue(0) else points.getValue(points.lastKey())
        val ordered = points.map { (x,c) -> Stop((if (reverse) 200-x else x)/2f,c) }
            .let { if (reverse) it.reversed() else it }
        val distinct = ordered.filter { it.percent==0f || it.percent>=1f }.associateBy { it.position }.values.toList()
        val samples = if (distinct.size<=12) distinct else List(12) { distinct[(it*distinct.lastIndex/11.0).roundToInt()] }
        return Gradient(samples,loop)
    }

    fun parse(text: String): Appearance {
        require(text.length<=LIMIT)
        val root = Json.parseToJsonElement(text.removePrefix("\uFEFF")).jsonObject
        val base = root.getValue("baseLayout").jsonObject
        require(base.getValue("type").jsonPrimitive.content=="BaseLayout")
        root["chinendarAndroid"]?.let {
            val native = Appearance.decode(it.jsonPrimitive.content)
            // Respect edits made by other tools, even if they retained our extension.
            val projected = layout(native)
            if (projected==base) return native
            val oldColors = projected.getValue("colors").jsonObject - skyColors.keys
            if (JsonObject(projected + ("colors" to JsonObject(oldColors)))==base) return native
        }
        val colors = base.getValue("colors").jsonObject
        val offsets = base.getValue("offsets").jsonObject
        val phases = base.getValue("startingPhase").jsonObject
        val defaults = Appearance()
        val gradients = defaults.gradients.toMutableList()
        for ((key,index) in ramps) colors[key]?.let { gradients[index] = gradient(it.jsonObject,index!=4) }
        val pigments = defaults.colors.toMutableList()
        for ((key,pigment) in inks) colors[key]?.let {
            pigments[pigment.ordinal] = it.jsonObject.getValue("dark").color()
        }
        for ((group,keys) in skyColors) colors[group]?.jsonObject?.let { values ->
            for ((key,pigment) in keys) values[key]?.let { pigments[pigment.ordinal]=it.color() }
        }
        colors["monthlyIndicators"]?.jsonObject?.let { marks ->
            for ((key,pigment) in indicators) marks[key]?.let { pigments[pigment.ordinal]=it.color() }
        }
        val orientations = rings.map { key ->
            val phase = phases[key]?.number() ?: 0.0
            require(phase in -1.0..1.0)
            Orientation(Math.floorMod((phase*360).roundToInt(),360),phase<0)
        }
        fun offset(key: String,index: Int,baseValue: Double,limit: Int): Int {
            val v = offsets[key]?.jsonArray?.get(index)?.number() ?: baseValue
            return ((v-baseValue)*1000).roundToInt().coerceIn(-limit,limit)
        }
        val size = offsets["watchSize"]?.jsonArray
        val w = size?.get(0)?.number() ?: 396.0
        val h = size?.get(1)?.number() ?: 484.0
        require(w in 1.0..100000.0 && h in 1.0..100000.0)
        val scale = min(484/max(w,h),max(1.0,270/min(w,h)))
        val g = Geometry((w*scale).roundToInt().coerceIn(270,484),(h*scale).roundToInt().coerceIn(270,484),
            ((offsets["cornerRadiusRatio"]?.number() ?: .5)*200).roundToInt().coerceIn(0,100),
            centerX=offset("centerTextOffset",0,.05,10),centerY=offset("centerTextOffset",1,.05,10),
            labelX=offset("textOffset",0,0.0,6),labelY=offset("textOffset",1,0.0,6),orientations=orientations)
        return defaults.copy(gradients=gradients,colors=pigments,geometry=g,
            shade=((colors["shadeAlpha"]?.number() ?: .37)*100).roundToInt().coerceIn(0,100),
            shadow=((colors["shadowSize"]?.number() ?: 0.0)*1000).roundToInt().coerceIn(0,100))
    }
}
