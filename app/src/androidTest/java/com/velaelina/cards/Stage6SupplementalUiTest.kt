package com.velaelina.cards

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** Test-only supplementary evidence on CI96 production source. No playable Regata. */
class Stage6SupplementalUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context get()=rule.activity.applicationContext
    private val prefs get()=context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
    private fun node(tag:String)=rule.onNodeWithTag(tag)
    @After fun reset() { rule.mainClock.autoAdvance=true; check(AppLanguage.select(context, AppLanguage.ES)) }

    // Existing production UI tags, as used in ReleaseFixLayoutUiTest.
    // Avoid system Back (which can close the Activity if asynchronously dispatched).
    private fun ensureHome() {
        rule.mainClock.autoAdvance=true
        rule.waitForIdle()
        if(rule.onAllNodesWithTag("audio_voice").fetchSemanticsNodes().isNotEmpty()) {
            val current=AppLanguage.restore(context)
            rule.onNodeWithText(current.localizedContext(context).getString(R.string.audio_close)).performClick()
            rule.waitForIdle()
        }
        if(rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty()) {
            node("mission_home").performClick()
            rule.waitForIdle()
        }
        node("home_play").assertExists()
        node("audio_voice").assertDoesNotExist()
    }

    private fun seed(lang:AppLanguage, complete:Boolean=true, omitEarned:Boolean=false) {
        ensureHome()
        rule.runOnIdle {
            val earned=if(omitEarned) MissionRegistry.taskIds - MissionRegistry.taskIds.last() else MissionRegistry.taskIds
            val edit=prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putBoolean("training_locale_namespace_v1",true).putStringSet("training_earned_tasks_v2",earned)
            if(complete) for(l in AppLanguage.entries) for(m in MissionRegistry.missions) {
                val prefix=if(l==AppLanguage.ES) "" else "l10n_v1_${l.tag}_"
                val suffix=if(m.storageKey=="top") "" else "_${m.storageKey}"
                edit.putInt(prefix+"training_score_v5"+suffix,m.required.size)
                edit.putInt(prefix+"training_legacy_score_v5"+suffix,0)
            }
            check(edit.commit())
            check(AppLanguage.select(context,lang))
        }
        rule.activityRule.scenario.recreate()
    }

    private fun capture(name:String,tags:List<String> = emptyList(),gold:Boolean=false) {
        rule.waitForIdle()
        val instrument=InstrumentationRegistry.getInstrumentation()
        val committed=java.util.concurrent.CountDownLatch(1)
        val activity=rule.activity
        instrument.runOnMainSync {
            val decor=activity.window.decorView
            check(decor.isHardwareAccelerated)
            decor.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            decor.postInvalidateOnAnimation()
        }
        assertTrue("No native frame for $name",committed.await(5,java.util.concurrent.TimeUnit.SECONDS))
        instrument.uiAutomation.waitForIdle(300,5000)
        val nodes=tags.mapNotNull { tag ->
            val list=rule.onAllNodesWithTag(tag).fetchSemanticsNodes()
            if(list.size==1) tag to list.single() else null
        }.toMap()
        val bmp=requireNotNull(instrument.uiAutomation.takeScreenshot())
        try {
            C00PixelEvidence.record(activity,name,bmp,nodes)
            if(gold) {
                val n=nodes.getValue("home_regata_block")
                val x=(n.positionInWindow.x+n.size.width*.08f).toInt()
                val y=(n.positionInWindow.y+n.size.height*.50f).toInt()
                assertEquals("Native Gold fill",android.graphics.Color.YELLOW,bmp.getPixel(x,y))
            }
        } finally { bmp.recycle() }
    }

    private fun textFailures(name:String):List<String> {
        val measured=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true).fetchSemanticsNodes()
        val groups=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaGroupFits),useUnmergedTree=true).fetchSemanticsNodes()
        val errors=mutableListOf<String>()
        if(measured.isEmpty()) errors.add("$name: no measured text")
        measured.filter{ !it.config[VelaTextFits] }.forEach{errors.add("$name: text fit false ${it.config}")}
        groups.filter{ !it.config[VelaGroupFits] }.forEach{errors.add("$name: group fit false ${it.config}")}
        return errors
    }
    private fun full(tag:String) {
        val n=node(tag).assertIsDisplayed().fetchSemanticsNode()
        assertTrue("$tag width clipped", abs(n.boundsInRoot.width-n.size.width)<=2)
        assertTrue("$tag height clipped",abs(n.boundsInRoot.height-n.size.height)<=2)
    }
    private fun reveal(tag:String) {
        try { full(tag) } catch(_:AssertionError) {
            node(tag).performScrollTo()
            full(tag)
        }
    }

    /** Test-only route stub: executes existing GameScreen seam in real Activity, no module. */
    private fun attachStub() {
        rule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                key("stage6-test-only-seam") {
                    MaterialTheme(colorScheme=darkColorScheme(primary=VelaPalette.Mint,
                        onPrimary=VelaPalette.Night,secondary=VelaPalette.Mint,
                        background=VelaPalette.Night,surface=VelaPalette.Purple,onSurface=Color.White),
                        typography=VelaTypography) {
                        Surface(Modifier.fillMaxSize(),color=VelaPalette.Night) {
                            GameScreen(regataContent={ back ->
                                Button(onClick=back,modifier=Modifier.testTag("stage6_stub_return")) { Text("TEST ONLY") }
                            })
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test fun maximumHomeAndFutureGuard() {
        for(lang in AppLanguage.entries) {
            seed(lang)
            val snapshot=rule.runOnIdle{prefs.all.toMap()}
            assertEquals(172,GameProgressStore(context,lang).homeScores().global)
            for(l in AppLanguage.entries) {
                assertEquals(43,GameProgressStore(context,l).totalScore())
                node("home_language_"+l.tag).assert(hasText("★ 43/43",substring=false))
            }
            node("home_global_score").performScrollTo().assertTextEquals("★ 172/172")
            node("home_regata").performScrollTo().assertIsNotEnabled()
            node("audio_settings").assertContentDescriptionEquals(lang.localizedContext(context).getString(R.string.audio_settings))
            assertEquals(snapshot,rule.runOnIdle{prefs.all.toMap()})
            capture("s6-${lang.tag}-max-locked",listOf("home_regata_block","home_regata","home_global_score"))
            attachStub()
            node("home_regata_block").performScrollTo().assertIsEnabled().assertHasClickAction()
            full("home_regata_block")
            capture("s6-${lang.tag}-max-gold",listOf("home_regata_block"),gold=true)
            node("home_regata_block").performClick()
            node("stage6_stub_return").assertIsDisplayed().performClick()
            node("home_regata_block").performScrollTo().assertIsEnabled().assertHasClickAction()
            seed(lang,omitEarned=true)
            attachStub()
            node("home_global_score").performScrollTo().assertTextEquals("★ 172/172")
            node("home_regata").performScrollTo().assertIsNotEnabled()
            node("stage6_stub_return").assertDoesNotExist()
            capture("s6-${lang.tag}-missing-id-locked",listOf("home_regata_block","home_regata","home_global_score"))
        }
    }

    /** Native terminal states use real persisted engine outcomes as test fixtures, not credited journeys. */
    @Test fun terminalStates() {
        val errors=mutableListOf<String>()
        for(lang in AppLanguage.entries) for(win in listOf(true,false)) {
            val name="s6-${lang.tag}-"+if(win)"win" else "loss"
            seed(lang,complete=false)
            rule.runOnIdle {
                val store=GameProgressStore(context,lang)
                val mission=PartsMission.TOP
                var state=store.newAttempt(mission)
                repeat(if(win)mission.required.size else GameRules.INITIAL_HEARTS) {
                    val next=state.answer(win,.5f,.5f)
                    state=requireNotNull(store.commitAnswer(state,next,mission)).advance()
                }
                check(state.done && state.won==win)
                check(store.load(mission).outcome==if(win)AttemptOutcome.WIN else AttemptOutcome.LOSS)
            }
            rule.activityRule.scenario.recreate()
            node("home_play").performScrollTo().performClick()
            node("mission_top").performScrollTo().performClick()
            node("terminal_missions").assertExists()
            if(win) node("next_mission").assertExists() else node("next_mission").assertDoesNotExist()
            errors.addAll(textFailures(name))
            try { reveal("terminal_missions") } catch(e:AssertionError){errors.add("$name: ${e.message}")}
            capture(name,listOf("terminal_missions","next_mission","mission_header"))
        }
        assertTrue(errors.joinToString("\n"),errors.isEmpty())
    }

    /** Stress 2.0 is separately reported. No lowered floor, no skipping failures. */
    @Test fun extremeFont() {
        assertTrue("Actual configuration fontScale",abs(rule.activity.resources.configuration.fontScale-2f)<.01)
        val errors=mutableListOf<String>()
        val tags=linkedMapOf("top" to "parts_field","side" to "parts_field","courses" to "m03_field",
            "m04" to "m04_steering_field","m05" to "m05_choice_0","m06" to "m06_play","m07" to "m07_field")
        fun check(name:String,body:()->Unit) {
            try { body() } catch(e:AssertionError) { errors.add("$name: ${e.message}") }
            catch(e:Exception) { errors.add("$name: ${e.message}") }
            errors.addAll(textFailures(name))
            android.util.Log.i("VelaStage6","$name errorsSoFar=${errors.size}")
        }
        for(lang in AppLanguage.entries) {
            val pre="s6-${lang.tag}-stress-"
            seed(lang)
            check(pre+"home") {
                node("home_regata").performScrollTo().assertIsNotEnabled()
                reveal("home_global_score")
                node("home_global_score").assertTextEquals("★ 172/172")
            }
            capture(pre+"home",listOf("home_play","audio_settings","home_regata_block"))
            check(pre+"settings") {
                node("audio_settings").performScrollTo().performClick()
                reveal("audio_voice");reveal("audio_effects")
            }
            capture(pre+"settings")
            for((key,tag) in tags) {
                seed(lang,complete=false)
                check(pre+key) {
                    node("home_play").performScrollTo().performClick()
                    node("mission_"+key).performScrollTo().performClick()
                    node("mission_header").assertExists()
                    node(tag).assertExists()
                    reveal(tag)
                    if(key=="m06") {
                        for(crossing in WindCrossing.entries) {
                            val ch="m06_choice_"+crossing.name.lowercase()
                            node(ch).assertExists()
                            reveal(ch)
                        }
                    }
                    if(key=="m07") for(setting in SailSetting.entries) {
                        val ch="m07_choice_"+setting.name.lowercase()
                        if(rule.onAllNodesWithTag(ch).fetchSemanticsNodes().isNotEmpty()) reveal(ch)
                    }
                }
                capture(pre+key,listOf("mission_header",tag))
                if(key=="m06" && rule.onAllNodesWithTag("m06_play").fetchSemanticsNodes().isNotEmpty()) {
                    rule.mainClock.autoAdvance=false
                    try {
                        check(pre+"m06-stop"){
                            node("m06_play").performClick()
                            rule.mainClock.advanceTimeBy(300)
                            node("m06_play").assertTextEquals(lang.localizedContext(context).getString(R.string.m06_stop))
                        }
                        capture(pre+"m06-stop",listOf("m06_play"))
                        check(pre+"m06-replay"){
                            node("m06_play").performClick()
                            rule.mainClock.advanceTimeBy(300)
                            node("m06_play").assertTextEquals(lang.localizedContext(context).getString(R.string.m06_replay))
                        }
                        capture(pre+"m06-replay",listOf("m06_play"))
                    } finally {rule.mainClock.autoAdvance=true}
                }
            }
        }
        errors.forEach{android.util.Log.e("VelaStage6",it)}
        assertTrue("Extreme font stress failures:\n"+errors.joinToString("\n"),errors.isEmpty())
    }
}
