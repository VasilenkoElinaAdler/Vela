package com.velaelina.cards

import android.content.Context
import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.test.platform.app.InstrumentationRegistry
import java.security.MessageDigest
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** Actual production route, deterministic persisted v5 order in dedicated QA emulator only. */
class C03M05GeometryTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context get() = rule.activity.applicationContext
    private val prefs get() = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
    // Fixed oracle, not inferred from CourseExercise.mirrored or cazar.
    private val rightToLeft = setOf("02", "04", "06", "07")
    private val below = setOf("01", "02", "05", "07")

    private fun open(id: String, left: Boolean, language: AppLanguage = AppLanguage.ES) {
        // Activity recreation restores the old route. Return HOME before reseeding.
        if (rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        rule.runOnIdle {
            check(prefs.edit().clear().putBoolean("training_migrated_v2", true)
                .putStringSet("training_earned_tasks_v2", PartsMission.TOP.required + PartsMission.SIDE.required + M03Mission.required + M04Mission.required)
                .putString("app_locale_v1", language.tag).commit())
            val store = GameProgressStore(context, language)
            store.newAttempt(M05Mission)
            val suffix = if (left) "L" else "R"
            val order = (listOf(id) + (1..8).map { "%02d".format(java.util.Locale.ROOT, it) }.filter { it != id })
                .joinToString(",") { "course_change.$it:$suffix" }
            val key = if (language == AppLanguage.ES) "training_order_v4_m05" else "l10n_v1_${language.tag}_training_order_v4_m05"
            check(prefs.edit().putString(key, order).commit())
            check(store.resumeAttempt(M05Mission).current == CoursePrompt(CourseExercise.entries.single { it.id == "course_change.$id" }, left))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m05").performScrollTo().performClick()
    }

    private fun upper(role: String) = rule.onNodeWithTag("m05_upper_$role", useUnmergedTree = true)

    private fun geometry(id: String) {
        val start = upper("start").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val target = upper("target").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val arrowNode = upper("arrow").assertIsDisplayed()
        val arrow = arrowNode.fetchSemanticsNode().boundsInRoot
        val startLabel = upper("start_label").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val targetLabel = upper("target_label").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val rtl = id in rightToLeft
        assertEquals("start/target slots $id", rtl, start.center.x > target.center.x)
        assertEquals("caption order $id", rtl, startLabel.center.x > targetLabel.center.x)
        assertTrue(arrow.center.x > minOf(start.center.x, target.center.x) && arrow.center.x < maxOf(start.center.x, target.center.x))
        // Actual arrow pixels: asymmetric filled head at one end; curve lies
        // on the approved side of its endpoint chord. Colour tolerance fixed.
        val bitmap = arrowNode.captureToImage()
        val pixels = bitmap.toPixelMap()
        val ink = mutableListOf<Pair<Float, Float>>()
        for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
            val p = pixels[x, y].toArgb()
            if (abs(Color.red(p)-226) <= 24 && abs(Color.green(p)-201) <= 24 && abs(Color.blue(p)-255) <= 24)
                ink += (x+.5f)/bitmap.width to (y+.5f)/bitmap.height
        }
        assertTrue("actual arrow visible", ink.isNotEmpty())
        val leftInk = ink.count { it.first < .25f }
        val rightInk = ink.count { it.first > .75f }
        assertTrue("non-symmetric head $id", leftInk != rightInk)
        assertEquals("actual arrowhead direction $id", rtl, leftInk > rightInk)
        val mid = ink.filter { it.first in 0.4f..0.6f }.map { it.second }
        val ends = ink.filter { it.first < .16f || it.first > .84f }.map { it.second }
        assertTrue(mid.isNotEmpty() && ends.isNotEmpty())
        assertEquals("actual curve above/below $id", id in below, mid.average() > ends.average())
    }

    @Test fun mirroredUpperSlotsArrowAndLabels() {
        // Soft collection ensures all four known failing cases are reported.
        val failures = mutableListOf<String>()
        for (id in (1..8).map { "%02d".format(java.util.Locale.ROOT, it) }) {
            open(id, true)
            try { geometry(id) } catch (e: AssertionError) { failures += "$id: ${e.message}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun photoScenariosAndUnchangedControls() {
        val failures = mutableListOf<String>()
        for (id in listOf("02", "06", "03")) for (left in listOf(true, false)) {
            open(id, left)
            try { geometry(id) } catch (e: AssertionError) { failures += "$id/$left: ${e.message}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }


    // The existing shell-owned capture path survives instrumentation uninstall.
    // These are actual screenshots, not C00 frame-token matched captures.
    private fun export(name: String) {
        rule.waitForIdle()
        val nodes = listOf("start", "target", "arrow", "wind", "start_label", "target_label")
            .associateWith { upper(it).fetchSemanticsNode() }
        val bitmap = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try { C00PixelEvidence.record(rule.activity, name, bitmap, nodes) } finally { bitmap.recycle() }
    }

    private fun answer(store: GameProgressStore, index: Int) {
        val revision = store.resumeAttempt(M05Mission).revision
        rule.onNodeWithTag("m05_choice_" + index).performScrollTo().assertIsEnabled().performTouchInput { click() }
        rule.waitUntil(5000) { store.resumeAttempt(M05Mission).revision == revision + 1 }
        rule.mainClock.advanceTimeBy(3000L)
        rule.waitForIdle()
    }

    @Test fun allEightTasksAndBothPlacements() {
        for (left in listOf(true,false)) {
            // Preserve all 16 actual presentations, but use two complete attempts
            // rather than recreating the Activity and clearing state 16 times.
            open("01",left)
            val store = GameProgressStore(context)
            val questions = store.resumeAttempt(M05Mission).questions
            for ((i,q) in questions.withIndex()) {
                val id = q.task.id.substringAfterLast('.')
                geometry(id)
                export("c03-es-" + id + "-" + if(left) "l" else "r")
                for (index in 0..1) rule.onNodeWithTag("m05_choice_" + index).performScrollTo()
                    .assertIsDisplayed().assertIsEnabled()
                answer(store, if(left) 0 else 1)
                assertEquals(i+1,store.load(M05Mission).stars)
            }
            assertEquals(8,store.load(M05Mission).stars)
        }
    }

    @Test fun errorRetryRestoreAndScores() {
        open("07",true)
        val store = GameProgressStore(context)
        val before = store.resumeAttempt(M05Mission)
        answer(store,1)
        val error = store.resumeAttempt(M05Mission)
        assertEquals(2,error.lives)
        assertEquals(0,error.stars)
        assertEquals(before.questions,error.questions)
        assertEquals(before.index,error.index)
        assertTrue(error.progress.taskHadError)
        assertEquals(before.progress.earned,error.progress.earned)
        rule.activityRule.scenario.recreate()
        val restored = store.resumeAttempt(M05Mission)
        assertEquals(before.attemptId,restored.attemptId)
        assertEquals(error.questions,restored.questions)
        assertEquals(error.revision,restored.revision)
        assertTrue(restored.progress.taskHadError)
        rule.onNodeWithTag("mission_home").performClick()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m05").performScrollTo().performClick()
        geometry("07")
        answer(store,0)
        assertEquals(2,store.load(M05Mission).lives)
        assertEquals(0,store.load(M05Mission).stars)
        assertEquals(setOf("course_change.07"),store.load(M05Mission).completed)
        assertEquals(before.progress.earned,store.load(M05Mission).earned)
    }

    @Test fun allLocalesAndBounds() {
        val pairs = mapOf("01" to (2 to 1), "02" to (1 to 0), "03" to (0 to 1),
            "04" to (1 to 2), "05" to (2 to 0), "06" to (0 to 2), "07" to (2 to 0), "08" to (0 to 2))
        // Exact approved D040 rows 27–29, independent of production label selection.
        val words = mapOf(
            AppLanguage.EN to listOf("CLOSE-HAULED","BEAM REACH","BROAD REACH"),
            AppLanguage.FR to listOf("PRÈS","TRAVERS","GRAND LARGUE"),
            AppLanguage.RU to listOf("БЕЙДЕВИНД","ГАЛФВИНД","БАКШТАГ"))
        // ES already has 16 cases above. All 8 IDs in each remaining locale,
        // with both answer placements represented, and exact bounds/words.
        for ((language,labels) in words) {
            val left = language != AppLanguage.FR
            open("01",left,language)
            val store = GameProgressStore(context,language)
            for (q in store.resumeAttempt(M05Mission).questions) {
                val id = q.task.id.substringAfterLast('.')
                geometry(id)
                val pair = requireNotNull(pairs[id])
                for((role,label) in listOf("start_label" to labels[pair.first],"target_label" to labels[pair.second])) {
                    val text=rule.onNode(hasText(label) and hasAnyAncestor(hasTestTag("m05_upper_"+role)),
                        useUnmergedTree=true)
                    text.assertTextEquals(label).assertIsDisplayed()
                }
                val fitted = rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true).fetchSemanticsNodes()
                assertTrue(fitted.isNotEmpty())
                fitted.forEach { assertTrue(language.tag + "/" + id,it.config[VelaTextFits]) }
                export("c03-" + language.tag + "-" + id + "-" + if(left) "l" else "r")
                val a = rule.onNodeWithTag("m05_choice_0").performScrollTo().assertIsEnabled().fetchSemanticsNode()
                val b = rule.onNodeWithTag("m05_choice_1").performScrollTo().assertIsEnabled().fetchSemanticsNode()
                assertTrue(abs(a.size.width-b.size.width)<=1)
                assertTrue(abs(a.size.height-b.size.height)<=1)
                answer(store,if(left) 0 else 1)
            }
            assertEquals(8,store.load(M05Mission).stars)
        }
    }

    @Test fun m06LegacyRendererUnchanged() {
        for (exercise in TackChangeExercise.entries) {
            val audio = AudioController(context)
            try {
                rule.activityRule.scenario.recreate()
                rule.runOnIdle {
                    rule.activity.setContent {
                        MaterialTheme(typography=VelaTypography) { TackChangeScreen(exercise,audio,{},{}) }
                    }
                }
                rule.onNodeWithTag("m06_choice_proa").assertIsNotEnabled()
                rule.onNodeWithTag("m06_choice_popa").assertIsNotEnabled()
                rule.onAllNodesWithTag("m05_upper_start",useUnmergedTree=true).assertCountEquals(0)
                rule.onNodeWithTag("m06_play").performScrollTo().performClick()
                rule.mainClock.advanceTimeBy(3800L)
                rule.waitForIdle()
                rule.onNodeWithTag("m06_choice_proa").assertIsEnabled()
                rule.onNodeWithTag("m06_choice_popa").assertIsEnabled()
                rule.onNodeWithTag("m06_choice_"+exercise.crossing.name.lowercase()).performScrollTo().performTouchInput { click() }
                rule.onNodeWithTag("m06_choice_proa").assertIsNotEnabled()
                rule.onNodeWithTag("m06_choice_popa").assertIsNotEnabled()
            } finally { rule.runOnIdle { audio.stop() } }
        }
    }

    @Test fun originalAssetsAndOfflineNavigation() {
        val expected = mapOf(
            R.drawable.m05_hull to "573f739af051a63448d95a2a4b54a825865f8b702289bc6a8d7c3cb77e171d92",
            R.drawable.m05_main to "28b30d73d3aea9a83180dd7da96c9eaf4aa84df7d7bd6b2a2e3bf36f86700870",
            R.drawable.m05_jib to "9ac46b1cc9c8bac4422ee02cf0166cf3daa58dae744a87f27816a8ecab093551")
        for ((res,hash) in expected) {
            val bytes=context.resources.openRawResource(res).use { it.readBytes() }
            val digest=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            assertEquals(hash,digest)
            val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size)
            try { assertEquals(1026,bitmap.width); assertEquals(1026,bitmap.height) } finally { bitmap.recycle() }
        }
        open("02",false)
        val store = GameProgressStore(context)
        val before = store.resumeAttempt(M05Mission)
        rule.onNodeWithTag("mission_home").performClick()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_m05").performScrollTo().performClick()
        geometry("02")
        val after = store.resumeAttempt(M05Mission)
        assertEquals(before.attemptId,after.attemptId)
        assertEquals(before.questions,after.questions)
        assertEquals(before.revision,after.revision)
    }

    // Independent transform of the original immutable PNGs. Do not query
    // SailingPose or the running animation for the expected geometry.
    private val sourceLayers by lazy {
        listOf(R.drawable.m05_hull,R.drawable.m05_main,R.drawable.m05_jib).map {
            requireNotNull(BitmapFactory.decodeResource(context.resources,it,
                BitmapFactory.Options().apply { inScaled=false }))
        }
    }

    private fun projected(width:Int,height:Int,heading:Float,opening:Float?,mirror:Boolean):Bitmap {
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.scale(width/1026f,height/1026f)
        if(mirror) canvas.scale(-1f,1f,513f,512.5f)
        canvas.rotate(heading,513f,512.5f)
        canvas.drawBitmap(sourceLayers[0],0f,0f,paint)
        if(opening!=null) {
            canvas.save()
            canvas.rotate(-opening-28.17244f,512.96166f,493.91599f)
            canvas.drawBitmap(sourceLayers[1],0f,0f,paint)
            canvas.restore()
            canvas.save()
            canvas.rotate(-opening+44.47755f,513.07509f,334.45563f)
            canvas.drawBitmap(sourceLayers[2],0f,0f,paint)
            canvas.restore()
        }
        return bitmap
    }

    private fun similarColor(a:Int,b:Int)=abs(Color.red(a)-Color.red(b))<=24 &&
        abs(Color.green(a)-Color.green(b))<=24 && abs(Color.blue(a)-Color.blue(b))<=24

    private fun matchesPose(actual:Bitmap,heading:Float,opening:Float?,mirror:Boolean):Boolean {
        val expected=projected(actual.width,actual.height,heading,opening,mirror)
        try {
            var checked=0
            var matched=0
            // Compare stable opaque interior pixels, not antialias edges.
            // One native pixel of raster sampling tolerance; fixed before CI.
            for(y in 1 until expected.height-1 step 2) for(x in 1 until expected.width-1 step 2) {
                val p=expected.getPixel(x,y)
                if(Color.alpha(p)<250) continue
                if((-1..1).any { dy -> (-1..1).any { dx ->
                    val q=expected.getPixel(x+dx,y+dy)
                    Color.alpha(q)<250 || !similarColor(p,q)
                } }) continue
                checked++
                if((-1..1).any { dy -> (-1..1).any { dx -> similarColor(p,actual.getPixel(x+dx,y+dy)) } }) matched++
            }
            return checked>20 && matched.toDouble()/checked>=.98
        } finally { expected.recycle() }
    }

    private fun boatFrame(role:String)=upper(role).captureToImage().asAndroidBitmap()

    @Test fun correctAnswerAnimationAndPivots() {
        // Both long transitions, independent fixed oracle from approved rows 05/06.
        for((id,start,end) in listOf(Triple("05",135f,45f),Triple("06",45f,135f))) {
            open(id,true)
            val mirror=id=="06"
            val a0=if(mirror)15f else 75f
            val a1=if(mirror)75f else 15f
            val initial=boatFrame("start")
            val target=boatFrame("target")
            val wind=boatFrame("wind")
            val initialSlot=upper("start").fetchSemanticsNode().boundsInRoot
            try {
                assertTrue("initial real layers "+id,matchesPose(initial,start,a0,mirror))
                assertTrue("target hull "+id,matchesPose(target,end,null,mirror))
                assertFalse("wrong final heading must be rejected",matchesPose(initial,end,a1,mirror))
                export("c03-animation-"+id+"-initial")
                // Compact has a partially visible choice below the complete upper
                // diagram. Scrolling with a frozen Compose clock can await a
                // scroll animation forever. Keep the viewport, tap the visible
                // clipped choice and step only the mission animation.
                val choice=rule.onNodeWithTag("m05_choice_0").assertIsDisplayed().assertIsEnabled()
                val choiceBounds=choice.fetchSemanticsNode().boundsInRoot
                assertTrue("visible answer area before freezing clock",choiceBounds.width>0f && choiceBounds.height>0f)
                android.util.Log.i("VelaC03Diag","animation "+id+" before tap "+choiceBounds)
                rule.mainClock.autoAdvance=false
                choice.performTouchInput { click(center) }
                android.util.Log.i("VelaC03Diag","animation "+id+" after tap")
                rule.mainClock.advanceTimeByFrame()
                var priorFraction=-1
                for((index,delta) in listOf(320L,320L,384L).withIndex()) {
                    rule.mainClock.advanceTimeBy(delta)
                    rule.waitForIdle()
                    upper("start").assertIsDisplayed()
                    android.util.Log.i("VelaC03Diag","animation "+id+" frame "+index+" before capture")
                    val rendered=boatFrame("start")
                    try {
                        val fraction=if(index==2)90 else (1..89).firstOrNull { degree ->
                            val p=degree/90f
                            matchesPose(rendered,start+(end-start)*p,a0+(a1-a0)*p,mirror)
                        } ?: error("No matching approved intermediate pose")
                        assertTrue("strict motion progression",fraction>priorFraction)
                        if(index==2) assertTrue("actual final pose",matchesPose(rendered,end,a1,mirror))
                        priorFraction=fraction
                        val now=upper("start").fetchSemanticsNode().boundsInRoot
                        assertEquals(initialSlot.center.x,now.center.x,1f)
                        assertEquals(initialSlot.width,now.width,1f)
                        val t=boatFrame("target")
                        val w=boatFrame("wind")
                        try {
                            assertTrue("target stays fixed",target.sameAs(t))
                            assertTrue("wind stays fixed",wind.sameAs(w))
                        } finally { t.recycle(); w.recycle() }
                        export("c03-animation-"+id+"-"+index)
                    } finally { rendered.recycle() }
                }
                assertEquals(1,GameProgressStore(context).load(M05Mission).stars)
            } finally {
                initial.recycle();target.recycle();wind.recycle()
                rule.mainClock.autoAdvance=true
            }
        }
    }
}
