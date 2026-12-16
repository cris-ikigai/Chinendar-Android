package chinendar

import java.time.*
import kotlin.test.*

class EclipseTest {
    @Test fun maximaAndCivilDay() {
        val madrid=ZoneId.of("Europe/Madrid")
        val date=LocalDate.of(2026,8,12)
        val pair=Eclipses.from(date,madrid)
        assertEquals(listOf("ST","LP"),pair.map { it.code })
        assertEquals(Instant.parse("2026-08-12T17:45:51Z"),pair.first().peak)
        assertEquals(19,pair.first().peak.atZone(madrid).hour)
        assertEquals("LP",Eclipses.from(date.plusDays(1),madrid).first().code)
        assertEquals("ST",Eclipses.from(date.plusDays(1),ZoneId.of("Asia/Tokyo")).first().code)
        assertEquals("SH",Eclipses.from(LocalDate.of(2023,4,20),madrid).first().code)
        assertEquals("SA",Eclipses.from(LocalDate.of(2026,2,17),madrid).first().code)
        assertEquals("LT",Eclipses.from(LocalDate.of(2026,3,3),madrid).first().code)
    }
}
