package org.chinendar.android

import chinendar.*
import java.net.URL
import java.time.*
import javax.net.ssl.HttpsURLConnection
import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

internal data class UsnoQuery(val date:LocalDate,val site:Location,val offset:ZoneOffset) {
    val url get()="https://aa.usno.navy.mil/api/rstt/oneday?date=$date&coords=${site.latitude},${site.longitude}&tz=${offset.totalSeconds/3600.0}"

    fun parse(text:String):Map<SkyEvent,Instant> {
        val root=Json.parseToJsonElement(text).jsonObject
        require("error" !in root)
        val xy=root.getValue("geometry").jsonObject.getValue("coordinates").jsonArray
        require(abs(xy[0].jsonPrimitive.double-site.longitude)<.0001 &&
            abs(xy[1].jsonPrimitive.double-site.latitude)<.0001)
        val data=root.getValue("properties").jsonObject.getValue("data").jsonObject
        fun number(key:String)=data.getValue(key).jsonPrimitive.int
        require(date==LocalDate.of(number("year"),number("month"),number("day")))
        require(data.getValue("tz").jsonPrimitive.double*3600==offset.totalSeconds.toDouble())
        require(!data.getValue("isdst").jsonPrimitive.boolean)
        val times=mutableMapOf<SkyEvent,Instant>()
        for(moon in listOf(false,true)) {
            val rows=data.getValue(if(moon) "moondata" else "sundata").jsonArray
            for(item in rows) {
                val row=item.jsonObject
                val event=when(row.getValue("phen").jsonPrimitive.content) {
                    "Rise" -> if(moon) SkyEvent.MOONRISE else SkyEvent.SUNRISE
                    "Set" -> if(moon) SkyEvent.MOONSET else SkyEvent.SUNSET
                    "Upper Transit" -> if(moon) SkyEvent.HIGH_MOON else SkyEvent.NOON
                    else -> continue
                }
                val time=LocalTime.parse(row.getValue("time").jsonPrimitive.content)
                require(times.put(event,date.atTime(time).toInstant(offset))==null)
            }
        }
        require(times.isNotEmpty())
        return times
    }

    suspend fun fetch()=withContext(Dispatchers.IO) {
        val connection=URL(url).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects=false
            connection.connectTimeout=8000
            connection.readTimeout=8000
            connection.useCaches=false
            check(connection.responseCode==200)
            connection.inputStream.bufferedReader().use { parse(it.readText()) }
        } finally { connection.disconnect() }
    }
}

internal fun Screen.usnoQuery():UsnoQuery? {
    val point=site ?: return null
    val date=dateTime.toLocalDate()
    val start=date.atStartOfDay(zone)
    val end=date.plusDays(1).atStartOfDay(zone)
    if(options.apparent || date.year !in 1700..2100 || start.offset!=end.offset) return null
    fun rounded(x:Double)=round(x*10000)/10000
    return UsnoQuery(date,Location(rounded(point.latitude),rounded(point.longitude)),start.offset)
}

internal fun Screen.withUsno(times:Map<SkyEvent,Instant>):Screen {
    val r=dial.reading
    fun fraction(t:Instant,start:Instant,end:Instant)=
        (Duration.between(start,t).toMillis().toDouble()/Duration.between(start,end).toMillis()).toFloat()
    val updated=times.map { (event,t) ->
        SkyTime(event,t,fraction(t,r.startOfDay,r.nextDay),
            if(t>=r.startOfHour && t<r.endOfHour) fraction(t,r.startOfHour,r.endOfHour) else null)
    } + dial.astronomy.times.filter { it.event==SkyEvent.MIDNIGHT }
    return copy(official=true,dial=dial.copy(astronomy=dial.astronomy.copy(times=updated.sortedBy { it.instant })))
}
