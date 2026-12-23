package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.*

/** All 43 stable task IDs per language, using actual controls in the common Android engine. */
class ReleaseFixJourneyUiTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val context get()=rule.activity.applicationContext
    @After fun reset() {
        rule.mainClock.autoAdvance=true
        check(AppLanguage.select(context,AppLanguage.ES))
    }
    @Test fun ES_all43()=journey(AppLanguage.ES)
    @Test fun EN_all43()=journey(AppLanguage.EN)
    @Test fun FR_all43()=journey(AppLanguage.FR)
    @Test fun RU_all43()=journey(AppLanguage.RU)

    private fun journey(language:AppLanguage) {
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true).commit())
            check(AppLanguage.select(context,language))
        }
        rule.activityRule.scenario.recreate()
        val store=GameProgressStore(context,language)
        val seen=mutableSetOf<String>()
        val m06=MissionRegistry.find("m06") as M06Mission
        val m07=MissionRegistry.find("m07") as M07Mission
        fun node(tag:String)=rule.onNodeWithTag(tag)
        fun <Q:Any> accept(mission:TrainingMission<Q>, action:()->Unit) {
            val before=store.resumeAttempt(mission)
            action()
            rule.waitUntil(5000){store.resumeAttempt(mission).revision==before.revision+1}
            rule.mainClock.advanceTimeBy(3500L)
            rule.waitForIdle()
        }
        fun tap(tag:String) {
            node(tag).assertIsEnabled().assertIsDisplayed().performTouchInput{click()}
        }
        fun <Q:Any> complete(mission:TrainingMission<Q>, play:(Q)->Unit, next:Boolean=true) {
            val initial=store.resumeAttempt(mission)
            assertEquals(mission.required.size,initial.questions.size)
            for(q in initial.questions) {
                val id=mission.taskId(q)
                assertTrue("duplicate $id",seen.add(id))
                assertEquals(q,store.resumeAttempt(mission).current)
                play(q)
                assertTrue("not earned $id",id in store.load(mission).completed)
            }
            val result=store.resumeAttempt(mission)
            assertTrue(mission.storageKey,result.won)
            assertEquals(mission.required.size,result.stars)
            assertEquals(mission.required.size,store.score(mission))
            // Diagnostic branch only: preserve the 3500 ms CI92 checkpoint,
            // then measure the bounded additional wait without changing the app.
            if (mission.storageKey == "m06" || mission.storageKey == "m07") {
                fun terminalPresent() = rule.onAllNodesWithTag("terminal_missions").fetchSemanticsNodes().isNotEmpty()
                val atCheckpoint = terminalPresent()
                val started = rule.mainClock.currentTime
                rule.mainClock.autoAdvance = false
                try {
                    while (!terminalPresent() && rule.mainClock.currentTime - started < 10000L) {
                        rule.mainClock.advanceTimeBy(250L)
                        rule.waitForIdle()
                    }
                    val appeared = terminalPresent()
                    android.util.Log.i(if (mission.storageKey == "m06") "VelaD049Terminal" else "VelaD049M07",
                        "locale=${language.tag} won=${result.won} stars=${result.stars} checkpoint3500=$atCheckpoint extraVirtualMs=${rule.mainClock.currentTime-started} terminal=$appeared")
                    assertTrue("${mission.storageKey} result saved but terminal absent after bounded wait (${language.tag})", appeared)
                } finally { rule.mainClock.autoAdvance = true }
                node("terminal_missions").revealOnScreen() // Only scroll when native bounds are clipped.
            }
            node("terminal_missions").assertExists()
            val bmp=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            try { C00PixelEvidence.record(rule.activity,"rf-${language.tag}-result-${mission.storageKey}",bmp,
                mapOf("terminal" to node("terminal_missions").fetchSemanticsNode())) } finally {bmp.recycle()}
            if(next) node("next_mission").performScrollTo().performClick()
        }
        node("home_play").performScrollTo().performClick()
        node("mission_top").performScrollTo().performClick()
        for(mission in listOf(PartsMission.TOP,PartsMission.SIDE)) {
            complete(mission,{q ->
                val point=if(mission==PartsMission.TOP && q==BoatPart.TIMON) Offset((530f-66f)/879f,(1280f-589f)/899f)
                    else if(mission==PartsMission.TOP && q==BoatPart.POPA) Offset((532f-66f)/879f,(1310f-589f)/899f)
                    else partPoint(q.word,mission==PartsMission.SIDE)
                accept(mission){node("parts_field").tapDiagramPoint(point)}
            })
        }
        val boats=listOf(Offset(630f,210f),Offset(900f,330f),Offset(1050f,610f),Offset(900f,885f),
            Offset(630f,1000f),Offset(345f,885f),Offset(215f,610f),Offset(345f,330f))
        val terms=mapOf(45 to "cenida",90 to "traves",135 to "largo",180 to "empopada")
        complete(M03Mission,{q ->
            val field=node("m03_field")
            val size=field.fetchSemanticsNode().size
            val index=boats.indices.first{terms[abs((it*45-135+540)%360-180)]==q.voiceId}
            val reference=boats[index]
            val pivot=Offset(629.5f,610.5f)
            val delta=reference-pivot
            val angle=q.rotationStep*Math.PI/4
            val rotated=pivot+Offset((delta.x*cos(angle)-delta.y*sin(angle)).toFloat(),(delta.x*sin(angle)+delta.y*cos(angle)).toFloat())
            val scale=min(size.width/1271f,size.height/1238f)
            val origin=Offset((size.width-1271f*scale)/2,(size.height-1238f*scale)/2)
            val target=origin+rotated*scale
            accept(M03Mission){field.tapDiagramPoint(Offset(target.x/size.width,target.y/size.height))}
        })
        val m04First=store.resumeAttempt(M04Mission)
        rule.waitUntil(10_000){store.introSeen(M04Mission,m04First.attemptId!!) && store.load(M04Mission).timingOpen}
        complete(M04Mission,{q ->
            val field=node("m04_steering_field").assertIsDisplayed()
            val ratio=field.fetchSemanticsNode().size.width/767f
            val a=Math.toRadians(q.start.toDouble())
            fun point(x:Float,y:Float)=Offset(382f+x*cos(a).toFloat()-y*sin(a).toFloat(),608f+x*sin(a).toFloat()+y*cos(a).toFloat())*ratio
            val side=if(q.goal>q.start)-1f else 1f
            val rotated=abs(q.goal-q.start)>30f
            accept(M04Mission){
                rule.mainClock.autoAdvance=false
                try {
                    field.performTouchInput{down(point(0f,74f));moveTo(point(side*(if(rotated)90f else 55f),74f))}
                    rule.mainClock.advanceTimeBy(if(rotated)1350L else 780L)
                    field.performTouchInput{up()}
                    rule.mainClock.advanceTimeBy(100L)
                } finally {rule.mainClock.autoAdvance=true}
            }
        })
        complete(M05Mission,{q -> accept(M05Mission){tap("m05_choice_"+if(q.correctOnLeft)0 else 1)} })
        val watches=listOf("Ver maniobra","Watch manoeuvre","Voir la manœuvre","Смотреть манёвр")
        fun awaitEnabled(tag:String) {
            rule.waitUntil(10_000) {
                rule.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            node(tag).assertIsEnabled().assertIsDisplayed()
        }
        complete(m06,{q ->
            // CI91: advancing the virtual clock once did not guarantee that the
            // Android draw of the initial pose happened before the elapsed time.
            // One real UI click; wait for its durable start and synchronize each
            // clock segment with native rendering. Never inject an observation.
            val startMarker=requireNotNull(store.resumeAttempt(m06).m06)
            assertFalse("fresh task must not be observed",startMarker.observed)
            assertFalse("fresh task must not have started",startMarker.hasStartedTask)
            awaitEnabled("m06_play")
            node("m06_play").assertTextEquals(watches[language.ordinal])
            WindCrossing.entries.forEach{node("m06_choice_"+it.name.lowercase()).assertIsNotEnabled()}
            rule.mainClock.autoAdvance=false
            try {
                node("m06_play").performClick()
                rule.mainClock.advanceTimeBy(100L)
                rule.waitForIdle()
                val started=requireNotNull(store.resumeAttempt(m06).m06)
                assertEquals(startMarker.generation+1,started.generation)
                assertTrue("native watch did not start $started",started.viewing)
                assertFalse(started.observed)
                val limit=if(q.number==2)21000L else 11000L
                var elapsed=0L
                while(elapsed<limit && store.resumeAttempt(m06).m06?.observed!=true) {
                    rule.mainClock.advanceTimeBy(250L)
                    rule.waitForIdle()
                    elapsed+=250L
                }
                val finished=requireNotNull(store.resumeAttempt(m06).m06)
                assertTrue("native observation did not finish in $limit ms: $finished",finished.observed)
                assertFalse(finished.viewing)
                assertEquals(started.generation,finished.generation)
                assertEquals(startMarker.revision,finished.revision)
            } finally {rule.mainClock.autoAdvance=true}
            val crossing="m06_choice_"+if(q.number<=2)"proa" else "popa"
            awaitEnabled(crossing)
            accept(m06){tap(crossing)}
            val quality="m06_quality_"+if(q.number==2||q.number==4)"1" else "0"
            awaitEnabled(quality)
            accept(m06){tap(quality)}
        })
        complete(m07,{q ->
            // The product can still display the previous positive reaction after
            // the persisted cursor moves. Wait for the correct native control
            // to become enabled, without modifying feedback/audio or clicking twice.
            val id=m07.taskId(q)
            val tag="m07_choice_"+q.pose.setting.name.lowercase()
            fun ready()=rule.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            val atCheckpoint=ready()
            val started=rule.mainClock.currentTime
            rule.mainClock.autoAdvance=false
            try {
                while(!ready() && rule.mainClock.currentTime-started<10000L) {
                    rule.mainClock.advanceTimeBy(250L)
                    rule.waitForIdle()
                }
                val available=ready()
                android.util.Log.i("VelaD049M07","locale=${language.tag} task=$id readyInitially=$atCheckpoint extraVirtualMs=${rule.mainClock.currentTime-started} ready=$available")
                if(!available) {
                    android.util.Log.e("VelaD049M07", "locale=${language.tag} task=$id hierarchy=" + rule.onRoot().printToString())
                    val bmp=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
                    try { C00PixelEvidence.record(rule.activity,"rf-${language.tag}-m07-blocked-$id",bmp,emptyMap()) } finally { bmp.recycle() }
                }
                assertTrue("M07 actual answer control absent or disabled for $id",available)
            } finally {rule.mainClock.autoAdvance=true}
            node("m07_field").assertIsDisplayed()
            // Original physical answer action and durable revision checks retained.
            accept(m07){tap(tag)}
        },false)
        assertEquals(MissionRegistry.taskIds,seen)
        assertEquals(43,store.totalScore())
        assertEquals(43,store.earnedTaskIds().size)
        android.util.Log.i("VelaD049M07","locale=${language.tag} verifiedUnique=${seen.size} total=${store.totalScore()}")
        for(other in AppLanguage.entries.filter{it!=language}) assertEquals(0,GameProgressStore(context,other).totalScore())
    }
}
