package com.velaelina.cards

import android.content.Context
import android.graphics.BitmapFactory
import java.security.MessageDigest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

class C02CatalogueTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun sevenApprovedIconsAndOnlyButtonsNavigate() {
        rule.runOnIdle {
            val context=rule.activity.applicationContext
            check(context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true).commit())
            check(AppLanguage.select(context,AppLanguage.ES))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        val ids=listOf("top","side","courses","m04","m05","m06","m07")
        ids.forEachIndexed { index,id ->
            val node=rule.onNodeWithTag("c02_icon_"+id,useUnmergedTree=true).performScrollTo()
            node.assertIsDisplayed().assertHasNoClickAction()
            val b=node.getUnclippedBoundsInRoot()
            assertTrue(abs((b.right-b.left).value-80f)<.6f)
            assertTrue(abs((b.bottom-b.top).value-80f)<.6f)
            rule.onNodeWithTag("c02_number_"+id,useUnmergedTree=true).assertTextEquals("0"+(index+1))
            rule.onNodeWithTag("mission_"+id).performScrollTo().assertHasClickAction()
        }
        rule.onNodeWithTag("mission_top").performScrollTo().assertIsEnabled()
        rule.onNodeWithTag("mission_side").performScrollTo().assertIsNotEnabled()
    }

    private val context get()=rule.activity.applicationContext
    private val prefs get()=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
    private val ids=listOf("top","side","courses","m04","m05","m06","m07")
    private val maxes=listOf(7,6,8,4,8,4,6)
    @After fun resetLanguage() { check(AppLanguage.select(context,AppLanguage.ES)) }

    private fun seed(language:AppLanguage=AppLanguage.ES,unlocked:Boolean=false,prepare:(android.content.SharedPreferences.Editor)->Unit={}) {
        if(rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        rule.runOnIdle {
            val e=prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putBoolean("training_locale_namespace_v1",true)
                .putStringSet("training_earned_tasks_v2",if(unlocked)MissionRegistry.taskIds else emptySet())
            for(id in ids) e.putInt("training_legacy_score_v5"+if(id=="top")"" else "_"+id,0)
            prepare(e);check(e.commit());check(AppLanguage.select(context,language))
        }
        rule.activityRule.scenario.recreate()
    }

    private fun catalogue()=rule.onNodeWithTag("home_play").performScrollTo().performClick()
    private fun action(id:String)=rule.onNodeWithTag("mission_"+id).performScrollTo()

    @Test fun allRoutesAndLockedPrerequisitesAcrossLocales() {
        seed()
        catalogue()
        val before=prefs.all.toMap()
        for(id in ids.drop(1)) {
            action(id).assertIsNotEnabled()
            assertFalse(GameProgressStore(context).select(requireNotNull(MissionRegistry.find(id))))
        }
        assertEquals(before,prefs.all)
        for(language in AppLanguage.entries) {
            seed(language,true)
            val store=GameProgressStore(context,language)
            catalogue()
            assertEquals(0,store.totalScore())
            for((i,id) in ids.withIndex()) {
                val m=requireNotNull(MissionRegistry.find(id))
                assertEquals(maxes[i],m.required.size)
                action(id).assertIsEnabled().performClick()
                rule.onNodeWithTag("mission_header").assertIsDisplayed()
                assertEquals(id,store.activeMission().storageKey)
                assertEquals(3,store.load(m).lives)
                assertEquals(0,store.load(m).stars)
                rule.onNodeWithTag("mission_home").performClick()
                catalogue()
            }
            rule.onNodeWithTag("mission_home").performClick()
        }
    }

    private fun <Q:Any> respond(store:GameProgressStore,mission:TrainingMission<Q>,answers:List<Boolean>) {
        var current=store.newAttempt(mission)
        for(correct in answers) {
            val next=current.answer(correct,.5f,.5f)
            assertNotEquals(current.revision,next.revision)
            current=requireNotNull(store.commitAnswer(current,next,mission)).advance()
        }
    }

    @Test fun activeWonLostMasteredAndLegacyStates() {
        seed(unlocked=true){e->e.putInt("training_score_v5_courses",8)
            .putInt("training_best_stars_v5_courses",8).putLong("training_best_seconds_v5_courses",12L)}
        val store=GameProgressStore(context)
        rule.runOnIdle {
            respond(store,PartsMission.TOP,List(7){true})
            respond(store,PartsMission.SIDE,List(3){false})
            respond(store,M03Mission,List(3){true})
        }
        catalogue()
        action("top").assertTextEquals("Ver resultado")
        action("side").assertTextEquals("Ver resultado")
        action("courses").assertTextEquals("Continuar")
        rule.onNodeWithTag("restart_courses").performScrollTo().assertIsEnabled()
        assertEquals(8,store.score(M03Mission))
        assertEquals(3,store.load(M03Mission).stars)
        assertTrue(store.masteredInLocale(M03Mission))
        assertEquals(AttemptOutcome.WIN,store.load(PartsMission.TOP).outcome)
        assertEquals(AttemptOutcome.LOSS,store.load(PartsMission.SIDE).outcome)
        action("top").performClick()
        val won=store.resumeAttempt(PartsMission.TOP)
        rule.onNodeWithTag("missions_back").performClick()
        action("top").performClick()
        assertEquals(won.attemptId,store.resumeAttempt(PartsMission.TOP).attemptId)
        assertEquals(won.progress.result,store.load(PartsMission.TOP).result)
        rule.onNodeWithTag("mission_home").performClick()
        // Independent legacy mastery fixture; no fabricated best time.
        seed(unlocked=true){e->e.putInt("training_legacy_score_v5",7)}
        catalogue()
        action("top").assertTextEquals("Jugar")
        assertTrue(GameProgressStore(context).masteredInLocale(PartsMission.TOP))
        assertNull(GameProgressStore(context).load(PartsMission.TOP).result)
    }

    @Test fun restartCancelAndRecoveryPreserveHistory() {
        seed(unlocked=true){e->e.putInt("training_score_v5_courses",8)
            .putInt("training_best_stars_v5_courses",8).putLong("training_best_seconds_v5_courses",12L)}
        val store=GameProgressStore(context)
        rule.runOnIdle { respond(store,M03Mission,List(3){true}) }
        catalogue()
        val active=store.resumeAttempt(M03Mission)
        val earned=store.earnedTaskIds()
        val snapshot=prefs.all.toMap()
        rule.onNodeWithTag("restart_courses").performScrollTo().performClick()
        val spanish=AppLanguage.ES.localizedContext(context)
        val warning=spanish.getString(R.string.mission_restart_confirm,5)
        val planned=spanish.getString(R.string.layout_mission_restart_confirm,5)
        val warningNode = rule.onNodeWithTag("restart_warning")
        warningNode.assert(hasText(warning) or hasText(planned)).assertIsDisplayed()
        warningNode.assert(SemanticsMatcher.expectValue(VelaTextFits, true))
        rule.onNodeWithText("Cancelar").performClick()
        assertEquals(snapshot,prefs.all)
        rule.onNodeWithTag("restart_courses").performScrollTo().performClick()
        rule.onNodeWithTag("confirm_restart").performClick()
        // Restart is committed when the destination lesson initializes, not in the dialog callback.
        rule.onNodeWithTag("mission_header").assertIsDisplayed()
        rule.waitUntil(10000) { store.resumeAttempt(M03Mission).attemptId != active.attemptId }
        val fresh=store.resumeAttempt(M03Mission)
        assertNotEquals(active.attemptId,fresh.attemptId)
        assertEquals(0,fresh.revision)
        assertEquals(3,fresh.lives)
        assertEquals(0,fresh.stars)
        assertEquals(3,store.score(M03Mission))
        assertEquals(earned,store.earnedTaskIds())
        assertTrue(store.masteredInLocale(M03Mission))
        rule.activityRule.scenario.recreate()
        assertEquals(fresh.attemptId,store.resumeAttempt(M03Mission).attemptId)
        assertEquals(3,store.score(M03Mission))
    }

    @Test fun approvedIconBytesAndActionBounds() {
        val resources=listOf(R.drawable.c02_m01,R.drawable.c02_m02,R.drawable.c02_m03,
            R.drawable.c02_m04,R.drawable.c02_m05,R.drawable.c02_m06,R.drawable.c02_m07)
        val hashes=listOf(
            "371107fe7f1df5e5ca9bbeb3691144d8c989b8211f3cbc576dd5f02ab498b4de",
            "a68a98d6b4b149b80fbb9ef96c8a0e6bf5f6fbc58ed8f6ef12aab3aa90090e09",
            "3b5c3599222c047c5aa356a9220c26047d4ce253a62a3d69af8dbce61eb48529",
            "3b9e4a360a6217f0a3d707a916f5b52bbfc398d397597db0ddcb0d0f2fdabaf0",
            "8faba1df1555cd22b8beeb2b88089f0f373b8ba0f8cb707582b2963af73a4321",
            "12fecbff260db50c172b425a5ec870eb5bffd8c6d8d8b03e49b5d00433c65339",
            "eb9b952898356d9d6edc97e94058823c710283a411942db45c6826c286046036")
        seed(unlocked=true)
        catalogue()
        for((i,id) in ids.withIndex()) {
            val bytes=context.resources.openRawResource(resources[i]).use{it.readBytes()}
            val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}
            assertEquals(hashes[i],hash)
            val bitmap=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
            try { assertEquals(512,bitmap.width);assertEquals(512,bitmap.height) } finally { bitmap.recycle() }
            val icon=rule.onNodeWithTag("c02_icon_"+id,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            val b=icon.getUnclippedBoundsInRoot()
            assertTrue(abs((b.right-b.left).value-80f)<.6f)
            assertTrue(abs((b.bottom-b.top).value-80f)<.6f)
            val button=action(id).assertIsDisplayed()
            val buttonBounds=button.getUnclippedBoundsInRoot()
            assertTrue((buttonBounds.bottom-buttonBounds.top).value>=48f)
            icon.performScrollTo()
            val screenshot=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            try { C00PixelEvidence.record(rule.activity,"c02-icon-"+id,screenshot,
                mapOf("icon" to icon.fetchSemanticsNode(),"action" to button.fetchSemanticsNode())) }
            finally { screenshot.recycle() }
        }
    }
}
