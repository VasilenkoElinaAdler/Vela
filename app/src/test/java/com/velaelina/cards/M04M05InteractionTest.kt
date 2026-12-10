package com.velaelina.cards

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.*
import org.junit.Test

class M04M05InteractionTest {
    @Test fun M04_candidateHitAreaAndInverseResponse() {
        assertEquals(Offset(382f,752f),SteeringTrial.pivot(0f))
        assertEquals(Offset(238f,608f),SteeringTrial.pivot(90f))
        for (h in listOf(0f,-25f,25f,90f)) for (r in listOf(-35f,0f,35f)) {
            val handle=SteeringTrial.handlePoint(h,r)
            assertTrue(SteeringTrial.canGrab(handle,h,r))
            assertFalse(SteeringTrial.canGrab(Offset.Zero,h,r))
            assertFalse(SteeringTrial.canGrab(SteeringTrial.pivot(h),h,r))
            assertEquals(r,SteeringTrial.tiller(handle,h),.001f)
            assertEquals(h-r/35f*40f*.5f,SteeringTrial.advance(h,r,.5f),.001f)
        }
        assertEquals(0f,SteeringTrial.advance(0f,0f,1f),.001f)
    }

    @Test fun M05_eachConfirmedTransitionCanUseExplicitReviewDistractor() {
        // Input choices here are test data, not a decision on the final distractors.
        val rows=listOf(Triple(90f,45f,75f),Triple(45f,15f,45f),Triple(90f,45f,15f),
            Triple(135f,75f,45f),Triple(45f,15f,75f),Triple(135f,75f,15f))
        for ((i,task) in CourseChange.entries.withIndex()) {
            val (heading,correct,wrong)=rows[i]
            val review=M05ReviewExercise(task,wrong)
            for(mirror in listOf(false,true)) {
                assertEquals(SailingPose(heading,correct,mirror),review.answerPose(true,mirror))
                assertEquals(SailingPose(heading,wrong,mirror),review.answerPose(false,mirror))
            }
        }
        assertEquals(M05FirstExercise.answerPose(false,false),M05ReviewExercise.FIRST.answerPose(false,false))
        assertThrows(IllegalArgumentException::class.java){M05ReviewExercise(CourseChange.LARGO_CENIDA,15f)}
    }
}
