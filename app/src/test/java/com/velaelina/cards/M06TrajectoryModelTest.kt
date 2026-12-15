package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test

class M06TrajectoryModelTest {
    @Test fun interpolationPreservesUnwrappedHeadingAndIndependentSails() {
        val a=M06Frame(0.0,179.0,5.0,20.0,10.0,2.0,1.0,4.0)
        val b=M06Frame(.02,181.0,7.0,-20.0,-10.0,1.0,3.0,2.0)
        val t=M06Trajectory(listOf(a,b))
        val mid=t.at(.01)
        assertEquals(180.0,mid.heading,1e-10)
        assertEquals(6.0,mid.rudder,1e-10)
        assertEquals(0.0,mid.mainOpening,1e-10)
        assertEquals(0.0,mid.jibOpening,1e-10)
        assertEquals(1.5,mid.speed,1e-10)
        assertEquals(2.0,mid.x,1e-10)
        assertEquals(3.0,mid.y,1e-10)
        assertEquals(a,t.at(-.5))
        assertEquals(b,t.at(5.0))
    }
}
