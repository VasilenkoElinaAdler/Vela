package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class M03InstrumentedTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    // Independent points on the approved JPEG, clockwise from the top boat.
    private val boats = listOf(
        Offset(630f, 210f), Offset(900f, 330f), Offset(1050f, 610f), Offset(900f, 885f),
        Offset(630f, 1000f), Offset(345f, 885f), Offset(215f, 610f), Offset(345f, 330f)
    )
    private val correctByRelativeHeading = mapOf(45 to "cenida", 90 to "traves", 135 to "largo", 180 to "empopada")
    private val context get() = rule.activity.applicationContext
    private val store get() = GameProgressStore(context)
    private val priorStars = setOf("proa", "popa", "babor", "estribor", "timon", "foque", "vela_mayor")
        .map { "parts.$it" }.toSet() + setOf("foque", "vela_mayor", "casco", "orza", "botavara", "mastil")
        .map { "parts.side.$it" }

    @Test
    fun M3_04_10_exactArtworkAndEveryCourseAcrossFieldScalesAndAngles() {
        val art = requireNotNull(M03Artwork.load(context))
        for (size in listOf(Size(320f, 420f), Size(400f, 400f), Size(800f, 600f))) {
            val transform = M03Transform(size)
            for (step in 0..7) {
                for ((index, point) in boats.withIndex()) {
                    val screen = screenPoint(point, step, size)
                    val hit = requireNotNull(transform.hit(screen, step * 45f, art.zones, true))
                    assertEquals("boat_0${index + 1}", hit.id)
                    assertNull(transform.hit(screen, step * 45f, art.zones, false))
                    M03Course.entries.forEach { course ->
                        assertEquals(expectedTerm(index, step) == course.voiceId, course.accepts(hit.id))
                    }
                }
                for (point in listOf(Offset(629.5f, 610.5f), Offset(630f, 86f), Offset(450f, 300f))) {
                    assertNull(transform.hit(screenPoint(point, step, size), step * 45f, art.zones, true))
                }
                art.zones.forEach { zone ->
                    zone.polygon.forEach { vertex ->
                        assertEquals(
                            zone.id,
                            transform.hit(screenPoint(vertex, step, size), step * 45f, art.zones, true)?.id
                        )
                    }
                }
            }
        }
    }

    @Test
    fun M3_11_16_realTapsWinEightStarsAndPreserveProgressOnReentry() {
        rule.runOnIdle {
            context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", priorStars)
                .commit()
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_courses").performScrollTo().assertIsEnabled().performClick()
        val initial = store.resumeAttempt(M03Mission)
        val voice = rule.onNodeWithTag("mission_listen").assertIsDisplayed()
        val headerBounds = rule.onNodeWithTag("mission_header").getUnclippedBoundsInRoot()
        val homeBounds = rule.onNodeWithTag("mission_home").getUnclippedBoundsInRoot()
        val missionsBounds = rule.onNodeWithTag("missions_back").getUnclippedBoundsInRoot()
        val voiceBounds = voice.getUnclippedBoundsInRoot()
        assertTrue(abs(((homeBounds.right-homeBounds.left) - (missionsBounds.right-missionsBounds.left)).value) <= 1f)
        assertTrue(abs((voiceBounds.left + voiceBounds.right - headerBounds.left - headerBounds.right).value / 2f) <= 1f)
        assertTrue(listOf(homeBounds, voiceBounds, missionsBounds).all { (it.right-it.left).value >= 48f && (it.bottom-it.top).value >= 48f })
        rule.onNodeWithText("Escuchar").assertDoesNotExist()
        assertEquals(3, initial.lives)
        assertEquals(13, initial.progress.permanentStars)
        assertEquals(0, initial.stars)

        tapBoat(boats[3], requireNotNull(initial.current).rotationStep)
        rule.waitUntil(5000) { store.resumeAttempt(M03Mission).revision == initial.revision + 1 }
        val afterWrong = store.resumeAttempt(M03Mission)
        assertEquals(2, afterWrong.lives)
        assertEquals(initial.current, afterWrong.current)
        assertEquals(initial.questions, afterWrong.questions)
        assertEquals(0, afterWrong.stars)
        rule.mainClock.advanceTimeBy(1200)

        // Navigate away from the first scheduled question and verify the saved pairing by reentering.
        rule.onNodeWithTag("missions_back").performClick()
        rule.onNodeWithTag("mission_courses").performScrollTo().performClick()
        assertEquals(afterWrong.current, store.resumeAttempt(M03Mission).current)

        repeat(8) { answer ->
            val before = store.resumeAttempt(M03Mission)
            val question = requireNotNull(before.current)
            val matches = boats.indices.filter { expectedTerm(it, question.rotationStep) == question.voiceId }
            val correctBoat = matches[answer % matches.size]
            tapBoat(boats[correctBoat], question.rotationStep)
            rule.waitUntil(5000) { store.resumeAttempt(M03Mission).revision == before.revision + 1 }
            val persisted = store.resumeAttempt(M03Mission)
            assertEquals(answer + 1, persisted.stars)
            assertEquals(2, persisted.lives)
            assertEquals(initial.questions, persisted.questions)
            assertEquals(if (answer == 7) 21 else 13, persisted.progress.permanentStars)
            rule.mainClock.advanceTimeBy(3500)
        }
        assertTrue(store.resumeAttempt(M03Mission).won)
        voice.assertIsDisplayed().assertIsNotEnabled()
        assertEquals(voiceBounds, voice.getUnclippedBoundsInRoot())
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithText("Estrellas conseguidas: 21").assertExists()
    }

    @Test
    fun M3_22_corruptTerminalAttemptRequiresConfirmedRestartWithoutLosingStars() {
        val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        val m03Ids = (1..2).flatMap { block ->
            listOf("cenida", "traves", "largo", "empopada").map { "courses.$it.$block" }
        }
        val corrupt = "courses.cenida.1:99"
        rule.runOnIdle {
            check(prefs.edit().clear()
                .putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", priorStars + m03Ids)
                .putInt("training_lives_v2_courses", 0)
                .putInt("training_schema_courses", 4)
                .putString("training_attempt_id_v4_courses", "corrupt")
                .putInt("training_revision_v4_courses", 3)
                .putInt("training_cursor_v4_courses", 0)
                .putString("training_order_v4_courses", corrupt)
                .commit())
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_courses").performScrollTo().performClick()
        rule.onNodeWithTag("mission_listen").assertIsDisplayed().assertIsNotEnabled()
        rule.onNodeWithTag("restart_unreadable_attempt").performClick()
        rule.onNodeWithText("Cancelar").performClick()
        assertEquals(corrupt, prefs.getString("training_order_v4_courses", null))
        rule.onNodeWithTag("restart_unreadable_attempt").performClick()
        rule.onNodeWithTag("confirm_restart").performClick()
        rule.onNodeWithTag("m03_field").assertExists()
        val restored = store.resumeAttempt(M03Mission)
        assertEquals(3, restored.lives)
        assertEquals(0, restored.stars)
        assertEquals(21, restored.progress.permanentStars)
    }

    private fun tapBoat(reference: Offset, step: Int) {
        val field = rule.onNodeWithTag("m03_field")
        val measured = field.fetchSemanticsNode().size
        val size = Size(measured.width.toFloat(), measured.height.toFloat())
        val position = screenPoint(reference, step, size)
        field.tapDiagramPoint(Offset(position.x / size.width, position.y / size.height))
    }

    private fun expectedTerm(index: Int, step: Int): String? {
        val heading = index * 45 + step * 45
        val from = 135 + step * 45
        return correctByRelativeHeading[abs((heading - from + 540) % 360 - 180)]
    }

    private fun screenPoint(reference: Offset, step: Int, size: Size): Offset {
        val scale = min(size.width / 1271f, size.height / 1238f)
        val origin = Offset((size.width - 1271f * scale) / 2f, (size.height - 1238f * scale) / 2f)
        val angle = step * Math.PI / 4
        val pivot = Offset(629.5f, 610.5f)
        val x = reference.x - pivot.x
        val y = reference.y - pivot.y
        val rotated = pivot + Offset((x * cos(angle) - y * sin(angle)).toFloat(), (x * sin(angle) + y * cos(angle)).toFloat())
        return origin + rotated * scale
    }
}
