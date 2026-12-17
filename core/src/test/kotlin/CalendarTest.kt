package chinendar

import java.time.*
import kotlin.test.*

class CalendarTest {
    private val ny = ZoneId.of("America/New_York")
    private val calendar = ChineseCalendar(CalendarConfig(ny, Location(40.0,-74.0), true,false,true))
    private fun midnight(day: String) = LocalDate.parse(day).atStartOfDay(ny).toInstant()
    private fun rows(file: String) = javaClass.getResourceAsStream("/$file.csv")!!
        .bufferedReader().use { it.readLines().drop(1).map { line -> line.split(',') } }

    @Test fun swiftExamples() = compare("conversiones",4)
    @Test fun swiftMatrix() = compare("reference/calendar",392)

    private fun compare(file: String, count: Int) {
        val cases = rows(file)
        assertEquals(count,cases.size)
        val failures = mutableListOf<String>()
        for (r in cases) {
            val engine = ChineseCalendar(CalendarConfig(ZoneId.of(r[1]),Location(r[2].toDouble(),r[3].toDouble()),
                r[4].toBooleanStrict(),r[5].toBooleanStrict(),r[6].toBooleanStrict()))
            val v = engine.at(Instant.parse(r[0]))
            if (v.dateString+v.timeString != r[7]) failures.add("$r -> ${v.dateString}${v.timeString}")
            if (r.size > 8) {
                assertEquals(LunarDate(r[8].toInt(),r[9].toInt(),r[10].toBooleanStrict()),v.date,r.toString())
                for ((i,t) in listOf(v.startOfDay,v.nextDay).withIndex())
                    assertEquals(r[11+i].toDouble(),t.epochSecond+t.nano/1e9,0.001)
            }
        }
        assertTrue(failures.isEmpty(), "${failures.size} differences: "+failures.take(10).joinToString("\n"))
    }

    @Test fun navigation() {
        fun verify(month: Boolean, vararg pairs: Pair<String,String>) {
            for ((a,b) in pairs) {
                val move = if (month) calendar::shiftMonth else calendar::shiftYear
                assertEquals(midnight(b),move(midnight(a),1),a)
                assertEquals(midnight(a),move(midnight(b),-1),b)
            }
        }
        verify(true,"2024-11-20" to "2024-12-20","2024-11-21" to "2024-12-21",
            "2024-01-11" to "2024-02-09","2023-12-12" to "2024-01-11")
        verify(false,"2023-12-31" to "2024-12-20","2024-01-01" to "2024-12-21","2023-01-21" to "2024-02-09")
    }

    @Test fun search() {
        for (anchor in listOf("2024-12-20","2024-12-22")) {
            val year = calendar.at(midnight(anchor)).cycleYear
            for (day in 20..22) assertEquals(midnight("2024-12-$day"),calendar.find(year,LunarDate(11,day)))
        }
        for ((target,expected) in listOf(LunarDate(8,15) to "2025-10-05",LunarDate(12,8) to "2026-01-25",
            LunarDate(12,30) to "2026-02-16",LunarDate(1,1) to "2026-02-17"))
            assertEquals(midnight(expected),calendar.findNext(midnight("2025-01-29"),target))
    }

    @Test fun swiftBoundaries() {
        val cases = rows("reference/boundaries")
        assertEquals(3984,cases.size)
        val engines = mutableMapOf<CalendarConfig,ChineseCalendar>()
        val failed = mutableListOf<String>()
        for (r in cases) {
            val config = CalendarConfig(ZoneId.of("Asia/Shanghai"), Location(34.52,108.94),
                r[1].toBooleanStrict(),r[2].toBooleanStrict(),r[3].toBooleanStrict())
            val c = engines.getOrPut(config) { ChineseCalendar(config) }
            val v = c.at(Instant.ofEpochSecond(r[0].toLong()))
            val actual = listOf(v.date.month,v.date.day,v.date.leap,v.time.hour,v.time.quarter,v.time.minor,
                v.dateString+v.timeString).map { it.toString() }
            if (actual != r.drop(4)) failed.add("$r -> $actual")
        }
        assertTrue(failed.isEmpty(), "${failed.size} differences: "+failed.take(8).joinToString("\n"))
    }

    @Test fun apparentTime() {
        for (lon in listOf(-180.0,-74.0,0.0,108.94,180.0)) for (large in listOf(true,false)) {
            val c = ChineseCalendar(CalendarConfig(ZoneId.of("Asia/Shanghai"),Location(40.0,lon),true,true,large))
            assertEquals(Math.round(lon*240).toInt(),(c.effectiveZone as ZoneOffset).totalSeconds)
            for (iso in listOf("2026-02-17T12:01:00Z","2026-03-08T07:00:00Z","2026-11-01T06:00:00Z",
                    "2026-11-24T04:43:00Z","2026-05-01T12:00:00Z","2026-08-01T12:00:00Z")) {
                val start = c.at(Instant.parse(iso)).startOfDay
                for (delta in listOf(-1L,0L,1L,86400L,-86400L)) {
                    val t = start.plusSeconds(delta)
                    val v = c.at(t)
                    assertTrue(v.startOfDay <= t && t < v.nextDay)
                    assertTrue(v.startOfHour <= t && t < v.endOfHour)
                    assertEquals(v.startOfDay,c.startOfDay(v.startOfDay))
                    assertEquals(v.nextDay,c.startOfDay(v.nextDay))
                }
            }
            val after = Instant.parse("2026-10-21T16:00:00Z")
            val target = LunarDate(1,1)
            val next = assertNotNull(c.findNext(after,target,ChineseTime(8,2)))
            assertTrue(next > after)
            assertEquals(target,c.at(next).date)
        }
    }

    @Test fun supportedRange() {
        for (global in listOf(false,true)) {
            val c = ChineseCalendar(CalendarConfig(ZoneOffset.UTC,globalMonth=global))
            assertEquals(ChineseCalendar.MIN,c.at(Instant.MIN).instant)
            assertEquals(ChineseCalendar.MAX,c.at(Instant.MAX).instant)
            assertNull(c.shiftMonth(ChineseCalendar.MAX,1))
            assertNull(c.shiftMonth(ChineseCalendar.MIN,-1))
            assertNull(c.find(2025,LunarDate(13,1)))
            for (year in 1902..2999) {
                val t = LocalDate.of(year,6,1).atStartOfDay().toInstant(ZoneOffset.UTC)
                val v = c.at(t)
                assertTrue(v.monthsInCycle in 12..13)
                assertEquals(t,c.find(year,v.date),"year=$year global=$global")
            }
        }
    }

    @Test fun civilZoneChanges() {
        for (iso in listOf("2024-10-09","2024-12-20","2024-12-31")) {
            val t = midnight(iso)
            calendar.at(t)
            assertEquals(ChineseCalendar(calendar.config).at(t.plusSeconds(86400)),calendar.at(t.plusSeconds(86400)))
        }
        val zone = ZoneId.of("Asia/Shanghai")
        val t = midnight("2024-10-09").plusSeconds(66600)
        val changed = ChineseCalendar(calendar.config.copy(zone=zone))
        assertEquals(t.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant(),changed.at(t).startOfDay)
        assertEquals(calendar.at(t).startOfDay,ChineseCalendar(CalendarConfig(ny,apparentTime=true)).at(t).startOfDay)
    }

    @Test fun ephemerisMatchesSwift() {
        val eph = javaClass.getResourceAsStream("/ephemeris.bin")!!.use(::LocalEphemeris)
        val events = rows("reference/events")
        assertEquals(53659,events.size)
        val years = events.groupBy { it[0].toInt() }
        for (year in 1900..3000) {
            val annual = eph.events(year)
            val group = years.getValue(year)
            assertEquals(group.size,annual.terms.size+annual.phases.size)
            for (row in group) {
                val index = row[2].toInt()
                val event = if (row[1]=="term") annual.terms[index] else {
                    assertEquals(if ((index%2==0)==annual.firstIsNew) "new" else "full",row[1])
                    annual.phases[index]
                }
                assertEquals(Instant.ofEpochSecond(row[3].toLong()),event)
            }
        }
    }

    @Test fun allMonthTransitions() {
        for (global in listOf(false,true)) {
            val c = ChineseCalendar(CalendarConfig(ZoneOffset.UTC,globalMonth=global))
            var v = c.at(ChineseCalendar.MIN)
            while (v.nextMonthStart <= ChineseCalendar.MAX) {
                val next = c.at(v.nextMonthStart)
                assertEquals(1,next.date.day)
                assertEquals(v.nextMonthStart,next.monthStart)
                assertTrue(next.nextMonthStart > next.monthStart)
                assertEquals(next.monthStart,c.find(next.cycleYear,next.date),next.toString())
                v = next
            }
        }
    }

    @Test fun swiftRingBoundaries() {
        val zone=ZoneId.of("Europe/Madrid")
        val t=Instant.parse("2026-12-17T18:00:00Z")
        for (large in listOf(false,true)) {
            val d=ChineseCalendar(CalendarConfig(zone,globalMonth=true,largeHour=large)).dial(t)
            assertEquals(0f,d.rings[0].ticks.first())
            assertEquals(0f,d.rings[1].ticks.first())
            assertEquals("一",d.rings[1].labels.last().label)
            assertEquals("子丑寅卯辰巳午未申酉戌亥",d.rings[2].labels.joinToString("") { it.label })
            assertEquals(if(large) 12 else 24,d.rings[2].ticks.size)
            val marks=d.rings[3].labels
            assertEquals(if(large) "酉一二三四五六七八" else "戌初一二三四戌正一二三四",marks.joinToString("") { it.label })
            if (!large) assertEquals(.5f,marks[5].fraction)
        }
    }

    @Test fun dialPositions() {
        for (global in listOf(false,true)) for (apparent in listOf(false,true)) {
            val engine = ChineseCalendar(calendar.config.copy(globalMonth=global,apparentTime=apparent))
            for (t in listOf(ChineseCalendar.MIN,ChineseCalendar.MAX,midnight("2025-07-25"),
                    midnight("2024-03-10"),midnight("2024-11-03"),midnight("2024-12-21"))) {
                val d = engine.dial(t)
                assertEquals(24,d.terms.size)
                assertEquals(4,d.rings.size)
                assertTrue(d.phase in 0f..1f)
                for (ring in d.rings) {
                    assertTrue(ring.progress in 0f..1f)
                    assertTrue(ring.labels.isNotEmpty())
                    assertTrue(ring.ticks.all { it in 0f..1f })
                    assertEquals(ring.ticks.sorted(),ring.ticks)
                }
            }
        }
    }
}
