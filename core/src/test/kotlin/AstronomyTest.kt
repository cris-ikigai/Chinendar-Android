package chinendar

import java.time.*
import kotlin.math.*
import kotlin.test.*

class AstronomyTest {
    @Test fun swiftSky() {
        val cases = javaClass.getResourceAsStream("/reference/sky.csv")!!.bufferedReader().use { it.readLines().drop(1) }
        assertEquals(108,cases.size)
        var maxTime = 0.0
        var maxAngle = 0.0
        var events = 0
        for (row in cases) {
            val r = row.split(',')
            val site = if (r[2]=="-") null else Location(r[2].toDouble(),r[3].toDouble())
            val c = ChineseCalendar(CalendarConfig(ZoneId.of(r[1]),site,apparentTime=r[4].toBooleanStrict(),legacySky=true))
            val d = c.dial(Instant.parse(r[0]))
            val sky = d.astronomy
            assertEquals(6,sky.positions.size)
            for ((i,p) in sky.positions.withIndex()) {
                val error = abs(p.fraction-r[5+i].toDouble())
                maxAngle = max(maxAngle,error)
                assertTrue(error<1e-8,"$row $p")
            }
            for ((i,event) in SkyEvent.entries.withIndex()) {
                val found = sky.times.singleOrNull { it.event==event }
                val time = r[11+i].toDoubleOrNull()
                if (time==null) assertNull(found,"$row $event") else {
                    val actual = assertNotNull(found,"$row $event")
                    val error = abs(actual.instant.epochSecond+actual.instant.nano/1e9-time)
                    assertTrue(error<0.001,"$row $event $error")
                    assertTrue(actual.dayFraction in 0f..1f)
                    maxTime=max(maxTime,error)
                    events++
                }
            }
        }
        println("events=$events maxErrorSeconds=$maxTime maxFractionError=$maxAngle")
    }

    @Test fun polarAndHourMarkers() {
        val polar = ChineseCalendar(CalendarConfig(ZoneId.of("Europe/Oslo"),Location(69.65,18.96)))
        for ((month,state) in listOf("06" to PolarState.DAY,"12" to PolarState.NIGHT)) {
            val sky=polar.dial(Instant.parse("2026-$month-21T12:00:00Z")).astronomy
            assertEquals(state,sky.polar)
            assertFalse(sky.times.any { it.event==SkyEvent.SUNRISE || it.event==SkyEvent.SUNSET })
        }
        val madrid = ChineseCalendar(CalendarConfig(ZoneId.of("Europe/Madrid"),Location(40.4168,-3.7038)))
        val t = Instant.parse("2026-12-14T10:15:00Z")
        val times = madrid.dial(t).astronomy.times
        assertTrue(times.isNotEmpty())
        for (event in times) {
            val v = madrid.dial(event.instant).astronomy.times.single { it.event==event.event }
            assertTrue(assertNotNull(v.hourFraction) in 0f..1f)
        }
        assertEquals(times,madrid.dial(t).astronomy.times)
    }
}
