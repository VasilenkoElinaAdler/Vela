package com.velaelina.cards

import android.content.Context
import android.graphics.Color
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

class SharedHeaderTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    // Independent screenshot oracle: find the actual coloured symbol pixels,
    // rather than comparing two full-width Canvas containers.
    @Test fun HDR01_actualSymbolSpansMatchForEveryMissionSize() {
        val count = mutableIntStateOf(4)
        val generations = listOf(4,6,7,8).associateWith { C00FrameCapture.nextToken() }
        rule.runOnIdle {
            rule.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    val total = count.intValue
                    C00FrameCapture.MarkedContent(generations.getValue(total), bottom=true) {
                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
                            MissionHeader({}, {}, GameProgress(), total)
                        }
                    }
                }
            }
        }
        for (total in listOf(4,6,7,8)) {
            rule.runOnIdle { count.intValue = total }
            rule.waitForIdle()
            val heart = rule.onNodeWithTag("progress_hearts").assertIsDisplayed().fetchSemanticsNode()
            val star = rule.onNodeWithTag("progress_stars").assertIsDisplayed().fetchSemanticsNode()
            val bitmap = C00FrameCapture.capture(rule,rule.activity,"hdr01-$total",
                generations.getValue(total),mapOf("heart" to heart,"star" to star))
            try {
                C00PixelEvidence.record(rule.activity, "hdr01-$total", bitmap,
                    mapOf("heart" to heart, "star" to star))
                fun span(node: androidx.compose.ui.semantics.SemanticsNode, expected: Int): Pair<Int,Int> {
                    val origin = node.positionInWindow
                    val left = origin.x.roundToInt().coerceIn(0, bitmap.width-1)
                    val top = origin.y.roundToInt().coerceIn(0, bitmap.height-1)
                    val right = (left + node.size.width).coerceAtMost(bitmap.width)
                    val bottom = (top + node.size.height).coerceAtMost(bitmap.height)
                    var first = right
                    var last = -1
                    val pixels = IntArray(right-left)
                    for (y in top until bottom) {
                        bitmap.getPixels(pixels, 0, pixels.size, left, y, pixels.size, 1)
                        for (i in pixels.indices) {
                            val p = pixels[i]
                            if (abs(Color.red(p)-Color.red(expected)) <= 10 &&
                                abs(Color.green(p)-Color.green(expected)) <= 10 &&
                                abs(Color.blue(p)-Color.blue(expected)) <= 10) {
                                first = minOf(first, left+i)
                                last = maxOf(last, left+i)
                            }
                        }
                    }
                    if (InstrumentationRegistry.getArguments().getString("velaC00PixelDiagnostics") == "true")
                        android.util.Log.i("VelaC00Diag", "HDR01 total=$total expected=$expected bounds=$left,$top,$right,$bottom span=$first,$last")
                    assertTrue("No coloured symbols found for $total", last > first)
                    return first to last
                }
                val hearts = span(heart, Color.rgb(255,32,166))
                val stars = span(star, Color.rgb(145,112,173))
                assertTrue("Left edge mismatch $total: $hearts vs $stars", abs(hearts.first-stars.first)<=3)
                assertTrue("Right edge mismatch $total: $hearts vs $stars", abs(hearts.second-stars.second)<=3)
            } finally { bitmap.recycle() }
        }
    }

    @Test fun HDR04_HDR05_realM03VoiceSlotDoesNotAffectProgress() {
        val context = rule.activity.applicationContext
        val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        val audioPrefs = context.getSharedPreferences("vela_audio", Context.MODE_PRIVATE)
        val original = audioPrefs.getBoolean("voice_enabled", true)
        val prior = setOf("parts.proa","parts.popa","parts.babor","parts.estribor","parts.timon","parts.foque","parts.vela_mayor",
            "parts.side.foque","parts.side.vela_mayor","parts.side.casco","parts.side.orza","parts.side.botavara","parts.side.mastil")
        try {
            rule.runOnIdle {
                check(audioPrefs.edit().putBoolean("voice_enabled",true).commit())
                check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                    .putStringSet("training_earned_tasks_v2",prior).commit())
            }
            rule.activityRule.scenario.recreate()
            rule.onNodeWithTag("home_play").performScrollTo().performClick()
            rule.onNodeWithTag("mission_courses").performScrollTo().performClick()
            val speaker = rule.onNodeWithTag("mission_listen").assertIsDisplayed().assertIsEnabled()
                .assertContentDescriptionEquals("Escuchar")
            val bounds = speaker.getUnclippedBoundsInRoot()
            val store = GameProgressStore(context)
            val before = store.resumeAttempt(M03Mission)
            repeat(2) { speaker.performClick() }
            val after = store.resumeAttempt(M03Mission)
            assertEquals(before,after)
            rule.onNodeWithTag("missions_back").performClick()
            speaker.assertDoesNotExist()
            rule.onNodeWithTag("mission_home").performClick()
            rule.onNodeWithTag("audio_settings").performScrollTo().performClick()
            rule.onNodeWithTag("audio_voice").assertIsOn().performClick().assertIsOff()
            rule.onNodeWithText("Cerrar").performClick()
            rule.onNodeWithTag("home_play").performScrollTo().performClick()
            rule.onNodeWithTag("mission_courses").performScrollTo().performClick()
            speaker.assertIsDisplayed().assertIsNotEnabled()
            assertEquals(bounds,speaker.getUnclippedBoundsInRoot())
            val resumed = store.resumeAttempt(M03Mission)
            assertEquals(before, resumed.copy(progress = resumed.progress.copy(
                activeMillis = before.progress.activeMillis,
                timingOpen = before.progress.timingOpen,
            )))
            assertTrue(requireNotNull(resumed.progress.activeMillis) >= requireNotNull(before.progress.activeMillis))
        } finally {
            rule.runOnIdle { audioPrefs.edit().putBoolean("voice_enabled",original).commit() }
        }
    }
}
