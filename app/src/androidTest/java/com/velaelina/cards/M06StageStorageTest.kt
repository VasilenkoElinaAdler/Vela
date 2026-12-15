package com.velaelina.cards

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class M06StageStorageTest {
    @Test fun exactStageAndLocaleRestore() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="c05_stage_test_${UUID.randomUUID()}"
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        try {
            val mission=MissionRegistry.find("m06") as M06Mission
            val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
            check(prefs.edit().putBoolean("training_migrated_v2",true).putStringSet("training_earned_tasks_v2",prior).commit())
            val es=GameProgressStore(prefs,MissionRegistry);val fr=GameProgressStore(prefs,MissionRegistry,AppLanguage.FR)
            var state=es.newAttempt(mission);val first=state.m06!!
            assertFalse(first.flipped);assertEquals(1,first.stage)
            fun observe() {
                val playing=state.m06!!.beginObservation()
                assertTrue(es.commitM06Observation(state,playing,mission))
                assertFalse(es.commitM06Observation(state,playing,mission))
                state=state.copy(m06=playing)
                val complete=playing.finishObservation(playing.generation)!!
                assertTrue(es.commitM06Observation(state,complete,mission))
                state=state.copy(m06=complete)
            }
            fun accept(correct:Boolean) {
                state=es.commitAnswer(state,state.answer(correct,.5f,.5f),mission)!!.advance()
            }
            observe();accept(true)
            assertEquals(2,state.m06!!.stage);assertEquals(0,state.stars);assertEquals(3,state.lives)
            assertEquals(state.m06,GameProgressStore(prefs,MissionRegistry).resumeAttempt(mission).m06)
            accept(false);assertEquals(2,state.lives);assertEquals(2,state.m06!!.stage);assertFalse(state.m06!!.observed)
            assertEquals(state.m06,es.resumeAttempt(mission).m06)
            observe();accept(true);assertEquals(0,state.stars);assertEquals(1,state.index)
            repeat(3){observe();accept(true);accept(true)}
            assertTrue(state.won);assertEquals(3,es.score(mission));assertTrue(es.resumeAttempt(mission).won)
            assertTrue(es.earnedTaskIds().containsAll(mission.required))
            val french=fr.newAttempt(mission);assertFalse(french.m06!!.flipped);assertEquals(0,fr.score(mission));assertEquals(3,es.score(mission))
            val replay=es.newAttempt(mission);assertTrue(replay.m06!!.flipped);assertEquals(3,es.score(mission));assertNotEquals(state.attemptId,replay.attemptId)
            // Dedicated synthetic fixture: simulate an old build that advanced the base revision after rollback.
            check(prefs.edit().putInt("training_revision_v4_m06",1).commit())
            val legacy=es.resumeAttempt(mission)
            assertNull(legacy.m06);assertEquals(1,legacy.answer(true,.5f,.5f).stars)
            assertEquals(replay.m06!!.encode(),prefs.getString("training_m06_state_v1_m06",null))
        } finally { context.deleteSharedPreferences(name) }
    }
}
