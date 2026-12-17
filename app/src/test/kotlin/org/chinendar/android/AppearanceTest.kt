package org.chinendar.android

import org.junit.Assert.*
import org.junit.Test

class AppearanceTest {
    @Test fun annualModesPreserveEachPaletteAndCustomEdits() {
        for (base in palettes) {
            val seasonal = base.selectYear(AnnualMode.SEASONAL)
            assertEquals(annualColors(true),seasonal.gradients.first())
            assertEquals(base.gradients.drop(1),seasonal.gradients.drop(1))
            assertEquals(base,Appearance.decode(seasonal.encode()).selectYear(AnnualMode.ORIGINAL))
            val custom = seasonal.selectYear(AnnualMode.CUSTOM).copy(iconTint=-123)
            val edited = custom.copy(gradients=listOf(custom.gradients.first().insert().first)+custom.gradients.drop(1))
            val restored = Appearance.decode(edited.selectYear(AnnualMode.ORIGINAL).encode())
            assertEquals(base.gradients,restored.gradients)
            val exported = ThemeJson.parse(ThemeJson.export(restored.selectYear(AnnualMode.SEASONAL)))
            assertEquals(edited,exported.selectYear(AnnualMode.CUSTOM))
        }
    }

    @Test fun sharedIconColorSurvivesExport() {
        val base = Appearance()
        assertNull(Appearance.decode(base.encode()).iconTint)
        val edited = base.copy(iconTint=-1234567)
        assertEquals(edited,Appearance.decode(edited.encode()))
        assertEquals(edited,ThemeJson.parse(ThemeJson.export(edited)))
        assertEquals(edited,Appearance.decode(edited.encode().substringBeforeLast("|")+"|auto,-1234567,-1"))
        assertEquals(base,edited.copy(iconTint=null))
    }

    @Test fun saveAndRestore() {
        val style = Appearance()
        val (custom,i) = style.gradients.first().insert()
        val changed = custom.change(i,Stop(34,0xff22bb88.toInt())).copy(loop=false)
        val edited = style.copy(gradients=listOf(changed)+style.gradients.drop(1),
            colors=style.colors.reversed(),autoHour=false,shade=82,shadow=45)
        assertEquals(edited,Appearance.decode(edited.encode()))
        assertEquals(Appearance(),style)
    }

    @Test fun unrecognizedSettingsFallBackToOriginal() {
        for (raw in listOf(null,"","2|false","1|false|100|0|1|false,0:1,100:1",
            Appearance().encode().replace("|37|","|130|"))) {
            assertEquals(Appearance(),Appearance.decode(raw))
        }
    }

    @Test fun circularGradientPreservesEndColor() {
        val gradient = Gradient(listOf(Stop(0,-1),Stop(100,-16777216)),true)
        assertEquals(-1,gradient.visible.last().rgb)
        assertEquals(-16777216,gradient.copy(loop=false).visible.last().rgb)
    }

    @Test fun insertMaintainsOrderAndEndpoints() {
        var g = Appearance().gradients.first()
        while (g.stops.size < 12) {
            val (next,index) = g.insert()
            assertTrue(index in 1 until next.stops.lastIndex)
            assertEquals(g.stops,next.stops.filterIndexed { i,_ -> i!=index })
            g=next
        }
        assertThrows(IllegalArgumentException::class.java) { g.change(1,g.stops.first()) }
    }
}
