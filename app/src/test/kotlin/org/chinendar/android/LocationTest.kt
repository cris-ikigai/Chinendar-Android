package org.chinendar.android

import chinendar.Location
import org.junit.Assert.*
import org.junit.Test

class LocationTest {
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
}
