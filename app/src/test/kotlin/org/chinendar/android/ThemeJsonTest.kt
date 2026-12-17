package org.chinendar.android

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlinx.serialization.json.*

class ThemeJsonTest {
    private val apple = javaClass.getResourceAsStream("/ios-layout.json")!!.bufferedReader().use { it.readText() }

    @Test fun appleDefault() {
        val style = ThemeJson.parse(apple)
        assertEquals(Geometry(),style.geometry)
        assertEquals(annualColors(false),style.gradients.first())
        assertEquals(25,style.shade)
        assertEquals(6,style.gradients[0].visible.size)
        assertTrue(style.gradients[0].loop)
        assertEquals(0xff101010.toInt(),style[Pigment.CENTER])
    }

    @Test fun roundTrip() {
        val source = Appearance(autoHour=false,shade=46,geometry=Geometry(310,415,56,86,83,2,-3,1,2,
            List(5) { Orientation(it*57,true) }))
        val text = ThemeJson.export(source)
        assertEquals(source,ThemeJson.parse(text))
        val shared = JsonObject(Json.parseToJsonElement(text).jsonObject - "chinendarAndroid").toString()
        val decoded = ThemeJson.parse(shared)
        assertEquals(source.geometry.orientations,decoded.geometry.orientations)
        assertEquals(source.gradients.take(3),decoded.gradients.take(3))
        File("build/theme-check").mkdirs()
        File("build/theme-check/android.json").writeText(text)
    }

    @Test fun rejectUnrelatedData() {
        for (invalid in listOf("{}", "[]", "", apple.replace("BaseLayout","ReminderList"),
                apple.replace("kCGColorSpaceDisplayP3","not-a-color"),"x".repeat(ThemeJson.LIMIT+1))) {
            assertTrue(runCatching { ThemeJson.parse(invalid) }.isFailure)
        }
    }

    @Test fun namesAvoidCollisions() {
        val taken = listOf("Luna","Luna (2)")
        assertEquals("luna (3)",availableName("luna",taken))
        assertTrue(validThemeName("LUNA",taken,"Luna"))
        assertFalse(validThemeName("luna",taken))
        assertFalse(validThemeName("  ",taken))
        assertFalse(validThemeName("../tema",taken))
        val long = "A".repeat(60)
        assertTrue(validThemeName(availableName(long,listOf(long)),listOf(long)))
    }

    @Test fun boundedInputAndExternalChanges() {
        assertEquals(ThemeJson.parse(apple),readTheme(apple.byteInputStream()))
        val bytes = ByteArray(ThemeJson.LIMIT+1) { 32 }
        assertThrows(IllegalArgumentException::class.java) { readTheme(bytes.inputStream()) }
        val text = ThemeJson.export(Appearance()).replace("\"shadeAlpha\":0.37","\"shadeAlpha\":0.81")
        assertEquals(81,ThemeJson.parse(text).shade)
    }

    @Test fun skyPigmentsMigrateAndSurviveAppleExchange() {
        val style = Appearance(colors=Appearance().colors.reversed(),shade=64)
        val fields = style.encode().split('|').toMutableList()
        fields[4] = style.colors.take(14).joinToString(",")
        val migrated = Appearance.decode(fields.joinToString("|"))
        assertEquals(style.colors.take(14),migrated.colors.take(14))
        assertEquals(Appearance().colors.drop(14),migrated.colors.drop(14))
        assertEquals(64,migrated.shade)
        val shared = JsonObject(Json.parseToJsonElement(ThemeJson.export(style)).jsonObject - "chinendarAndroid")
        val imported = ThemeJson.parse(shared.toString())
        assertEquals(style.colors.drop(14),imported.colors.drop(14))
    }
}
