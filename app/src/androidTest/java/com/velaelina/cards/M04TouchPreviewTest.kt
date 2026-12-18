package com.velaelina.cards

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class M04TouchPreviewTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()

    @Test fun M04_actualTouchTurnsOppositeAndReleaseCentresWithoutAward() {
        var heading=0f
        var rudder=0f
        rule.runOnIdle {
            rule.activity.setSpanishPreviewContent {
                MaterialTheme(colorScheme=darkColorScheme(),typography=VelaTypography) {
                    SteeringTouchPreview(0f,-25f,{},{}){h,r->heading=h;rudder=r}
                }
            }
        }
        val field=rule.onNodeWithTag("m04_steering_field").performScrollTo().assertIsDisplayed()
        val ratio=field.fetchSemanticsNode().size.width/767f
        field.performTouchInput{click(Offset(180f,350f)*ratio)}
        rule.runOnIdle{assertEquals(0f,heading,.001f)}
        rule.mainClock.autoAdvance=false
        try {
            field.performTouchInput {
                down(Offset(382f,682f)*ratio)
                moveTo(Offset(437f,682f)*ratio)
            }
            rule.mainClock.advanceTimeBy(400L)
            field.performTouchInput{up()}
            rule.mainClock.advanceTimeBy(100L)
        } finally {rule.mainClock.autoAdvance=true}
        rule.runOnIdle {
            assertTrue("Caña right should turn bow left: $heading",heading<0f)
            assertEquals(0f,rudder,.001f)
        }
        rule.onNodeWithTag("progress_stars").assertContentDescriptionEquals("Estrellas del intento: 0 de 4").assertIsDisplayed()
    }
}
