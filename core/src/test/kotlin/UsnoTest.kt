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
        for((reference,calculated) in expected.split(" ").zip(actual.split(" "))) {
            val delta=Duration.between(LocalTime.parse(reference),LocalTime.parse(calculated)).abs()
            assertTrue(delta.toMinutes()<=maxDifference,"USNO $expected vs $actual")
        }
    }
    private val madrid=Location(40.4167,-3.7033)
    @Test fun madridWinter()=checkDay("Europe/Madrid",madrid,"2026-12-14","08:30 13:09 17:49 12:08 17:26 22:52")
    @Test fun madridNext()=checkDay("Europe/Madrid",madrid,"2026-12-15","08:31 13:10 17:49 12:31 18:08 23:54")
    @Test fun madridSummer()=checkDay("Europe/Madrid",madrid,"2026-06-21","06:45 14:17 21:48 13:56 20:06 01:44")
    @Test fun sydney()=checkDay("Australia/Sydney",Location(-33.8688,151.2093),"2026-12-14","05:38 12:50 20:01 09:49 16:48 23:39",maxDifference=1)
}
