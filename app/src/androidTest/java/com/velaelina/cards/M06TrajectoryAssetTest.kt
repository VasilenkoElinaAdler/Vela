package com.velaelina.cards

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest

class M06TrajectoryAssetTest {
    @Test fun approvedExactEightTrajectoriesAndMirrorOracle() {
        val bytes=InstrumentationRegistry.getInstrumentation().targetContext.resources.openRawResource(R.raw.m06_trajectories_rev3).use { it.readBytes() }
        val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals("8f05bcbab0375204eed7650c56c7143fdae8190011a2caabb04a8e85853839f6",hash)
        val model=M06ModelRev3.read(bytes.inputStream().bufferedReader())
        val expected=listOf(Triple("tack",10.0,45.0),Triple("tack_loss",20.0,45.0),
            Triple("controlled",10.0,225.0),Triple("loose",10.0,225.0))
        var count=0
        for((case,duration,endHeading) in expected) {
            val a=model.trajectory(case,false)
            val b=model.trajectory(case,true)
            assertEquals(duration,a.duration,1e-10)
            assertEquals(duration,b.duration,1e-10)
            assertEquals(endHeading,a.at(duration).heading,1e-8)
            assertEquals(-endHeading,b.at(duration).heading,1e-8)
            assertEquals(2.5,a.at(0.0).speed,1e-10)
            assertEquals((duration*50).toInt()+1,a.sampleCount)
            assertEquals(a.sampleCount,b.sampleCount)
            count+=a.sampleCount+b.sampleCount
            for(i in 0 until a.sampleCount) {
                val x=a.at(i*.02); val y=b.at(i*.02)
                assertEquals(x.heading,-y.heading,1e-8)
                assertEquals(x.rudder,-y.rudder,1e-8)
                assertEquals(x.mainOpening,-y.mainOpening,1e-8)
                assertEquals(x.jibOpening,-y.jibOpening,1e-8)
                assertEquals(x.x,-y.x,1e-8)
                assertEquals(x.y,y.y,1e-8)
                assertEquals(x.speed,y.speed,1e-8)
            }
        }
        assertEquals(5008,count)
    }
}
