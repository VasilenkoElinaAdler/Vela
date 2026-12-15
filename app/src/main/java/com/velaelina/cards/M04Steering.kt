package com.velaelina.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

private val boatCenter = Offset(382f, 608f)
private val neutralRudderPivot = Offset(382f, 752f)

internal fun steeringTargetAt(degrees: Float): Offset {
    val radians = Math.toRadians(degrees.toDouble())
    return boatCenter + Offset(340f * sin(radians).toFloat(), -340f * cos(radians).toFloat())
}

@Composable
internal fun SteeringScreen(
    heading: Float,
    rudder: Float,
    targetHeading: Float,
    onHome: () -> Unit,
    onMissions: () -> Unit,
    input: Modifier = Modifier,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        MissionHeader(onHome, onMissions, GameProgress(), taskCount = 4, mission=M04Mission)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val headerSpace = (91f * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
            val fieldWidth = ((maxHeight - headerSpace).coerceAtLeast(220.dp) * (767f / 1014f))
                .coerceAtMost(400.dp)
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .missionOuterFrame().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                VelaFitText(stringResource(R.string.m04_steer_prompt), color = VelaPalette.Gold,
                    fontSize = 24.sp, textAlign = TextAlign.Center)
                SteeringField(heading, rudder, targetHeading, Modifier.widthIn(max = fieldWidth).fillMaxWidth().then(input))
            }
        }
    }
}

@Composable
internal fun SteeringField(heading: Float, rudder: Float, targetHeading: Float, modifier: Modifier, demoArrow:Boolean=false) {
    val background = ImageBitmap.imageResource(R.drawable.m04_01_background)
    val target = ImageBitmap.imageResource(R.drawable.m04_02_target)
    val hull = ImageBitmap.imageResource(R.drawable.m04_03_hull)
    val blade = ImageBitmap.imageResource(R.drawable.m04_04_rudder)
    Canvas(modifier.aspectRatio(767f / 1014f).missionInnerFrame().testTag("m04_steering_field")) {
        // The entire scene uses the handover's logical coordinate system.
        val ratio = size.width / 767f
        scale(ratio, ratio, Offset.Zero) {
            drawAnchoredLayer(background, Offset.Zero, Offset.Zero, 767f / background.width, 1014f / background.height)
            drawAnchoredLayer(target, steeringTargetAt(targetHeading), Offset(123.5f, 125f), 156f / 251f)
            // Overlay for the documented introductory demonstration only; the four original layers remain unchanged.
            if(demoArrow) {
                val r=275f
                drawArc(Color.Red,-90f,-25f,false,
                    topLeft=boatCenter-Offset(r,r),size=Size(2*r,2*r),
                    style=Stroke(9f,cap=StrokeCap.Round))
                val tip=boatCenter+Offset(r*sin(Math.toRadians(-25.0)).toFloat(),-r*cos(Math.toRadians(-25.0)).toFloat())
                drawLine(Color.Red,tip,tip+Offset(35f,-5f),9f,StrokeCap.Round)
                drawLine(Color.Red,tip,tip+Offset(14f,-30f),9f,StrokeCap.Round)
            }
            rotate(heading, boatCenter) {
                drawAnchoredLayer(hull, neutralRudderPivot, Offset(142f, 535f), 338f / 564f)
                rotate(rudder, neutralRudderPivot) {
                    drawAnchoredLayer(blade, neutralRudderPivot, Offset(32f, 209f), 102f / 209f)
                }
            }
        }
    }
}

private fun DrawScope.drawAnchoredLayer(
    image: ImageBitmap,
    position: Offset,
    anchor: Offset,
    scaleX: Float,
    scaleY: Float = scaleX,
) {
    scale(scaleX, scaleY, position) {
        drawImage(image, topLeft = position - anchor)
    }
}
