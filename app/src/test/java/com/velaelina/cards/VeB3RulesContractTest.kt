package com.velaelina.cards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Independent fixed expectations for Decision 036 rev 2.
 * Deliberately RED on A; do not weaken the expected values to make A pass.
 * This suite checks the shared reducer, not persisted results, lifecycle or Android UI.
 */
class VeB3RulesContractTest {
    private val ids = (1..4).map { "fixture.$it" }.toSet()
    private fun answer(p: GameProgress, task: Int, correct: Boolean) =
        GameRules.answer(p, "fixture.$task", correct, ids)

    private fun expect(p: GameProgress, hearts: Int, stars: Int) {
        assertEquals("hearts", hearts, p.lives)
        assertEquals("first-try stars", stars, p.stars)
    }

    @Test fun initialAndFirstWrong() {
        expect(GameProgress(), 3, 0)
        val p = answer(GameProgress(), 1, false)
        expect(p, 2, 0)
        assertTrue(p.completed.isEmpty())
    }

    @Test fun b01CorrectedTaskAdvancesWithoutStarOrHealing() {
        val p = answer(answer(GameProgress(), 1, false), 1, true)
        expect(p, 2, 0)
        assertEquals(setOf("fixture.1"), p.completed)
        assertFalse(p.exhausted)
    }

    @Test fun b02NextCleanAnswerHealsAndAwards() {
        val corrected = answer(answer(GameProgress(), 1, false), 1, true)
        val p = answer(corrected, 2, true)
        expect(p, 3, 1)
        assertEquals(setOf("fixture.1", "fixture.2"), p.completed)
    }

    @Test fun twoErrorsThenCorrectionThenCleanAnswer() {
        var p = GameProgress()
        p = answer(p, 1, false)
        p = answer(p, 1, false)
        p = answer(p, 1, true)
        expect(p, 1, 0)
        p = answer(p, 2, true)
        expect(p, 2, 1)
    }

    @Test fun b03ThirdWrongAtInitialHealthLosesAndCannotAnswerAgain() {
        var p = GameProgress()
        repeat(3) { p = answer(p, 1, false) }
        assertEquals(0, p.lives)
        assertTrue(p.exhausted)
        assertFalse(p.mastered(ids))
        assertEquals(p, answer(p, 1, true))
    }

    @Test fun cleanAnswerAtFullHealthAndDuplicateCompletedTask() {
        val p = answer(GameProgress(), 1, true)
        expect(p, 3, 1)
        assertEquals(p, answer(p, 1, true))
        assertEquals(p, answer(p, 1, false))
    }

    @Test fun fourTaskWinWithOneStarStillProvesCompletion() {
        // Wrong+correct, wrong+correct, first-try correct, wrong+correct.
        var p = GameProgress()
        p = answer(answer(p, 1, false), 1, true)
        p = answer(answer(p, 2, false), 2, true)
        p = answer(p, 3, true)
        p = answer(answer(p, 4, false), 4, true)
        expect(p, 1, 1)
        assertTrue(p.mastered(ids))
        assertEquals(ids, p.completed)
        // Historical completion and prerequisites are separate from mutable scores.
        assertTrue(p.earned.containsAll(ids))
    }

    @Test fun eightTaskWinWithThreeStars() {
        val required = (1..8).map { "fixture.$it" }.toSet()
        var p = GameProgress()
        for (i in 1..8) {
            val id = "fixture.$i"
            if (i in setOf(1,2,4,6,8)) p = GameRules.answer(p, id, false, required)
            p = GameRules.answer(p, id, true, required)
        }
        expect(p, 1, 3)
        assertTrue(p.mastered(required))
        assertTrue(p.earned.containsAll(required))
    }
}
