package com.velaelina.cards

import org.junit.Assert.*
import org.junit.Test

class VeB3ResultTest {
    @Test fun b04ThroughB07_scoreReplacesWinAndCapsLoss() {
        for ((previous, stars, expected) in listOf(
            Triple(8, 7, 7), Triple(8, 3, 3), Triple(4, 6, 4), Triple(0, 5, 0),
        )) {
            val result = GameRules.result(previous, GameProgress(stars = stars, outcome = AttemptOutcome.LOSS), null, 1000)
            assertEquals(expected, result.score)
            assertEquals(expected - previous, result.delta)
            assertNull(result.seconds)
            assertFalse(result.record)
        }
        for ((previous, stars, expected) in listOf(Triple(8, 6, 6), Triple(3, 8, 8))) {
            val result = GameRules.result(previous, GameProgress(stars = stars, outcome = AttemptOutcome.WIN), null, 1000)
            assertEquals(expected, result.score)
            assertEquals(expected - previous, result.delta)
        }
    }

    @Test fun b08_recordsKeepStarsAndTimeFromTheSameSuccessfulRun() {
        var best: SuccessfulRun? = null
        var score = 0
        for ((stars, seconds, record) in listOf(
            Triple(8, 130L, false), Triple(8, 105L, true), Triple(7, 80L, false),
            Triple(8, 120L, false), Triple(8, 95L, true), Triple(8, 95L, false),
        )) {
            val result = GameRules.result(score, GameProgress(stars = stars, outcome = AttemptOutcome.WIN),
                best, seconds * 1000 + if (record) 999 else 0)
            assertEquals(seconds, result.seconds)
            assertEquals(record, result.record)
            score = result.score
            best = result.best
        }
        assertEquals(SuccessfulRun(8, 95), best)
        val untimed = GameRules.result(score, GameProgress(stars = 8, outcome = AttemptOutcome.WIN), best, null)
        assertFalse(untimed.record)
        assertNull(untimed.seconds)
        assertEquals(SuccessfulRun(8, 95), untimed.best)
        val loss = GameRules.result(score, GameProgress(stars = 8, outcome = AttemptOutcome.LOSS), best, 9000)
        assertFalse(loss.record)
        assertNull(loss.seconds)
        assertEquals(SuccessfulRun(8, 95), loss.best)
    }

    @Test fun noSpeedRecordUntilTwoEqualStarTimesCanBeCompared() {
        val win = GameProgress(stars = 8, outcome = AttemptOutcome.WIN)
        val unknown = GameRules.result(0, win, null, null)
        assertEquals(SuccessfulRun(8, null), unknown.best)
        val firstKnown = GameRules.result(8, win, unknown.best, 120_000L)
        assertFalse(firstKnown.record)
        assertEquals(SuccessfulRun(8, 120), firstKnown.best)
        assertTrue(GameRules.result(8, win, firstKnown.best, 119_000L).record)
    }
}
