package chinendar

import java.time.*
import kotlin.test.*

class UpcomingTest {
    private val zone=ZoneId.of("Europe/Madrid")
    private val calendar=ChineseCalendar(CalendarConfig(zone,Location(40.4167,-3.7033)))
    private val start=Instant.parse("2026-12-14T00:00:00Z")

    @Test fun rollsOverAtEvent() {
        for (group in EventGroup.entries) {
            val first=assertNotNull(calendar.upcoming(group,start))
            assertEquals(first,calendar.upcoming(group,first.instant.minusSeconds(1)))
            val second=assertNotNull(calendar.upcoming(group,first.instant))
            assertTrue(second.instant>first.instant)
            assertNotEquals(first.name,second.name)
        }
    }

    @Test fun madrid() {
        val dawn=calendar.upcoming(EventGroup.SUN,start)!!
        assertEquals("SUNRISE",dawn.name)
        assertEquals("08:30",dawn.instant.plusSeconds(30).atZone(zone).toLocalTime().toString().take(5))
        assertEquals("冬至",calendar.upcoming(EventGroup.TERMS,start)?.name)
        assertEquals("望",calendar.upcoming(EventGroup.PHASES,start)?.name)
    }

    @Test fun requiresLocationOnlyForHorizon() {
        val other=ChineseCalendar(CalendarConfig(ZoneId.of("Asia/Shanghai")))
        assertNull(other.upcoming(EventGroup.SUN,start))
        assertNull(other.upcoming(EventGroup.MOON,start))
        val newYear=other.upcoming(EventGroup.FESTIVALS,Instant.parse("2026-02-16T15:00:00Z"))!!
        assertEquals("元旦",newYear.name)
        assertEquals(Instant.parse("2026-02-16T16:00:00Z"),newYear.instant)
    }
}
