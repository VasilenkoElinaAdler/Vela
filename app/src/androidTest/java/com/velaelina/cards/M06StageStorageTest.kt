package com.velaelina.cards

import android.content.Context
import android.content.SharedPreferences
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

    @Test fun atomicFailureAndStaleCallbackNeverMutateProgress() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="c05_atomic_test_${UUID.randomUUID()}"
        val backing=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val mission=MissionRegistry.find("m06") as M06Mission
        try {
            val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
            check(backing.edit().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",prior).commit())
            var failNext=false
            val wrapped=object:SharedPreferences by backing {
                override fun edit():SharedPreferences.Editor {
                    val underlying=backing.edit()
                    return object:SharedPreferences.Editor by underlying {
                        override fun putString(key:String,value:String?):SharedPreferences.Editor {
                            underlying.putString(key,value);return this
                        }
                        override fun putInt(key:String,value:Int):SharedPreferences.Editor {
                            underlying.putInt(key,value);return this
                        }
                        override fun putBoolean(key:String,value:Boolean):SharedPreferences.Editor {
                            underlying.putBoolean(key,value);return this
                        }
                        override fun putLong(key:String,value:Long):SharedPreferences.Editor {
                            underlying.putLong(key,value);return this
                        }
                        override fun putStringSet(key:String,values:MutableSet<String>?):SharedPreferences.Editor {
                            underlying.putStringSet(key,values);return this
                        }
                        override fun commit():Boolean {
                            val result=underlying.commit()
                            if(failNext){failNext=false;return false}
                            return result
                        }
                    }
                }
            }
            val store=GameProgressStore(wrapped,MissionRegistry)
            var state=store.newAttempt(mission)
            val playing=state.m06!!.beginObservation()
            val initial=backing.all.toMap()
            failNext=true
            assertFalse(store.commitM06Observation(state,playing,mission))
            assertEquals(initial,backing.all)
            assertEquals(state.m06,store.resumeAttempt(mission).m06)
            assertTrue(store.commitM06Observation(state,playing,mission))
            assertFalse(store.commitM06Observation(state,playing,mission))
            state=state.copy(m06=playing)
            val complete=playing.finishObservation(playing.generation)!!
            assertTrue(store.commitM06Observation(state,complete,mission))
            state=state.copy(m06=complete)
            val beforeAnswer=backing.all.toMap()
            val next=state.answer(true,.5f,.5f)
            failNext=true
            assertNull(store.commitAnswer(state,next,mission))
            assertEquals(beforeAnswer,backing.all)
            assertEquals(state.m06,store.resumeAttempt(mission).m06)
            val stage2=store.commitAnswer(state,next,mission)!!.advance()
            assertEquals(2,stage2.m06!!.stage)
            assertEquals(0,stage2.stars)
            assertEquals(3,stage2.lives)
            val after=backing.all.toMap()
            assertNull(store.commitAnswer(state,next,mission))
            assertFalse(store.commitM06Observation(state,complete.beginObservation(),mission))
            assertEquals(after,backing.all)
        } finally { context.deleteSharedPreferences(name) }
    }

    @Test fun legacyAndNewAttemptsRemainIsolated() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="c05_legacy_test_${UUID.randomUUID()}"
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val mission=MissionRegistry.find("m06") as M06Mission
        try {
            val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
            check(prefs.edit().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",prior).commit())
            val es=GameProgressStore(prefs,MissionRegistry)
            val initial=es.newAttempt(mission)
            // Emulate an attempt saved by the prior schema (no stage marker).
            check(prefs.edit().remove("training_m06_state_v1_m06").commit())
            val legacy=es.resumeAttempt(mission)
            assertNull(legacy.m06)
            assertEquals(initial.attemptId,legacy.attemptId)
            val accepted=es.commitAnswer(legacy,legacy.answer(true,.5f,.5f),mission)!!.advance()
            assertEquals(1,accepted.stars)
            assertEquals(1,accepted.index)
            assertNull(es.resumeAttempt(mission).m06)
            val fr=GameProgressStore(prefs,MissionRegistry,AppLanguage.FR)
            val french=fr.newAttempt(mission)
            assertNotNull(french.m06)
            assertEquals(0,french.stars)
            assertEquals(accepted.attemptId,es.resumeAttempt(mission).attemptId)
            assertEquals(1,es.resumeAttempt(mission).stars)
            val replay=es.newAttempt(mission)
            assertNotEquals(legacy.attemptId,replay.attemptId)
            assertEquals(1,replay.m06!!.stage)
            assertEquals(0,replay.stars)
            assertTrue(es.earnedTaskIds().containsAll(prior))
            assertEquals(french.m06,fr.resumeAttempt(mission).m06)
        } finally { context.deleteSharedPreferences(name) }
    }
}
