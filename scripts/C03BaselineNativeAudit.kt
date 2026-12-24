package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Color
import kotlin.math.abs
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
class C03BaselineNativeAudit {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val context get()=rule.activity.applicationContext
    private val prefs get()=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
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


    @Test fun captureOriginalEightTasks() {
        // Independent expected direction map from the approved C03 specification.
        val pairs=listOf(2 to 1,1 to 0,0 to 1,1 to 2,2 to 0,0 to 2,2 to 0,0 to 2)
        val labels=listOf("CEÑIDA","TRAVÉS","LARGO")
        val rtl=setOf("02","04","06","07")
        val audit=mutableListOf("task,placement,expected_rtl,actual_label_rtl,actual_arrow_rtl")
        val failures=mutableListOf<String>()
        for (left in listOf(true,false)) for (n in 1..8) {
            val id="%02d".format(java.util.Locale.ROOT,n)
            open(id,left)
            rule.onNodeWithTag("m05_choice_0").assertExists()
            val placement=if(left)"l" else "r"
            rule.waitForIdle()
            try {
            val (from,to)=pairs[n-1]
            val start=rule.onNodeWithText(labels[from],useUnmergedTree=true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val target=rule.onNodeWithText(labels[to],useUnmergedTree=true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val bottom=rule.onNodeWithText("Toca el dibujo correcto.",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot.top
            val root=rule.onRoot().captureToImage().asAndroidBitmap()
            // The very same rendered native root bitmap is measured and saved.
            // uiAutomation.takeScreenshot() could still show the previous screen
            // after the semantics had updated (CI89 Default 01-l).
            val file=java.io.File(context.filesDir,"baseline-m05-$id-$placement.png")
            file.outputStream().use { assertTrue(root.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)) }
            // The frozen renderer has no arrow test tag. Crop the central
            // gap between the two native label positions and the choices.
            val cx=(start.center.x+target.center.x)/2
            val half=20f*context.resources.displayMetrics.density
            val x0=(cx-half).toInt().coerceAtLeast(0)
            val x1=(cx+half).toInt().coerceAtMost(root.width)
            val y0=maxOf(start.bottom,target.bottom).toInt().coerceAtLeast(0)
            val y1=bottom.toInt().coerceAtMost(root.height)
            assertTrue(x1>x0 && y1>y0)
            val ink=mutableListOf<Int>()
            for(y in y0 until y1) for(x in x0 until x1) {
                val p=root.getPixel(x,y)
                if(abs(Color.red(p)-226)<=24 && abs(Color.green(p)-201)<=24 && abs(Color.blue(p)-255)<=24) ink.add(x)
            }
            assertTrue("Native arrow ink $id missing",ink.isNotEmpty())
            val min=ink.minOrNull()!!; val max=ink.maxOrNull()!!
            assertTrue(max-min>10)
            val leftInk=ink.count{it<min+(max-min)*.25f}
            val rightInk=ink.count{it>max-(max-min)*.25f}
            assertNotEquals("Arrowhead must be asymmetric",leftInk,rightInk)
            val actualArrowRtl=leftInk>rightInk
            val actualLabelRtl=start.center.x>target.center.x
            val expected=id in rtl
            // Four original red cases and four controls, both placements.
            assertEquals("Frozen original label defect or positive control $id",expected,actualLabelRtl!=expected)
            assertEquals("Frozen original arrow defect or positive control $id",expected,actualArrowRtl!=expected)
            audit.add("$id,$placement,$expected,$actualLabelRtl,$actualArrowRtl")
            } catch (e:AssertionError) {
                failures.add("$id/$placement: "+e.message)
            }
        }
        java.io.File(context.filesDir,"baseline-m05-audit.csv").writeText(audit.joinToString("\n")+"\n")
        assertTrue(failures.joinToString("\n"),failures.isEmpty())
    }
}
