package org.chinendar.android

import androidx.compose.ui.geometry.Offset
import chinendar.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlin.math.*

internal data class Detail(val symbol:String,val title:String,val lines:List<String>,val art:Int=-1)
private val branches="子丑寅卯辰巳午未申酉戌亥"
private val readings="Zǐ Chǒu Yín Mǎo Chén Sì Wǔ Wèi Shēn Yǒu Xū Hài".split(" ")
internal class DetailText(
    val animals:List<String>, val movements:List<String>, val solar:List<String>,
    val pigments:List<String>, val phases:List<String>, val moon:String, val literalNames:List<String>,
    val text:(Int)->String
) {
    fun format(id:Int,vararg args:Any) = text(id).format(*args)
}

internal fun android.content.res.Resources.detailText() = DetailText(
    getStringArray(R.array.animals).toList(),getStringArray(R.array.movements).toList(),
    getStringArray(R.array.solar_names).toList(),getStringArray(R.array.pigments).toList(),
    getStringArray(R.array.moon_phases).toList(),getString(R.string.sky_luna),
    getStringArray(R.array.planet_literals).toList(),::getString
)

internal fun branchDetail(symbol:String,t:DetailText,large:Boolean=false):Detail {
    val n=branches.indexOf(symbol)
    val movement=t.movements[listOf(0,1,2,2,1,3,3,1,4,4,1,0)[n]]
    fun hour(h:Int)=(h%24).toString().padStart(2,'0')+":00"
    val start=2*n+if (large) 0 else 23
    return Detail("$symbol · ${readings[n]}",t.animals[n],listOf(
        t.format(R.string.detail_branch,n+1),
        movement+" · "+t.text(if(n%2==0) R.string.detail_yang else R.string.detail_yin),
        hour(start)+" – "+hour(start+2)+" · "+t.text(if (large) R.string.detail_double else R.string.detail_traditional)),n)
}

private val planetSymbols="月 水星 金星 火星 木星 土星".split(' ')
private val planetReadings = listOf("Yuè", "Shuǐxīng", "Jīnxīng", "Huǒxīng", "Mùxīng", "Tǔxīng")
internal fun planetDetail(n: Int,t:DetailText):Detail {
    if (n==0) return Detail(planetSymbols[n],t.moon,listOf(t.text(R.string.detail_satellite)),12)
    return Detail(planetSymbols[n],t.pigments[Pigment.MERCURY.ordinal+n-1],
        listOf(t.literalNames[n-1]),12+n)
}
internal fun Detail.reading() = if (art in 12..17) planetReadings[art-12] else symbol.substringAfter(" · ")

private val numerals=listOf("初","一","二","三","四","五","六","七","八","九","十")
internal fun numeral(s:String):Int = when {
    s=="三十" -> 30
    s.startsWith("廿") -> 20+numerals.indexOf(s.drop(1))
    s=="二十" -> 20
    s.length>1 && s.startsWith("十") -> 10+numerals.indexOf(s.drop(1))
    else -> numerals.indexOf(s)
}

internal fun Screen.describeMark(i:Int,m:Mark,t:DetailText):Detail {
    fun Instant.format(pattern:String)=atZone(zone).format(DateTimeFormatter.ofPattern(pattern))
    val s=m.label
    val term=termNames.indexOf(s)
    if(term>=0) return Detail(s,t.solar[term],listOf(t.format(R.string.detail_longitude_solar,(270+term*15)%360),
        m.start.format("dd/MM/yyyy · HH:mm"),zone.id))
    if(s=="望" || s=="朔") return Detail(s,t.phases[if(s=="望") 4 else 0],
        listOf(m.start.format("dd/MM/yyyy · HH:mm"),zone.id))
    return when(i) {
        0 -> {
            val name=when(val ch=s[s.lastIndex-1]) {
                '冬' -> t.text(R.string.detail_winter_month)
                '臘' -> t.text(R.string.detail_twelfth_month)
                '正' -> t.text(R.string.detail_first_month)
                else -> t.format(R.string.detail_lunar_month,numeral(ch.toString()))
            }
            val days=(Duration.between(m.start,m.end).seconds/86400.0).roundToInt()
            val range=if(options.global) listOf(m.start.format("dd/MM/yyyy · HH:mm"),m.end.format("dd/MM/yyyy · HH:mm"))
                else listOf(m.start.format("dd/MM/yyyy")+" – "+m.end.minusNanos(1).format("dd/MM/yyyy"))
            Detail(s,name,range+((if(s.startsWith("閏")) t.text(R.string.detail_leap_month)+" · " else "")+
                (if(options.global) "≈ " else "")+t.format(R.string.detail_days,days)))
        }
        1 -> {
            val light=m.illumination
            val phase=t.phases[phaseIndex(light,m.waxing)]
            Detail(s,t.format(R.string.detail_lunar_day,numeral(s)),listOf(
                m.midpoint.format("dd/MM/yyyy · HH:mm"),
                "$phase · ${(light*100).roundToInt()} %",
                t.text(R.string.detail_next_full), (m.nextFull?.format("dd/MM HH:mm") ?: "—")))
        }
        2 -> branchDetail(s,t,dial.reading.largeHour)
        3 -> if (s.first() in branches) branchDetail(s.take(1),t,dial.reading.largeHour)
             else Detail(s,t.format(R.string.detail_fraction,numeral(s)),listOf(m.start.format("HH:mm:ss")+" – "+m.end.format("HH:mm:ss"),zone.id))
        else -> error("Unknown ring $i")
    }
}

// Use the same perimeter and normals as the renderer, including rounded corners.
internal class DialTouch(val g:Geometry,width:Float,height:Float) {
    private val bounds=g.fit(width,height)
    private val u=min(bounds.first,bounds.second)
    private val origin=Offset((width-bounds.first)/2,(height-bounds.second)/2)
    private val tracks=(-1..3).associateWith { i ->
        Track(bounds.first,bounds.second,u*if(i<0) .020f else g.inset(i),u*g.rounding/200,g.orientations[i+1])
    }
    fun hit(p:Offset,s:Screen,t:DetailText):Detail? {
        var best=.049f*u
        var selected:(()->Detail)?=null
        fun tryHit(i:Int,f:Float,normal:Float=0f,block:()->Detail) {
            val dist=(tracks.getValue(i).pointAt(f,normal*u*g.band)+origin-p).getDistance()
            if(dist<best) { best=dist; selected=block }
        }
        val d=s.dial
        val core=moonCore(bounds.first,bounds.second,g)
        val center=origin+Offset(bounds.first/2+u*g.centerX/1000,bounds.second/2+u*g.centerY/1000)
        val rel=(p-center)/core
        if(abs(rel.x)<.16f && rel.y in -.044f.. .107f) {
            if(rel.y>.03f) return branchDetail(d.reading.timeString.take(1),t,d.reading.largeHour)
            return Detail(d.reading.dateString,t.format(R.string.detail_lunar_day,d.reading.date.day),listOf(
                s.dateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")),
                t.phases[phaseIndex(d.moon.illumination,d.moon.waxing)]+" · ${(d.moon.illumination*100).roundToInt()} %",
                t.text(R.string.detail_next_full), d.moon.nextFull.atZone(s.zone).format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))))
        }
        d.terms.forEach { m -> tryHit(-1,m.fraction) { s.describeMark(-1,m,t) } }
        d.rings.forEachIndexed { i,r ->
            r.labels.forEach { m -> tryHit(i,m.fraction) { s.describeMark(i,m,t) } }
            r.events.forEach { m -> tryHit(i,m.fraction,.44f) { s.describeMark(i,m,t) } }
        }
        d.astronomy.positions.forEach { b ->
            tryHit(0,b.fraction.toFloat(),.46f) {
                val n=b.body.ordinal
                planetDetail(n,t)
            }
        }
        d.astronomy.times.forEach { e ->
            val card={ Detail(if(e.event.ordinal<4) "日" else "月",t.pigments[Pigment.MIDNIGHT.ordinal+e.event.ordinal],
                listOf(s.timeOf(e.event),s.zone.id)) }
            tryHit(2,e.dayFraction,-.46f,card)
            e.hourFraction?.let { tryHit(3,it,-.46f,card) }
        }
        return selected?.invoke()
    }
    fun nearest(p:Offset,ring:Int?=null):Pair<Int,Float>? {
        var best=u*.065f
        var nearest:Pair<Int,Float>?=null
        for(i in 0..3) {
            if(ring!=null && ring!=i) continue
            val track=tracks.getValue(i)
            for(j in 0 until 360) {
                val f=j/360f
                val distance=(track.pointAt(f)+origin-p).getDistance()
                if(distance<best) { best=distance; nearest=i to f }
            }
        }
        return nearest
    }
}
