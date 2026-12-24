package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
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
        assertEquals(2,p.lives);assertEquals(0,p.stars);assertTrue(p.transition);assertEquals(7,p.permanentStars)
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
        rule.onNodeWithText("Estrellas de la misión: 7 (+0)").assertExists()
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        tapTop(word())
        repeat(3){tapTop(if(word()=="PROA")"POPA" else "PROA")}
        rule.onNodeWithText("¡Inténtalo de nuevo!").assertExists()
        assertEquals(7,GameProgressStore(context).load(PartsMission.TOP).permanentStars)
        rule.onNodeWithText("← Inicio").performClick()
        catalogue();rule.onNodeWithTag("mission_side").performScrollTo().assertIsEnabled().performClick()
        rule.onNodeWithText("¡MISIÓN CUMPLIDA!").assertExists()
        rule.onNodeWithText("Estrellas de la misión: 6 (+0)").assertExists()
        rule.onNodeWithTag("missions_back").performClick()
        rule.onNodeWithTag("mission_top").assertIsEnabled()
        assertEquals(7,GameProgressStore(context).load().permanentStars)
    }
    @Test fun N04_T06_exitDuringAcceptedFeedback() {
        seed()
        catalogue();rule.onNodeWithTag("mission_top").performClick()
        val previous = word()
        val field = rule.onNodeWithTag("parts_field")
        // Compact may need a scroll to make the answer coordinate visible.
        val point = field.visibleDiagramPoint(partPoint(previous))
        val goHome = requireNotNull(rule.onNodeWithTag("mission_home")
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        val store = GameProgressStore(context)
        val revision = store.resumeAttempt(PartsMission.TOP).revision
        rule.mainClock.autoAdvance = false
        try {
            field.performTouchInput { click(point) }
            rule.mainClock.advanceTimeBy(100)
            assertEquals(revision + 1, store.resumeAttempt(PartsMission.TOP).revision)
            rule.onNodeWithText("¡BRAVO!").assertExists()
            // Invoke the same home action as performClick without an idle wait under the frozen clock.
            rule.runOnUiThread { assertTrue(goHome()) }
            rule.mainClock.advanceTimeBy(100)
        } finally {
            rule.mainClock.autoAdvance = true
        }
        rule.onNodeWithTag("home_play").assertExists()
        catalogue();rule.onNodeWithTag("mission_top").performClick()
        assertNotEquals(previous,word())
        assertEquals(1,GameProgressStore(context).load().stars)
        assertEquals(3,GameProgressStore(context).load().lives)
    }
    @Test fun REL33_01_freshTrainingWorksWithoutCardAssets() {
        seed()
        assertTrue(context.assets.list("cards").orEmpty().isEmpty())
        rule.onNodeWithTag("home_regata").revealOnScreen().assertIsNotEnabled()
        rule.onNodeWithText("Mi colección", substring = true).assertDoesNotExist()
        rule.onNodeWithTag("album_cards").assertDoesNotExist()
        catalogue()
        rule.onNodeWithTag("mission_top").performClick()
        rule.onNodeWithTag("parts_word").assertIsDisplayed()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("parts_word").assertIsDisplayed()
    }

    @Test fun REL33_02_legacyDataCannotOpenRegataOrBlockTraining() {
        val collected = setOf("VELA-001", "obsolete.card")
        val earned = top + "future.task"
        seed { p -> p.putStringSet("training_earned_tasks_v2", earned)
            .putStringSet("collected_v1", collected)
            .putStringSet("discovered_v1", collected)
            .putString("session_v1", "invalid old prototype")
            .putInt("stars_v1", 43).putInt("wins_v1", 4) }
        rule.onNodeWithTag("home_global_score").performScrollTo().assertTextEquals("★ 7/172").assertIsDisplayed()
        rule.onNodeWithTag("home_regata").revealOnScreen().assertIsNotEnabled()
        rule.onNodeWithText("Mi colección", substring = true).assertDoesNotExist()
        catalogue()
        rule.onNodeWithTag("mission_side").performScrollTo().assertIsEnabled().performClick()
        rule.onNodeWithTag("parts_word").assertIsDisplayed()
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_play").assertExists()
        val p = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
        assertEquals(earned, p.getStringSet("training_earned_tasks_v2", null))
        assertEquals(collected, p.getStringSet("collected_v1", null))
        assertEquals(collected, p.getStringSet("discovered_v1", null))
        assertEquals("invalid old prototype", p.getString("session_v1", null))
        assertEquals(43, p.getInt("stars_v1", 0))
        assertEquals(4, p.getInt("wins_v1", 0))
    }
}
