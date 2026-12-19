package com.velaelina.cards

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Native production route and persisted attempt. Virtual phase tests, not wall-clock timing evidence. */
class M04DemoLifecycleTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context get() = rule.activity.applicationContext
    private val store get() = GameProgressStore(context,AppLanguage.restore(context))

    private fun enter(language:AppLanguage=AppLanguage.ES): String {
        rule.mainClock.autoAdvance = true
        if (rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", PartsMission.TOP.required + PartsMission.SIDE.required + M03Mission.required)
                .commit())
            check(AppLanguage.select(context,language))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        val mission = rule.onNodeWithTag("mission_m04").performScrollTo().assertIsEnabled()
        rule.mainClock.autoAdvance = false
        mission.performClick()
        // Force initial composition/layout and an actual draw before measuring virtual elapsed.
        repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
        rule.onNodeWithTag("m04_steering_field").assertIsDisplayed()
        return requireNotNull(store.resumeAttempt(M04Mission).attemptId)
    }

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun assertPending(id: String) {
        assertFalse("intro cannot finish before full demo", store.introSeen(M04Mission, id))
        val state = store.resumeAttempt(M04Mission)
        assertEquals(id, state.attemptId)
        assertEquals(0, state.revision)
        assertEquals(3, state.lives)
        assertEquals(0, state.stars)
        assertFalse(state.progress.timingOpen)
    }

    private fun complete(id: String) {
        repeat(24) {
            if (store.introSeen(M04Mission, id) && store.load(M04Mission).timingOpen) return
            advance(500L)
        }
        fail("intro/interactive handoff never completed within bounded virtual window")
    }

    // External runner executes seed and restore in distinct OS processes.
    @Test fun processDeathPersistence() {
        val phase=InstrumentationRegistry.getArguments().getString("velaDeathPhase") ?: "local"
        val file=java.io.File(context.filesDir,"m04-death-oracle.txt")
        fun snapshot(): List<String> {
            val a=store.resumeAttempt(M04Mission)
            return listOf(a.attemptId.toString(),a.revision.toString(),a.lives.toString(),
                a.stars.toString(),a.index.toString(),a.questions.toString(),
                store.earnedTaskIds().sorted().joinToString(","),
                store.introSeen(M04Mission,requireNotNull(a.attemptId)).toString())
        }
        try {
            if(phase=="local" || phase.startsWith("seed-")) {
                val id=enter()
                if(phase=="seed-complete") complete(id) else { advance(1550); assertPending(id) }
                val before=snapshot()
                if(phase=="local") {
                    rule.activityRule.scenario.recreate()
                    assertEquals(before,snapshot())
                } else {
                    val ready=java.io.File(context.filesDir,file.name+".tmp")
                    ready.outputStream().use { out ->
                        out.write((listOf(android.os.Process.myPid().toString())+before).joinToString("\n").toByteArray())
                        out.fd.sync()
                    }
                    check(ready.renameTo(file))
                    // The host must terminate this live instrumentation process.
                    // A normal return/teardown is explicitly a failure.
                    SystemClock.sleep(90000)
                    fail("Host did not kill living M04 process")
                }
            } else {
                check(phase=="restore-pending" || phase=="restore-complete")
                val expected=file.readLines()
                assertNotEquals("OS process must change",expected.first().toInt(),android.os.Process.myPid())
                assertEquals(expected.drop(1),snapshot())
                val id=requireNotNull(store.resumeAttempt(M04Mission).attemptId)
                rule.onNodeWithTag("home_play").performScrollTo().performClick()
                val mission=rule.onNodeWithTag("mission_m04").performScrollTo().assertIsEnabled()
                rule.mainClock.autoAdvance=false
                mission.performClick()
                repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                rule.onNodeWithTag("m04_steering_field").assertIsDisplayed()
                if(phase=="restore-pending") { advance(1000); assertPending(id); complete(id) }
                else { assertTrue(store.introSeen(M04Mission,id)); assertEquals(expected.drop(1),snapshot()) }
                assertEquals(expected.drop(1).dropLast(1),snapshot().dropLast(1))
                assertTrue(store.introSeen(M04Mission,id))
            }
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun inputBlockedDuringDemo() {
        try {
            val id = enter()
            val field = rule.onNodeWithTag("m04_steering_field")
            val ratio = field.fetchSemanticsNode().size.width / 767f
            field.performTouchInput {
                down(Offset(382f, 682f) * ratio)
                moveTo(Offset(442f, 682f) * ratio)
            }
            advance(600)
            field.performTouchInput { up() }
            assertPending(id)
            // Old nominal 1850ms behavior fails here; no timing expectation is derived from code.
            advance(1700)
            assertPending(id)
            advance(2200)
            assertPending(id)
            complete(id)
            val after = store.resumeAttempt(M04Mission)
            assertEquals(0, after.revision)
            assertEquals(3, after.lives)
            assertEquals(0, after.stars)
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun backgroundDuringEveryPhaseRestarts() {
        try {
            // Phase midpoints from the approved, independent timing oracle.
            for (elapsed in listOf(600L, 1550L, 2800L, 3900L, 4600L)) {
                val id = enter()
                advance(elapsed)
                assertPending(id)
                rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                rule.mainClock.advanceTimeBy(6000)
                assertPending(id)
                rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
                advance(1000)
                assertPending(id)
                complete(id)
            }
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun activityRecreationPreservesMarker() {
        try {
            val id = enter()
            advance(1500)
            assertPending(id)
            rule.activityRule.scenario.recreate()
            repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
            advance(1000)
            assertPending(id)
            complete(id)
            val before = store.resumeAttempt(M04Mission)
            rule.activityRule.scenario.recreate()
            repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
            assertTrue(store.introSeen(M04Mission, id))
            val after = store.resumeAttempt(M04Mission)
            assertEquals(before.questions, after.questions)
            assertEquals(before.attemptId, after.attemptId)
            assertEquals(before.revision, after.revision)
            assertEquals(before.lives, after.lives)
            assertEquals(before.stars, after.stars)
        } finally { rule.mainClock.autoAdvance = true }
    }

    @Test fun successfulMarkerEnablesNewGesture() {
        try {
            val id=enter()
            assertPending(id)
            complete(id)
            assertTrue(store.introSeen(M04Mission,id))
            val before=store.resumeAttempt(M04Mission)
            val q=requireNotNull(before.current)
            val field=rule.onNodeWithTag("m04_steering_field").assertIsDisplayed()
            val ratio=field.fetchSemanticsNode().size.width/767f
            val a=Math.toRadians(q.start.toDouble())
            fun point(x:Float,y:Float)=Offset(
                382f+x*kotlin.math.cos(a).toFloat()-y*kotlin.math.sin(a).toFloat(),
                608f+x*kotlin.math.sin(a).toFloat()+y*kotlin.math.cos(a).toFloat())*ratio
            // Deliberately steer the opposite way only after the durable marker.
            val side=if(q.goal>q.start)1f else -1f
            field.performTouchInput { down(point(0f,74f));moveTo(point(side*55f,74f)) }
            advance(450L)
            field.performTouchInput { up() }
            advance(100L)
            rule.mainClock.autoAdvance=true
            rule.waitUntil(5000){store.resumeAttempt(M04Mission).revision==before.revision+1}
            val after=store.resumeAttempt(M04Mission)
            assertEquals(id,after.attemptId)
            assertEquals(2,after.lives)
            assertEquals(0,after.stars)
            assertEquals(before.index,after.index)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun exitDuringEveryPhaseRestarts() {
        try {
            for(elapsed in listOf(600L,1550L,2800L,3900L,4600L)) {
                val id=enter()
                advance(elapsed)
                assertPending(id)
                rule.onNodeWithTag("mission_home").performClick()
                repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                rule.onNodeWithTag("home_play").assertExists()
                advance(6000L)
                assertPending(id)
                rule.mainClock.autoAdvance=true
                rule.onNodeWithTag("home_play").performScrollTo().performClick()
                val mission=rule.onNodeWithTag("mission_m04").performScrollTo().assertIsEnabled()
                rule.mainClock.autoAdvance=false
                mission.performClick()
                repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                advance(1000L)
                assertPending(id)
                complete(id)
            }
        } finally { rule.mainClock.autoAdvance=true }
    }

    // Terminal fixtures use the real persisted commit contract, not invented
    // preference keys. Real four-task tiller gestures remain in the existing
    // mandatory M04M05JourneyTest.M04_realTillerAllFourAndRestoredIntro.
    private fun terminalFixture(): String {
        val id=enter()
        complete(id)
        rule.runOnIdle {
            var current=store.resumeAttempt(M04Mission)
            repeat(4){
                val next=current.answer(true,.5f,.5f)
                current=requireNotNull(store.commitAnswer(current,next,M04Mission)).advance()
            }
        }
        assertEquals(4,store.score(M04Mission))
        assertEquals(AttemptOutcome.WIN,store.load(M04Mission).outcome)
        rule.mainClock.autoAdvance=true
        rule.onNodeWithTag("mission_home").performClick()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m04").performScrollTo().performClick()
        return id
    }

    @Test fun completedAttemptDoesNotReplay() {
        try {
            val id=terminalFixture()
            val before=store.resumeAttempt(M04Mission)
            rule.onNodeWithTag("m04_steering_field").assertDoesNotExist()
            rule.onNodeWithText("Estrellas de la misión: 4 (+4)").performScrollTo().assertIsDisplayed()
            rule.activityRule.scenario.recreate()
            rule.onNodeWithTag("m04_steering_field").assertDoesNotExist()
            val after=store.resumeAttempt(M04Mission)
            assertEquals(id,after.attemptId)
            assertEquals(before.questions,after.questions)
            assertEquals(before.progress.completed,after.progress.completed)
            assertEquals(before.progress.result,after.progress.result)
            assertEquals(before.progress.earned,after.progress.earned)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun newAttemptReplaysAndKeepsAchievements() {
        try {
            val id=terminalFixture()
            val earned=store.earnedTaskIds()
            val score=store.score(M04Mission)
            val result=rule.onNodeWithText("Jugar otra vez").performScrollTo().assertIsDisplayed()
            rule.mainClock.autoAdvance=false
            result.performClick()
            repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
            val next=requireNotNull(store.resumeAttempt(M04Mission).attemptId)
            assertNotEquals(id,next)
            assertPending(next)
            assertEquals(score,store.score(M04Mission))
            assertEquals(earned,store.earnedTaskIds())
            complete(next)
            assertEquals(score,store.score(M04Mission))
            assertEquals(earned,store.earnedTaskIds())
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun staleMarkerNeverEnablesInput() {
        try {
            val old=enter()
            advance(1500L)
            val replacement=rule.runOnIdle { requireNotNull(store.newAttempt(M04Mission).attemptId) }
            assertNotEquals(old,replacement)
            advance(7000L)
            assertFalse(store.introSeen(M04Mission,old))
            assertFalse(store.introSeen(M04Mission,replacement))
            assertPending(replacement)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun persistedSnapshotAcrossFourLocales() {
        try {
            for(language in AppLanguage.entries) {
                val id=enter(language)
                val before=store.resumeAttempt(M04Mission)
                advance(2800L)
                assertPending(id)
                rule.activityRule.scenario.recreate()
                repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                val after=store.resumeAttempt(M04Mission)
                assertEquals(language,AppLanguage.restore(context))
                assertEquals(before.questions,after.questions)
                assertEquals(before.attemptId,after.attemptId)
                assertEquals(before.revision,after.revision)
                assertEquals(before.progress.completed,after.progress.completed)
                assertEquals(before.progress.earned,after.progress.earned)
                assertPending(id)
                complete(id)
                val read=GameProgressStore(context,language)
                assertTrue(read.introSeen(M04Mission,id))
                assertEquals(before.questions,read.resumeAttempt(M04Mission).questions)
            }
        } finally {
            rule.mainClock.autoAdvance=true
            check(AppLanguage.select(context,AppLanguage.ES))
        }
    }

    @Test fun failedMarkerDoesNotAdvance() {
        // Android commits update the in-memory map before attempting the disk
        // write. Inject that exact failure mode without corrupting real data.
        val name="c04_failed_intro_"+UUID.randomUUID()
        val backing=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val attempt="known-test-attempt"
        try {
            check(backing.edit().putString("training_attempt_id_v4_m04",attempt).commit())
            val before=backing.all.toMap()
            var failNext=true
            val wrapped=object:SharedPreferences by backing {
                override fun edit():SharedPreferences.Editor {
                    val underlying=backing.edit()
                    return object:SharedPreferences.Editor by underlying {
                        private var marker=false
                        override fun putString(key:String,value:String?):SharedPreferences.Editor {
                            if(key=="training_intro_v1_m04")marker=true
                            underlying.putString(key,value)
                            return this
                        }
                        override fun commit():Boolean {
                            val committed=underlying.commit()
                            if(marker&&failNext){failNext=false;return false}
                            return committed
                        }
                    }
                }
            }
            val failing=GameProgressStore(wrapped,MissionRegistry)
            assertFalse(failing.markIntroSeen(M04Mission,attempt))
            // A new store/Activity in the same process must still play the demo.
            assertFalse(GameProgressStore(wrapped,MissionRegistry).introSeen(M04Mission,attempt))
            assertEquals(before,backing.all)
            assertTrue(failing.markIntroSeen(M04Mission,attempt))
            assertTrue(GameProgressStore(wrapped,MissionRegistry).introSeen(M04Mission,attempt))
        } finally { context.deleteSharedPreferences(name) }
    }

    @Test fun demoAndBackgroundExcludedFromActiveTime() {
        try {
            val id=enter()
            val original=store.load(M04Mission).activeMillis
            advance(2800L)
            assertPending(id)
            assertEquals(original,store.load(M04Mission).activeMillis)
            rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            advance(6000L)
            assertEquals(original,store.load(M04Mission).activeMillis)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
            advance(2300L)
            assertPending(id)
            assertEquals(original,store.load(M04Mission).activeMillis)
            complete(id)
            assertTrue(store.load(M04Mission).timingOpen)
            rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
            val paused=store.load(M04Mission)
            assertFalse(paused.timingOpen)
            advance(6000L)
            assertEquals(paused.activeMillis,store.load(M04Mission).activeMillis)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun actualTimingAndLocalizedBounds() {
        // Virtual-phase oracle plus actual screen frames. Record monotonic
        // timestamps for each visible phase. Wall-clock production timing and
        // process-death evidence remain separate Handover requirements.
        try {
            for(language in AppLanguage.entries) {
                val id=enter(language)
                val field=rule.onNodeWithTag("m04_steering_field")
                val bounds=field.fetchSemanticsNode().boundsInRoot
                val initial=rule.mainClock.currentTime
                var last=0L
                for(t in listOf(600L,1550L,2800L,3900L,4600L)) {
                    advance(t-last);last=t
                    assertPending(id)
                    assertEquals(bounds,field.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
                    rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true)
                        .fetchSemanticsNodes().forEach { assertTrue(it.config[VelaTextFits]) }
                    val bitmap=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
                    try {
                        C00PixelEvidence.record(rule.activity,"c04-"+language.tag+"-"+t,bitmap,
                            mapOf("field" to field.fetchSemanticsNode()))
                    } finally { bitmap.recycle() }
                    android.util.Log.i("VelaC00Diag","C04 "+language.tag+" virtual="+
                        (rule.mainClock.currentTime-initial)+" monotonic="+SystemClock.elapsedRealtimeNanos())
                }
                complete(id)
                assertTrue(rule.mainClock.currentTime-initial>=5100L)
                assertEquals(bounds,field.fetchSemanticsNode().boundsInRoot)
            }
        } finally {
            rule.mainClock.autoAdvance=true
            check(AppLanguage.select(context,AppLanguage.ES))
        }
    }
}


/** Real Android render clock; deliberately has NO Compose test rule or virtual clock.
 * The actual demo-only red arrow does not occur in any of the four original
 * layers (verified source bytes). Its first/last visible frames bound the
 * visible demo; actual source poses and the existing interaction test cover
 * phase geometry and the new gesture. No game state is advanced by this test. */
class M04WallClockTest {
    private data class Capture(val bitmap:Bitmap,val before:Long,val after:Long,val red:Boolean,val top:Int) {
        val midpoint get()=(before+after)/2
    }
    private fun capture():Capture {
        val start=SystemClock.elapsedRealtimeNanos()
        val bitmap=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        val end=SystemClock.elapsedRealtimeNanos()
        var count=0
        var top=bitmap.height
        val row=IntArray(bitmap.width)
        // The red-only scan is independent of demo model fields/clock.
        for(y in bitmap.height/5 until bitmap.height step 2) {
            bitmap.getPixels(row,0,bitmap.width,0,y,bitmap.width,1)
            for(x in bitmap.width/10 until bitmap.width*9/10 step 2) {
                val p=row[x]
                if(android.graphics.Color.red(p)>230 && android.graphics.Color.green(p)<30 &&
                    android.graphics.Color.blue(p)<30) {count++;top=minOf(top,y)}
            }
        }
        return Capture(bitmap,start,end,count>20,top)
    }

    private fun changed(a:Bitmap,b:Bitmap,top:Int):Int {
        assertEquals(a.width,b.width);assertEquals(a.height,b.height)
        val pa=IntArray(a.width);val pb=IntArray(b.width)
        var changes=0
        for(y in top until a.height*95/100 step 4) {
            a.getPixels(pa,0,a.width,0,y,a.width,1)
            b.getPixels(pb,0,b.width,0,y,b.width,1)
            for(x in a.width/10 until a.width*9/10 step 4) {
                val p=pa[x];val q=pb[x]
                if(kotlin.math.abs(android.graphics.Color.red(p)-android.graphics.Color.red(q))+
                    kotlin.math.abs(android.graphics.Color.green(p)-android.graphics.Color.green(q))+
                    kotlin.math.abs(android.graphics.Color.blue(p)-android.graphics.Color.blue(q))>35)changes++
            }
        }
        return changes
    }

    @Test fun fiveAttemptsOnRealFrameClock() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        val prior=PartsMission.TOP.required+PartsMission.SIDE.required+M03Mission.required
        check(AppLanguage.select(context,AppLanguage.ES))
        for(index in 0 until 5) {
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",prior).commit())
            val store=GameProgressStore(context,AppLanguage.ES)
            val state=store.newAttempt(M04Mission)
            val id=requireNotNull(state.attemptId)
            val captures=mutableListOf<Pair<String,Capture>>()
            var previous:Capture?=null
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                lateinit var activity:MainActivity
                scenario.onActivity { a->a.setContent {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize())
                }}
                SystemClock.sleep(100)
                val initial=capture()
                assertFalse("red demo arrow must not exist on HOME",initial.red)
                initial.bitmap.recycle()
                // Native production composable in the real Activity and Recomposer,
                // without the Compose testing clock. Only route selection is fixture setup.
                val launch=SystemClock.elapsedRealtimeNanos()
                scenario.onActivity { a->
                    activity=a
                    val localized=AppLanguage.ES.localizedContext(a)
                    val audio=AudioController(a)
                    a.setContent {
                        MaterialTheme(colorScheme=darkColorScheme(),typography=VelaTypography) {
                            CompositionLocalProvider(LocalContext provides localized,LocalConfiguration provides localized.resources.configuration) {
                                M04Lesson(store,audio,{}, {}, {}, false,{})
                            }
                        }
                    }
                }
                var first:Long?=null
                var lastMotion:Long?=null
                var firstMotion:Long?=null
                var end:Long?=null
                var roiTop=0
                val milestones=mutableListOf(600L,1550L,2800L,3900L,4600L)
                val trace=mutableListOf<org.json.JSONObject>()
                try {
                    while(SystemClock.elapsedRealtimeNanos()-launch<10_000_000_000L) {
                        val frame=capture()
                        val earlier=previous
                        val now=frame.midpoint
                        if(first==null && frame.red) {
                            first=now;roiTop=frame.top
                            captures.add("initial" to frame.copy(bitmap=requireNotNull(frame.bitmap.copy(Bitmap.Config.ARGB_8888,false))))
                        }
                        val begin=first
                        var motion=0
                        if(begin!=null && frame.red && earlier?.red==true) {
                            motion=changed(earlier.bitmap,frame.bitmap,roiTop)
                            // Compare against the neutral frame for onset: small rudder steps can be below the per-frame threshold.
                            // A static neutral reference has no moving pixels. Detect the first small
                            // visible rudder displacement rather than waiting for 17 sampled pixels.
                            if(firstMotion==null && changed(captures.first().second.bitmap,frame.bitmap,roiTop)>1) firstMotion=now
                            if(motion>1) lastMotion=now
                        }
                        trace.add(org.json.JSONObject().put("before",frame.before).put("after",frame.after)
                            .put("red",frame.red).put("changedSamples",motion))
                        if(begin!=null && frame.red && milestones.isNotEmpty() &&
                            (now-begin)/1_000_000L>=milestones.first()) {
                            val phase=milestones.removeAt(0)
                            captures.add("phase-"+phase to frame.copy(bitmap=requireNotNull(frame.bitmap.copy(Bitmap.Config.ARGB_8888,false))))
                        }
                        previous=frame
                        earlier?.bitmap?.recycle()
                        if(begin!=null && !frame.red) {
                            end=now
                            captures.add("interactive" to frame.copy(bitmap=requireNotNull(frame.bitmap.copy(Bitmap.Config.ARGB_8888,false))))
                            break
                        }
                        SystemClock.sleep(24)
                    }
                    val start=requireNotNull(first){"No demo arrow reached a real Android display"}
                    val stop=requireNotNull(end){"Demo arrow never disappeared"}
                    val duration=(stop-start)/1_000_000.0
                    val initialHold=(requireNotNull(firstMotion){"No yacht movement"}-start)/1_000_000.0
                    val resultHold=(stop-requireNotNull(lastMotion))/1_000_000.0
                    val report=org.json.JSONObject().put("attempt",index).put("start",start).put("end",stop)
                        .put("durationMs",duration).put("initialHoldMs",initialHold).put("resultHoldMs",resultHold)
                        .put("samples",org.json.JSONArray(trace))
                    android.util.Log.i("VelaC00Diag","C04 real-clock "+report.toString())
                    for((name,frame) in captures) {
                        val metadata=org.json.JSONObject().put("captureBefore",frame.before).put("captureAfter",frame.after)
                            .put("demoArrow",frame.red).put("trace",report)
                        C00PixelEvidence.record(activity,"c04-wall-"+index+"-"+name,frame.bitmap,emptyMap(),frame=metadata)
                    }
                    assertTrue("Real visible duration: "+duration,duration in 4940.0..5460.0)
                    assertTrue("Real initial hold: "+initialHold,initialHold in 940.0..1460.0)
                    assertTrue("Real final hold: "+resultHold,resultHold in 840.0..1360.0)
                    assertTrue("All five actual phase images required",milestones.isEmpty())
                    assertTrue("Demo completion must be durable",store.introSeen(M04Mission,id))
                    val deadline=SystemClock.elapsedRealtime()+1000
                    while(!store.load(M04Mission).timingOpen && SystemClock.elapsedRealtime()<deadline) SystemClock.sleep(20)
                    val after=store.resumeAttempt(M04Mission)
                    assertTrue("Interactive render must enable timing",after.progress.timingOpen)
                    assertEquals(state.attemptId,after.attemptId)
                    assertEquals(0,after.revision);assertEquals(3,after.lives);assertEquals(0,after.stars)
                } finally {
                    previous?.bitmap?.recycle()
                    captures.forEach{it.second.bitmap.recycle()}
                }
            }
        }
    }
}
