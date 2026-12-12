package com.velaelina.cards

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Cross-locale screen smoke and actual Compose text layout; no production fixtures. */
class LocaleMissionUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @After fun resetLanguage() {
        check(AppLanguage.select(rule.activity.applicationContext, AppLanguage.ES))
    }

    private fun journey(language: AppLanguage, gybe: String, tack: String) {
        val context = rule.activity.applicationContext
        val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        val audioPrefs=context.getSharedPreferences("vela_audio",Context.MODE_PRIVATE)
        val originalVoice=audioPrefs.getBoolean("voice_enabled",true)
        try {
        rule.runOnIdle {
            check(audioPrefs.edit().putBoolean("voice_enabled",true).commit())
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2", MissionRegistry.taskIds).commit())
            check(AppLanguage.select(context, language))
        }
        rule.activityRule.scenario.recreate()
        for (mission in MissionRegistry.missions) {
            rule.onNodeWithTag("home_play").performScrollTo().performClick()
            rule.onNodeWithTag("mission_" + mission.storageKey).performScrollTo().assertIsEnabled().performClick()
            rule.onNodeWithTag("mission_header").assertExists()
            val speaker=rule.onNodeWithTag("mission_listen")
            val baselineSpeech=language==AppLanguage.ES && mission.storageKey in setOf("top","side","courses")
            if(expectsQaVoicePack() || baselineSpeech) speaker.assertIsEnabled().performClick()
            else speaker.assertIsNotEnabled()
            if (mission.storageKey == "m06") {
                rule.onNodeWithText(gybe).assertExists()
                rule.onNodeWithText(tack).assertExists()
            }
            val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits), useUnmergedTree = true)
                .fetchSemanticsNodes()
            assertTrue("No measured text for " + mission.storageKey, texts.isNotEmpty())
            texts.forEach { assertTrue(language.tag + "/" + mission.storageKey + ": " + it.config, it.config[VelaTextFits]) }
            rule.onNodeWithTag("mission_home").performClick()
        }
        assertEquals(language, AppLanguage.restore(context))
        } finally { rule.runOnIdle { check(audioPrefs.edit().putBoolean("voice_enabled",originalVoice).commit()) } }
    }

    @Test fun A08_RU_locked_M07_prerequisite_is_complete_and_fits() {
        val context = rule.activity.applicationContext
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true).commit())
            check(AppLanguage.select(context, AppLanguage.RU))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m07").performScrollTo().assertIsNotEnabled()
        val prerequisite = SemanticsMatcher("complete Russian M06 prerequisite") { node ->
            val key = androidx.compose.ui.semantics.SemanticsProperties.Text
            key in node.config && node.config[key].any {
                it.text.replace(Regex("\\s+"), " ") == "Сначала пройди: Повороты оверштаг и фордевинд"
            }
        }
        rule.onNode(prerequisite, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(VelaTextFits, true))
    }

    @Test fun A08_long_M05_course_captions_fit_in_EN_and_FR() {
        val context = rule.activity.applicationContext
        for ((language, from, to) in listOf(
            Triple(AppLanguage.EN, "BROAD REACH", "CLOSE-HAULED"),
            Triple(AppLanguage.FR, "GRAND LARGUE", "PRÈS")
        )) {
            rule.activityRule.scenario.recreate()
            val localized = language.localizedContext(rule.activity)
            val audio = AudioController(localized)
            rule.runOnIdle {
                rule.activity.setContent {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalContext provides localized,
                        androidx.compose.ui.platform.LocalConfiguration provides localized.resources.configuration
                    ) {
                        androidx.compose.material3.MaterialTheme(typography = VelaTypography) {
                            CourseChangeScreen(audio, {}, {})
                        }
                    }
                }
            }
            for (label in listOf(from, to)) {
                val caption = rule.onNodeWithText(label, useUnmergedTree = true)
                caption.assertIsDisplayed().assert(SemanticsMatcher.expectValue(VelaTextFits, true))
            }
        }
    }

    @Test fun ES_all_seven_screens_fit() = journey(AppLanguage.ES, "TRASLUCHADA", "VIRADA")
    @Test fun EN_all_seven_screens_fit() = journey(AppLanguage.EN, "GYBE", "TACK")
    @Test fun FR_all_seven_screens_fit() = journey(AppLanguage.FR, "EMPANNAGE", "VIREMENT")
    @Test fun RU_all_seven_screens_fit() = journey(AppLanguage.RU, "ФОРДЕВИНД", "ОВЕРШТАГ")
}
