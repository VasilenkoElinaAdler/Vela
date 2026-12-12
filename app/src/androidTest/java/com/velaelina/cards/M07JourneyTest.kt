package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Production routes, actual persisted attempts and physical taps, not preview models. */
class M07JourneyTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun M07_realCataloguePrerequisiteRestoreAnd43PermanentStars() {
        val ctx=rule.activity.applicationContext
        val prefs=ctx.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        val store=GameProgressStore(ctx)
        val mission=MissionRegistry.find("m07") as M07Mission
        val m06=requireNotNull(MissionRegistry.find("m06"))
        val earlier=MissionRegistry.taskIds-mission.required
        fun seed(ids:Set<String>) {
            rule.runOnIdle { check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",ids).commit()) }
            rule.activityRule.scenario.recreate()
            rule.waitForIdle()
        }
        fun catalogue()=rule.onNodeWithTag("home_play").performScrollTo().performClick()
        fun entry()=rule.onNodeWithTag("mission_m07").performScrollTo()
        fun choose(setting:SailSetting) {
            val revision=store.resumeAttempt(mission).revision
            val node=rule.onNodeWithTag("m07_choice_"+setting.name.lowercase())
            rule.waitUntil(12000){runCatching{node.assertIsEnabled()}.isSuccess}
            node.assertIsDisplayed().assertIsEnabled().performTouchInput{click()}
            rule.waitUntil(5000){store.resumeAttempt(mission).revision==revision+1}
            rule.mainClock.advanceTimeBy(2500L)
            rule.waitForIdle()
        }
        seed(earlier-m06.required)
        catalogue()
        entry().assertIsNotEnabled()
        rule.onNodeWithTag("mission_home").performClick()
        seed(earlier)
        catalogue()
        entry().assertIsEnabled().performClick()
        rule.onNodeWithTag("m07_field").assertIsDisplayed()
        val first=store.resumeAttempt(mission)
        val current=requireNotNull(first.current)
        choose(current.distractor)
        assertEquals(2,store.load(mission).lives)
        assertEquals(37,store.load(mission).permanentStars)
        choose(current.pose.setting)
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        val restored=store.resumeAttempt(mission)
        assertEquals(first.attemptId,restored.attemptId)
        assertEquals(first.questions,restored.questions)
        assertEquals(1,restored.index)
        assertEquals(2,restored.lives)
        for(q in restored.questions.drop(1)) choose(q.pose.setting)
        rule.waitUntil(12000){rule.onAllNodesWithText("Estrellas de la misión: 5 (+5)").fetchSemanticsNodes().isNotEmpty()}
        rule.onNodeWithText("Estrellas de la misión: 5 (+5)").revealOnScreen().assertIsDisplayed()
        assertEquals(42,store.load(mission).permanentStars)
        assertTrue(MissionRegistry.graph.regataQualified(store.load(mission).earned))
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().assertIsDisplayed().performClick()
        val replay=store.resumeAttempt(mission)
        for(q in replay.questions) choose(q.pose.setting)
        rule.waitUntil(12000){rule.onAllNodesWithText("Estrellas de la misión: 6 (+1)").fetchSemanticsNodes().isNotEmpty()}
        rule.onNodeWithText("Estrellas de la misión: 6 (+1)").revealOnScreen().assertIsDisplayed()
        assertEquals(43,store.load(mission).permanentStars)
        rule.onNodeWithTag("mission_home").performClick()
        rule.onNodeWithTag("home_regata").performScrollTo().assertIsNotEnabled()
    }
}
