package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GameJourneyTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun progress() = GameProgressStore(rule.activity.applicationContext).load()
    private fun word(): String =
        rule.onNodeWithTag("parts_word").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text

    private var injectedPoint = Offset.Zero

    private fun tapPart(word: String) {
        val side = GameProgressStore(rule.activity.applicationContext).activeMission() == PartsMission.SIDE
        injectedPoint = rule.onNodeWithTag("parts_field").tapDiagramPoint(partPoint(word, side))
        rule.waitForIdle()
    }

    @Test fun G04_popaAfterThreeAcceptedAnswersRetainsAllHearts() {
        val prefs = rule.activity.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        // Restore the exact progress and pending order from CI #18 just before POPA.
        rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2", true)
                .putInt("training_lives_v2", 3)
                .putStringSet("training_attempt_tasks_v2", setOf("parts.vela_mayor", "parts.timon", "parts.foque"))
                .putInt("training_schema", 4)
                .putString("training_attempt_id_v4", "popa-regression")
                .putInt("training_revision_v4", 3)
                .putInt("training_cursor_v4", 3)
                .putString("training_order_v4", "VELA_MAYOR,TIMON,FOQUE,POPA,PROA,ESTRIBOR,BABOR")
                .commit())
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_top").performClick()
        assertEquals("POPA", word())
        tapPart("POPA")
        rule.mainClock.advanceTimeBy(800)
        assertEquals(3, progress().lives)
        assertEquals(0, progress().stars)
        assertTrue(progress().transition)
        assertEquals(0, progress().permanentStars)
        assertEquals(4, prefs.getInt("training_revision_v4", -1))
        assertEquals("PROA", word())
    }
    private fun diagnosticState(): String {
        val prefs = rule.activity.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        val keys = listOf("training_attempt_id_v4", "training_order_v4", "training_revision_v4",
            "training_cursor_v4", "training_lives_v2", "training_attempt_tasks_v2", "training_earned_tasks_v2")
        val snapshot = prefs.all
        return keys.joinToString { key -> "$key=${snapshot[key]}" }
    }

    private fun completeRound(count:Int=7): List<String> {
        val order=mutableListOf<String>()
        repeat(count) { i ->
            val term=word()
            order += term
            rule.mainClock.autoAdvance=false
            val before = diagnosticState()
            val field = rule.onNodeWithTag("parts_field")
            val bounds = field.fetchSemanticsNode().boundsInRoot
            val startTime = rule.mainClock.currentTime
            tapPart(term)
            val afterTap = diagnosticState()
            rule.mainClock.advanceTimeBy(100)
            when {
                i==count-1 -> rule.onNodeWithTag("reaction_complete").assertExists()
                (i+1)%3==0 -> {
                    rule.onNodeWithTag("reaction_streak").assertExists()
                    rule.onNodeWithText("¡VIENTO EN POPA!").assertExists()
                    rule.onNodeWithContentDescription("Gaviota volando con un pez hacia la derecha").assertExists()
                }
            }
            val feedback = listOf("reaction_streak", "reaction_complete", "reaction_error").filter {
                rule.onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty()
            }
            rule.mainClock.advanceTimeBy(1800)
            rule.mainClock.autoAdvance=true
            try {
                rule.waitUntil(5000) {
                    val nodes=rule.onAllNodesWithTag("parts_word").fetchSemanticsNodes()
                    nodes.isEmpty() || nodes.first().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text != term
                }
            } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
                val tree = rule.onRoot(useUnmergedTree = true).printToString()
                throw AssertionError(
                    "VE-036-DIAG step=$i term=$term order=$order field=$bounds localTap=$injectedPoint clock=$startTime->${rule.mainClock.currentTime} " +
                        "before=[$before] afterTap=[$afterTap] feedback=$feedback final=[${diagnosticState()}] tree=$tree",
                    failure
                )
            }
        }
        rule.onNodeWithText("Jugar otra vez").revealOnScreen()
        rule.onNodeWithText("¡MISIÓN CUMPLIDA!").revealOnScreen()
        rule.onNodeWithContentDescription("Gaviota volando con un pez hacia la izquierda").revealOnScreen()
        return order
    }
    private fun failAttempt() {
        val mission = GameProgressStore(rule.activity.applicationContext).activeMission() as PartsMission
        repeat(progress().lives) {
            val current = word()
            val wrong = mission.parts.first { it.word != current }.word
            tapPart(wrong)
            rule.mainClock.advanceTimeBy(1800)
            rule.waitForIdle()
        }
        rule.onNodeWithText("¡Inténtalo de nuevo!").revealOnScreen()
        assertEquals(0,progress().lives)
    }
    @Test fun mainJourney() {
        rule.runOnIdle {
            rule.activity.getSharedPreferences("vela_progress",Context.MODE_PRIVATE).edit().clear().commit()
        }
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.onNodeWithTag("home_title").assertDoesNotExist()
        rule.onNodeWithTag("home_art").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("home_play").performScrollTo().assertIsDisplayed().assertHasClickAction()
        rule.onNodeWithTag("home_regata").performScrollTo().assertIsNotEnabled()
        val art=rule.onNodeWithTag("home_art").getUnclippedBoundsInRoot()
        val play=rule.onNodeWithTag("home_play").getUnclippedBoundsInRoot()
        val regata=rule.onNodeWithTag("home_regata").getUnclippedBoundsInRoot()
        assertTrue(art.bottom <= play.top)
        assertTrue(play.bottom <= regata.top)
        assertTrue(kotlin.math.abs((play.left+play.right).value/2-(art.left+art.right).value/2)<2f)
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_courses").assertIsNotEnabled()
        rule.onNodeWithTag("mission_top").revealOnScreen().performClick()
        assertEquals(3,progress().lives)
        assertEquals(0,progress().stars)
        val first=word()
        val wrong=listOf("PROA","POPA","BABOR","ESTRIBOR","TIMÓN","FOQUE","VELA MAYOR").first{it!=first}
        tapPart(wrong)
        rule.waitUntil(5000){progress().lives==2}
        rule.mainClock.advanceTimeBy(800)
        rule.mainClock.autoAdvance=false
        tapPart(wrong)
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithTag("reaction_error").assertExists()
        rule.onNodeWithText("¡UPS!").assertExists()
        rule.onNodeWithContentDescription("Tres gaviotas sorprendidas").assertExists()
        rule.mainClock.advanceTimeBy(1800)
        rule.mainClock.autoAdvance=true
        rule.waitUntil(5000){progress().lives==1}
        assertEquals(0,progress().stars)
        // Correct the twice-missed task, then lose the last heart.
        tapPart(word())
        rule.mainClock.advanceTimeBy(800)
        assertEquals(0,progress().stars);assertEquals(0,progress().permanentStars)
        failAttempt()
        assertEquals(0,progress().permanentStars)
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        assertEquals(3,progress().lives);assertEquals(0,progress().stars)
        val a=completeRound()
        assertEquals(7,a.toSet().size)
        assertEquals(7,progress().permanentStars)
        rule.onNodeWithText("Estrellas de la misión: 7 (+7)").revealOnScreen()
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        assertEquals(3,progress().lives);assertEquals(0,progress().stars)
        assertEquals(7,progress().permanentStars)
        val b=completeRound()
        assertNotEquals(a,b)
        assertEquals(7,progress().permanentStars)
        rule.onNodeWithText("Estrellas de la misión: 7 (+0)").revealOnScreen()
        // Regression: previously successful mission, then fail a new replay.
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        failAttempt()
        assertEquals(0,progress().permanentStars)
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 0/172").assertIsDisplayed()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_top").revealOnScreen().performClick()
        rule.onNodeWithText("¡Inténtalo de nuevo!").revealOnScreen()
        assertEquals(0,progress().stars)
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        // Activity recreation restores the existing mission route.
        rule.onNodeWithText("¡Inténtalo de nuevo!").revealOnScreen()
        assertEquals(0,progress().stars);assertEquals(0,progress().permanentStars)
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        assertEquals(3,progress().lives);assertEquals(0,progress().stars)
        assertEquals(0,progress().permanentStars)
        // The original journey above already tested retry, failure, replay and restart.
        completeRound()
        rule.onNodeWithTag("next_mission").revealOnScreen().performClick()
        rule.onNodeWithContentDescription("Esquema de un barco visto de lado").revealOnScreen()
        assertEquals(PartsMission.SIDE,GameProgressStore(rule.activity.applicationContext).activeMission())
        assertEquals(3,progress().lives);assertEquals(0,progress().stars);assertEquals(7,progress().permanentStars)
        val firstSide=word()
        tapPart(firstSide);rule.mainClock.advanceTimeBy(800)
        assertEquals(1,progress().stars);assertEquals(7,progress().permanentStars)
        rule.onNodeWithText("← Inicio").performClick()
        rule.activityRule.scenario.recreate();rule.waitForIdle()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_side").revealOnScreen().performClick()
        assertEquals(1,progress().stars);assertNotEquals(firstSide,word())
        // Complete the remaining five tasks, preserving the first provisional star.
        repeat(5) { tapPart(word());rule.mainClock.advanceTimeBy(1800);rule.waitForIdle() }
        rule.onNodeWithText("¡MISIÓN CUMPLIDA!").revealOnScreen()
        rule.onNodeWithText("Estrellas de la misión: 6 (+6)").revealOnScreen()
        assertEquals(13,progress().permanentStars)
        rule.onNodeWithTag("next_mission").assertIsEnabled()
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        completeRound(6)
        assertEquals(13,progress().permanentStars)
        rule.onNodeWithText("Estrellas de la misión: 6 (+0)").revealOnScreen()
        // Fail a side replay after gaining a provisional star; retain the completion proof and reduce the current score.
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        tapPart(word());rule.mainClock.advanceTimeBy(800)
        assertEquals(1,progress().stars)
        failAttempt()
        assertEquals(8,progress().permanentStars)
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 8/172").assertIsDisplayed()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_courses").performScrollTo().assertIsEnabled()
        rule.onNodeWithTag("mission_side").performScrollTo().performClick()
        rule.onNodeWithText("Estrellas de la misión: 1 (-5)").revealOnScreen().assertIsDisplayed()
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        assertEquals(3,progress().lives);assertEquals(0,progress().stars)
        assertEquals(8,progress().permanentStars)
    }
}
