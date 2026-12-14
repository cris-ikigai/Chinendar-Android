package org.chinendar.android

import org.junit.Assert.*
import org.junit.Test

class GeometryTest {
    @Test fun previousVersionKeepsColors() {
        val style = Appearance(colors=Appearance().colors.reversed(),autoHour=false,shadow=79,shade=90)
        val old = style.encode().substringBeforeLast('|').replaceFirst("2|","1|")
        assertEquals(style,Appearance.decode(old))
    }

    @Test fun layoutRoundTrip() {
        val g = Geometry(394,300,30,87,104,-4,5,6,-6,List(5) { Orientation(it*70,it%2==0) })
        val style = Appearance(geometry=g)
        assertEquals(style,Appearance.decode(style.encode()))
        assertEquals(Orientation(0,true),Geometry.decode(g.encode()).orientations.first())
    }

    @Test fun arcsKeepTheirLengthsAcrossOrigin() {
        for (start in listOf(0,37,90,180,270,359)) for (reverse in listOf(true,false)) {
            val orientation = Orientation(start,reverse)
            for (step in 0..100) {
                val progress = step/100f
                val pieces = orientation.segments(progress)
                assertTrue(pieces.all { (a,b) -> a in 0f..1f && b in a..1f })
                assertEquals(progress,pieces.sumOf { (a,b) -> (b-a).toDouble() }.toFloat(),.00001f)
                val point = orientation.position(progress)
                assertTrue(point in 0f..1f)
                if (progress>0f) {
                    val edge = if (reverse) pieces.first().first else pieces.last().second
                    val diff = kotlin.math.abs(point-edge)
                    assertTrue(diff<.00001f || diff>.99999f)
                }
            }
        }
        assertEquals(.75f,Orientation(0,true).position(.25f))
    }

    @Test fun presetsFitAndRingsStaySeparate() {
        for (w in listOf(270,396,484)) for (h in listOf(270,396,484))
            for (spacing in listOf(80,110)) for (thickness in listOf(75,100)) {
                val g = Geometry(width=w,height=h,spacing=spacing,thickness=thickness)
                val (width,height) = g.fit(320f,390f)
                assertTrue(width<=320.001f && height<=390.001f)
                assertEquals(w.toFloat()/h,width/height,.0001f)
                assertTrue(g.centerInset<.34f)
                for (i in 1..3) assertTrue(g.inset(i)-g.inset(i-1)>g.band)
            }
    }
}
