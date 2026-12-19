package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class M06LessonTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()

    @Test fun M06_sharedLoopRestoresAcceptedAnswersAndAwardsOnlyOnce() {
        // Real MainActivity route, real production store and actual M05 prerequisite.
        // Earlier earned IDs are seeded only for this targeted M06 regression.
        val context=rule.activity.applicationContext
        val prefs=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
        val mission=MissionRegistry.find("m06") as M06Mission
        val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
        val store=GameProgressStore(context)
        rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",prior-M05Mission.required).commit())
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m06").performScrollTo().assertIsNotEnabled()
        assertFalse(store.isUnlocked(mission))
        rule.runOnIdle{check(prefs.edit().putStringSet("training_earned_tasks_v2",prior).commit())}
        rule.activityRule.scenario.recreate()
        assertTrue(store.isUnlocked(mission))
        rule.onNodeWithTag("mission_m06").performScrollTo().assertIsEnabled().performClick()
        val first=store.resumeAttempt(mission)

        fun node(choice:WindCrossing)=rule.onNodeWithTag("m06_choice_"+choice.name.lowercase())
        fun watch() {
            val state=store.resumeAttempt(mission)
            if(state.m06!!.stage==1)WindCrossing.entries.forEach{node(it).assertIsNotEnabled()}
            else repeat(2){rule.onNodeWithTag("m06_quality_$it").assertIsNotEnabled()}
            rule.onNodeWithTag("m06_play").performScrollTo().assertIsDisplayed().performClick()
            rule.mainClock.advanceTimeBy(if(state.current?.number==2)21000L else 11000L)
            rule.waitForIdle()
        }
        fun answerTag(tag:String) {
            val before=store.resumeAttempt(mission).revision
            rule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput{click()}
            rule.waitUntil(5000){store.resumeAttempt(mission).revision==before+1}
            rule.mainClock.advanceTimeBy(2500L)
            rule.waitUntil(10000) { store.resumeAttempt(mission).progress.outcome != null ||
                rule.onAllNodes(hasTestTag("m06_play") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            rule.waitForIdle()
        }
        fun answer(choice:WindCrossing)=answerTag("m06_choice_"+choice.name.lowercase())
        fun quality(q:TackChangeExercise)=answerTag("m06_quality_"+if(q.number==2||q.number==4)"1" else "0")
        watch()
        rule.onNodeWithText("¿Trasluchada o virada?").assertExists()
        rule.onNodeWithText("VIRADA").assertExists()
        rule.onNodeWithText("TRASLUCHADA").assertExists()
        rule.onNodeWithText("PROA").assertDoesNotExist()
        rule.onNodeWithText("POPA").assertDoesNotExist()
        val fitted = rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(fitted.isNotEmpty())
        fitted.forEach { assertTrue("Unexpected text wrap/clip: " + it.config, it.config[VelaTextFits]) }
        val before=store.load(mission)
        rule.onNodeWithTag("m06_play").performScrollTo().assertIsDisplayed().performClick()
        rule.mainClock.advanceTimeBy(if(first.current?.number==2)21000L else 11000L)
        rule.waitForIdle()
        val afterReplay = store.load(mission)
        assertEquals(before.lives, afterReplay.lives)
        assertEquals(before.stars, afterReplay.stars)
        assertEquals(before.completed, afterReplay.completed)
        assertEquals(before.earned, afterReplay.earned)
        assertEquals(first.revision, store.resumeAttempt(mission).revision)
        answer(WindCrossing.entries.single{it!=first.questions.first().crossing})
        assertEquals(2,store.load(mission).lives)
        assertTrue(store.load(mission).completed.isEmpty())
        watch();answer(first.questions[0].crossing)
        assertTrue(store.load(mission).completed.isEmpty())
        assertEquals(2,store.resumeAttempt(mission).m06!!.stage)
        assertEquals(0,store.load(mission).stars)
        assertEquals(prior,store.load(mission).earned)
        rule.activityRule.scenario.recreate()
        val restored=store.resumeAttempt(mission)
        assertEquals(first.attemptId,restored.attemptId)
        assertEquals(first.questions,restored.questions)
        assertEquals(0,restored.index)
        assertEquals(2,restored.m06!!.stage)
        assertEquals(2,restored.lives)
        quality(first.questions[0])
        assertEquals(setOf(mission.taskId(first.questions[0])),store.load(mission).completed)
        rule.onNodeWithTag("mission_home").performClick()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m06").performScrollTo().performClick()
        for(q in first.questions.drop(1)){watch();answer(q.crossing);quality(q)}
        val won=store.load(mission)
        assertEquals(3,won.stars)
        assertEquals(prior+mission.required,won.earned)
        rule.waitUntil(10000) { rule.onAllNodesWithText("Estrellas de la misión: 3 (+3)").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Estrellas de la misión: 3 (+3)").assertIsDisplayed()
        rule.onNodeWithText("Jugar otra vez").performScrollTo().performClick()
        val replay=store.resumeAttempt(mission)
        assertNotEquals(first.attemptId,replay.attemptId)
        assertNotEquals(first.m06!!.flipped,replay.m06!!.flipped)
        for(q in replay.questions){watch();answer(q.crossing);quality(q)}
        rule.waitUntil(10000) { rule.onAllNodesWithText("Estrellas de la misión: 4 (+1)").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Estrellas de la misión: 4 (+1)").assertIsDisplayed()
        assertEquals(won.earned,store.load(mission).earned)
        assertEquals(37,store.load(mission).permanentStars)
        rule.onNodeWithTag("next_mission").performScrollTo().performClick()
        rule.onNodeWithTag("m07_field").assertIsDisplayed()
    }

    private val context get()=rule.activity.applicationContext
    private val mission get()=MissionRegistry.find("m06") as M06Mission
    private fun store()=GameProgressStore(context,AppLanguage.restore(context))
    private fun state()=store().resumeAttempt(mission)

    @After fun resetLocale() {
        rule.mainClock.autoAdvance=true
        check(AppLanguage.select(context,AppLanguage.ES))
    }

    private fun enter(language:AppLanguage=AppLanguage.ES,flipped:Boolean=false) {
        rule.mainClock.autoAdvance=true
        if(rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        val prior=MissionRegistry.missions.takeWhile{it.storageKey!="m06"}.flatMap{it.required}.toSet()
        rule.runOnIdle {
            check(context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true).putStringSet("training_earned_tasks_v2",prior).commit())
            check(AppLanguage.select(context,language))
            val local=GameProgressStore(context,language)
            local.newAttempt(mission)
            if(flipped)local.newAttempt(mission)
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m06").performScrollTo().assertIsEnabled().performClick()
        assertEquals(flipped,state().m06!!.flipped)
    }

    // Expected assessment is the approved fixed mapping, not a production choice index.
    private fun correctKind(q:TackChangeExercise)=if(q.number<=2)"m06_choice_proa" else "m06_choice_popa"
    private fun correctQuality(q:TackChangeExercise)=if(q.number==2||q.number==4)"m06_quality_1" else "m06_quality_0"
    private fun opposite(tag:String)=when(tag) {
        "m06_choice_proa"->"m06_choice_popa"
        "m06_choice_popa"->"m06_choice_proa"
        "m06_quality_0"->"m06_quality_1"
        "m06_quality_1"->"m06_quality_0"
        else->error("unexpected choice")
    }
    private fun duration(q:TackChangeExercise)=if(q.number==2)20000L else 10000L
    private fun assertLocked() {
        val tags=if(state().m06!!.stage==1)listOf("m06_choice_proa","m06_choice_popa")
            else listOf("m06_quality_0","m06_quality_1")
        tags.forEach{rule.onNodeWithTag(it).assertIsNotEnabled()}
    }
    private fun watchCurrent() {
        assertLocked()
        val before=state()
        rule.onNodeWithTag("m06_play").performScrollTo().assertIsEnabled().performClick()
        rule.mainClock.advanceTimeBy(duration(requireNotNull(before.current))+1000L)
        rule.waitForIdle()
        assertTrue(state().m06!!.observed)
        assertEquals(before.revision,state().revision)
        assertEquals(before.stars,state().stars)
        assertEquals(before.lives,state().lives)
    }
    private fun choose(tag:String) {
        val before=state().revision
        rule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput{click()}
        rule.waitUntil(5000){state().revision==before+1}
        rule.mainClock.advanceTimeBy(3000L)
        rule.waitUntil(10000) { state().progress.outcome != null ||
            rule.onAllNodes(hasTestTag("m06_play") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }

    @Test fun twoStageObservationAndErrorGateAllCases() {
        enter()
        val original=state()
        val order=original.questions
        assertEquals(setOf(1,2,3,4),order.map{it.number}.toSet())
        for((index,q) in order.withIndex()) {
            assertEquals(q,state().current)
            assertEquals(1,state().m06!!.stage)
            watchCurrent()
            val before=state()
            choose(correctKind(q))
            assertEquals(2,state().m06!!.stage)
            assertEquals(before.index,state().index)
            assertEquals(before.stars,state().stars)
            assertEquals(before.lives,state().lives)
            assertEquals(before.progress.completed,state().progress.completed)
            if(index==0) {
                choose(opposite(correctQuality(q)))
                assertEquals(2,state().lives)
                assertEquals(2,state().m06!!.stage)
                assertEquals(before.index,state().index)
                assertFalse(state().m06!!.observed)
                assertLocked()
                watchCurrent()
            }
            choose(correctQuality(q))
            assertTrue(store().load(mission).completed.contains(mission.taskId(q)))
        }
        assertEquals(3,store().score(mission))
        assertEquals(3,store().load(mission).lives)
        assertEquals(mission.required,store().load(mission).completed)
    }

    private fun exportFrame(name:String) {
        val node=rule.onNodeWithTag("m06_trajectory_field",useUnmergedTree=true).assertIsDisplayed()
        val bitmap=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try { C00PixelEvidence.record(rule.activity,name,bitmap,mapOf("field" to node.fetchSemanticsNode())) }
        finally { bitmap.recycle() }
    }

    @Test fun realPlaybackFramesAndBothTacks() {
        // Actual rendered frames on both attempt orientations. Keep the viewport
        // fixed while stepping virtual time; no frozen-clock scrolling.
        // This is a pixel-motion/observation test, not a real-clock duration trace.
        for(flipped in listOf(false,true)) {
            enter(flipped=flipped)
            for(q in state().questions) {
                val before=state()
                val play=rule.onNodeWithTag("m06_play").performScrollTo().assertIsDisplayed().assertIsEnabled()
                val field=rule.onNodeWithTag("m06_trajectory_field",useUnmergedTree=true).assertIsDisplayed()
                val initial=field.captureToImage().asAndroidBitmap()
                val key="c05-"+q.number+"-"+if(flipped)"mirror" else "base"
                try {
                    exportFrame(key+"-initial")
                    rule.mainClock.autoAdvance=false
                    play.performTouchInput{click(center)}
                    repeat(4){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                    rule.mainClock.advanceTimeBy(duration(q)/2)
                    rule.waitForIdle()
                    assertFalse(state().m06!!.observed)
                    assertLocked()
                    val middle=field.captureToImage().asAndroidBitmap()
                    try {
                        assertFalse("real yacht pixels must move "+key,initial.sameAs(middle))
                        exportFrame(key+"-middle")
                        rule.mainClock.advanceTimeBy(duration(q)/2+1000L)
                        // A batched virtual advance does not guarantee a native Canvas draw.
                        // Pump the final rendered frame and its following frame callback.
                        repeat(4){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
                        assertTrue(state().m06!!.observed)
                        val end=field.captureToImage().asAndroidBitmap()
                        try {
                            assertFalse("initial/final "+key,initial.sameAs(end))
                            assertFalse("middle/final "+key,middle.sameAs(end))
                            exportFrame(key+"-final")
                        } finally { end.recycle() }
                    } finally { middle.recycle() }
                    assertEquals(before.revision,state().revision)
                    assertEquals(before.stars,state().stars)
                } finally { initial.recycle();rule.mainClock.autoAdvance=true }
                choose(correctKind(q))
                choose(correctQuality(q))
            }
            assertEquals(4,store().score(mission))
        }
    }


    // Actual OS interruption in a dedicated clean emulator. The host observes a
    // durable snapshot AND the same live PID, kills it, then starts restore.
    @Test fun processDeathPersistence() {
        val phase=InstrumentationRegistry.getArguments().getString("velaDeathPhase") ?: "local"
        val file=java.io.File(context.filesDir,"m06-death-oracle.txt")
        fun snapshot():List<String> {
            val a=state()
            return listOf(requireNotNull(a.attemptId),a.revision.toString(),a.lives.toString(),
                a.stars.toString(),a.index.toString(),a.questions.toString(),
                a.progress.completed.sorted().joinToString(","),store().earnedTaskIds().sorted().joinToString(","),
                store().score(mission).toString(),a.progress.taskHadError.toString(),requireNotNull(a.m06).encode())
        }
        try {
            if(phase=="local" || phase.startsWith("seed-")) {
                enter()
                val q=requireNotNull(state().current)
                watchCurrent()
                choose(correctKind(q))
                choose(opposite(correctQuality(q)))
                assertEquals(2,state().m06!!.stage)
                assertEquals(2,state().lives)
                assertEquals(0,state().stars)
                if(phase=="seed-complete") watchCurrent()
                else {
                    val play=rule.onNodeWithTag("m06_play").performScrollTo().assertIsEnabled()
                    rule.mainClock.autoAdvance=false
                    play.performTouchInput { click(center) }
                    rule.mainClock.advanceTimeBy(1000L)
                    rule.waitForIdle()
                    assertFalse(state().m06!!.observed)
                    assertLocked()
                }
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
                    android.os.SystemClock.sleep(90000)
                    fail("Host did not kill living M06 process")
                }
            } else {
                check(phase=="restore-pending" || phase=="restore-complete")
                val expected=file.readLines()
                assertNotEquals("OS process must change",expected.first().toInt(),android.os.Process.myPid())
                assertEquals(expected.drop(1),snapshot())
                rule.onNodeWithTag("home_play").performScrollTo().performClick()
                rule.onNodeWithTag("mission_m06").performScrollTo().assertIsEnabled().performClick()
                assertEquals(2,state().m06!!.stage)
                assertEquals(2,state().lives)
                assertTrue(state().progress.taskHadError)
                if(phase=="restore-pending") {
                    assertFalse(state().m06!!.observed)
                    assertLocked()
                    watchCurrent()
                } else {
                    assertTrue(state().m06!!.observed)
                    rule.onNodeWithTag("m06_quality_0").assertIsEnabled()
                    rule.onNodeWithTag("m06_quality_1").assertIsEnabled()
                }
                val before=state()
                val q=requireNotNull(before.current)
                choose(correctQuality(q))
                assertEquals(before.index+1,state().index)
                assertEquals(before.stars,state().stars)
                assertEquals(before.progress.completed+mission.taskId(q),state().progress.completed)
                // The interrupted task had an error: correction adds neither a heart nor a star.
                assertEquals(2,state().lives)
                assertEquals(expected[8],store().earnedTaskIds().sorted().joinToString(","))
            }
        } finally { rule.mainClock.autoAdvance=true }
    }

    @Test fun lifecycleReplayAndActiveTime() {
        enter()
        val before=state()
        val play=rule.onNodeWithTag("m06_play").performScrollTo().assertIsDisplayed()
        try {
            rule.mainClock.autoAdvance=false
            play.performTouchInput{click(center)}
            rule.mainClock.advanceTimeByFrame()
            rule.mainClock.advanceTimeBy(1000L)
            rule.waitForIdle()
            assertFalse(state().m06!!.observed)
            assertFalse(store().load(mission).timingOpen)
            rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            rule.mainClock.advanceTimeBy(25000L)
            assertFalse(state().m06!!.observed)
            assertFalse(store().load(mission).timingOpen)
            assertEquals(before.progress.activeMillis,store().load(mission).activeMillis)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            repeat(3){rule.mainClock.advanceTimeByFrame();rule.waitForIdle()}
            assertLocked()
        } finally {rule.mainClock.autoAdvance=true}
        watchCurrent()
        assertEquals(before.attemptId,state().attemptId)
        assertEquals(before.revision,state().revision)
        val q=requireNotNull(state().current)
        choose(correctKind(q))
        val stage2=state()
        rule.activityRule.scenario.recreate()
        assertEquals(stage2.m06,state().m06)
        assertEquals(stage2.questions,state().questions)
        assertEquals(stage2.stars,state().stars)
        assertEquals(stage2.lives,state().lives)
    }

    private fun visibleText(expected:String) {
        fun norm(s:String)=s.replace(Regex("\\s+")," ").trim()
        val nodes=rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),useUnmergedTree=true).fetchSemanticsNodes()
        assertTrue("approved displayed text: "+expected,nodes.any{n->
            n.config[SemanticsProperties.Text].any{norm(it.text)==norm(expected)}
        })
    }

    @Test fun fourLocalesQuestionsBoundsAndAudio() {
        val approved=mapOf(
            AppLanguage.ES to listOf("¿Trasluchada o virada?","TRASLUCHADA","VIRADA","¿Cómo cambia la velocidad?","PÉRDIDA MODERADA","PÉRDIDA ACENTUADA","¿Cómo pasa la botavara?","PASO SUAVE","PASO BRUSCO"),
            AppLanguage.EN to listOf("Gybe or tack?","GYBE","TACK","How does the speed change?","MODERATE LOSS","MARKED LOSS","How does the boom swing?","SMOOTH SWING","ABRUPT SWING"),
            AppLanguage.FR to listOf("Empannage ou virement ?","EMPANNAGE","VIREMENT","Comment évolue la vitesse ?","PERTE MODÉRÉE","PERTE MARQUÉE","Comment passe la bôme ?","PASSAGE FLUIDE","PASSAGE BRUSQUE"),
            AppLanguage.RU to listOf("Поворот фордевинд или оверштаг?","ФОРДЕВИНД","ОВЕРШТАГ","Как меняется скорость?","УМЕРЕННАЯ ПОТЕРЯ","СИЛЬНАЯ ПОТЕРЯ","Как переходит гик?","ПЛАВНЫЙ ПЕРЕХОД","РЕЗКИЙ ПЕРЕБРОС"))
        val voices=listOf("m06.question","m06.virada","m06.trasluchada","m06.quality.tack.question",
            "m06.quality.tack.moderate","m06.quality.tack.accentuated","m06.quality.gybe.question",
            "m06.quality.gybe.controlled","m06.quality.gybe.abrupt","m06.explain.tack","m06.explain.tack_loss",
            "m06.explain.gybe","m06.explain.gybe_abrupt")
        for((language,words) in approved) {
            enter(language)
            val audio=AudioController(context)
            try {
                for(id in voices)assertNotNull(language.tag+"/"+id,audio.library?.voice(id,language.tag))
                rule.runOnIdle {
                    audio.setSettings(SoundPreferences(voice=true,effects=true))
                    assertTrue(audio.playVoice("m06.quality.tack.question",language.tag))
                    audio.stop()
                }
            } finally {rule.runOnIdle{audio.stop()}}
            visibleText(words[0])
            rule.onNodeWithTag("m06_choice_popa").assertContentDescriptionEquals(words[1])
            rule.onNodeWithTag("m06_choice_proa").assertContentDescriptionEquals(words[2])
            val q=requireNotNull(state().current)
            watchCurrent()
            choose(correctKind(q))
            val offset=if(q.number<=2)3 else 6
            visibleText(words[offset])
            rule.onNodeWithTag("m06_quality_0").assertContentDescriptionEquals(words[offset+1])
            rule.onNodeWithTag("m06_quality_1").assertContentDescriptionEquals(words[offset+2])
            val a=rule.onNodeWithTag("m06_quality_0").performScrollTo().assertIsDisplayed().fetchSemanticsNode()
            val b=rule.onNodeWithTag("m06_quality_1").performScrollTo().assertIsDisplayed().fetchSemanticsNode()
            assertTrue(kotlin.math.abs(a.size.width-b.size.width)<=1)
            assertTrue(kotlin.math.abs(a.size.height-b.size.height)<=1)
            val fitted=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true).fetchSemanticsNodes()
            assertTrue(fitted.isNotEmpty())
            fitted.forEach{assertTrue(language.tag+": "+it.config,it.config[VelaTextFits])}
        }
    }

    @Test fun lossRestartAndLegacyResultsRemainReadable() {
        enter()
        val original=state()
        val prior=original.progress.earned
        repeat(3) {
            watchCurrent()
            choose(opposite(correctKind(requireNotNull(state().current))))
        }
        val lost=store().load(mission)
        assertEquals(0,lost.lives)
        assertEquals(0,lost.stars)
        assertEquals(AttemptOutcome.LOSS,lost.outcome)
        assertEquals(prior,lost.earned)
        rule.activityRule.scenario.recreate()
        assertEquals(lost.result,store().load(mission).result)
        rule.onNodeWithText("Jugar otra vez").performScrollTo().assertIsDisplayed().performClick()
        val fresh=state()
        assertNotEquals(original.attemptId,fresh.attemptId)
        assertEquals(1,fresh.m06!!.stage)
        assertEquals(3,fresh.lives)
        assertEquals(0,fresh.stars)
        assertEquals(prior,fresh.progress.earned)
        // Old attempts/results are covered independently by M06StageStorageTest;
        // never clear a user's existing history to force a new marker.
    }
}
