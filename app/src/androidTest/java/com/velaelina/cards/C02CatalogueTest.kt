package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

class C02CatalogueTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun sevenApprovedIconsAndOnlyButtonsNavigate() {
        rule.runOnIdle {
            val context=rule.activity.applicationContext
            check(context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true).commit())
            check(AppLanguage.select(context,AppLanguage.ES))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        val ids=listOf("top","side","courses","m04","m05","m06","m07")
        ids.forEachIndexed { index,id ->
            val node=rule.onNodeWithTag("c02_icon_"+id,useUnmergedTree=true).performScrollTo()
            node.assertIsDisplayed().assertHasNoClickAction()
            val b=node.getUnclippedBoundsInRoot()
            assertTrue(abs((b.right-b.left).value-80f)<.6f)
            assertTrue(abs((b.bottom-b.top).value-80f)<.6f)
            rule.onNodeWithTag("c02_number_"+id,useUnmergedTree=true).assertTextEquals("0"+(index+1))
            rule.onNodeWithTag("mission_"+id).performScrollTo().assertHasClickAction()
        }
        rule.onNodeWithTag("mission_top").performScrollTo().assertIsEnabled()
        rule.onNodeWithTag("mission_side").performScrollTo().assertIsNotEnabled()
    }
}
