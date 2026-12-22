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
        complete(m06,{q ->
            node("m06_play").assertTextEquals(watches[language.ordinal]).performClick()
            rule.mainClock.advanceTimeBy(if(q.number==2)21000L else 11000L)
            rule.waitForIdle()
            accept(m06){tap("m06_choice_"+if(q.number<=2)"proa" else "popa")}
            accept(m06){tap("m06_quality_"+if(q.number==2||q.number==4)"1" else "0")}
        })
        complete(m07,{q -> accept(m07){tap("m07_choice_"+q.pose.setting.name.lowercase())}},false)
        assertEquals(MissionRegistry.taskIds,seen)
        assertEquals(43,store.totalScore())
        assertEquals(43,store.earnedTaskIds().size)
        for(other in AppLanguage.entries.filter{it!=language}) assertEquals(0,GameProgressStore(context,other).totalScore())
    }
}
