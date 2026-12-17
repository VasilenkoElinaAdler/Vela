package com.velaelina.cards

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Native production route and persisted attempt. Virtual phase tests, not wall-clock timing evidence. */
class M04DemoLifecycleTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context get() = rule.activity.applicationContext
    private val store get() = GameProgressStore(context,AppLanguage.restore(context))

    private fun enter(language:AppLanguage=AppLanguage.ES): String {
        rule.mainClock.autoAdvance = true
        if (rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", PartsMission.TOP.required + PartsMission.SIDE.required + M03Mission.required)
                .commit())
            check(AppLanguage.select(context,language))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        val mission = rule.onNodeWithTag("mission_m04").performScrollTo().assertIsEnabled()
        rule.mainClock.autoAdvance = false
        mission.performClick()
        // Force initial composition/layout and an actual draw before measuring virtual elapsed.
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        rule.onNodeWithTag("m04_steering_field").assertIsDisplayed()
        return requireNotNull(store.resumeAttempt(M04Mission).attemptId)
    }

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun assertPending(id: String) {
        assertFalse("intro cannot finish before full demo", store.introSeen(M04Mission, id))
        val state = store.resumeAttempt(M04Mission)
        assertEquals(id, state.attemptId)
        assertEquals(0, state.revision)
        assertEquals(3, state.lives)
        assertEquals(0, state.stars)
        assertFalse(state.progress.timingOpen)
    }

    private fun complete(id: String) {
        repeat(24) {
            if (store.introSeen(M04Mission, id) && store.load(M04Mission).timingOpen) return
            advance(500L)
        }
        fail("intro/interactive handoff never completed within bounded virtual window")
    }

    @Test fun inputBlockedDuringDemo() {
        try {
            val id = enter()
            val field = rule.onNodeWithTag("m04_steering_field")
            val ratio = field.fetchSemanticsNode().size.width / 767f
            field.performTouchInput {
                down(Offset(382f, 682f) * ratio)
                moveTo(Offset(442f, 682f) * ratio)
            }
            advance(600)
            field.performTouchInput { up() }
            assertPending(id)
            // Old nominal 1850ms behavior fails here; no timing expectation is derived from code.
            advance(1700)
            assertPending(id)
            advance(2200)
            assertPending(id)
            complete(id)
            val after = store.resumeAttempt(M04Mission)
            assertEquals(0, after.revision)
            assertEquals(3, after.lives)
            assertEquals(0, after.stars)
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun backgroundDuringEveryPhaseRestarts() {
        try {
            // Phase midpoints from the approved, independent timing oracle.
            for (elapsed in listOf(600L, 1550L, 2800L, 3900L, 4600L)) {
                val id = enter()
                advance(elapsed)
                assertPending(id)
                rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                rule.mainClock.advanceTimeBy(6000)
                assertPending(id)
                rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
                advance(1000)
                assertPending(id)
                complete(id)
            }
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun activityRecreationPreservesMarker() {
        try {
            val id = enter()
            advance(1500)
            assertPending(id)
            rule.activityRule.scenario.recreate()
            repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
            advance(1000)
            assertPending(id)
            complete(id)
            val before = store.resumeAttempt(M04Mission)
            rule.activityRule.scenario.recreate()
            repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
            assertTrue(store.introSeen(M04Mission, id))
            val after = store.resumeAttempt(M04Mission)
            assertEquals(before.questions, after.questions)
            assertEquals(before.attemptId, after.attemptId)
            assertEquals(before.revision, after.revision)
            assertEquals(before.lives, after.lives)
            assertEquals(before.stars, after.stars)
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun successfulMarkerEnablesNewGesture() {
        try {
            val id=enter()
            assertPending(id)
            complete(id)
            assertTrue(store.introSeen(M04Mission,id))
            val before=store.resumeAttempt(M04Mission)
            val q=requireNotNull(before.current)
            val field=rule.onNodeWithTag("m04_steering_field").assertIsDisplayed()
            val ratio=field.fetchSemanticsNode().size.width/767f
            val a=Math.toRadians(q.start.toDouble())
            fun point(x:Float,y:Float)=Offset(
                382f+x*kotlin.math.cos(a).toFloat()-y*kotlin.math.sin(a).toFloat(),
                608f+x*kotlin.math.sin(a).toFloat()+y*kotlin.math.cos(a).toFloat())*ratio
            // Deliberately steer the opposite way only after the durable marker.
            val side=if(q.goal>q.start)1f else -1f
            field.performTouchInput { down(point(0f,74f));moveTo(point(side*55f,74f)) }
            advance(450L)
            field.performTouchInput { up() }
            advance(100L)
            rule.mainClock.autoAdvance=true
            rule.waitUntil(5000){store.resumeAttempt(M04Mission).revision==before.revision+1}
            val after=store.resumeAttempt(M04Mission)
            assertEquals(id,after.attemptId)
            assertEquals(2,after.lives)
            assertEquals(0,after.stars)
            assertEquals(before.index,after.index)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun exitDuringEveryPhaseRestarts() {
        try {
            for(elapsed in listOf(600L,1550L,2800L,3900L,4600L)) {
                val id=enter()
                advance(elapsed)
                assertPending(id)
                rule.onNodeWithTag("mission_home").performClick()
                repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                rule.onNodeWithTag("home_play").assertExists()
                advance(6000L)
                assertPending(id)
                rule.mainClock.autoAdvance=true
                rule.onNodeWithTag("home_play").performScrollTo().performClick()
                val mission=rule.onNodeWithTag("mission_m04").performScrollTo().assertIsEnabled()
                rule.mainClock.autoAdvance=false
                mission.performClick()
                repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                advance(1000L)
                assertPending(id)
                complete(id)
            }
        } finally { rule.mainClock.autoAdvance=true }
    }

    // Terminal fixtures use the real persisted commit contract, not invented
    // preference keys. Real four-task tiller gestures remain in the existing
    // mandatory M04M05JourneyTest.M04_realTillerAllFourAndRestoredIntro.
    private fun terminalFixture(): String {
        val id=enter()
        complete(id)
        rule.runOnIdle {
            var current=store.resumeAttempt(M04Mission)
            repeat(4){
                val next=current.answer(true,.5f,.5f)
                current=requireNotNull(store.commitAnswer(current,next,M04Mission)).advance()
            }
        }
        assertEquals(4,store.score(M04Mission))
        assertEquals(AttemptOutcome.WIN,store.load(M04Mission).outcome)
        rule.mainClock.autoAdvance=true
        rule.onNodeWithTag("mission_home").performClick()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m04").performScrollTo().performClick()
        return id
    }

    @Test fun completedAttemptDoesNotReplay() {
        try {
            val id=terminalFixture()
            val before=store.resumeAttempt(M04Mission)
            rule.onNodeWithTag("m04_steering_field").assertDoesNotExist()
            rule.onNodeWithText("Estrellas de la misión: 4 (+4)").performScrollTo().assertIsDisplayed()
            rule.activityRule.scenario.recreate()
            rule.onNodeWithTag("m04_steering_field").assertDoesNotExist()
            val after=store.resumeAttempt(M04Mission)
            assertEquals(id,after.attemptId)
            assertEquals(before.questions,after.questions)
            assertEquals(before.progress.completed,after.progress.completed)
            assertEquals(before.progress.result,after.progress.result)
            assertEquals(before.progress.earned,after.progress.earned)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun newAttemptReplaysAndKeepsAchievements() {
        try {
            val id=terminalFixture()
            val earned=store.earnedTaskIds()
            val score=store.score(M04Mission)
            val result=rule.onNodeWithText("Jugar otra vez").performScrollTo().assertIsDisplayed()
            rule.mainClock.autoAdvance=false
            result.performClick()
            repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
            val next=requireNotNull(store.resumeAttempt(M04Mission).attemptId)
            assertNotEquals(id,next)
            assertPending(next)
            assertEquals(score,store.score(M04Mission))
            assertEquals(earned,store.earnedTaskIds())
            complete(next)
            assertEquals(score,store.score(M04Mission))
            assertEquals(earned,store.earnedTaskIds())
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun staleMarkerNeverEnablesInput() {
        try {
            val old=enter()
            advance(1500L)
            val replacement=rule.runOnIdle { requireNotNull(store.newAttempt(M04Mission).attemptId) }
            assertNotEquals(old,replacement)
            advance(7000L)
            assertFalse(store.introSeen(M04Mission,old))
            assertFalse(store.introSeen(M04Mission,replacement))
            assertPending(replacement)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun persistedSnapshotAcrossFourLocales() {
        try {
            for(language in AppLanguage.entries) {
                val id=enter(language)
                val before=store.resumeAttempt(M04Mission)
                advance(2800L)
                assertPending(id)
                rule.activityRule.scenario.recreate()
                repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                val after=store.resumeAttempt(M04Mission)
                assertEquals(language,AppLanguage.restore(context))
                assertEquals(before.questions,after.questions)
                assertEquals(before.attemptId,after.attemptId)
                assertEquals(before.revision,after.revision)
                assertEquals(before.progress.completed,after.progress.completed)
                assertEquals(before.progress.earned,after.progress.earned)
                assertPending(id)
                complete(id)
                val read=GameProgressStore(context,language)
                assertTrue(read.introSeen(M04Mission,id))
                assertEquals(before.questions,read.resumeAttempt(M04Mission).questions)
            }
        } finally {
            rule.mainClock.autoAdvance=true
            check(AppLanguage.select(context,AppLanguage.ES))
        }
    }

    @Test fun failedMarkerDoesNotAdvance() {
        // Android commits update the in-memory map before attempting the disk
        // write. Inject that exact failure mode without corrupting real data.
        val name="c04_failed_intro_"+UUID.randomUUID()
        val backing=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val attempt="known-test-attempt"
        try {
            check(backing.edit().putString("training_attempt_id_v4_m04",attempt).commit())
            val before=backing.all.toMap()
            var failNext=true
            val wrapped=object:SharedPreferences by backing {
                override fun edit():SharedPreferences.Editor {
                    val underlying=backing.edit()
                    return object:SharedPreferences.Editor by underlying {
                        private var marker=false
                        override fun putString(key:String,value:String?):SharedPreferences.Editor {
                            if(key=="training_intro_v1_m04")marker=true
                            underlying.putString(key,value)
                            return this
                        }
                        override fun commit():Boolean {
                            val committed=underlying.commit()
                            if(marker&&failNext){failNext=false;return false}
                            return committed
                        }
                    }
                }
            }
            val failing=GameProgressStore(wrapped,MissionRegistry)
            assertFalse(failing.markIntroSeen(M04Mission,attempt))
            // A new store/Activity in the same process must still play the demo.
            assertFalse(GameProgressStore(wrapped,MissionRegistry).introSeen(M04Mission,attempt))
            assertEquals(before,backing.all)
            assertTrue(failing.markIntroSeen(M04Mission,attempt))
            assertTrue(GameProgressStore(wrapped,MissionRegistry).introSeen(M04Mission,attempt))
        } finally { context.deleteSharedPreferences(name) }
    }

    @Test fun demoAndBackgroundExcludedFromActiveTime() {
        try {
            val id=enter()
            val original=store.load(M04Mission).activeMillis
            advance(2800L)
            assertPending(id)
            assertEquals(original,store.load(M04Mission).activeMillis)
            rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            advance(6000L)
            assertEquals(original,store.load(M04Mission).activeMillis)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
            advance(2300L)
            assertPending(id)
            assertEquals(original,store.load(M04Mission).activeMillis)
            complete(id)
            assertTrue(store.load(M04Mission).timingOpen)
            rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
            val paused=store.load(M04Mission)
            assertFalse(paused.timingOpen)
            advance(6000L)
            assertEquals(paused.activeMillis,store.load(M04Mission).activeMillis)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun actualTimingAndLocalizedBounds() {
        // Virtual-phase oracle plus actual screen frames. Record monotonic
        // timestamps for each visible phase. Wall-clock production timing and
        // process-death evidence remain separate Handover requirements.
        try {
            for(language in AppLanguage.entries) {
                val id=enter(language)
                val field=rule.onNodeWithTag("m04_steering_field")
                val bounds=field.fetchSemanticsNode().boundsInRoot
                val initial=rule.mainClock.currentTime
                var last=0L
                for(t in listOf(600L,1550L,2800L,3900L,4600L)) {
                    advance(t-last);last=t
                    assertPending(id)
                    assertEquals(bounds,field.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
                    rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true)
                        .fetchSemanticsNodes().forEach { assertTrue(it.config[VelaTextFits]) }
                    val bitmap=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
                    try {
                        C00PixelEvidence.record(rule.activity,"c04-"+language.tag+"-"+t,bitmap,
                            mapOf("field" to field.fetchSemanticsNode()))
                    } finally { bitmap.recycle() }
                    android.util.Log.i("VelaC00Diag","C04 "+language.tag+" virtual="+
                        (rule.mainClock.currentTime-initial)+" monotonic="+SystemClock.elapsedRealtimeNanos())
                }
                complete(id)
                assertTrue(rule.mainClock.currentTime-initial>=5100L)
                assertEquals(bounds,field.fetchSemanticsNode().boundsInRoot)
            }
        } finally {
            rule.mainClock.autoAdvance=true
            check(AppLanguage.select(context,AppLanguage.ES))
        }
    }
}
