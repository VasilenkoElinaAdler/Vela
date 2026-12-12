package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class M06LessonTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()

    @Test fun M06_sharedLoopRestoresAcceptedAnswersAndAwardsOnlyOnce() {
        // Real MainActivity route, real production store and actual M05 prerequisite.
        // Earlier earned IDs are seeded only for this targeted M06 regression.
        val context=rule.activity.applicationContext
        val prefs=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        val mission=MissionRegistry.find("m06") as M06Mission
        val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
        val store=GameProgressStore(context)
        rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",prior-M05Mission.required).commit())
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m06").performScrollTo().assertIsNotEnabled()
        assertFalse(store.isUnlocked(mission))
        rule.runOnIdle{check(prefs.edit().putStringSet("training_earned_tasks_v2",prior).commit())}
        rule.activityRule.scenario.recreate()
        assertTrue(store.isUnlocked(mission))
        rule.onNodeWithTag("mission_m06").performScrollTo().assertIsEnabled().performClick()
        val first=store.resumeAttempt(mission)

        fun node(choice:WindCrossing)=rule.onNodeWithTag("m06_choice_"+choice.name.lowercase())
        fun watch() {
            WindCrossing.entries.forEach{node(it).assertIsNotEnabled()}
            rule.onNodeWithTag("m06_play").performScrollTo().assertIsDisplayed().performClick()
            rule.mainClock.advanceTimeBy(3800L)
            rule.waitForIdle()
        }
        fun answer(choice:WindCrossing) {
            val before=store.resumeAttempt(mission).revision
            node(choice).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput{click()}
            rule.waitUntil(5000){store.resumeAttempt(mission).revision==before+1}
            rule.mainClock.advanceTimeBy(2500L)
            rule.waitForIdle()
        }
        watch()
        rule.onNodeWithText("¿Trasluchada o virada?").assertExists()
        rule.onNodeWithText("VIRADA").assertExists()
        rule.onNodeWithText("TRASLUCHADA").assertExists()
        rule.onNodeWithText("PROA").assertDoesNotExist()
        rule.onNodeWithText("POPA").assertDoesNotExist()
        val fitted = rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(fitted.isNotEmpty())
        fitted.forEach { assertTrue("Unexpected text wrap/clip: " + it.config, it.config[VelaTextFits]) }
        val before=store.load(mission)
        rule.onNodeWithTag("m06_play").performScrollTo().assertIsDisplayed().performClick()
        rule.mainClock.advanceTimeBy(3800L)
        rule.waitForIdle()
        val afterReplay = store.load(mission)
        assertEquals(before.lives, afterReplay.lives)
        assertEquals(before.stars, afterReplay.stars)
        assertEquals(before.completed, afterReplay.completed)
        assertEquals(before.earned, afterReplay.earned)
        assertEquals(first.revision, store.resumeAttempt(mission).revision)
        answer(WindCrossing.entries.single{it!=first.questions.first().crossing})
        assertEquals(2,store.load(mission).lives)
        assertTrue(store.load(mission).completed.isEmpty())
        watch();answer(first.questions[0].crossing)
        assertEquals(setOf(mission.taskId(first.questions[0])),store.load(mission).completed)
        assertEquals(prior,store.load(mission).earned)
        rule.activityRule.scenario.recreate()
        val restored=store.resumeAttempt(mission)
        assertEquals(first.attemptId,restored.attemptId)
        assertEquals(first.questions,restored.questions)
        assertEquals(1,restored.index)
        assertEquals(2,restored.lives)
        rule.onNodeWithTag("mission_home").performClick()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m06").performScrollTo().performClick()
        for(q in first.questions.drop(1)){watch();answer(q.crossing)}
        val won=store.load(mission)
        assertEquals(3,won.stars)
        assertEquals(prior+mission.required,won.earned)
        rule.onNodeWithText("Estrellas de la misión: 3 (+3)").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Jugar otra vez").performScrollTo().performClick()
        val replay=store.resumeAttempt(mission)
        assertNotEquals(first.attemptId,replay.attemptId)
        for(q in replay.questions){watch();answer(q.crossing)}
        rule.onNodeWithText("Estrellas de la misión: 4 (+1)").performScrollTo().assertIsDisplayed()
        assertEquals(won.earned,store.load(mission).earned)
        assertEquals(37,store.load(mission).permanentStars)
        rule.onNodeWithTag("next_mission").performScrollTo().performClick()
        rule.onNodeWithTag("m07_field").assertIsDisplayed()
    }
}
