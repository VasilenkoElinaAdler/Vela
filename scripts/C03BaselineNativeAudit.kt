package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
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
        for(id in (1..8).map { "%02d".format(java.util.Locale.ROOT,it) }) {
            open(id,true)
            rule.onNodeWithTag("m05_choice_0").assertExists()
            rule.waitForIdle()
            val bitmap=requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            val file=java.io.File(context.filesDir,"baseline-m05-$id.png")
            try { file.outputStream().use { assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)) } }
            finally { bitmap.recycle() }
        }
    }
}
