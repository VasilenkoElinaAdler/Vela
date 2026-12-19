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
    @Test fun fiveOriginalNativeAttempts() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val prior=PartsMission.TOP.required+PartsMission.SIDE.required+M03Mission.required
        val prefs=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        val rows=mutableListOf("attempt,first_visible_ns,first_interactive_ns,duration_ms,marker,timing_open")
        for(i in 0 until 5){
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",prior).commit())
            check(AppLanguage.select(context,AppLanguage.ES))
            val store=GameProgressStore(context,AppLanguage.ES)
            val id=requireNotNull(store.newAttempt(M04Mission).attemptId)
            val samples=mutableListOf("before_ns,after_ns,red")
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { a->a.setContent { Box(Modifier.fillMaxSize()) } }
                SystemClock.sleep(120)
                val blank=capture()
                assertFalse(blank.red);blank.image.recycle()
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
                val deadline=SystemClock.elapsedRealtime()+8000
                var start:Long?=null
                var stop:Long?=null
                var middle=false
                while(SystemClock.elapsedRealtime()<deadline){
                    val f=capture()
                    try {
                        samples.add("${f.before},${f.after},${f.red}")
                        if(start==null&&f.red){start=f.time;save(context,"baseline-m04-$i-first.png",f.image)}
                        val first=start
                        if(first!=null&&f.red&&!middle&&(f.time-first)>650_000_000L){
                            middle=true;save(context,"baseline-m04-$i-motion.png",f.image)
                        }
                        if(first!=null&&!f.red){stop=f.time;save(context,"baseline-m04-$i-interactive.png",f.image);break}
                    } finally {f.image.recycle()}
                    SystemClock.sleep(24)
                }
                val first=requireNotNull(start);val end=requireNotNull(stop)
                val duration=(end-first)/1e6
                assertTrue("Original visible demo must reproduce approved timing defect: $duration",duration in 500.0..4939.0)
                assertTrue(middle)
                val timingDeadline=SystemClock.elapsedRealtime()+1000
                while(!store.load(M04Mission).timingOpen&&SystemClock.elapsedRealtime()<timingDeadline)SystemClock.sleep(20)
                assertTrue(store.introSeen(M04Mission,id))
                assertTrue(store.load(M04Mission).timingOpen)
                rows.add("$i,$first,$end,$duration,true,true")
                java.io.File(context.filesDir,"baseline-m04-$i-trace.csv").writeText(samples.joinToString("\n")+"\n")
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
