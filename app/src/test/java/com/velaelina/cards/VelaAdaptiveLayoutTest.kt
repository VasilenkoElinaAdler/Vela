package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test

class VelaAdaptiveLayoutTest {
    @Test fun equalSlotsReservePaddingGapAndFixedControlsWithoutOddPixelBias() {
        assertEquals(272,velaEqualSlotPx(560,2,16))
        assertEquals(288,velaEqualSlotPx(592,2,16))
        assertEquals(288,velaEqualSlotPx(593,2,16))
        assertEquals(236,velaEqualSlotPx(608,2,16,1,104))
        assertEquals(0,velaEqualSlotPx(10,2,16))
        assertEquals(560,velaEqualSlotPx(560,1,0))
        for(width in 1..1600) for(gap in 0..24) {
            val each=velaEqualSlotPx(width,2,gap)
            if(width>=gap) {
                val residual=width-gap-2*each
                assertTrue(residual==0 || residual==1)
            } else assertEquals(0,each)
        }
    }
}
