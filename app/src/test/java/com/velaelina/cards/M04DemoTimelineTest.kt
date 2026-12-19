package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class M04DemoTimelineTest {
    @Test fun independentPhaseOracle() {
        // Independent, owner-approved checkpoints. Do not reuse production constants.
        val expected = listOf(
            Triple(0.0, 0f, 0f), Triple(1200.0, 0f, 0f),
            Triple(1550.0, 0f, 17.5f), Triple(1900.0, 0f, 35f),
            Triple(2800.0, -12.5f, 35f), Triple(3700.0, -25f, 35f),
            Triple(3900.0, -25f, 17.5f), Triple(4100.0, -25f, 0f),
            Triple(5200.0, -25f, 0f),
        )
        for ((time, heading, rudder) in expected) {
            val pose = m04DemoPose(time)
            assertEquals("heading $time", heading, pose.heading, .1f)
            assertEquals("rudder $time", rudder, pose.rudder, .1f)
        }
        assertEquals(5200L, M04_DEMO_DURATION_MS)
    }

    @Test fun boundariesAndContinuousAngles() {
        for (boundary in listOf(1200.0, 1900.0, 3700.0, 4100.0, 5200.0)) {
            val before = m04DemoPose(boundary - .1)
            val after = m04DemoPose(boundary + .1)
            assertTrue(abs(before.heading - after.heading) < .1f)
            assertTrue(abs(before.rudder - after.rudder) < .1f)
        }
        for (time in 0..5200) {
            val pose = m04DemoPose(time.toDouble())
            assertTrue(pose.heading in -25f..0f)
            assertTrue(pose.rudder in 0f..35f)
            if (time <= 1200) { assertEquals(0f, pose.heading, 0f); assertEquals(0f, pose.rudder, 0f) }
            if (time in 1200..1900) assertEquals(0f, pose.heading, 0f)
            if (time in 1900..3700) assertEquals(35f, pose.rudder, .001f)
            if (time >= 3700) assertEquals(-25f, pose.heading, 0f)
            if (time >= 4100) assertEquals(0f, pose.rudder, 0f)
        }
        assertEquals(m04DemoPose(0.0), m04DemoPose(-1.0))
        assertEquals(m04DemoPose(5200.0), m04DemoPose(5201.0))
    }
}
