package org.chinendar.android

import androidx.datastore.preferences.core.mutablePreferencesOf
import chinendar.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class VisualsTest {
    @Test fun themedCardsTintBothModesWithoutChangingThePage() {
        val shades=palettes.map { theme ->
            val night=theme.infoCard()
            assertNotEquals(theme[Pigment.BACK],night[Pigment.BACK])
            assertNotEquals(0xff110f19.toInt(),night[Pigment.BACK])
            assertEquals(255,night[Pigment.BACK] ushr 24)
            assertEquals(theme.gradients,night.gradients)
            val light=theme.copy(colors=theme.colors.toMutableList().apply { set(Pigment.BACK.ordinal,-1) })
            val card=light.infoCard()
            assertEquals(-1,light[Pigment.BACK])
            assertNotEquals(-1,card[Pigment.BACK])
            assertEquals(theme.gradients,card.gradients)
            card[Pigment.BACK]
        }
        assertEquals(palettes.size,shades.distinct().size)
        assertEquals(palettes.size,palettes.map { it.infoCard()[Pigment.BACK] }.distinct().size)
    }

    @Test fun oldPreferencesDefaultToLightAndOnlySystemFollowsAndroid() {
        val prefs=mutablePreferencesOf()
        assertEquals(ScreenMode.LIGHT,prefs.visuals().mode)
        for (mode in ScreenMode.entries) {
            val selection=Visuals(mode=mode)
            prefs.storeVisuals(selection)
            assertEquals(selection,prefs.visuals())
            assertEquals(mode==ScreenMode.DARK,mode.dark(false))
            assertEquals(mode!=ScreenMode.LIGHT,mode.dark(true))
        }
    }

    private val now=Instant.parse("2026-12-14T12:00:00Z")
    private val calendar=ChineseCalendar(CalendarConfig(ZoneId.of("Europe/Madrid"),Location(40.4167,-3.7033)))

    @Test fun legacyNightPaletteUsesAndroidUntilUserChoosesAnotherMode() {
        val key=androidx.datastore.preferences.core.intPreferencesKey("night_palette")
        val prefs=mutablePreferencesOf(key to 2)
        assertEquals(ScreenMode.SYSTEM,prefs.visuals().mode)
        prefs.storeVisuals(Visuals(mode=ScreenMode.LIGHT))
        assertNull(prefs[key])
        assertEquals(ScreenMode.LIGHT,prefs.visuals().mode)
    }

    @Test fun seasonalThemeFollowsSolarTermsAndSurvivesSaving() {
        val original=palettes.last().copy(iconTint=0xff552277.toInt(),geometry=Geometry(height=396))
        val saved=Appearance.decode(original.encode())
        val terms=calendar.dial(now).terms
        for ((term,colour) in mapOf(0 to 0x78B5F1,2 to 0xFAD476,8 to 0xFAD476,14 to 0xFAD476,20 to 0xFAD476,3 to 0x76D8B3,9 to 0xFA9987,15 to 0xC2CCD8,21 to 0x78B5F1)) {
            val instant=terms[term].start
            val result=Visuals().resolve(saved,calendar.dial(instant))
            assertEquals(colour,result.gradients[2].visible.first().rgb and 0xffffff)
            assertEquals(original.geometry,result.geometry)
            assertEquals(original.iconTint,result.iconTint)
            assertEquals(result.gradients[2],saved.seasonal(calendar.dial(instant.minusSeconds(1))).gradients[2])
        }
        val outer=saved.seasonal(calendar.dial(now)).gradients.first().stops
        assertEquals(outer.first().rgb,outer.last().rgb)
        assertTrue(saved.seasonal(calendar.dial(now)).gradients.first().continuous)
        assertFalse(palettes.first().seasonal(calendar.dial(now)).gradients.first().continuous)
        val tones=listOf(0x78B5F1,0x76D8B3,0xFA9987,0xFAD476,0xC2CCD8)
        val year=calendar.dial(now).rings.first()
        val days=Duration.between(year.from,year.until).toMillis()/86400000.0
        for (i in tones.indices) {
            val sector=outer.subList(i*8,i*8+9)
            assertNotEquals(sector[0].rgb,sector[1].rgb)
            assertEquals(tones[i],sector[1].rgb and 0xffffff)
            assertEquals(tones[(i+1)%5],sector[7].rgb and 0xffffff)
            assertTrue(sector.all { it.rgb ushr 24 == 255 })
            for (side in listOf(sector,sector.reversed())) {
                for (shift in listOf(0,8,16)) {
                    val channels=side.subList(1,4).map { (it.rgb ushr shift) and 255 }
                    assertTrue(channels.zipWithNext().all { (a,b) -> a<b })
                }
            }
            assertNotEquals(0xffffff,sector[4].rgb and 0xffffff)
            assertEquals(18.0,(sector[5].percent-sector[3].percent)*days/100,.001)
        }
        for (theme in palettes) {
            val annual=theme.seasonal(calendar.dial(now)).gradients.first().visible
            assertEquals(annual.first().rgb,annual.last().rgb)
        }
        assertEquals(original,saved)
    }

    @Test fun preservesGeometryAndManualPalette() {
        val base=palettes[1].copy(geometry=Geometry(height=396))
        val auto=Visuals(mode=ScreenMode.SYSTEM)
        assertEquals(base,auto.resolve(base,calendar.dial(now)))
        val evening=calendar.dial(now.plusSeconds(36000))
        assertEquals(base,auto.resolve(base,evening))
        for (theme in palettes) {
            val selected=auto.resolve(theme,evening)
            val day=selected.onScreen(auto.mode.dark(false))
            val night=selected.onScreen(auto.mode.dark(true))
            assertEquals(day.gradients,night.gradients)
            assertNotEquals(day[Pigment.BACK],night[Pigment.BACK])
        }
        assertEquals(base,Visuals().resolve(base,evening))
        assertEquals(base,auto.resolve(base,ChineseCalendar(CalendarConfig(ZoneOffset.UTC)).dial(now)))
    }

    @Test fun visualSettingsPersistSeparatelyFromThemes() {
        val prefs=mutablePreferencesOf()
        assertEquals(Visuals(),prefs.visuals())
        val v=Visuals(Lettering.BOLD,110,true,false)
        prefs.storeVisuals(v)
        assertEquals(v,prefs.visuals())
        for(style in palettes) assertEquals(style,Appearance.decode(style.encode()))
        assertEquals("闰腊月 时 惊蛰 谷雨 小满 芒种 处暑",simplifiedLabel("閏臘月 時 驚蟄 穀雨 小滿 芒種 處暑"))
    }
}
