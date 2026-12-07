package com.velaelina.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class M03MissionTest {
    @Test
    fun M3_01_03_twoCompleteBlocksWithDistinctPersistedWindDirections() {
        val terms = setOf("cenida", "traves", "largo", "empopada")
        val firstBlock = terms.map { "courses.$it.1" }.toSet()
        val secondBlock = terms.map { "courses.$it.2" }.toSet()
        val firstOnDifferentSeeds = (0..63).map { seed ->
            val order = M03Mission.newOrder(emptyList(), Random(seed))
            assertEquals(8, order.size)
            assertEquals(firstBlock, order.take(4).map { it.id }.toSet())
            assertEquals(secondBlock, order.drop(4).map { it.id }.toSet())
            assertEquals((0..7).toSet(), order.map { it.rotationStep }.toSet())
            assertEquals(order, order.map { M03Mission.decode(M03Mission.encode(it)) })
            assertTrue(M03Mission.validOrder(order))
            val sameSeedReplay = M03Mission.newOrder(order, Random(seed))
            assertNotEquals(order.map { it.id }, sameSeedReplay.map { it.id })
            assertTrue(M03Mission.validOrder(sameSeedReplay))
            order.first().voiceId
        }.toSet()
        assertEquals(terms, firstOnDifferentSeeds)
    }

    @Test
    fun M3_22_invalidCourseAndWindPlansAreRejected() {
        val order = M03Mission.newOrder(emptyList(), Random(1))
        assertNull(M03Mission.decode("courses.largo.1"))
        assertNull(M03Mission.decode("courses.proa.1:0"))
        assertNull(M03Mission.decode("courses.cenida.1:8"))
        assertFalse(M03Mission.validOrder(order.drop(1)))
        assertFalse(M03Mission.validOrder(order.reversed()))
        assertFalse(M03Mission.validOrder(order.map { it.copy(rotationStep = 0) }))
    }

    @Test
    fun m03UnlocksAfterBothPartsMissionsAndAwardsEightOnlyOnce() {
        val top = setOf("proa", "popa", "babor", "estribor", "timon", "foque", "vela_mayor")
            .map { "parts.$it" }.toSet()
        val side = setOf("foque", "vela_mayor", "casco", "orza", "botavara", "mastil")
            .map { "parts.side.$it" }.toSet()
        assertFalse(MissionRegistry.unlocked(M03Mission, top))
        assertFalse(MissionRegistry.unlocked(M03Mission, side))
        assertTrue(MissionRegistry.unlocked(M03Mission, top + side))
        assertEquals(M03Mission, MissionRegistry.next(PartsMission.SIDE, top + side))

        val order = M03Mission.newOrder(emptyList(), Random(7))
        fun complete(progress: GameProgress) =
            order.fold(TrainingAttempt(M03Mission, order, progress)) { attempt, _ ->
                attempt.answer(true, 0f, 0f).advance()
            }

        val first = complete(GameProgress(earned = top + side))
        assertTrue(first.won)
        assertEquals(8, first.progress.newStars)
        assertEquals(21, first.progress.permanentStars)
        val replay = complete(GameRules.newAttempt(first.progress))
        assertEquals(0, replay.progress.newStars)
        val lost = (1..3).fold(TrainingAttempt(M03Mission, order, GameRules.newAttempt(replay.progress))) { attempt, _ ->
            attempt.answer(false, 0f, 0f).advance()
        }
        assertEquals(0, lost.lives)
        assertEquals(0, lost.stars)
        assertEquals(21, lost.progress.permanentStars)
    }
}
