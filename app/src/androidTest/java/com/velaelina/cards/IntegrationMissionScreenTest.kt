package com.velaelina.cards

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class IntegrationMissionScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun steeringRendersBothTargetSidesAndUsesSharedNavigation() {
        val heading = mutableFloatStateOf(0f)
        val rudder = mutableFloatStateOf(0f)
        val target = mutableFloatStateOf(-25f)
        var wentHome = false
        rule.runOnIdle {
            rule.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    SteeringScreen(heading.floatValue, rudder.floatValue, target.floatValue,
                        onHome = { wentHome = true }, onMissions = {})
                }
            }
        }
        for ((start, goal) in listOf(0f to -25f, 0f to 25f, -25f to 25f, 25f to -25f)) {
            rule.runOnIdle {
                heading.floatValue = start
                rudder.floatValue = if (goal < 0f) 35f else -35f
                target.floatValue = goal
            }
            rule.onNodeWithTag("m04_steering_field").performScrollTo().assertIsDisplayed()
        }
        rule.onNodeWithTag("m04_steering_field").performScrollTo()
        capture("m04-steering.png")
        rule.onNodeWithText("← Inicio").performClick()
        rule.runOnIdle { assertTrue(wentHome) }
    }

    @Test
    fun courseChangeShowsTwoChoicesAndDisablesUnavailableAudio() {
        val audio = AudioController(rule.activity)
        rule.runOnIdle {
            rule.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    CourseChangeScreen(audio, onHome = {}, onMissions = {})
                }
            }
        }
        rule.onNodeWithText("▶ Escuchar").assertIsNotEnabled()
        capture("m05-course-change.png")
        val left = rule.onNodeWithContentDescription("Dibujo de la izquierda")
        val right = rule.onNodeWithContentDescription("Dibujo de la derecha")
        left.performScrollTo().assertIsDisplayed()
        right.performScrollTo().assertIsDisplayed()
        capture("m05-course-options.png")

        left.performClick()
        val completed = "Estrellas de la misión: 1/8"
        if (rule.onAllNodesWithText(completed).fetchSemanticsNodes().isEmpty()) {
            rule.mainClock.advanceTimeBy(700)
            right.performClick()
        }
        rule.onNodeWithText(completed).assertExists()
        left.assertIsNotEnabled()
        right.assertIsNotEnabled()
    }

    @Test
    fun tackChangeShowsChoicesOnlyAfterViewingAndAwardsOneProvisionalStar() {
        val audio = AudioController(rule.activity)
        rule.runOnIdle {
            rule.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    TackChangeScreen(TackChangeExercise.TRASLUCHADA_MIRRORED, audio, onHome = {}, onMissions = {})
                }
            }
        }
        val bow = rule.onNodeWithText("PROA")
        val stern = rule.onNodeWithText("POPA")
        bow.assertIsNotEnabled()
        stern.assertIsNotEnabled()
        rule.onNodeWithText("▶ Ver maniobra").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(3750)
        stern.performScrollTo().assertIsDisplayed()
        capture("m06-tack-change.png")
        stern.performClick()
        rule.onNodeWithText("Estrellas de la misión: 1/4").assertExists()
        bow.assertIsNotEnabled()
        stern.assertIsNotEnabled()
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            rule.activity.openFileOutput(name, android.content.Context.MODE_PRIVATE).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            bitmap.recycle()
        }
    }
}
