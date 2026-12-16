package chinendar

import java.time.*
import kotlin.test.*

class PillarsTest {
    private val zone=ZoneId.of("Europe/Madrid")
    private val calendar=ChineseCalendar(CalendarConfig(zone))
    private fun at(whenLocal:String) = calendar.dial(LocalDateTime.parse(whenLocal).atZone(zone).toInstant()).pillars(zone)
    private fun Pillars.signs()=listOf(year,month,day,hour).joinToString(" ")

    @Test fun almanacAndBazi() {
        assertEquals("乙巳 己丑 丙午 甲午",at("2026-02-01T12:00").signs())
        assertEquals("丙午 庚寅 乙卯 壬午",at("2026-02-10T12:00").signs())
        assertEquals("丙午 庚子 癸亥 戊午",at("2026-12-15T11:31").signs())
        assertEquals("庚子",at("2026-12-08T12:00").month.toString())
        assertEquals("庚子",at("2026-12-23T12:00").month.toString())
    }

    @Test fun lunarNewYearAndSolarYear() {
        val cn = ZoneId.of("Asia/Shanghai")
        val engine = ChineseCalendar(CalendarConfig(cn))
        fun noon(date:String) = engine.dial(LocalDate.parse(date).atTime(12,0).atZone(cn).toInstant()).pillars(cn).signs()
        assertEquals("甲辰 丙寅 甲辰 庚午",noon("2024-02-10"))
        assertEquals("甲辰 丁丑 戊戌 戊午",noon("2025-01-29"))
        for (city in listOf("Europe/Madrid","Asia/Shanghai","America/New_York","Pacific/Auckland")) {
            val z=ZoneId.of(city)
            val local=ChineseCalendar(CalendarConfig(z))
            for (day in 0L..59L) {
                val date=LocalDate.of(2026,2,10).plusDays(day)
                val pillars=(1..23 step 2).map { h -> local.dial(date.atTime(h,30).atZone(z).toInstant()).pillars(z) }
                assertEquals((1..11).toList()+0,pillars.map { it.hour.branch })
                assertEquals(1,pillars.map { it.day }.distinct().size)
                assertEquals(((51+day)%10).toInt(),pillars.first().day.stem)
                assertEquals(((51+day)%12).toInt(),pillars.first().day.branch)
            }
        }
    }

    @Test fun samePillarsDifferentLocalLunarDates() {
        // USNO: conjunction on 2026-01-18 19:52 UTC, already Jan 19 in China.
        fun localDial(z:ZoneId)=ChineseCalendar(CalendarConfig(z)).dial(
            LocalDateTime.parse("2026-02-10T11:30").atZone(z).toInstant())
        val china=ZoneId.of("Asia/Shanghai")
        val madrid=localDial(zone)
        val shanghai=localDial(china)
        assertEquals(LunarDate(12,24),madrid.reading.date)
        assertEquals(LunarDate(12,23),shanghai.reading.date)
        assertEquals(madrid.pillars(zone),shanghai.pillars(china))
    }

    @Test fun exactBoundaries() {
        val dial=calendar.dial(Instant.parse("2026-03-01T12:00:00Z"))
        for ((i,term) in dial.terms.withIndex()) {
            val before=calendar.dial(term.start.minusSeconds(1)).pillars(zone)
            val after=calendar.dial(term.start).pillars(zone)
            assertEquals(i==3,before.year!=after.year,term.label)
            assertEquals(i%2==1,before.month!=after.month,term.label)
        }
    }

    @Test fun midnightAndZi() {
        val zi=at("2026-02-10T23:00")
        assertEquals(11,at("2026-02-10T22:59").hour.branch)
        assertEquals("乙卯",zi.day.toString())
        assertEquals("丙子",zi.hour.toString())
        assertEquals("戊子",at("2026-02-11T00:00").hour.toString())
        assertEquals(1,at("2026-02-11T01:00").hour.branch)
    }

    @Test fun solarAndCivil() {
        val site=Location(40.4167,-3.7033)
        val t=Instant.parse("2026-02-10T23:30:00Z")
        val solar=ChineseCalendar(CalendarConfig(zone,site,apparentTime=true)).dial(t).pillars(zone,site.longitude)
        assertEquals(LocalDate.of(2026,2,10),solar.date)
        assertEquals("乙卯",solar.day.toString())
        assertEquals("丙辰",calendar.dial(t).pillars(zone).day.toString())
        for (instant in listOf(ChineseCalendar.MIN,ChineseCalendar.MAX,Instant.parse("2026-10-25T01:30:00Z"))) {
            assertEquals(calendar.dial(instant).pillars(zone),
                ChineseCalendar(CalendarConfig(zone,largeHour=true)).dial(instant).pillars(zone))
        }
    }
}
