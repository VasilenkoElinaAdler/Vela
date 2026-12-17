package com.velaelina.cards

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
        val generation = C00FrameCapture.nextToken()
        rule.runOnIdle {
            rule.activity.setSpanishPreviewContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    C00FrameCapture.MarkedContent(generation) {
                        SteeringScreen(heading.floatValue, rudder.floatValue, target.floatValue,
                            onHome = { wentHome = true }, onMissions = {})
                    }
                }
            }
        }
        val field = rule.onNodeWithTag("m04_steering_field").performScrollTo().assertIsDisplayed()
        val bounds = field.fetchSemanticsNode()
        val captured = C00FrameCapture.capture(rule,rule.activity,"m04-steering",generation,mapOf("field" to bounds))
        capture("m04-steering.png", captured) { bitmap ->
            // At neutral heading, this sample is inside the beige stern next to the tiller pivot.
            val scale = bounds.size.width / 767f
            val origin = bounds.positionInWindow
            C00PixelEvidence.record(rule.activity, "m04-steering", bitmap, mapOf("field" to bounds),
                sample = intArrayOf((origin.x + 420f * scale).roundToInt(),
                    (origin.y + 729f * scale).roundToInt()))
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
        if (rule.onAllNodesWithContentDescription(completed).fetchSemanticsNodes().isEmpty()) {
            rule.mainClock.advanceTimeBy(700)
            right.performClick()
        }
        rule.onNodeWithContentDescription(completed).assertExists()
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
        rule.onNodeWithContentDescription("Estrellas del intento: 0 de 4").assertExists()
        rule.onNodeWithText("Ver maniobra").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(3750)
        rule.waitForIdle()
        bow.assertIsEnabled()
        stern.performScrollTo().assertIsDisplayed().assertIsEnabled()
        capture("m06-tack-change.png")
        stern.performClick()
        rule.onNodeWithContentDescription("Estrellas del intento: 1 de 4").assertExists()
        bow.assertTextContains("VIRADA", substring = false).assertIsNotEnabled()
        stern.assertTextContains("TRASLUCHADA", substring = false).assertIsNotEnabled()
    }

    private fun capture(name: String, captured: Bitmap? = null, inspect: (Bitmap) -> Unit = {}) {
        val bitmap = captured ?: run {
            rule.waitForIdle()
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.waitForIdle(300, 5_000)
            requireNotNull(automation.takeScreenshot())
        }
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


/** C00 rev.3: diagnostic-only transport. Preserve original screenshot/assertions.
 * Shell-owned files survive UTP uninstall. Normal test execution is unchanged. */
internal object C00PixelEvidence {
    private const val DIR = "/data/local/tmp/vela-c00-diag"
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun enabled() =
        InstrumentationRegistry.getArguments().getString("velaC00PixelDiagnostics") == "true"

    @android.annotation.TargetApi(31)
    private fun write(name: String, bytes: ByteArray) {
        require(name.matches(Regex("[a-z0-9._-]+")))
        val fds = instrumentation.uiAutomation.executeShellCommandRw("dd of=$DIR/$name")
        android.os.ParcelFileDescriptor.AutoCloseOutputStream(fds[1]).use { it.write(bytes) }
        val response = android.os.ParcelFileDescriptor.AutoCloseInputStream(fds[0]).use { it.readBytes() }
        android.util.Log.i("VelaC00Diag", "shell write " + name + " bytes=" + bytes.size + " response=" + String(response))
    }

    fun record(activity: MainActivity, name: String, bitmap: Bitmap,
        nodes: Map<String, androidx.compose.ui.semantics.SemanticsNode>, sample: IntArray? = null,
        frame: org.json.JSONObject? = null) {
        if (!enabled()) return
        if (android.os.Build.VERSION.SDK_INT < 31) {
            android.util.Log.e("VelaC00Diag", "Diagnostic export requires API 31+")
            return
        }
        runCatching {
            val recorded = android.os.SystemClock.elapsedRealtimeNanos()
            val png = java.io.ByteArrayOutputStream().use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
                out.toByteArray()
            }
            write("$name.png", png)
            val metadata = org.json.JSONObject()
                .put("name", name).put("recordedElapsedNanos", recorded)
                .put("bitmapWidth", bitmap.width).put("bitmapHeight", bitmap.height)
                .put("bitmapConfig", bitmap.config?.name ?: "unknown")
                .put("sdk", android.os.Build.VERSION.SDK_INT)
                .put("sha256", java.security.MessageDigest.getInstance("SHA-256")
                    .digest(png).joinToString("") { "%02x".format(it.toInt() and 255) })
            val nodeData = org.json.JSONObject()
            for ((key, node) in nodes) {
                val pos = node.positionInWindow
                val root = node.positionInRoot
                nodeData.put(key, org.json.JSONObject()
                    .put("windowX", pos.x.toDouble()).put("windowY", pos.y.toDouble())
                    .put("rootX", root.x.toDouble()).put("rootY", root.y.toDouble())
                    .put("width", node.size.width).put("height", node.size.height))
            }
            metadata.put("nodes", nodeData)
            if (frame != null) metadata.put("frame",frame)
            if (sample != null) {
                val x = sample[0]; val y = sample[1]
                metadata.put("sampleX", x).put("sampleY", y)
                if (x in 0 until bitmap.width && y in 0 until bitmap.height) {
                    val pixel = bitmap.getPixel(x, y)
                    metadata.put("sampleArgb", pixel).put("sampleRed", Color.red(pixel))
                        .put("sampleGreen", Color.green(pixel)).put("sampleBlue", Color.blue(pixel))
                } else metadata.put("sampleOutOfBounds", true)
            }
            instrumentation.runOnMainSync {
                val decor = activity.window.decorView
                val screen = IntArray(2); val window = IntArray(2)
                decor.getLocationOnScreen(screen); decor.getLocationInWindow(window)
                val configuration = activity.resources.configuration
                metadata.put("decorScreenX", screen[0]).put("decorScreenY", screen[1])
                    .put("decorWindowX", window[0]).put("decorWindowY", window[1])
                    .put("decorWidth", decor.width).put("decorHeight", decor.height)
                    .put("densityDpi", configuration.densityDpi)
                    .put("fontScale", configuration.fontScale.toDouble())
                    .put("orientation", configuration.orientation)
            }
            write("$name.json", metadata.toString(2).toByteArray(Charsets.UTF_8))
            android.util.Log.i("VelaC00Diag", metadata.toString())
        }.onFailure { android.util.Log.e("VelaC00Diag", "Evidence export failed: $name", it) }
    }
}
