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
        fun fullVisible(tag:String): androidx.compose.ui.semantics.SemanticsNode {
            val n=node(tag).revealOnScreen().fetchSemanticsNode()
            assertTrue("$tag clipped horizontally: "+n.boundsInRoot, n.boundsInRoot.width+2f>=n.size.width)
            assertTrue("$tag clipped vertically: "+n.boundsInRoot, n.boundsInRoot.height+2f>=n.size.height)
            return n
        }
        fun tap(tag:String) {
            fullVisible(tag)
            node(tag).assertIsEnabled().performTouchInput{click()}
        }
        // Capture the real displayed frame, not the previous screen's SurfaceFlinger buffer.
        fun evidence(name:String, nodes:Map<String,androidx.compose.ui.semantics.SemanticsNode>) {
            rule.waitForIdle()
            val instrument=InstrumentationRegistry.getInstrumentation()
            val activity=rule.activity
            val committed=java.util.concurrent.CountDownLatch(1)
            instrument.runOnMainSync {
                val decor=activity.window.decorView
                check(decor.isHardwareAccelerated)
                decor.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
                decor.postInvalidateOnAnimation()
            }
            assertTrue("No native frame submitted for $name",committed.await(5,java.util.concurrent.TimeUnit.SECONDS))
            instrument.uiAutomation.waitForIdle(300,5000)
            val bmp=requireNotNull(instrument.uiAutomation.takeScreenshot())
            try { C00PixelEvidence.record(activity,"rf-${language.tag}-$name",bmp,nodes) } finally {bmp.recycle()}
        }
        val reachability=InstrumentationRegistry.getArguments().getString("velaD049Reachability")=="true"
        val recorded=mutableSetOf<String>()
        fun userSwipeIfBelow(tag:String) {
            // SemanticsNode geometry is live, not a snapshot. Read the actual
            // pre-gesture coordinates now, before the next layout pass.
            val before=node(tag).fetchSemanticsNode()
            val beforePosition=before.positionInRoot
            val beforeBounds=before.boundsInRoot
            val beforeSize=before.size
            if(beforePosition.y+beforeSize.height <= beforeBounds.bottom+2f) return
            val viewport=rule.onRoot().fetchSemanticsNode().size
            rule.onRoot().performTouchInput {
                swipe(Offset(viewport.width*.5f,viewport.height*.88f),
                    Offset(viewport.width*.5f,viewport.height*.45f),durationMillis=400L)
            }
            rule.waitForIdle()
            val after=node(tag).fetchSemanticsNode()
            val afterPosition=after.positionInRoot
            val afterBounds=after.boundsInRoot
            android.util.Log.i("VelaD049Reachability","locale=${language.tag} physicalSwipe=$tag from=$beforePosition to=$afterPosition before=$beforeBounds after=$afterBounds")
            assertTrue("Physical swipe could not reveal $tag: $beforePosition -> $afterPosition",
                afterPosition.y < beforePosition.y-1f)
        }
        fun reachEvidence(key:String, tag:String, before:androidx.compose.ui.geometry.Rect,
            after:androidx.compose.ui.semantics.SemanticsNode) {
            if(!reachability || !recorded.add(key)) return
            val heading=rule.onAllNodesWithTag("parts_word").fetchSemanticsNodes().firstOrNull()
            val headingFull=heading?.let{it.boundsInRoot.height+2f>=it.size.height && it.boundsInRoot.width+2f>=it.size.width}
            android.util.Log.i("VelaD049Reachability","locale=${language.tag} mission=$key tag=$tag before=$before after=${after.boundsInRoot} size=${after.size} headingFullyVisible=$headingFull")
            evidence("reach-$key",mapOf("field" to after))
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
            assertEquals("clean journey lost a heart in ${mission.storageKey}",initial.lives,result.lives)
            assertTrue(mission.storageKey,result.won)
            assertEquals(mission.required.size,result.stars)
            assertEquals(mission.required.size,store.score(mission))
            // D049 regression: preserve the 3500 ms CI92 checkpoint,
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
            evidence("result-${mission.storageKey}",mapOf("terminal" to node("terminal_missions").fetchSemanticsNode()))
            if(next) node("next_mission").performScrollTo().performClick()
        }
        node("home_play").performScrollTo().performClick()
        node("mission_top").performScrollTo().performClick()
        for(mission in listOf(PartsMission.TOP,PartsMission.SIDE)) {
            complete(mission,{q ->
                fun point(part:BoatPart)=if(mission==PartsMission.TOP && part==BoatPart.TIMON) Offset((530f-66f)/879f,(1280f-589f)/899f)
                    else if(mission==PartsMission.TOP && part==BoatPart.POPA) Offset((532f-66f)/879f,(1310f-589f)/899f)
                    else partPoint(part.word,mission==PartsMission.SIDE)
                val before=node("parts_field").fetchSemanticsNode().boundsInRoot
                val saved=store.resumeAttempt(mission)
                if(reachability && mission.storageKey !in recorded) userSwipeIfBelow("parts_field")
                val field=fullVisible("parts_field")
                for(part in mission.parts) {
                    val p=point(part)
                    val target=field.positionInRoot+Offset(p.x*field.size.width,p.y*field.size.height)
                    assertTrue("unreachable ${mission.storageKey}/$part at $target",field.boundsInRoot.contains(target))
                }
                val after=store.resumeAttempt(mission)
                assertEquals(saved.revision,after.revision)
                assertEquals(saved.lives,after.lives)
                assertEquals(saved.stars,after.stars)
                reachEvidence(mission.storageKey,"parts_field",before,field)
                accept(mission){node("parts_field").tapDiagramPoint(point(q))}
            })
        }
        val boats=listOf(Offset(630f,210f),Offset(900f,330f),Offset(1050f,610f),Offset(900f,885f),
            Offset(630f,1000f),Offset(345f,885f),Offset(215f,610f),Offset(345f,330f))
        val terms=mapOf(45 to "cenida",90 to "traves",135 to "largo",180 to "empopada")
        complete(M03Mission,{q ->
            val field=node("m03_field")
            val size=field.fetchSemanticsNode().size
            val index=boats.indices.first{terms[abs((it*45-135+540)%360-180)]==q.voiceId}
            val before=field.fetchSemanticsNode().boundsInRoot
            if(reachability && "courses" !in recorded) {
                val saved=store.resumeAttempt(M03Mission)
                userSwipeIfBelow("m03_field")
                // Each of the eight independent accessible zones must be completely reachable.
                for(i in 1..8) fullVisible("m03_boat_0$i")
                val after=store.resumeAttempt(M03Mission)
                assertEquals(saved.revision,after.revision)
                assertEquals(saved.lives,after.lives)
                assertEquals(saved.stars,after.stars)
            }
            val targetTag="m03_boat_0${index+1}"
            val targetNode=fullVisible(targetTag)
            reachEvidence("courses",targetTag,before,targetNode)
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
            val field=node("m04_steering_field")
            val before=field.fetchSemanticsNode().boundsInRoot
            // Steering requires the entire diagram, not a partially visible drag surface.
            val visible=fullVisible("m04_steering_field")
            reachEvidence("m04","m04_steering_field",before,visible)
            val ratio=visible.size.width/767f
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
        complete(M05Mission,{q ->
            val before=node("m05_choice_0").fetchSemanticsNode().boundsInRoot
            val left=fullVisible("m05_choice_0")
            val right=fullVisible("m05_choice_1")
            assertEquals(left.size.width,right.size.width)
            assertEquals(left.size.height,right.size.height)
            reachEvidence("m05","m05_choice_0",before,left)
            accept(M05Mission){tap("m05_choice_"+if(q.correctOnLeft)0 else 1)}
        })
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
            for(choice in q.choices) {
                val choiceTag="m07_choice_"+choice.name.lowercase()
                fullVisible(choiceTag)
                node(choiceTag).assertTextEquals(language.localizedContext(context).getString(choice.labelRes))
            }
            val groups=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaGroupFits),useUnmergedTree=true).fetchSemanticsNodes()
            assertTrue("M07 missing group contract",groups.isNotEmpty())
            assertTrue("M07 adaptive group failed for $id",groups.all{it.config[VelaGroupFits]})
            val measured=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true).fetchSemanticsNodes()
            assertTrue("M07 text overflow for $id",measured.isNotEmpty() && measured.all{it.config[VelaTextFits]})
            // Original physical answer action and durable revision checks retained.
            accept(m07){tap(tag)}
        },false)
        if(reachability) assertEquals(setOf("top","side","courses","m04","m05"),recorded)
        assertEquals(MissionRegistry.taskIds,seen)
        assertEquals(43,store.totalScore())
        assertEquals(43,store.earnedTaskIds().size)
        android.util.Log.i("VelaD049M07","locale=${language.tag} verifiedUnique=${seen.size} total=${store.totalScore()}")
        for(other in AppLanguage.entries.filter{it!=language}) assertEquals(0,GameProgressStore(context,other).totalScore())
    }
}
