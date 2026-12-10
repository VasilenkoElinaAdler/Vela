package com.velaelina.cards

import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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
            // Compose's node capture synchronizes with the render frame and crops to
            // actual node bounds; avoid a global screenshot with a stale window origin.
            // Preserve independent oracle, pixel tolerance and all six poses.
            rule.waitForIdle()
            val bitmap=field.captureToImage()
            val pixels=bitmap.toPixelMap()
            val scale=minOf(bitmap.width/320f,bitmap.height/252f)
            val originX=(bitmap.width-320f*scale)/2f
            val originY=(bitmap.height-252f*scale)/2f
            run {
                fun hasColour(x: Float,y: Float,colour: Int): Boolean {
                    val px=(originX+x*scale).roundToInt()
                    val py=(originY+y*scale).roundToInt()
                    val radius=maxOf(2,(3f*scale).roundToInt())
                    for (dy in -radius..radius) for (dx in -radius..radius) {
                        if(px+dx !in 0 until bitmap.width || py+dy !in 0 until bitmap.height) continue
                        val p=pixels[px+dx,py+dy].toArgb()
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
            }
        }
    }
}
