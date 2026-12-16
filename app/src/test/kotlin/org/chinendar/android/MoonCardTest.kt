package org.chinendar.android

import org.junit.Assert.assertEquals
import org.junit.Test

class MoonCardTest {
    @Test fun eightLabelsFollowTheLunation() {
        val samples=listOf(0.0, .28, .50, .84, 1.0, .84, .50, .28)
        samples.forEachIndexed { index, light ->
            assertEquals(index,phaseIndex(light,index<4))
        }
    }

    @Test fun principalPhasesDoNotFlipWithDirection() {
        for (waxing in listOf(true,false)) {
            assertEquals(0,phaseIndex(.004,waxing))
            assertEquals(4,phaseIndex(.996,waxing))
        }
    }
}
