package org.chinendar.android

import chinendar.Location
import org.junit.Assert.*
import org.junit.Test

class LocationTest {
    @Test fun localityNeedsCityAndCountry() {
        assertEquals("Granada, España", placeName("Granada", "España"))
        assertNull(placeName(null, "España"))
        assertNull(placeName("Granada", " "))
        assertEquals("Singapore", placeName("Singapore", "Singapore"))
    }
    private val madrid = Location(40.4168,-3.7038)
    private val barcelona = Location(41.3851,2.1734)
    private val options = Options("Europe/Madrid",madrid,apparent=true,automatic=true)

    @Test fun manualIgnoresDevice() {
        assertFalse(Options().automatic)
        val config = options.copy(automatic=false).config(DeviceFix(FixState.PRECISE,barcelona))
        assertEquals(madrid,config.location)
        assertTrue(config.apparentTime)
    }

    @Test fun missingFixSuspendsSolarTimeWithoutUsingManualCoordinates() {
        for (state in listOf(FixState.PERMISSION,FixState.DISABLED,FixState.SEARCHING,FixState.UNAVAILABLE)) {
            val config = options.config(DeviceFix(state))
            assertNull(config.location)
            assertFalse(config.apparentTime)
        }
    }

    @Test fun movementUpdatesLocationAndPreservesZone() {
        val first = options.config(DeviceFix(FixState.APPROXIMATE,madrid))
        val next = options.config(DeviceFix(FixState.PRECISE,barcelona))
        assertEquals(madrid,first.location)
        assertEquals(barcelona,next.location)
        assertEquals("Europe/Madrid",next.zone.id)
        assertTrue(first.apparentTime && next.apparentTime)
    }

    @Test fun noManualCoordinatesMeansNoSolarTime() {
        val missing = options.copy(automatic=false,location=null)
            .config(DeviceFix(FixState.PRECISE,barcelona))
        assertNull(missing.location)
        assertFalse(missing.apparentTime)
    }

    @Test fun granadaRetainsMadridZoneAcrossSeasons() {
        val granada = Location(37.1773,-3.5986)
        val current = options.config(DeviceFix(FixState.PRECISE,granada))
        assertEquals(granada,current.location)
        assertEquals("Europe/Madrid",current.zone.id)
        fun hours(month:Int) = java.time.LocalDate.of(2026,month,15)
            .atStartOfDay(current.zone).offset.totalSeconds / 3600
        assertEquals(1,hours(1))
        assertEquals(2,hours(7))
    }
}
