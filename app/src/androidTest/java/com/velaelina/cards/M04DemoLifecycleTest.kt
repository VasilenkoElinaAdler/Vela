package com.velaelina.cards

import android.content.Context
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
    private val store get() = GameProgressStore(context)

    private fun enter(): String {
        rule.mainClock.autoAdvance = true
        if (rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", PartsMission.TOP.required + PartsMission.SIDE.required + M03Mission.required)
                .commit())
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
}
