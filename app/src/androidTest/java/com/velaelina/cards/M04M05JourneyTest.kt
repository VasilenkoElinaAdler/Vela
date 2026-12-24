package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class M04M05JourneyTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val context get()=rule.activity.applicationContext
    private val store get()=GameProgressStore(context)

    private fun seed(earned:Set<String>) {
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",earned).commit())
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
    }

    private fun prior()=PartsMission.TOP.required+PartsMission.SIDE.required+M03Mission.required

    @Test fun M04_realTillerAllFourAndRestoredIntro() {
        seed(prior())
        rule.onNodeWithTag("mission_m05").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithTag("mission_m04").performScrollTo().assertIsEnabled().performClick()
        val first=store.resumeAttempt(M04Mission)
        // D046 / C04: do not hand off before the full visible introduction,
        // durable marker and rendered interactive field. Bound the wait, not the phases.
        rule.waitUntil(10_000){store.introSeen(M04Mission,first.attemptId!!) && store.load(M04Mission).timingOpen}
        assertEquals(0,store.load(M04Mission).stars)
        assertEquals(3,store.load(M04Mission).lives)

        // Independent source-space coordinates: hull center (382,608);
        // neutral internal caña grasp is 74 logical units below center.
        fun steer(q:SteeringTask,correct:Boolean) {
            val field=rule.onNodeWithTag("m04_steering_field").assertIsDisplayed()
            val ratio=field.fetchSemanticsNode().size.width/767f
            val a=Math.toRadians(q.start.toDouble())
            fun point(x:Float,y:Float)=Offset(
                382f+x*cos(a).toFloat()-y*sin(a).toFloat(),
                608f+x*sin(a).toFloat()+y*cos(a).toFloat())*ratio
            val side=(if(q.goal>q.start)-1f else 1f)*(if(correct)1f else -1f)
            val rotated=abs(q.goal-q.start)>30f
            val move=if(correct&&rotated)90f else 55f
            val hold=if(!correct)450L else if(rotated)1350L else 780L
            val before=store.resumeAttempt(M04Mission).revision
            rule.mainClock.autoAdvance=false
            try {
                field.performTouchInput{down(point(0f,74f));moveTo(point(side*move,74f))}
                rule.mainClock.advanceTimeBy(hold)
                field.performTouchInput{up()}
                rule.mainClock.advanceTimeBy(100L)
            }finally{rule.mainClock.autoAdvance=true}
            rule.waitUntil(5000){store.resumeAttempt(M04Mission).revision==before+1}
            rule.mainClock.advanceTimeBy(2500L)
        }
        steer(first.questions.first(),false)
        assertEquals(2,store.load(M04Mission).lives)
        assertEquals(0,store.load(M04Mission).stars)
        for((i,q) in first.questions.withIndex()) {
            steer(q,true)
            assertEquals(i,store.load(M04Mission).stars)
            if(i==0) {
                rule.activityRule.scenario.recreate()
                val restored=store.resumeAttempt(M04Mission)
                assertEquals(first.questions,restored.questions)
                assertEquals(1,restored.index)
                assertTrue(store.introSeen(M04Mission,first.attemptId!!))
            }
        }
        assertEquals(24,store.load(M04Mission).permanentStars)
        rule.onNodeWithText("Estrellas de la misión: 3 (+3)").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("next_mission").performScrollTo().performClick()
        rule.onNodeWithTag("m05_choice_0").assertExists()
    }

    @Test fun M05_realEightQuestionsRestoreChoicesAndUnlockM06() {
        seed(prior()+M04Mission.required)
        rule.onNodeWithTag("mission_m06").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithTag("mission_m05").performScrollTo().assertIsEnabled().performClick()
        val first=store.resumeAttempt(M05Mission)
        fun answer(q:CoursePrompt,correct:Boolean) {
            val index=if(q.correctOnLeft==correct)0 else 1
            val revision=store.resumeAttempt(M05Mission).revision
            rule.onNodeWithTag("m05_choice_"+index).performScrollTo().assertIsDisplayed().assertIsEnabled()
                .performTouchInput{click()}
            rule.waitUntil(5000){store.resumeAttempt(M05Mission).revision==revision+1}
            rule.mainClock.advanceTimeBy(3000L)
        }
        answer(first.questions[0],false)
        assertEquals(2,store.load(M05Mission).lives)
        assertEquals(0,store.load(M05Mission).stars)
        for((i,q) in first.questions.withIndex()) {
            answer(q,true)
            assertEquals(i,store.load(M05Mission).stars)
            if(i==0) {
                rule.activityRule.scenario.recreate()
                val restored=store.resumeAttempt(M05Mission)
                assertEquals(first.questions,restored.questions)
                assertEquals(1,restored.index)
                assertEquals(2,restored.lives)
                rule.onNodeWithTag("mission_home").performClick()
                rule.onNodeWithTag("home_play").performScrollTo().performClick()
                rule.onNodeWithTag("mission_m05").performScrollTo().performClick()
            }
        }
        assertEquals(32,store.load(M05Mission).permanentStars)
        rule.onNodeWithText("Estrellas de la misión: 7 (+7)").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Jugar otra vez").performScrollTo().performClick()
        val replay=store.resumeAttempt(M05Mission)
        assertNotEquals(first.attemptId,replay.attemptId)
        for(q in replay.questions)answer(q,true)
        assertEquals(33,store.load(M05Mission).permanentStars)
        rule.onNodeWithText("Estrellas de la misión: 8 (+1)").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("next_mission").performScrollTo().performClick()
        rule.onNodeWithTag("m06_play").assertExists()
    }
}
