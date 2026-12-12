package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LocaleHomeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @After fun resetLanguage() {
        check(AppLanguage.select(rule.activity.applicationContext, AppLanguage.ES))
    }

    private fun assertFittedText() {
        val nodes = rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue("No measured text nodes", nodes.isNotEmpty())
        nodes.forEach { node ->
            assertTrue("Unexpected wrap or clipped text: " + node.config, node.config[VelaTextFits])
        }
    }

    @Test fun A09_dialogs_follow_the_explicit_app_language() {
        val context = rule.activity.applicationContext
        val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        val expected = listOf(
            Triple(AppLanguage.ES, "Cerrar", "Cancelar"),
            Triple(AppLanguage.EN, "Close", "Cancel"),
            Triple(AppLanguage.FR, "Fermer", "Annuler"),
            Triple(AppLanguage.RU, "Закрыть", "Отмена")
        )
        for ((language, close, cancel) in expected) {
            rule.runOnIdle {
                check(prefs.edit().clear().putBoolean("training_migrated_v2",true).commit())
                check(AppLanguage.select(context, language))
                GameProgressStore(context, language).newAttempt(PartsMission.TOP)
            }
            rule.activityRule.scenario.recreate()
            rule.onNodeWithTag("audio_settings").performScrollTo().performClick()
            rule.onNodeWithText(close).assertIsDisplayed().performClick()
            rule.onNodeWithTag("home_play").performScrollTo().performClick()
            rule.onNodeWithTag("restart_top").performScrollTo().performClick()
            rule.onNodeWithText(cancel).assertIsDisplayed().performClick()
            rule.onNodeWithTag("mission_top").assertExists()
            rule.onNodeWithTag("mission_home").performClick()
        }
    }

    @Test fun four_explicit_languages_on_home_and_catalogue() {
        val context = rule.activity.applicationContext
        val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        rule.runOnIdle { check(prefs.edit().clear().putBoolean("training_migrated_v2",true).commit()) }
        rule.activityRule.scenario.recreate()
        for ((language, play, missions) in listOf(
            Triple(AppLanguage.ES, "Jugar", "Misiones"),
            Triple(AppLanguage.EN, "Play", "Missions"),
            Triple(AppLanguage.FR, "Jouer", "Missions"),
            Triple(AppLanguage.RU, "Играть", "Миссии")
        )) {
            rule.onNodeWithTag("home_language_" + language.tag).performScrollTo().assertIsEnabled().performClick()
            rule.onNodeWithTag("home_language_" + language.tag).assertIsSelected()
            rule.onNodeWithText(play).performScrollTo().assertIsDisplayed()
            assertFittedText()
            rule.onNodeWithTag("home_play").performScrollTo().performClick()
            rule.onNodeWithText(missions).assertExists()
            rule.onNodeWithTag("home_language_es").assertDoesNotExist()
            assertFittedText()
            rule.activityRule.scenario.recreate()
            rule.onNodeWithText(missions).assertExists()
            assertEquals(language, AppLanguage.restore(context))
            rule.onNodeWithTag("mission_home").performClick()
        }
        rule.onNodeWithTag("home_language_es").performScrollTo().performClick()
    }
}
