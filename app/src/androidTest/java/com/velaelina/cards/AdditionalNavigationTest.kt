package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.geometry.Offset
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
    private fun catalogue(){rule.onNodeWithTag("home_play").performClick()}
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
        rule.onNodeWithTag("next_mission").performClick()
        assertEquals("VELA MAYOR",word())
        rule.activityRule.scenario.recreate();assertEquals("VELA MAYOR",word())
        rule.onNodeWithText("← Inicio").performClick()
        catalogue();rule.onNodeWithTag("mission_side").performScrollTo().performClick()
        assertEquals("VELA MAYOR",word())
        val p=GameProgressStore(context).load(PartsMission.SIDE)
        assertEquals(2,p.lives);assertEquals(1,p.stars);assertEquals(7,p.permanentStars)
    }
    private fun tapTop(term:String) {
        val (x,y)=when(term) {
            "PROA"->505f to 700f;"POPA"->435f to 1306f;"BABOR"->363f to 1090f;"ESTRIBOR"->648f to 1090f
            "TIMÓN"->505f to 1380f;"FOQUE"->553f to 850f;"VELA MAYOR"->465f to 1040f;else->error(term)
        }
        rule.onNodeWithTag("parts_field").performTouchInput {click(Offset((x-66f)/879f*center.x*2f,(y-589f)/899f*center.y*2f))}
        rule.mainClock.advanceTimeBy(1800);rule.waitForIdle()
    }
    @Test fun N09_bothMasteredLoseTopAndKeepSideAvailable() {
        val side=setOf("parts.side.foque","parts.side.vela_mayor","parts.side.casco","parts.side.orza","parts.side.botavara","parts.side.mastil")
        seed{p->p.putStringSet("training_earned_tasks_v2",top+side).putStringSet("training_attempt_tasks_v2",top)
            .putStringSet("training_attempt_tasks_v2_side",side).putStringSet("training_awarded_tasks_v2",top)}
        catalogue();rule.onNodeWithTag("mission_top").performClick()
        rule.onNodeWithText("Nuevas estrellas: +0").assertExists()
        rule.onNodeWithText("Practicar otra vez").performClick()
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
        val (x,y)=when(previous) {
            "PROA"->505f to 700f;"POPA"->435f to 1306f;"BABOR"->363f to 1090f;"ESTRIBOR"->648f to 1090f
            "TIMÓN"->505f to 1380f;"FOQUE"->553f to 850f;"VELA MAYOR"->465f to 1040f;else->error(previous)
        }
        rule.mainClock.autoAdvance=false
        try {
            rule.onNodeWithTag("parts_field").performTouchInput{click(Offset((x-66f)/879f*center.x*2f,(y-589f)/899f*center.y*2f))}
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
    @Test fun N13_albumRetainsScrollAndHome() {
        seed { p->p.putStringSet("collected_v1",(1..30).map{String.format(java.util.Locale.ROOT,"VELA-%03d",it)}.toSet()) }
        rule.onNodeWithText("Mi colección · 30/30").performScrollTo().performClick()
        val last=rule.onNodeWithTag("card_VELA-030")
        last.performScrollTo().performClick()
        rule.onNodeWithText("Volver a la colección").performClick()
        last.assertIsDisplayed()
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_play").assertExists()
    }
}
