package com.velaelina.cards

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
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
import kotlin.math.roundToInt

class IntegrationMissionScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun steeringRendersBothTargetSidesAndUsesSharedNavigation() {
        val heading = mutableFloatStateOf(0f)
        val rudder = mutableFloatStateOf(0f)
        val target = mutableFloatStateOf(-25f)
        var wentHome = false
        rule.runOnIdle {
            rule.activity.setSpanishPreviewContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    SteeringScreen(heading.floatValue, rudder.floatValue, target.floatValue,
                        onHome = { wentHome = true }, onMissions = {})
                }
            }
        }
        val field = rule.onNodeWithTag("m04_steering_field").performScrollTo().assertIsDisplayed()
        val bounds = field.fetchSemanticsNode()
        capture("m04-steering.png") { bitmap ->
            // At neutral heading, this sample is inside the beige stern next to the tiller pivot.
            val scale = bounds.size.width / 767f
            val origin = bounds.positionInWindow
            val pixel = bitmap.getPixel((origin.x + 420f * scale).roundToInt(),
                (origin.y + 729f * scale).roundToInt())
            assertTrue("The neutral tiller pivot must meet the hull at the stern",
                Color.red(pixel) > 180 && Color.green(pixel) > 140 && Color.blue(pixel) in 70..215)
        }
        for ((start, goal) in listOf(0f to -25f, 0f to 25f, -25f to 25f, 25f to -25f)) {
            rule.runOnIdle {
                heading.floatValue = start
                rudder.floatValue = if (goal < 0f) 35f else -35f
                target.floatValue = goal
            }
            rule.onNodeWithTag("m04_steering_field").performScrollTo().assertIsDisplayed()
        }
        rule.onNodeWithText("← Inicio").performClick()
        rule.runOnIdle { assertTrue(wentHome) }
    }

    @Test
    fun courseChangeShowsTwoChoicesAndDisablesUnavailableAudio() {
        checkCourseChange(mirrored=false)
    }

    @Test
    fun M05_G01_mirroredFirstExerciseUsesTheSameTwoChoices() {
        checkCourseChange(mirrored=true)
    }

    private fun checkCourseChange(mirrored:Boolean) {
        val audio = AudioController(rule.activity)
        rule.runOnIdle {
            rule.activity.setSpanishPreviewContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    CourseChangeScreen(audio, onHome = {}, onMissions = {}, mirrored=mirrored)
                }
            }
        }
        rule.onNodeWithTag("mission_listen").assertIsDisplayed().assertIsNotEnabled()
        capture(if(mirrored) "m05-course-change-mirror.png" else "m05-course-change.png")
        val left = rule.onNodeWithContentDescription("Dibujo de la izquierda")
        val right = rule.onNodeWithContentDescription("Dibujo de la derecha")
        left.performScrollTo().assertIsDisplayed()
        right.performScrollTo().assertIsDisplayed()
        capture(if(mirrored) "m05-course-options-mirror.png" else "m05-course-options.png")

        left.performClick()
        val completed = "Estrellas del intento: 1 de 8"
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
            rule.activity.setSpanishPreviewContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    TackChangeScreen(TackChangeExercise.TRASLUCHADA_MIRRORED, audio, onHome = {}, onMissions = {})
                }
            }
        }
        // Correct-answer feedback also contains TRASLUCHADA. Locate the buttons
        // by their stable IDs, and check the approved labels on those exact nodes.
        val bow = rule.onNodeWithTag("m06_choice_proa")
        val stern = rule.onNodeWithTag("m06_choice_popa")
        bow.assertTextContains("VIRADA", substring = false).assertIsNotEnabled()
        stern.assertTextContains("TRASLUCHADA", substring = false).assertIsNotEnabled()
        rule.onNodeWithText("Estrellas del intento: 0 de 4").assertExists()
        rule.onNodeWithText("Ver maniobra").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(3750)
        rule.waitForIdle()
        bow.assertIsEnabled()
        stern.performScrollTo().assertIsDisplayed().assertIsEnabled()
        capture("m06-tack-change.png")
        stern.performClick()
        rule.onNodeWithText("Estrellas del intento: 1 de 4").assertExists()
        bow.assertTextContains("VIRADA", substring = false).assertIsNotEnabled()
        stern.assertTextContains("TRASLUCHADA", substring = false).assertIsNotEnabled()
    }

    private fun capture(name: String, inspect: (Bitmap) -> Unit = {}) {
        rule.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.waitForIdle(300, 5_000)
        val bitmap = requireNotNull(automation.takeScreenshot())
        try {
            inspect(bitmap)
            rule.activity.openFileOutput(name, android.content.Context.MODE_PRIVATE).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            bitmap.recycle()
        }
    }
}
