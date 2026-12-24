package com.velaelina.cards

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Only compiled into the frozen CI75 AndroidTest APK. Actual B rendering,
 * not a reconstruction of its nominal old timing. */
class D048BaselineM04Clock {
    private data class Frame(val image:Bitmap,val before:Long,val after:Long,val red:Boolean) {
        val time get()=(before+after)/2
    }
    private fun capture():Frame {
        val before=SystemClock.elapsedRealtimeNanos()
        val image=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        val after=SystemClock.elapsedRealtimeNanos()
        var count=0
        val row=IntArray(image.width)
        for(y in image.height/5 until image.height step 2){
            image.getPixels(row,0,image.width,0,y,image.width,1)
            for(x in image.width/10 until image.width*9/10 step 2){
                val p=row[x]
                if(Color.red(p)>230&&Color.green(p)<30&&Color.blue(p)<30)count++
            }
        }
        return Frame(image,before,after,count>20)
    }
    private fun save(context:Context,name:String,image:Bitmap) {
        java.io.File(context.filesDir,name).outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
    private fun resetOriginalAttempt(context:Context):Pair<GameProgressStore,String> {
        val prior=PartsMission.TOP.required+PartsMission.SIDE.required+M03Mission.required
        val prefs=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
            .putStringSet("training_earned_tasks_v2",prior).commit())
        check(AppLanguage.select(context,AppLanguage.ES))
        val store=GameProgressStore(context,AppLanguage.ES)
        val id=requireNotNull(store.newAttempt(M04Mission).attemptId)
        assertFalse("New original attempt already completed",store.introSeen(M04Mission,id))
        return store to id
    }
    private fun showOriginal(scenario:ActivityScenario<MainActivity>,store:GameProgressStore) {
        scenario.onActivity { a->
            val local=AppLanguage.ES.localizedContext(a)
            val audio=AudioController(a)
            a.setContent {
                MaterialTheme(colorScheme=darkColorScheme(),typography=VelaTypography){
                    CompositionLocalProvider(LocalContext provides local,LocalConfiguration provides local.resources.configuration){
                        M04Lesson(store,audio,{}, {}, {}, false,{})
                    }
                }
            }
        }
    }
    private fun warmOriginalRenderer(context:Context) {
        // This is a separate, unmeasured native attempt, not one of the five
        // observations. CI97 default completed the durable demo before the
        // capture loop ever sampled red; cold M04 composition/asset/GPU setup
        // can consume B's short demo. Exercise the exact renderer first so
        // one-time setup is not confused with the visible demo interval.
        val (store,id)=resetOriginalAttempt(context)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            showOriginal(scenario,store)
            val deadline=SystemClock.elapsedRealtime()+8000
            var ready=false
            while(SystemClock.elapsedRealtime()<deadline){
                val marker=store.introSeen(M04Mission,id)
                val timing=store.load(M04Mission).timingOpen
                val frame=capture()
                ready=marker && timing && !frame.red
                frame.image.recycle()
                if(ready) break
                SystemClock.sleep(24)
            }
            assertTrue("Separate unmeasured M04 warm-up never reached native ready state",ready)
        }
    }
    @Test fun fiveOriginalNativeAttempts() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        warmOriginalRenderer(context)
        val rows=mutableListOf("attempt,launch_ns,first_visible_ns,last_visible_ns,first_interactive_ns,duration_ms,upper_bound_ms,marker,timing_open")
        for(i in 0 until 5){
            val (store,id)=resetOriginalAttempt(context)
            val samples=mutableListOf("before_ns,after_ns,red,marker_before,timing_open_before")
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { a->a.setContent { Box(Modifier.fillMaxSize()) } }
                SystemClock.sleep(120)
                val blank=capture()
                assertFalse(blank.red);blank.image.recycle()
                assertFalse("New original attempt already completed",store.introSeen(M04Mission,id))
                // Include all layout/start-up delay in the conservative upper bound
                // for each of the five independent measured attempts.
                val launch=SystemClock.elapsedRealtimeNanos()
                showOriginal(scenario,store)
                val deadline=SystemClock.elapsedRealtime()+8000
                var firstRed:Frame?=null
                var lastRed:Frame?=null
                var interactive:Frame?=null
                var redCount=0
                try {
                    // Do not compress PNG or write files while sampling: those operations
                    // can consume the short B demo and make a real frame disappear.
                    while(SystemClock.elapsedRealtime()<deadline){
                        val marker=store.introSeen(M04Mission,id)
                        val timing=store.load(M04Mission).timingOpen
                        val f=capture()
                        samples.add("${f.before},${f.after},${f.red},$marker,$timing")
                        if(f.red){
                            redCount++
                            if(firstRed==null) firstRed=f
                            val prior=lastRed
                            if(prior!=null && prior!==firstRed) prior.image.recycle()
                            lastRed=f
                        } else if(firstRed!=null && marker && timing){
                            // Non-red screenshot acquired only AFTER durable completion and
                            // the real input/timing gate became open. No early false-negative stop.
                            interactive=f
                            break
                        } else {
                            f.image.recycle()
                        }
                        SystemClock.sleep(24)
                    }
                    val first=firstRed
                    val last=lastRed
                    val ready=interactive
                    // Persist partial trace/screens even when an assumption fails.
                    if(first!=null) save(context,"baseline-m04-$i-first.png",first.image)
                    if(last!=null) save(context,"baseline-m04-$i-last-visible.png",last.image)
                    if(ready!=null) save(context,"baseline-m04-$i-interactive.png",ready.image)
                    java.io.File(context.filesDir,"baseline-m04-$i-trace.csv").writeText(samples.joinToString("\n")+"\n")
                    requireNotNull(first) { "Attempt $i: no native red-arrow frame in ${samples.size-1} samples" };requireNotNull(last) { "Attempt $i: no last red frame" };requireNotNull(ready) { "Attempt $i: no non-red frame after durable ready state" }
                    assertTrue("At least two independent visible samples required",redCount>=2 && last.time>first.time)
                    val duration=(ready.time-first.time)/1e6
                    val upper=(ready.after-launch)/1e6
                    // No invented minimum duration for defective B. Even including
                    // loading, scheduling and capture uncertainty, the original must
                    // end earlier than the unchanged approved C lower bound 4940 ms.
                    assertTrue("Original demo conservative upper bound: $upper; observed: $duration",
                        duration>0.0 && duration<=upper && upper<4940.0)
                    assertTrue(store.introSeen(M04Mission,id))
                    assertTrue(store.load(M04Mission).timingOpen)
                    rows.add("$i,$launch,${first.time},${last.time},${ready.time},$duration,$upper,true,true")
                } finally {
                    firstRed?.image?.recycle()
                    val last=lastRed
                    if(last!=null && last!==firstRed)last.image.recycle()
                    interactive?.image?.recycle()
                }
            }
        }
        java.io.File(context.filesDir,"baseline-m04-audit.csv").writeText(rows.joinToString("\n")+"\n")
    }
}

/** Real original M06 route: the first correct selection immediately advances
 * one task, demonstrating the old one-stage assessment before correction. */
class D048BaselineM06SingleStage {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun originalFirstAnswerAdvances() {
        val context=rule.activity.applicationContext
        val prefs=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        val mission=MissionRegistry.find("m06") as M06Mission
        val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
        rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",prior).commit())
            check(AppLanguage.select(context,AppLanguage.ES))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m06").performScrollTo().assertIsEnabled().performClick()
        val store=GameProgressStore(context)
        val before=store.resumeAttempt(mission)
        rule.onNodeWithTag("m06_play").performScrollTo().assertIsDisplayed().performClick()
        rule.mainClock.advanceTimeBy(3800L);rule.waitForIdle()
        fun screenshot(name:String) {
            val bmp=rule.onRoot().captureToImage().asAndroidBitmap()
            java.io.File(context.filesDir,name).outputStream().use{assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,it))}
        }
        val q=requireNotNull(before.current)
        val choice=rule.onNodeWithTag("m06_choice_"+q.crossing.name.lowercase()).performScrollTo().assertIsEnabled()
        screenshot("baseline-m06-first-question.png")
        choice.performTouchInput{click()}
        rule.waitUntil(5000){store.resumeAttempt(mission).revision==before.revision+1}
        rule.mainClock.advanceTimeBy(2500L);rule.waitForIdle()
        val after=store.resumeAttempt(mission)
        assertEquals(before.index+1,after.index)
        assertEquals(before.stars+1,after.stars)
        assertEquals(before.progress.completed+mission.taskId(q),after.progress.completed)
        assertEquals(before.progress.earned,after.progress.earned)
        screenshot("baseline-m06-next-question.png")
        java.io.File(context.filesDir,"baseline-m06-audit.csv").writeText("before_index,after_index,before_stars,after_stars\n${before.index},${after.index},${before.stars},${after.stars}\n")
    }
}
