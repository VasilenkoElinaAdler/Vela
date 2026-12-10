package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** A05/G04: executed both at the default emulator size and compact/large font. */
class AdaptiveNavigationTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun A05_navAndActualDiagramBoundsOnDevice() {
        rule.runOnIdle {
            rule.activity.getSharedPreferences("vela_audio",Context.MODE_PRIVATE).edit()
                .putBoolean("voice_enabled",true).commit()
            rule.activity.getSharedPreferences("vela_progress",Context.MODE_PRIVATE).edit().clear()
                .putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",setOf("parts.proa","parts.popa","parts.babor","parts.estribor","parts.timon","parts.foque","parts.vela_mayor")).commit()
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        for((id,ratio) in listOf("top" to 879f/899f,"side" to 1208f/1302f)) {
            rule.onNodeWithTag("mission_"+id).performScrollTo().performClick()
            rule.onNodeWithText("← Inicio").assertIsDisplayed()
            rule.onNodeWithTag("missions_back").assertIsDisplayed()
            val header = rule.onNodeWithTag("mission_header").getUnclippedBoundsInRoot()
            val home = rule.onNodeWithTag("mission_home").getUnclippedBoundsInRoot()
            val missions = rule.onNodeWithTag("missions_back").getUnclippedBoundsInRoot()
            val speaker = rule.onNodeWithTag("mission_listen").assertIsEnabled()
                .assertContentDescriptionEquals("Escuchar")
            val voice = speaker.getUnclippedBoundsInRoot()
            assertTrue(abs(((home.right - home.left) - (missions.right - missions.left)).value) <= 1f)
            assertTrue(abs(((voice.left + voice.right) - (header.left + header.right)).value / 2f) <= 1f)
            assertTrue(listOf(home, voice, missions).all { (it.bottom - it.top).value >= 48f && (it.right - it.left).value >= 48f })
            rule.onNodeWithText("Escuchar").assertDoesNotExist()
            val store = GameProgressStore(rule.activity.applicationContext)
            val beforeListen = store.load()
            speaker.performClick()
            assertEquals(beforeListen, store.load())
            val heartBounds=rule.onNodeWithTag("progress_hearts").getUnclippedBoundsInRoot()
            val starBounds=rule.onNodeWithTag("progress_stars").getUnclippedBoundsInRoot()
            assertTrue(abs((heartBounds.right-heartBounds.left).value-(starBounds.right-starBounds.left).value)<1f)
            val field=rule.onNodeWithTag("parts_field")
            if(rule.activity.resources.configuration.screenHeightDp<700 || rule.activity.resources.configuration.fontScale>1.2f) {
                runCatching{field.performScrollTo()}
            }
            if(runCatching{field.assertIsDisplayed()}.isFailure)field.performScrollTo()
            val bounds=field.assertIsDisplayed().getUnclippedBoundsInRoot()
            assertEquals(voice, speaker.getUnclippedBoundsInRoot())
            assertTrue((bounds.right-bounds.left).value>100f&&(bounds.bottom-bounds.top).value>100f)
            assertTrue(abs((bounds.right-bounds.left).value/(bounds.bottom-bounds.top).value-ratio)<.025f)
            val word=rule.onNodeWithTag("parts_word").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
            field.tapDiagramPoint(partPoint(word, side = id == "side"))
            rule.waitUntil(5000){GameProgressStore(rule.activity.applicationContext).load().stars==1}
            rule.mainClock.advanceTimeBy(1800)
            rule.onNodeWithTag("missions_back").assertIsDisplayed().performClick()
        }
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_play").assertExists()
        rule.onNodeWithTag("mission_listen").assertDoesNotExist()
    }
}
