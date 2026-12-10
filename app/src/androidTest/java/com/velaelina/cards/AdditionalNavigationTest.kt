package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AdditionalNavigationTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val context get()=rule.activity.applicationContext
    private val top=setOf("parts.proa","parts.popa","parts.babor","parts.estribor","parts.timon","parts.foque","parts.vela_mayor")
    private fun seed(prepare:(android.content.SharedPreferences.Editor)->Unit={}) {
        rule.runOnIdle {
            val p=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
            p.edit().clear().putBoolean("training_migrated_v2",true).also(prepare).commit()
        }
        rule.activityRule.scenario.recreate();rule.waitForIdle()
    }
    private fun catalogue(){rule.onNodeWithTag("home_play").revealOnScreen().performClick()}
    private fun back(){rule.runOnIdle{rule.activity.onBackPressedDispatcher.onBackPressed()};rule.waitForIdle()}
    private fun word()=rule.onNodeWithTag("parts_word").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text

    @Test fun N05_N06_N11_T02_T03_explicitRestartAndBack() {
        seed { p->p.putInt("training_lives_v2",2).putStringSet("training_attempt_tasks_v2",setOf("parts.proa"))
            .putString("parts_order_v1","PROA,POPA,BABOR,ESTRIBOR,TIMON,FOQUE,VELA_MAYOR") }
        catalogue()
        rule.onNodeWithTag("mission_top").performClick()
        assertEquals("POPA",word())
        rule.activityRule.scenario.recreate()
        assertEquals("POPA",word())
        back()
        rule.onNodeWithTag("restart_top").performScrollTo().performClick()
        rule.onNodeWithText("Cancelar").performClick()
        rule.onNodeWithTag("mission_top").performClick()
        assertEquals("POPA",word())
        assertEquals(2,GameProgressStore(context).load(PartsMission.TOP).lives)
        rule.onNodeWithTag("missions_back").performClick()
        rule.onNodeWithTag("restart_top").performScrollTo().performClick()
        rule.onNodeWithTag("confirm_restart").performClick()
        rule.onNodeWithTag("parts_word").assertExists()
        val p=GameProgressStore(context).load(PartsMission.TOP)
        assertEquals(3,p.lives);assertEquals(0,p.stars);assertEquals(0,p.permanentStars)
        back();rule.onNodeWithTag("mission_top").assertExists()
        back();rule.onNodeWithTag("home_play").assertExists()
    }
    @Test fun N08_N11_N12_nextKeepsExistingSideAttempt() {
        seed { p->p.putStringSet("training_earned_tasks_v2",top).putStringSet("training_attempt_tasks_v2",top)
            .putInt("training_lives_v2_side",2).putStringSet("training_attempt_tasks_v2_side",setOf("parts.side.foque"))
            .putString("parts_order_v1_side","FOQUE,VELA_MAYOR,CASCO,ORZA,BOTAVARA,MASTIL") }
        catalogue();rule.onNodeWithTag("mission_top").performClick()
        rule.onNodeWithTag("next_mission").revealOnScreen().performClick()
        assertEquals("VELA MAYOR",word())
        rule.activityRule.scenario.recreate();assertEquals("VELA MAYOR",word())
        rule.onNodeWithText("← Inicio").performClick()
        catalogue();rule.onNodeWithTag("mission_side").performScrollTo().performClick()
        assertEquals("VELA MAYOR",word())
        val p=GameProgressStore(context).load(PartsMission.SIDE)
        assertEquals(2,p.lives);assertEquals(1,p.stars);assertEquals(7,p.permanentStars)
    }
    private fun tapTop(term:String) {
        rule.onNodeWithTag("parts_field").tapDiagramPoint(partPoint(term))
        rule.mainClock.advanceTimeBy(1800);rule.waitForIdle()
    }
    @Test fun N09_bothMasteredLoseTopAndKeepSideAvailable() {
        val side=setOf("parts.side.foque","parts.side.vela_mayor","parts.side.casco","parts.side.orza","parts.side.botavara","parts.side.mastil")
        seed{p->p.putStringSet("training_earned_tasks_v2",top+side).putStringSet("training_attempt_tasks_v2",top)
            .putStringSet("training_attempt_tasks_v2_side",side).putStringSet("training_awarded_tasks_v2",top)}
        catalogue();rule.onNodeWithTag("mission_top").performClick()
        rule.onNodeWithText("Nuevas estrellas: +0").assertExists()
        rule.onNodeWithText("Practicar otra vez").revealOnScreen().performClick()
        tapTop(word())
        repeat(3){tapTop(if(word()=="PROA")"POPA" else "PROA")}
        rule.onNodeWithText("¡Inténtalo de nuevo!").assertExists()
        assertEquals(13,GameProgressStore(context).load(PartsMission.TOP).permanentStars)
        rule.onNodeWithText("← Inicio").performClick()
        catalogue();rule.onNodeWithTag("mission_side").performScrollTo().assertIsEnabled().performClick()
        rule.onNodeWithText("¡MISIÓN CUMPLIDA!").assertExists()
        rule.onNodeWithText("Nuevas estrellas: +0").assertExists()
        rule.onNodeWithTag("missions_back").performClick()
        rule.onNodeWithTag("mission_top").assertIsEnabled()
        assertEquals(13,GameProgressStore(context).load().permanentStars)
    }
    @Test fun N04_T06_exitDuringAcceptedFeedback() {
        seed()
        catalogue();rule.onNodeWithTag("mission_top").performClick()
        val previous=word()
        rule.mainClock.autoAdvance=false
        try {
            rule.onNodeWithTag("parts_field").tapDiagramPoint(partPoint(previous))
            rule.mainClock.advanceTimeBy(100)
            rule.onNodeWithText("← Inicio").performClick()
            rule.mainClock.advanceTimeBy(100)
        }finally{rule.mainClock.autoAdvance=true}
        rule.onNodeWithTag("home_play").assertExists()
        catalogue();rule.onNodeWithTag("mission_top").performClick()
        assertNotEquals(previous,word())
        assertEquals(1,GameProgressStore(context).load().stars)
        assertEquals(3,GameProgressStore(context).load().lives)
    }
    // Observe the actual semantics tree; never scroll after recreation to repair the assertion.
    private fun albumEvidence(stage: String): String {
        val album = rule.onAllNodesWithTag("album_cards").fetchSemanticsNodes()
        val axis = album.singleOrNull()?.config?.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        val position = axis?.let { "${it.value()}/${it.maxValue()}" } ?: "absent"
        val visible = rule.onAllNodes(SemanticsMatcher("card tag") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("card_") == true
        }).fetchSemanticsNodes().joinToString { node ->
            "${node.config.getOrNull(SemanticsProperties.TestTag)}@${node.boundsInRoot}"
        }
        val home = rule.onAllNodesWithTag("home_play").fetchSemanticsNodes().size
        return "N13 $stage albumNodes=${album.size} homeNodes=$home scroll=$position cards=[$visible]"
    }

    private fun assertAlbumRestored(cardTag: String, before: String) {
        rule.waitForIdle()
        val after = albumEvidence("after recreate")
        println(before)
        println(after)
        try {
            rule.onNodeWithTag("album_cards").assertIsDisplayed()
            rule.onNodeWithTag(cardTag).assertIsDisplayed().assertIsNotEnabled()
        } catch (failure: AssertionError) {
            throw AssertionError("$before\n$after\n${rule.onRoot().printToString()}", failure)
        }
    }

    @Test fun N13_albumRetainsScrollAndHome() {
        seed()
        rule.onNodeWithText("Mi colección · 0/30").revealOnScreen().performClick()
        val last=rule.onNodeWithTag("card_VELA-030")
        rule.onNodeWithTag("album_cards").performScrollToNode(hasTestTag("card_VELA-030"))
        last.assertIsDisplayed().assertIsNotEnabled()
        val before = albumEvidence("before recreate")
        rule.activityRule.scenario.recreate()
        assertAlbumRestored("card_VELA-030", before)
        last.assertIsDisplayed().assertIsNotEnabled()
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_play").assertExists()
    }

    @Test fun N13_R02_middleCardRetainsPosition() {
        seed()
        rule.onNodeWithText("Mi colección · 0/30").revealOnScreen().performClick()
        val tag = "card_VELA-015"
        rule.onNodeWithTag("album_cards").performScrollToNode(hasTestTag(tag))
        val card = rule.onNodeWithTag(tag)
        card.assertIsDisplayed().assertIsNotEnabled()
        val topBefore = card.fetchSemanticsNode().boundsInRoot.top
        val before = albumEvidence("middle before recreate")
        rule.activityRule.scenario.recreate()
        assertAlbumRestored(tag, before)
        val topAfter = card.fetchSemanticsNode().boundsInRoot.top
        assertEquals("Visible card position changed", topBefore, topAfter, 1f)
    }

    @Test fun N13_R04_homeRemainsReachableAfterRecreate() {
        seed()
        rule.onNodeWithText("Mi colección · 0/30").revealOnScreen().performClick()
        rule.onNodeWithTag("album_cards").performScrollToNode(hasTestTag("card_VELA-030"))
        rule.onNodeWithTag("card_VELA-030").assertIsDisplayed()
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.onNodeWithTag("album_cards").assertIsDisplayed()
        rule.onNodeWithText("← Inicio").assertIsDisplayed().performClick()
        rule.onNodeWithTag("home_play").assertExists()
    }

    @Test fun REL29_02_freshCardsAndRegataRemainLocked() {
        seed()
        assertLockedCollectionAndRegata()
    }

    @Test fun REL29_02_legacyCardsRemainLockedAndHistoryIsPreserved() {
        val collected = setOf("VELA-001", "VELA-030", "obsolete.card")
        val discovered = collected + "VELA-015"
        seed { editor ->
            editor.putStringSet("collected_v1", collected)
                .putStringSet("discovered_v1", discovered)
                .putInt("wins_v1", 4)
                .putInt("stars_v1", 12)
        }

        assertLockedCollectionAndRegata()
        back()
        rule.onNodeWithTag("home_play").assertExists()

        val preferences = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        assertEquals(collected, preferences.getStringSet("collected_v1", null))
        assertEquals(discovered, preferences.getStringSet("discovered_v1", null))
        assertEquals(4, preferences.getInt("wins_v1", 0))
        assertEquals(12, preferences.getInt("stars_v1", 0))
    }

    private fun assertLockedCollectionAndRegata() {
        rule.onNodeWithTag("home_regata").revealOnScreen()
            .assertTextEquals("Regata · Próximamente").assertIsNotEnabled()
        rule.onNodeWithText("Mi colección · 0/30").revealOnScreen().performClick()
        for (number in 1..30) {
            val id = "VELA-${number.toString().padStart(3, '0')}"
            rule.onNodeWithTag("album_cards").performScrollToNode(hasTestTag("card_$id"))
            rule.onNodeWithTag("card_$id").assertTextEquals("$id · Por descubrir")
                .assertIsNotEnabled()
        }
    }
}
