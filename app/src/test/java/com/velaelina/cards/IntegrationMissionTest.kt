package com.velaelina.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrationMissionTest {
    @Test
    fun steeringWorkingFixturesPlaceTheTargetAtTheHandoverCoordinates() {
        val fixtures = listOf(0f to -25f, 0f to 25f, -25f to 25f, 25f to -25f)
        for ((_, target) in fixtures) {
            val center = steeringTargetAt(target)
            assertEquals(if (target < 0) 238.31f else 525.69f, center.x, 0.01f)
            assertEquals(299.86f, center.y, 0.01f)
        }
    }

    @Test
    fun M05_G01_firstExerciseMirrorsBoatNotTheQuestionOrOpening() {
        for (mirrored in listOf(false,true)) {
            val poses=listOf(135f,90f,45f).map { M05FirstExercise.animatedPose(it,mirrored) }
            assertEquals(listOf(135f,90f,45f),poses.map { it.heading })
            assertEquals(listOf(75f,45f,15f),poses.map { it.opening })
            assertTrue(poses.all { it.mirrored == mirrored })
            val target = M05FirstExercise.targetPose(mirrored)
            assertEquals(SailingPose(45f,null,mirrored),target)
            assertEquals(SailingPose(45f,15f,mirrored),M05FirstExercise.answerPose(true,mirrored))
            assertEquals(SailingPose(45f,75f,mirrored),M05FirstExercise.answerPose(false,mirrored))
        }
    }

    @Test
    fun firstCourseChangeCanEarnOnlyOneProvisionalStar() {
        val original = GameProgress(earned = setOf("existing"))
        val task = setOf("05")
        val correct = GameRules.answer(original, "05", true, task, awardOnCompletion = false)
        assertEquals(1, correct.stars)
        assertEquals(original.earned, correct.earned)
        assertTrue(correct.awarded.isEmpty())
        assertEquals(correct, GameRules.answer(correct, "05", true, task, awardOnCompletion = false))

        val failed = (1..3).fold(original) { progress, _ ->
            GameRules.answer(progress, "05", false, task, awardOnCompletion = false)
        }
        assertTrue(failed.exhausted)
        assertEquals(0, failed.stars)
        assertEquals(original.earned, failed.earned)
    }

    @Test
    fun tackChangeAnswerKeyMatchesTheSpecificationForBothTacks() {
        val exercises = TackChangeExercise.entries
        assertEquals(listOf(1, 2, 3, 4), exercises.map { it.number })
        assertEquals(listOf(WindCrossing.PROA, WindCrossing.PROA, WindCrossing.POPA, WindCrossing.POPA),
            exercises.map { it.crossing })
        assertFalse(exercises[0].mirrored)
        assertTrue(exercises[1].mirrored)
        assertFalse(exercises[2].mirrored)
        assertTrue(exercises[3].mirrored)
    }
    @Test
    fun tackChangeReviewCrossesWindThroughTheConfirmedIntermediateHeading() {
        val headings = listOf(listOf(315f,0f,45f), listOf(45f,0f,315f),
            listOf(135f,180f,225f), listOf(225f,180f,135f))
        val openings = listOf(listOf(15f,-15f), listOf(-15f,15f),
            listOf(-75f,75f), listOf(75f,-75f))
        for ((i, exercise) in TackChangeExercise.entries.withIndex()) {
            val poses = listOf(0f,.5f,1f).map(exercise::previewPose)
            assertEquals(headings[i], poses.map {
                ((it.heading * if (it.mirrored) -1 else 1) + 360f) % 360f
            })
            assertEquals(openings[i], listOf(poses.first(), poses.last()).map {
                requireNotNull(it.opening) * if (it.mirrored) 1 else -1
            })
        }
    }
}
