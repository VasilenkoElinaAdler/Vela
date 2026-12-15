package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

class C02HomeScoreTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @After fun resetLanguage() { check(AppLanguage.select(rule.activity.applicationContext, AppLanguage.ES)) }

    @Test fun homeScoreUsesAllFourLocalesWithoutNewWrites() {
        val context = rule.activity.applicationContext
        val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        val before = rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putBoolean("training_locale_namespace_v1",true)
                .putInt("training_score_v5",7)
                .putInt("l10n_v1_en_training_score_v5_side",6)
                .putInt("l10n_v1_fr_training_score_v5_courses",8)
                .putInt("l10n_v1_ru_training_score_v5",7)
                .putInt("l10n_v1_ru_training_score_v5_m04",3).commit())
            check(AppLanguage.select(context, AppLanguage.ES))
            prefs.all.toMap()
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_title").assertDoesNotExist()
        rule.onNodeWithTag("home_art").assertExists()
        rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 31/172")
        assertEquals(before, prefs.all)
        for (locale in AppLanguage.entries) {
            rule.onNodeWithTag("home_language_"+locale.tag).performScrollTo().performClick()
            rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 31/172")
            assertEquals(31, GameProgressStore(context,locale).homeScores().global)
        }
    }
}

