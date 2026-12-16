package chinendar

import java.time.*
import kotlin.test.*

class LunarInfoTest {
    private val engine=ChineseCalendar(CalendarConfig(ZoneId.of("Europe/Madrid")))
    private val t=Instant.parse("2026-12-14T15:00:00Z")

    @Test fun previousNewAndNextFull() {
        val m=engine.dial(t).moon
        assertTrue(m.waxing)
        assertTrue(m.ageDays in 5.0..6.0)
        assertTrue(m.illumination in 0.18..0.42)
        assertEquals(engine.upcoming(EventGroup.PHASES,t)!!.instant,m.nextFull)
        val full=engine.dial(m.nextFull).moon
        assertFalse(full.waxing)
        assertTrue(full.illumination>0.99)
        assertTrue(full.nextFull>m.nextFull)
        val newMoon=engine.upcoming(EventGroup.PHASES,m.nextFull)!!.instant
        val new=engine.dial(newMoon).moon
        assertEquals(0.0,new.ageDays)
        assertTrue(new.illumination<0.01)
        assertTrue(new.waxing)
        assertEquals(full.nextFull,new.nextFull)
    }

    @Test fun independentOfCivilMonthAndSite() {
        val other=ChineseCalendar(CalendarConfig(ZoneId.of("Asia/Shanghai"),Location(31.2,121.5),true,true))
        for (day in 0..35) {
            val instant=t.plusSeconds(day*86400L)
            assertEquals(engine.dial(instant).moon,other.dial(instant).moon)
        }
    }
}
