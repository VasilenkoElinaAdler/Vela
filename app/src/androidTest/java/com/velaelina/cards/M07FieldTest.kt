package com.velaelina.cards

import android.graphics.Color
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** Isolated native renderer; never opens an unregistered mission or writes progress. */
class M07FieldTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()

    @Test fun M07_02_sixNativePosesUseFixedMastSheetAndBoomEndpoints() {
        val question = mutableStateOf(M07Question.CAZADA_BABOR)
        rule.runOnIdle {
            rule.activity.setContent {
                MaterialTheme(colorScheme=darkColorScheme(), typography=VelaTypography) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
                        MissionHeader({}, {}, GameProgress(), taskCount=6)
                        M07Field(question.value, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        // Fixed endpoints from handover oracle, not calculated from M07Geometry.
        val expected=listOf(136.09f to 212.49f,183.91f to 212.49f,
            83.05f to 185.46f,236.95f to 185.46f,47.51f to 123.91f,272.49f to 123.91f)
        for ((i,q) in M07Question.entries.withIndex()) {
            rule.runOnIdle { question.value=q }
            val field=rule.onNodeWithTag("m07_field").assertIsDisplayed()
            field.assertContentDescriptionEquals("Esquema de la vela")
            val node=field.fetchSemanticsNode()
            assertTrue(abs(node.size.width.toFloat()/node.size.height - 320f/252f)<.015f)
            val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.waitForIdle(300,5000)
            val bitmap=requireNotNull(automation.takeScreenshot())
            try {
                val origin=node.positionInWindow
                val scale=node.size.width/320f
                fun hasColour(x: Float,y: Float,colour: Int): Boolean {
                    val px=(origin.x+x*scale).roundToInt()
                    val py=(origin.y+y*scale).roundToInt()
                    val radius=maxOf(2,(3f*scale).roundToInt())
                    for (dy in -radius..radius) for (dx in -radius..radius) {
                        if(px+dx !in 0 until bitmap.width || py+dy !in 0 until bitmap.height) continue
                        val p=bitmap.getPixel(px+dx,py+dy)
                        if(abs(Color.red(p)-Color.red(colour))<=20 &&
                            abs(Color.green(p)-Color.green(colour))<=20 &&
                            abs(Color.blue(p)-Color.blue(colour))<=20) return true
                    }
                    return false
                }
                val (x,y)=expected[i]
                assertTrue("Boom endpoint ${q.id}",hasColour(x,y,Color.rgb(255,82,103)))
                assertTrue("Fixed mast ${q.id}",hasColour(160f,100f,Color.rgb(245,230,190)))
                assertTrue("Fixed sheet anchor ${q.id}",hasColour(160f,211f,Color.rgb(54,216,221)))
            } finally { bitmap.recycle() }
        }
    }
}
