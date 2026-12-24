package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** Decision 049: actual MainActivity screens; no alternate layout or engine. */
class ReleaseFixLayoutUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context get() = rule.activity.applicationContext
    @After fun reset() {
        rule.mainClock.autoAdvance = true
        check(AppLanguage.select(context, AppLanguage.ES))
    }
    private fun seed(language: AppLanguage) {
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2", MissionRegistry.taskIds).commit())
            check(AppLanguage.select(context,language))
        }
        rule.activityRule.scenario.recreate()
    }
    private fun node(tag:String) = rule.onNodeWithTag(tag)
    private fun displayed(tag:String): SemanticsNode {
        val n=node(tag).assertIsDisplayed().fetchSemanticsNode()
        assertTrue("$tag clipped horizontally: "+n.boundsInRoot, abs(n.boundsInRoot.width-n.size.width)<=2)
        assertTrue("$tag clipped vertically: "+n.boundsInRoot, abs(n.boundsInRoot.height-n.size.height)<=2)
        return n
    }
    private val layoutFailures = mutableListOf<String>()
    private fun textFits(lang: AppLanguage, screen: String, expectParts: Boolean = false, expectGroup: Boolean = true) {
        val measured=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true).fetchSemanticsNodes()
        if (measured.isEmpty()) layoutFailures.add("${lang.tag}/$screen: no measured text")
        val scales=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextScale),useUnmergedTree=true).fetchSemanticsNodes()
        val requested=rule.activity.resources.configuration.fontScale
        // Independent expected value: physical Android config remains unchanged;
        // the approved geometry envelope may use at most 1.3.
        val expectedScale=minOf(requested,1.3f)
        if(scales.isEmpty()) layoutFailures.add("${lang.tag}/$screen: no D050 font evidence")
        scales.filter { abs(it.config[VelaTextScale]-expectedScale)>.01f }.forEach {
            layoutFailures.add("${lang.tag}/$screen: incorrect effective scale "+it.config[VelaTextScale]+" for "+requested)
        }
        val groups=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaGroupFits),useUnmergedTree=true).fetchSemanticsNodes()
        if(expectGroup && groups.isEmpty()) layoutFailures.add("${lang.tag}/$screen: missing adaptive layout contract")
        groups.filter { !it.config[VelaGroupFits] }.forEach {
            val message="${lang.tag}/$screen: adaptive group cannot fit all approved labels: "+it.config
            layoutFailures.add(message)
            android.util.Log.e("VelaD049Layout",message)
        }
        measured.filter { !it.config[VelaTextFits] }.forEach {
            val message="${lang.tag}/$screen: Text overflow or broken word: "+it.config
            layoutFailures.add(message)
            android.util.Log.e("VelaD049Layout",message)
        }
        if(expectParts) {
            val approved=lang.localizedContext(context).getString(R.string.parts_instruction)
            val actual=measured.filter { it.config.contains(SemanticsProperties.Text) }
                .flatMap { it.config[SemanticsProperties.Text] }.map { it.text }
            if(actual.none { it.replace('\n',' ')==approved }) {
                val message="${lang.tag}/$screen: complete approved instruction absent; actual=$actual"
                layoutFailures.add(message)
                android.util.Log.e("VelaD049Layout",message)
            }
        }
        android.util.Log.i("VelaD049Layout","checked locale=${lang.tag} screen=$screen nodes=${measured.size} errorsSoFar=${layoutFailures.size}")
    }
    private fun capture(lang:AppLanguage, state:String, nodes:Map<String,SemanticsNode> = emptyMap()) {
        rule.waitForIdle()
        val instrument=InstrumentationRegistry.getInstrumentation()
        // Compose semantics may already describe the next screen while SurfaceFlinger
        // still displays the old screen. Request a real frame after the assertions
        // and wait for its submission, then for native accessibility-idle (C00).
        // Both waits are bounded and failure is fatal; do not advance the game clock.
        val committed=java.util.concurrent.CountDownLatch(1)
        val activity=rule.activity
        instrument.runOnMainSync {
            val decor=activity.window.decorView
            check(decor.isHardwareAccelerated) { "Native capture requires hardware rendering" }
            decor.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            decor.postInvalidateOnAnimation()
        }
        assertTrue("No native frame submitted for $state",
            committed.await(5,java.util.concurrent.TimeUnit.SECONDS))
        val automation=instrument.uiAutomation
        automation.waitForIdle(300,5000)
        val bmp=requireNotNull(automation.takeScreenshot())
        try { C00PixelEvidence.record(activity,"rf-${lang.tag}-$state",bmp,nodes) } finally { bmp.recycle() }
    }
    private fun open(key:String) {
        node("home_play").performScrollTo().performClick()
        node("mission_$key").performScrollTo().assertIsEnabled().performClick()
        node("mission_header").assertExists()
    }
    @Test fun primaryMatrix() {
        assertEquals(7,MissionRegistry.missions.size)
        assertEquals(43,MissionRegistry.taskIds.size)
        assertEquals(listOf(7,6,8,4,8,4,6),MissionRegistry.missions.map { it.required.size })
        val tags=mapOf("top" to "parts_field","side" to "parts_field","courses" to "m03_field",
            "m04" to "m04_steering_field","m05" to "m05_choice_0","m06" to "m06_trajectory_field","m07" to "m07_field")
        val labels=mapOf(AppLanguage.ES to listOf("Ver maniobra","Detener maniobra","Repetir maniobra"),
            AppLanguage.EN to listOf("Watch manoeuvre","Stop manoeuvre","Replay manoeuvre"),
            AppLanguage.FR to listOf("Voir la manœuvre","Arrêter la manœuvre","Revoir la manœuvre"),
            AppLanguage.RU to listOf("Смотреть манёвр","Остановить манёвр","Повторить манёвр"))
        for(lang in AppLanguage.entries) {
            seed(lang)
            node("home_play").performScrollTo()
            textFits(lang,"home")
            capture(lang,"home")
            node("home_regata").performScrollTo().assertIsNotEnabled()
            val block=node("home_regata_block").fetchSemanticsNode()
            val play=node("home_play").fetchSemanticsNode()
            val audio=node("audio_settings").fetchSemanticsNode()
            assertEquals(play.size.width,block.size.width)
            assertEquals(play.size.width,audio.size.width)
            assertTrue(play.positionInRoot.y<audio.positionInRoot.y && audio.positionInRoot.y<block.positionInRoot.y)
            textFits(lang,"home-regata")
            capture(lang,"home-regata",mapOf("play" to play,"settings" to audio,"regata" to block))
            node("audio_settings").performScrollTo().performClick()
            val voice=displayed("audio_voice"); val effects=displayed("audio_effects")
            val local=lang.localizedContext(context)
            rule.onNodeWithText(local.getString(R.string.audio_voice)).assertIsDisplayed()
            rule.onNodeWithText(local.getString(R.string.audio_effects)).assertIsDisplayed()
            textFits(lang,"settings",expectGroup=false)
            capture(lang,"settings",mapOf("voice" to voice,"effects" to effects))
            rule.onNodeWithText(lang.localizedContext(context).getString(R.string.audio_close)).performClick()
            node("home_play").performScrollTo().performClick()
            node("mission_top").assertExists()
            textFits(lang,"catalogue")
            capture(lang,"catalogue")
            node("mission_top").performScrollTo().performClick()
            for((key,tag) in tags) {
                if(key!="top") open(key)
                node("mission_header").assertExists()
                node(tag).assertExists()
                textFits(lang,key,expectParts=key=="top"||key=="side")
                val nodes=linkedMapOf("header" to node("mission_header").fetchSemanticsNode(),"field" to node(tag).fetchSemanticsNode())
                if (key=="m06") {
                    val upper=displayed("m06_play")
                    val choices=WindCrossing.entries.map { crossing ->
                        val tagChoice="m06_choice_"+crossing.name.lowercase()
                        // D040: preserve the entire approved single-word answer at every font.
                        node(tagChoice).assertTextEquals(lang.localizedContext(context).getString(crossing.labelRes))
                        displayed(tagChoice)
                    }
                    assertEquals(choices[0].size.width,choices[1].size.width)
                    assertEquals(choices[0].size.height,choices[1].size.height)
                    val left=choices.minBy{it.positionInRoot.x}; val right=choices.maxBy{it.positionInRoot.x}
                    assertTrue(abs(upper.positionInRoot.x-left.positionInRoot.x)<=2)
                    assertTrue(abs(upper.positionInRoot.x+upper.size.width-right.positionInRoot.x-right.size.width)<=2)
                    displayed("m06_trajectory_field")
                    nodes["play"]=upper; nodes["left"]=left; nodes["right"]=right
                    val expected=labels.getValue(lang)
                    val mission=MissionRegistry.find("m06") as M06Mission
                    val store=GameProgressStore(context,lang)
                    val before=store.resumeAttempt(mission)
                    node("m06_play").assertTextEquals(expected[0])
                    capture(lang,"m06",nodes)
                    rule.mainClock.autoAdvance=false
                    try {
                        node("m06_play").performClick()
                        rule.mainClock.advanceTimeBy(300)
                        node("m06_play").assertTextEquals(expected[1])
                        WindCrossing.entries.forEach{node("m06_choice_"+it.name.lowercase()).assertIsNotEnabled()}
                        textFits(lang,"m06-stop")
                        capture(lang,"m06-stop")
                        node("m06_play").performClick()
                        rule.mainClock.advanceTimeBy(300)
                        node("m06_play").assertTextEquals(expected[2])
                        val after=store.resumeAttempt(mission)
                        assertEquals(before.attemptId,after.attemptId)
                        assertEquals(before.revision,after.revision)
                        assertEquals(before.index,after.index)
                        assertEquals(before.lives,after.lives)
                        assertEquals(before.progress.stars,after.progress.stars)
                        assertFalse(after.m06!!.viewing)
                        assertFalse(after.m06!!.observed)
                        WindCrossing.entries.forEach{node("m06_choice_"+it.name.lowercase()).assertIsNotEnabled()}
                        textFits(lang,"m06-replay")
                        capture(lang,"m06-replay")
                    } finally {rule.mainClock.autoAdvance=true}
                } else {
                    if(key=="m07") {
                        val buttons=SailSetting.entries.mapNotNull{
                            val choice="m07_choice_"+it.name.lowercase()
                            if(rule.onAllNodesWithTag(choice).fetchSemanticsNodes().isNotEmpty()) displayed(choice) else null
                        }
                        assertEquals(2,buttons.size)
                        assertEquals(buttons[0].size.width,buttons[1].size.width)
                        assertEquals(buttons[0].size.height,buttons[1].size.height)
                        displayed("m07_field")
                        nodes["choice-0"]=buttons[0];nodes["choice-1"]=buttons[1]
                    }
                    val name=when(key){"top"->"m01";"side"->"m02";"courses"->"m03";else->key}
                    capture(lang,name,nodes)
                }
                node("mission_home").performClick()
            }
        }
        assertTrue("D049 layout failures:\n"+layoutFailures.joinToString("\n"),layoutFailures.isEmpty())
    }
}
