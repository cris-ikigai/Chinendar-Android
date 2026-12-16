package org.chinendar.android

import chinendar.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class UsnoQueryTest {
    private val zone=ZoneId.of("Europe/Madrid")
    private val site=Location(40.4167,-3.7033)
    private fun screen(date:String):Screen {
        val dial=ChineseCalendar(CalendarConfig(zone,site)).dial(Instant.parse(date+"T12:00:00Z"))
        return Screen(Options(location=site),zone,dial,false,DeviceFix(FixState.MANUAL))
    }
    private val json=javaClass.getResourceAsStream("/usno-madrid.json")!!.bufferedReader().use { it.readText() }

    @Test fun madrid() {
        val s=screen("2026-12-14")
        val times=s.usnoQuery()!!.parse(json)
        assertEquals(6,times.size)
        val verified=s.withUsno(times)
        assertTrue(verified.official)
        for(frame in listOf(s,verified)) {
            assertEquals("12:08",frame.timeOf(SkyEvent.MOONRISE))
            assertEquals("22:52",frame.timeOf(SkyEvent.MOONSET))
            assertEquals("17:49",frame.timeOf(SkyEvent.SUNSET))
        }
    }

    @Test fun rejectUnrelatedData() {
        val query=screen("2026-12-14").usnoQuery()!!
        for(other in listOf(query.copy(offset=ZoneOffset.UTC),query.copy(site=Location(41.0,-3.7)),
            query.copy(date=query.date.plusDays(1)))) {
            assertTrue(runCatching { other.parse(json) }.isFailure)
        }
        assertTrue(runCatching { query.parse("{}") }.isFailure)
    }

    @Test fun civilDaysOnly() {
        assertNull(screen("2026-03-29").usnoQuery())
        assertNull(screen("2026-10-25").usnoQuery())
        assertEquals(ZoneOffset.ofHours(2),screen("2026-06-21").usnoQuery()!!.offset)
    }
}
