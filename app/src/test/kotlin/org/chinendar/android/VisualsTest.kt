package org.chinendar.android

import androidx.datastore.preferences.core.mutablePreferencesOf
import chinendar.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class VisualsTest {
    private val now=Instant.parse("2026-12-14T12:00:00Z")
    private val calendar=ChineseCalendar(CalendarConfig(ZoneId.of("Europe/Madrid"),Location(40.4167,-3.7033)))

    @Test fun solarEdgesAreInclusive() {
        val sky=calendar.dial(now).astronomy
        for (event in listOf(SkyEvent.SUNRISE,SkyEvent.SUNSET)) {
            val t=sky.times.single { it.event==event }.instant
            assertEquals(event==SkyEvent.SUNSET,daylight(sky,t.minusNanos(1)))
            assertEquals(event==SkyEvent.SUNRISE,daylight(sky,t))
        }
    }

    @Test fun solarFallbackAndPolarDays() {
        val empty=Astronomy(emptyList(),emptyList(),null)
        assertNull(daylight(empty,now))
        assertEquals(true,daylight(empty.copy(polar=PolarState.DAY),now))
        assertEquals(false,daylight(empty.copy(polar=PolarState.NIGHT),now))
    }

    @Test fun preservesGeometryAndManualPalette() {
        val base=palettes[1].copy(geometry=Geometry(height=396))
        val auto=Visuals(night=2)
        assertEquals(base,auto.resolve(base,calendar.dial(now)))
        val evening=calendar.dial(now.plusSeconds(36000))
        assertEquals(palettes[2].copy(geometry=base.geometry),auto.resolve(base,evening))
        assertEquals(base,Visuals().resolve(base,evening))
        assertEquals(base,auto.resolve(base,ChineseCalendar(CalendarConfig(ZoneOffset.UTC)).dial(now)))
    }

    @Test fun visualSettingsPersistSeparatelyFromThemes() {
        val prefs=mutablePreferencesOf()
        assertEquals(Visuals(),prefs.visuals())
        val v=Visuals(Lettering.BOLD,110,true,2,false)
        prefs.storeVisuals(v)
        assertEquals(v,prefs.visuals())
        for(style in palettes) assertEquals(style,Appearance.decode(style.encode()))
        assertEquals("闰腊月 时 惊蛰 谷雨 小满 芒种 处暑",simplifiedLabel("閏臘月 時 驚蟄 穀雨 小滿 芒種 處暑"))
    }
}
