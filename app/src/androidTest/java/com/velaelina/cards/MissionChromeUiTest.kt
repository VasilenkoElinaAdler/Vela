package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class MissionChromeUiTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun activeMissionTitleAndRealAccessibleScoreInAllLocales() {
        val ctx=rule.activity.applicationContext
        val prefs=ctx.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        val titles=listOf("01 · Partes del velero","01 · Parts of a sailboat","01 · Parties du voilier","01 · Части яхты")
        for((i,locale) in AppLanguage.entries.withIndex()) {
            rule.runOnIdle {
                check(prefs.edit().clear().putBoolean("training_migrated_v2",true).commit())
                check(AppLanguage.select(ctx,locale))
            }
            rule.activityRule.scenario.recreate()
            rule.onNodeWithTag("home_play").performScrollTo().performClick()
            rule.onNodeWithTag("mission_top").performScrollTo().performClick()
            rule.onNodeWithTag("mission_header_title").assertTextEquals(titles[i]).assertIsDisplayed()
            val local=locale.localizedContext(ctx)
            rule.onNodeWithTag("progress_stars").assertContentDescriptionEquals(local.getString(R.string.progress_tasks,0,7))
            rule.onNodeWithText(local.getString(R.string.progress_attempt_stars,0,7)).assertDoesNotExist()
            rule.onNodeWithTag("mission_home").performClick()
        }
        check(AppLanguage.select(ctx,AppLanguage.ES))
    }
}
