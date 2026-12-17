package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

/** Independent NAV-01, NAV-02, NAV-07 oracle. */
class NavigationRegressionTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun seed(mastered:Boolean) {
        rule.runOnIdle {
            val p=rule.activity.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
            p.edit().clear().putBoolean("training_migrated_v2",true).commit()
            if(mastered) {
                val top=setOf("parts.proa","parts.popa","parts.babor","parts.estribor","parts.timon","parts.foque","parts.vela_mayor")
                val side=setOf("parts.side.foque","parts.side.vela_mayor","parts.side.casco","parts.side.orza","parts.side.botavara","parts.side.mastil")
                p.edit().putStringSet("training_earned_tasks_v2",top+side)
                    .putStringSet("training_attempt_tasks_v2",top)
                    .putStringSet("training_attempt_tasks_v2_side",side)
                    .putString("training_active_mission_v3","side").commit()
            }
        }
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
    }
    @Test fun N01_freshInstallOpensCatalogue() {
        seed(false)
        rule.onNodeWithTag("home_play").revealOnScreen().performClick()
        rule.onNodeWithTag("mission_top").revealOnScreen().assertIsEnabled()
        rule.onNodeWithTag("mission_side").revealOnScreen().assertIsNotEnabled()
    }
    @Test fun N02_bothMasteredCanChooseTopAfterSide() {
        seed(true)
        rule.onNodeWithTag("home_play").revealOnScreen().performClick()
        rule.onNodeWithTag("mission_top").revealOnScreen().assertIsEnabled().performClick()
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        rule.onNodeWithContentDescription("Esquema de un barco visto desde arriba").revealOnScreen()
        rule.onNodeWithTag("missions_back").performClick()
        rule.onNodeWithTag("mission_side").revealOnScreen().assertIsEnabled().performClick()
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        rule.onNodeWithContentDescription("Esquema de un barco visto de lado").revealOnScreen()
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 13/172").assertIsDisplayed()
    }
}
