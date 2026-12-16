package chinendar

import java.time.*
import java.time.format.DateTimeFormatter
import kotlin.test.*

// USNO API 4.0.1, rstt/oneday. Times in local civil time.
class UsnoTest {
    private fun checkDay(zone:String,site:Location,date:String,expected:String, maxDifference:Long=0) {
        val z=ZoneId.of(zone)
        val t=LocalDate.parse(date).atTime(12,0).atZone(z).toInstant()
        val times=ChineseCalendar(CalendarConfig(z,site)).dial(t).astronomy.times
        val fmt=DateTimeFormatter.ofPattern("HH:mm").withZone(z)
        val actual=SkyEvent.entries.drop(1).joinToString(" ") { event ->
            fmt.format(times.single { it.event==event }.instant.plusSeconds(30))
        }
        assertEquals(expected.split(" ").size,actual.split(" ").size)
        for((reference,calculated) in expected.split(" ").zip(actual.split(" "))) {
            val delta=Duration.between(LocalTime.parse(reference),LocalTime.parse(calculated)).abs()
            assertTrue(delta.toMinutes()<=maxDifference,"USNO $expected vs $actual")
        }
    }
    private val madrid=Location(40.4167,-3.7033)
    @Test fun granadaWinter()=checkDay("Europe/Madrid",Location(37.1773,-3.5986),"2026-12-14","08:20 13:09 17:58 12:02 17:26 22:57",1)
    @Test fun madridWinter()=checkDay("Europe/Madrid",madrid,"2026-12-14","08:30 13:09 17:49 12:08 17:26 22:52")
    @Test fun madridNext()=checkDay("Europe/Madrid",madrid,"2026-12-15","08:31 13:10 17:49 12:31 18:08 23:54")
    @Test fun madridSummer()=checkDay("Europe/Madrid",madrid,"2026-06-21","06:45 14:17 21:48 13:56 20:06 01:44")
    @Test fun sydney()=checkDay("Australia/Sydney",Location(-33.8688,151.2093),"2026-12-14","05:38 12:50 20:01 09:49 16:48 23:39",maxDifference=1)
    @Test fun newYork()=checkDay("America/New_York",Location(40.7128,-74.006),"2026-12-14","07:12 11:51 16:29 10:55 16:16 21:45",1)
    @Test fun tokyo()=checkDay("Asia/Tokyo",Location(35.6762,139.6503),"2026-12-14","06:43 11:36 16:29 10:16 15:36 21:02",1)
    @Test fun delhi()=checkDay("Asia/Kolkata",Location(28.6139,77.209),"2026-12-14","07:05 12:16 17:26 10:49 16:23 22:02",1)
}
