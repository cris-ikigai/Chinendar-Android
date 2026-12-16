package chinendar

import java.time.*
import kotlin.test.*

class AlertTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val calendar = ChineseCalendar(CalendarConfig(zone))
    private fun next(now: String, advance: Int=0, term: Int=-1) =
        calendar.nextAlert(Instant.parse(now), LunarDate(1,1),term,540,advance)!!.atZone(zone)

    @Test fun newYear() {
        assertEquals("2026-02-17T09:00",next("2026-01-01T00:00:00Z").toLocalDateTime().toString())
        assertEquals("2026-02-16T09:00",next("2026-01-01T00:00:00Z",1).toLocalDateTime().toString())
    }
    @Test fun skipDeliveredAndExpiredAdvance() {
        assertEquals(2027,next("2026-02-17T01:00:00Z").year)
        assertEquals(2027,next("2026-02-16T02:00:00Z",1).year)
    }
    @Test fun annualAlertAfterZoneChange() {
        val now=Instant.parse("2026-01-01T00:00:00Z")
        for (id in listOf("Europe/Madrid","Europe/Lisbon","Asia/Shanghai")) {
            val z=ZoneId.of(id)
            val engine=ChineseCalendar(CalendarConfig(z))
            val due=engine.nextAlert(now,LunarDate(1,1),-1,540,1)!!
            assertEquals(LocalDateTime.parse("2026-02-16T09:00"),due.atZone(z).toLocalDateTime())
            assertTrue(engine.nextAlert(due,LunarDate(1,1),-1,540,1)!!>due)
        }
    }
    @Test fun winterSolstice() {
        val first = next("2026-12-01T00:00:00Z",term=0)
        assertEquals(LocalDate.of(2026,12,22),first.toLocalDate())
        assertEquals(2027,next(first.toInstant().toString(),term=0).year)
    }
}
