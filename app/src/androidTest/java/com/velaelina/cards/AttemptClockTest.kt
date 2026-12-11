package com.velaelina.cards

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicLong

class AttemptClockTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun b10_clockExcludesDemonstrationBackgroundFeedbackAndMenu() {
        val mission = M04Mission
        val context = rule.activity.applicationContext
        val earned = MissionRegistry.missions.takeWhile { it != mission }.flatMap { it.required }.toSet()
        val store = GameProgressStore(context)
        val clock = AtomicLong(100)
        val ready = mutableStateOf(false)
        val open = mutableStateOf(true)
        rule.runOnIdle {
            assertTrue(context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", earned).commit())
            val audio = AudioController(context)
            rule.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    if (open.value) {
                        TrainingLesson(
                            mission, store, audio, { open.value = false }, { open.value = false },
                            {}, {}, false, {}, true, emptyMap(), { "" }, { "m04.question" },
                            fieldOwnsScroll = true, clock = clock::get,
                        ) { _, feedback, _, answer, modifier ->
                            val availability = LocalAnswerAvailability.current
                            SideEffect { availability(ready.value) }
                            androidx.compose.foundation.layout.Box(modifier) {
                                Button(onClick = { answer(true, 0f, 0f) },
                                    enabled = ready.value && feedback == null,
                                    modifier = Modifier.testTag("clock_answer")) { Text("Responder") }
                            }
                        }
                    } else {
                        Button(onClick = { open.value = true }, modifier = Modifier.testTag("clock_continue")) {
                            Text("Continuar")
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        assertFalse(store.load(mission).timingOpen)
        rule.runOnIdle { clock.set(5100); ready.value = true }
        rule.waitForIdle()
        assertTrue(store.load(mission).timingOpen)

        clock.set(6600)
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        assertEquals(1500L, store.load(mission).activeMillis)
        clock.set(16600)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        assertTrue(store.load(mission).timingOpen)

        rule.mainClock.autoAdvance = false
        try {
            clock.set(17600)
            rule.onNodeWithTag("clock_answer").performClick()
            rule.mainClock.advanceTimeBy(100)
            assertFalse(store.load(mission).timingOpen)
            assertEquals(2500L, store.load(mission).activeMillis)
            clock.set(22600)
            rule.mainClock.advanceTimeBy(900)
        } finally {
            rule.mainClock.autoAdvance = true
        }
        rule.waitForIdle()
        assertTrue(store.load(mission).timingOpen)
        clock.set(24600)
        rule.onNodeWithTag("missions_back").performClick()
        rule.waitForIdle()
        assertEquals(4500L, store.load(mission).activeMillis)
        clock.set(34600)
        rule.onNodeWithTag("clock_continue").performClick()
        rule.waitForIdle()
        clock.set(35600)
        rule.onNodeWithTag("clock_answer").performClick()
        rule.waitForIdle()
        assertEquals(5500L, store.load(mission).activeMillis)
        assertEquals(2, store.load(mission).stars)
    }
}
