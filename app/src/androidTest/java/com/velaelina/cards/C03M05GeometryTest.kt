package com.velaelina.cards

import android.content.Context
import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** Actual production route, deterministic persisted v5 order in dedicated QA emulator only. */
class C03M05GeometryTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context get() = rule.activity.applicationContext
    private val prefs get() = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
    // Fixed oracle, not inferred from CourseExercise.mirrored or cazar.
    private val rightToLeft = setOf("02", "04", "06", "07")
    private val below = setOf("01", "02", "05", "07")

    private fun open(id: String, left: Boolean, language: AppLanguage = AppLanguage.ES) {
        // Activity recreation restores the old route. Return HOME before reseeding.
        if (rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", PartsMission.TOP.required + PartsMission.SIDE.required + M03Mission.required + M04Mission.required)
                .putString("app_locale_v1", language.tag).commit())
            val store = GameProgressStore(context, language)
            store.newAttempt(M05Mission)
            val suffix = if (left) "L" else "R"
            val order = (listOf(id) + (1..8).map { "%02d".format(java.util.Locale.ROOT, it) }.filter { it != id })
                .joinToString(",") { "course_change.$it:$suffix" }
            val key = if (language == AppLanguage.ES) "training_order_v4_m05" else "l10n_v1_${language.tag}_training_order_v4_m05"
            check(prefs.edit().putString(key, order).commit())
            check(store.resumeAttempt(M05Mission).current == CoursePrompt(CourseExercise.entries.single { it.id == "course_change.$id" }, left))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m05").performScrollTo().performClick()
    }

    private fun upper(role: String) = rule.onNodeWithTag("m05_upper_$role", useUnmergedTree = true)

    private fun geometry(id: String) {
        val start = upper("start").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val target = upper("target").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val arrowNode = upper("arrow").assertIsDisplayed()
        val arrow = arrowNode.fetchSemanticsNode().boundsInRoot
        val startLabel = upper("start_label").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val targetLabel = upper("target_label").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val rtl = id in rightToLeft
        assertEquals("start/target slots $id", rtl, start.center.x > target.center.x)
        assertEquals("caption order $id", rtl, startLabel.center.x > targetLabel.center.x)
        assertTrue(arrow.center.x > minOf(start.center.x, target.center.x) && arrow.center.x < maxOf(start.center.x, target.center.x))
        // Actual arrow pixels: asymmetric filled head at one end; curve lies
        // on the approved side of its endpoint chord. Colour tolerance fixed.
        val bitmap = arrowNode.captureToImage()
        val pixels = bitmap.toPixelMap()
        val ink = mutableListOf<Pair<Float, Float>>()
        for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
            val p = pixels[x, y].toArgb()
            if (abs(Color.red(p)-226) <= 24 && abs(Color.green(p)-201) <= 24 && abs(Color.blue(p)-255) <= 24)
                ink += (x+.5f)/bitmap.width to (y+.5f)/bitmap.height
        }
        assertTrue("actual arrow visible", ink.isNotEmpty())
        val leftInk = ink.count { it.first < .25f }
        val rightInk = ink.count { it.first > .75f }
        assertTrue("non-symmetric head $id", leftInk != rightInk)
        assertEquals("actual arrowhead direction $id", rtl, leftInk > rightInk)
        val mid = ink.filter { it.first in 0.4f..0.6f }.map { it.second }
        val ends = ink.filter { it.first < .16f || it.first > .84f }.map { it.second }
        assertTrue(mid.isNotEmpty() && ends.isNotEmpty())
        assertEquals("actual curve above/below $id", id in below, mid.average() > ends.average())
    }

    @Test fun mirroredUpperSlotsArrowAndLabels() {
        // Soft collection ensures all four known failing cases are reported.
        val failures = mutableListOf<String>()
        for (id in (1..8).map { "%02d".format(java.util.Locale.ROOT, it) }) {
            open(id, true)
            try { geometry(id) } catch (e: AssertionError) { failures += "$id: ${e.message}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun photoScenariosAndUnchangedControls() {
        val failures = mutableListOf<String>()
        for (id in listOf("02", "06", "03")) for (left in listOf(true, false)) {
            open(id, left)
            try { geometry(id) } catch (e: AssertionError) { failures += "$id/$left: ${e.message}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun allEightTasksAndBothPlacements() {
        for (id in (1..8).map { "%02d".format(java.util.Locale.ROOT, it) }) for (left in listOf(true, false)) {
            open(id, left)
            geometry(id)
            for (index in 0..1) rule.onNodeWithTag("m05_choice_$index").performScrollTo().assertIsDisplayed().assertIsEnabled()
            val store = GameProgressStore(context)
            val before = store.resumeAttempt(M05Mission)
            rule.onNodeWithTag("m05_choice_${if (left) 0 else 1}").performScrollTo().performTouchInput { click() }
            rule.waitUntil(5000) { store.resumeAttempt(M05Mission).revision == before.revision+1 }
            assertEquals(1, store.load(M05Mission).stars)
        }
    }
}
