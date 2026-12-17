package com.velaelina.cards
import android.content.Context
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AttemptStorageTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get()=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
    @Before fun seed(){prefs.edit().clear().putBoolean("training_migrated_v2",true).commit()}
    @Test fun T02_T06_G03_persistOrderAndRejectDuplicateEvent() {
        val store=GameProgressStore(context)
        val start=store.newAttempt(PartsMission.TOP)
        val wrong=start.answer(BoatHit(null),.5f,.5f)
        assertTrue(store.saveAccepted(start,wrong,PartsMission.TOP))
        assertFalse(store.saveAccepted(start,wrong,PartsMission.TOP))
        val restored=GameProgressStore(context).resumeAttempt(PartsMission.TOP)
        assertEquals(start.questions,restored.questions)
        assertEquals(start.current,restored.current)
        assertEquals(2,restored.lives)
        val correct=restored.answer(BoatHit(restored.current),.5f,.5f)
        assertTrue(store.saveAccepted(restored,correct,PartsMission.TOP))
        assertFalse(store.saveAccepted(restored,correct,PartsMission.TOP))
        val next=GameProgressStore(context).resumeAttempt(PartsMission.TOP)
        assertEquals(start.questions,next.questions)
        assertEquals(start.questions[1],next.current)
        assertEquals(0,next.stars)
        assertEquals(0,next.progress.permanentStars)
    }
    @Test fun A02_migrateBothLegacyAttemptsAndEarnedIds() {
        val top=setOf("parts.proa","parts.popa","parts.babor","parts.estribor","parts.timon","parts.foque","parts.vela_mayor")
        val side=setOf("parts.side.foque","parts.side.vela_mayor","parts.side.casco","parts.side.orza","parts.side.botavara","parts.side.mastil")
        prefs.edit().putStringSet("training_earned_tasks_v2",top+side)
            .putInt("training_lives_v2",2).putStringSet("training_attempt_tasks_v2",setOf("parts.proa"))
            .putString("parts_order_v1","PROA,POPA,BABOR,ESTRIBOR,TIMON,FOQUE,VELA_MAYOR")
            .putInt("training_lives_v2_side",1).putStringSet("training_attempt_tasks_v2_side",setOf("parts.side.foque"))
            .putString("parts_order_v1_side","FOQUE,VELA_MAYOR,CASCO,ORZA,BOTAVARA,MASTIL").commit()
        val store=GameProgressStore(context)
        val a=store.resumeAttempt(PartsMission.TOP)
        val b=store.resumeAttempt(PartsMission.SIDE)
        assertEquals(13,a.progress.permanentStars);assertEquals(13,b.progress.permanentStars)
        assertEquals(2,a.lives);assertEquals(1,b.lives)
        assertEquals(BoatPart.POPA,a.current);assertEquals(BoatPart.VELA_MAYOR,b.current)
        assertTrue(a.progress.transition);assertTrue(b.progress.transition)
        assertEquals(0,a.stars);assertEquals(0,b.stars)
        val reset=store.newAttempt(PartsMission.TOP)
        assertEquals(3,reset.lives);assertEquals(0,reset.stars);assertEquals(13,reset.progress.permanentStars)
        assertEquals(1,store.resumeAttempt(PartsMission.SIDE).lives)
    }
    @Test fun A02_freshAndLegacySevenAndUnknownIds() {
        val top=PartsMission.TOP.required
        prefs.edit().putStringSet("training_earned_tasks_v2",top+setOf("obsolete.unknown")).commit()
        val store=GameProgressStore(context)
        assertEquals(7,store.load(PartsMission.TOP).permanentStars)
        assertTrue(store.isUnlocked(PartsMission.SIDE))
        assertTrue(store.newAttempt(PartsMission.TOP).progress.earned.containsAll(top))
        assertTrue(prefs.getStringSet("training_earned_tasks_v2",emptySet())!!.contains("obsolete.unknown"))
    }
    @Test fun A03_invalidV4OrderIsNotSilentlyOverwritten() {
        val store=GameProgressStore(context)
        store.newAttempt(PartsMission.TOP)
        prefs.edit().putString("training_order_v4","INVALID").commit()
        assertTrue(runCatching{store.resumeAttempt(PartsMission.TOP)}.isFailure)
        assertEquals("INVALID",prefs.getString("training_order_v4",null))
        assertEquals(0,store.load(PartsMission.TOP).permanentStars)
    }

    @Test fun b09_b11_confirmedRestartAndTerminalAreIdempotentAcrossStoreInstances() {
        val store = GameProgressStore(context)
        val mission = PartsMission.TOP
        prefs.edit().putStringSet("training_earned_tasks_v2", mission.required + PartsMission.SIDE.required).commit()
        val beforeAnswer = store.newAttempt(mission)
        assertEquals(0, store.restartLoss(mission))
        val previous = store.newAttempt(mission)
        assertNotEquals(beforeAnswer.attemptId, previous.attemptId)
        assertEquals(13, store.totalScore())
        val accepted = requireNotNull(store.commitAnswer(previous, previous.answer(true, 0f, 0f), mission)).advance()
        assertEquals(6, store.restartLoss(mission))
        assertEquals(13, store.totalScore())
        val restarted = store.newAttempt(mission)
        assertNotEquals(previous.attemptId, restarted.attemptId)
        assertEquals(7, store.totalScore())
        assertFalse(GameProgressStore(context).saveAccepted(accepted, accepted.answer(true, 0f, 0f), mission))
        assertEquals(1, store.score(mission))
        assertTrue(store.isUnlocked(PartsMission.SIDE))

        var state = store.newAttempt(mission)
        repeat(3) {
            val next = state.answer(false, 0f, 0f)
            assertTrue(store.saveAccepted(state, next, mission))
            assertFalse(GameProgressStore(context).saveAccepted(state, next, mission))
            state = next.advance()
        }
        repeat(2) {
            val terminal = GameProgressStore(context).resumeAttempt(mission)
            assertEquals(AttemptOutcome.LOSS, terminal.progress.outcome)
            assertEquals(-1, terminal.progress.result?.delta)
            assertEquals(6, terminal.progress.permanentStars)
        }
    }

    @Test fun b10_interruptedIntervalKeepsProgressAndMakesTimeUnknown() {
        val store = GameProgressStore(context)
        val mission = PartsMission.TOP
        val initial = store.newAttempt(mission)
        val clean = initial.copy(progress = initial.progress.copy(activeMillis = 3100)).answer(true, 0f, 0f)
        val saved = requireNotNull(store.commitAnswer(initial, clean, mission)).advance()
        val paused = GameProgressStore(context).resumeAttempt(mission, recoverInterruptedTiming = true)
        assertEquals(3100L, paused.progress.activeMillis)
        assertTrue(store.saveTiming(saved.copy(progress = saved.progress.copy(timingOpen = true)), mission))
        val interrupted = GameProgressStore(context).resumeAttempt(mission, recoverInterruptedTiming = true)
        assertEquals(saved.attemptId, interrupted.attemptId)
        assertEquals(saved.current, interrupted.current)
        assertEquals(1, interrupted.stars)
        assertNull(interrupted.progress.activeMillis)
        assertNull(store.resumeAttempt(mission).progress.activeMillis)
    }

    @Test fun b12_b13_allLegacyIdsRemainAndAllNewCleanAttemptsEarn43() {
        val store = GameProgressStore(context)
        val registry = MissionRegistry
        prefs.edit().putStringSet("training_earned_tasks_v2", registry.taskIds).commit()
        assertEquals(43, store.totalScore())
        for (mission in registry.missions) {
            assertTrue(store.isUnlocked(mission))
            assertNull(store.load(mission).result)
        }

        prefs.edit().clear().putBoolean("training_migrated_v2", true).commit()
        var expected = 0
        for (mission in registry.missions) {
            assertTrue(store.isUnlocked(mission))
            playClean(store, mission)
            expected += mission.required.size
            assertEquals(expected, store.totalScore())
        }
        assertEquals(43, expected)
    }

    @Test fun b12_legacyResumeUnlocksWithoutInventingScoreOrRecord() {
        val store = GameProgressStore(context)
        val mission = PartsMission.TOP
        prefs.edit().putInt("training_lives_v2", 2)
            .putStringSet("training_attempt_tasks_v2", setOf("parts.proa"))
            .putString("parts_order_v1", "PROA,POPA,BABOR,ESTRIBOR,TIMON,FOQUE,VELA_MAYOR")
            .commit()
        var attempt = store.resumeAttempt(mission)
        assertEquals(BoatPart.POPA, attempt.current)
        assertEquals(2, attempt.lives)
        assertTrue(attempt.progress.transition)
        assertEquals(attempt, store.resumeAttempt(mission))
        repeat(6) {
            val answer = attempt.answer(true, 0f, 0f)
            attempt = requireNotNull(store.commitAnswer(attempt, answer, mission)).advance()
        }
        assertTrue(attempt.won)
        assertTrue(store.isUnlocked(PartsMission.SIDE))
        assertEquals(0, store.score(mission))
        assertNull(attempt.progress.result?.seconds)
        assertNull(attempt.progress.result?.best)
        playClean(store, mission)
        assertEquals(7, store.score(mission))
    }

    @Test fun b09_failedTerminalWriteRestoresRevisionAndDoesNotApplyScore() {
        val store = GameProgressStore(context)
        val mission = PartsMission.TOP
        var state = store.newAttempt(mission)
        repeat(6) {
            val answer = state.answer(true, 0f, 0f)
            state = requireNotNull(store.commitAnswer(state, answer, mission)).advance()
        }
        var failNextCommit = true
        val failing = object : SharedPreferences by prefs {
            override fun edit(): SharedPreferences.Editor {
                val real = prefs.edit()
                return object : SharedPreferences.Editor by real {
                    override fun putBoolean(key: String, value: Boolean) = apply { real.putBoolean(key, value) }
                    override fun putInt(key: String, value: Int) = apply { real.putInt(key, value) }
                    override fun putLong(key: String, value: Long) = apply { real.putLong(key, value) }
                    override fun putString(key: String, value: String?) = apply { real.putString(key, value) }
                    override fun putStringSet(key: String, values: MutableSet<String>?) =
                        apply { real.putStringSet(key, values) }
                    override fun commit(): Boolean = real.commit().let {
                        if (failNextCommit) {
                            failNextCommit = false
                            false
                        } else it
                    }
                }
            }
        }
        val answer = state.answer(true, 0f, 0f)
        assertNull(GameProgressStore(failing, MissionRegistry).commitAnswer(state, answer, mission))
        assertEquals(state.revision, store.resumeAttempt(mission).revision)
        assertEquals(0, store.totalScore())
        assertFalse(store.isUnlocked(PartsMission.SIDE))
        assertTrue(store.saveAccepted(state, answer, mission))
        assertEquals(7, store.totalScore())
    }

    private fun <Q : Any> playClean(store: GameProgressStore, mission: TrainingMission<Q>) {
        var attempt = store.newAttempt(mission)
        repeat(mission.required.size) {
            // M06 C05 uses the same durable attempt and score, but requires
            // observation and both correct choices before awarding one task.
            if (attempt.m06 != null) {
                val playing = attempt.m06!!.beginObservation()
                assertTrue(store.commitM06Observation(attempt, playing, mission))
                attempt = attempt.copy(m06 = playing)
                val observed = requireNotNull(playing.finishObservation(playing.generation))
                assertTrue(store.commitM06Observation(attempt, observed, mission))
                attempt = attempt.copy(m06 = observed)
                val starsBefore = attempt.stars
                val indexBefore = attempt.index
                attempt = requireNotNull(store.commitAnswer(attempt, attempt.answer(true, 0f, 0f), mission)).advance()
                assertEquals(2, attempt.m06!!.stage)
                assertEquals(starsBefore, attempt.stars)
                assertEquals(indexBefore, attempt.index)
            }
            val answer = attempt.answer(true, 0f, 0f)
            attempt = requireNotNull(store.commitAnswer(attempt, answer, mission)).advance()
        }
        assertTrue(attempt.won)
        assertEquals(mission.required.size, store.score(mission))
    }
}
