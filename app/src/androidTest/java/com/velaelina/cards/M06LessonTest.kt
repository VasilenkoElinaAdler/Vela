package com.velaelina.cards

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class M06LessonTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()

    @Test fun M06_sharedLoopRestoresAcceptedAnswersAndAwardsOnlyOnce() {
        // Actual production catalogue and actual M05 prerequisite; seed earlier
        // earned IDs only to isolate this Android lifecycle regression.
        val context=rule.activity.applicationContext
        val prefs=context.getSharedPreferences("qa_m06_lesson",Context.MODE_PRIVATE)
        val mission=MissionRegistry.find("m06") as M06Mission
        val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
        check(prefs.edit().clear().putBoolean("training_migrated_v2",true).commit())
        val store=GameProgressStore(prefs,MissionRegistry)
        assertFalse(store.isUnlocked(mission))
        check(prefs.edit().putStringSet("training_earned_tasks_v2",prior-M05Mission.required).commit())
        assertFalse(store.isUnlocked(mission))
        check(prefs.edit().putStringSet("training_earned_tasks_v2",prior).commit())
        assertTrue(store.isUnlocked(mission))
        val first=store.newAttempt(mission)
        fun mount() {
            rule.runOnIdle {
                rule.activity.setContent {
                    MaterialTheme(colorScheme=darkColorScheme(),typography=VelaTypography) {
                        val audio=androidx.compose.runtime.remember { AudioController(context) }
                        M06Lesson(mission,store,audio,{},{},{},false,{})
                    }
                }
            }
            rule.waitForIdle()
        }
        fun node(choice:WindCrossing)=rule.onNodeWithTag("m06_choice_"+choice.name.lowercase())
        fun watch() {
            WindCrossing.entries.forEach{node(it).assertIsNotEnabled()}
            rule.onNodeWithTag("m06_play").performScrollTo().performClick()
            rule.mainClock.advanceTimeBy(3800L)
            rule.waitForIdle()
        }
        fun answer(choice:WindCrossing) {
            val answer = node(choice).performScrollTo().assertIsDisplayed().assertIsEnabled()
            // Exercise the same physical hit path as a child; do not invoke the callback directly.
            answer.performTouchInput { click() }
            rule.mainClock.advanceTimeBy(2500L)
            rule.waitForIdle()
        }
        try {
            mount()
            watch()
            val before=store.load(mission)
            rule.onNodeWithTag("m06_play").performScrollTo().performClick()
            rule.mainClock.advanceTimeBy(3800L)
            rule.waitForIdle()
            assertEquals(before,store.load(mission))
            answer(WindCrossing.entries.single{it!=first.questions.first().crossing})
            assertEquals(2,store.load(mission).lives)
            assertTrue(store.load(mission).completed.isEmpty())
            watch();answer(first.questions[0].crossing)
            assertEquals(setOf(mission.taskId(first.questions[0])),store.load(mission).completed)
            assertEquals(prior,store.load(mission).earned)
            rule.activityRule.scenario.recreate()
            mount()
            val restored=store.resumeAttempt(mission)
            assertEquals(first.attemptId,restored.attemptId)
            assertEquals(first.questions,restored.questions)
            assertEquals(1,restored.index)
            assertEquals(2,restored.lives)
            for(q in first.questions.drop(1)){watch();answer(q.crossing)}
            val won=store.load(mission)
            assertEquals(4,won.stars)
            assertEquals(prior+mission.required,won.earned)
            rule.onNodeWithText("Nuevas estrellas: +4").performScrollTo().assertIsDisplayed()
            rule.onNodeWithText("Practicar otra vez").performScrollTo().performClick()
            val replay=store.resumeAttempt(mission)
            assertNotEquals(first.attemptId,replay.attemptId)
            for(q in replay.questions){watch();answer(q.crossing)}
            rule.onNodeWithText("Nuevas estrellas: +0").performScrollTo().assertIsDisplayed()
            assertEquals(won.earned,store.load(mission).earned)
        } finally { prefs.edit().clear().commit() }
    }
}
