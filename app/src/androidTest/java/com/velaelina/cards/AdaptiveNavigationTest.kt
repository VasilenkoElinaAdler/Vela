package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.geometry.Offset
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
            val heartBounds=rule.onNodeWithTag("progress_hearts").getUnclippedBoundsInRoot()
            val starBounds=rule.onNodeWithTag("progress_stars").getUnclippedBoundsInRoot()
            assertTrue(abs((heartBounds.right-heartBounds.left).value-(starBounds.right-starBounds.left).value)<1f)
            val field=rule.onNodeWithTag("parts_field")
            if(rule.activity.resources.configuration.screenHeightDp<700 || rule.activity.resources.configuration.fontScale>1.2f) {
                runCatching{field.performScrollTo()}
            }
            if(runCatching{field.assertIsDisplayed()}.isFailure)field.performScrollTo()
            val bounds=field.assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue((bounds.right-bounds.left).value>100f&&(bounds.bottom-bounds.top).value>100f)
            assertTrue(abs((bounds.right-bounds.left).value/(bounds.bottom-bounds.top).value-ratio)<.025f)
            val word=rule.onNodeWithTag("parts_word").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
            val point=if(id=="top")when(word){
                "PROA"->505f to 700f;"POPA"->435f to 1306f;"BABOR"->363f to 1090f;"ESTRIBOR"->648f to 1090f
                "TIMÓN"->505f to 1380f;"FOQUE"->553f to 850f;"VELA MAYOR"->465f to 1040f;else->error(word)
            }.let{(x,y)->(x-66f)/879f to (y-589f)/899f}
            else when(word){
                "FOQUE"->450f to 380f;"VELA MAYOR"->260f to 325f;"CASCO"->300f to 510f
                "ORZA"->330f to 575f;"BOTAVARA"->210f to 444f;"MÁSTIL"->374f to 175f;else->error(word)
            }.let{(x,y)->x/592f to y/638f}
            field.performTouchInput{click(Offset(point.first*center.x*2f,point.second*center.y*2f))}
            rule.waitUntil(5000){GameProgressStore(rule.activity.applicationContext).load().stars==1}
            rule.mainClock.advanceTimeBy(1800)
            rule.onNodeWithTag("missions_back").assertIsDisplayed().performClick()
        }
        rule.onNodeWithText("← Inicio").performClick()
        rule.onNodeWithTag("home_play").assertExists()
    }
}
