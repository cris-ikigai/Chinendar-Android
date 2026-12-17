package org.chinendar.android

import chinendar.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ExploreTest {
    private val texts = loadText("values")
    private fun loadText(folder:String): DetailText {
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        val contents = listOf("details","lunar","strings").flatMap { file ->
            val root=factory.newDocumentBuilder().parse(java.io.File("src/main/res/$folder/$file.xml"))
            val items=root.documentElement.childNodes
            (0 until items.length).mapNotNull { items.item(it) as? org.w3c.dom.Element }
        }.associateBy { it.getAttribute("name") }
        fun array(name:String):List<String> {
            val items=contents.getValue(name).getElementsByTagName("item")
            return List(items.length) { items.item(it).textContent }
        }
        val names=R.string::class.java.fields.associate { it.getInt(null) to it.name }
        return DetailText(array("animals"),array("movements"),array("solar_names"),
            array("pigments"),array("moon_phases"),contents.getValue("sky_luna").textContent,array("planet_literals")) {
                contents.getValue(names.getValue(it)).textContent
            }
    }
    @Test fun literalPlanetNames() {
        val words=listOf("agua","metal","fuego","madera","tierra")
        words.forEachIndexed { index,word ->
            val card=planetDetail(index+1,texts)
            assertEquals("水金火木土"[index].toString()+"星",card.symbol)
            assertEquals(listOf("Estrella de $word"),card.lines)
        }
    }
    @Test fun translatedDetails() {
        for ((folder,dragon) in listOf("values-en" to "Dragon","values-fr" to "Dragon","values-de" to "Drache","values-pt" to "Dragão","values-it" to "Drago","values-zh" to "龙","values-b+zh+Hant" to "龍")) {
            val t=loadText(folder)
            assertEquals(dragon,branchDetail("辰",t).title)
            assertEquals(24,t.solar.size)
            assertEquals(12,t.animals.size)
            assertEquals(Pigment.entries.size,t.pigments.size)
            assertEquals("Yuè",planetDetail(0,t).reading())
            for(i in 0..5) assertTrue(planetDetail(i,t).title.isNotBlank())
        }
    }

    @Test fun dragonAndMidnight() {
        val dragon=branchDetail("辰",texts)
        assertEquals("Dragón",dragon.title)
        assertEquals("Tierra · Yang",dragon.lines[1])
        assertTrue(dragon.lines.last().startsWith("07:00 – 09:00"))
        assertTrue(branchDetail("子",texts).lines.last().startsWith("23:00 – 01:00"))
        assertEquals(12,"子丑寅卯辰巳午未申酉戌亥".map { branchDetail(it.toString(),texts).art }.distinct().size)
    }
    @Test fun hoursFollowDialWhilePillarsKeepTraditionalRanges() {
        val zone=ZoneId.of("Europe/Madrid")
        for (large in listOf(false,true)) {
            val dial=ChineseCalendar(CalendarConfig(zone,largeHour=large)).dial(Instant.parse("2026-12-17T18:00:00Z"))
            val screen=Screen(Options(large=large),zone,dial,false,DeviceFix(FixState.MANUAL))
            val hour=screen.describeMark(3,dial.rings[3].labels.first(),texts)
            assertEquals(if(large) "Gallo" else "Perro",hour.title)
            assertTrue(hour.lines.last().startsWith(if(large) "18:00 – 20:00" else "19:00 – 21:00"))
            assertEquals("戌",dial.pillars(zone).hour.branchSign.toString())
            assertEquals(hour,screen.describeMark(2,dial.rings[2].labels.single { it.label==hour.symbol.take(1) },texts))
        }
    }
    @Test fun numbers() {
        assertEquals(listOf(1,10,12,20,27,30),listOf("一","十","十二","二十","廿七","三十").map(::numeral))
    }
    @Test fun visibleLabelsHaveDetails() {
        val zone=ZoneId.of("Europe/Madrid")
        for(global in listOf(false,true)) {
            val calendar=ChineseCalendar(CalendarConfig(zone,globalMonth=global))
            for(t in listOf(ChineseCalendar.MIN,Instant.parse("2026-12-14T15:00:00Z"),ChineseCalendar.MAX)) {
                val d=calendar.dial(t)
                val screen=Screen(Options(global=global),zone,d,false,DeviceFix(FixState.MANUAL))
                d.terms.forEach { assertTrue(screen.describeMark(-1,it,texts).title.isNotEmpty()) }
                d.rings.forEachIndexed { i,r ->
                    assertTrue(r.from<r.until)
                    (r.labels+r.events).forEach {
                        assertTrue(screen.describeMark(i,it,texts).title.isNotEmpty())
                    }
                }
            }
        }
    }
}
