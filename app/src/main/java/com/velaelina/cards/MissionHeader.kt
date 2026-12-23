package com.velaelina.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MissionHeader(
    onHome: () -> Unit,
    onMissions: () -> Unit,
    progress: GameProgress? = null,
    taskCount: Int = 0,
    onListen: (() -> Unit)? = null,
    pulseListen: Boolean = false,
    mission: TrainingMission<*>? = null,
) {
    Column(Modifier.fillMaxWidth().testTag("mission_header"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        MissionNavigation(onHome, onMissions, showVoice = true, onListen = onListen, pulseListen = pulseListen)
        if (progress != null) ProgressHeader(progress, taskCount, mission)
    }
}

@Composable
internal fun MissionNavigation(
    onHome: () -> Unit,
    onMissions: (() -> Unit)? = null,
    showVoice: Boolean = false,
    onListen: (() -> Unit)? = null,
    pulseListen: Boolean = false,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labels = listOf("← " + stringResource(R.string.home)) +
            if (onMissions != null) listOf(stringResource(R.string.missions)) else emptyList()
        val plan=planVelaEqualText(labels,maxWidth,VelaTextGroups.navigation(labels.size,showVoice),
            MaterialTheme.typography.labelLarge)
        val font=plan.font
        Row(
            Modifier.fillMaxWidth().velaGroupFits(plan.fits),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
        NavigationButton(R.string.home, onHome, Modifier.width(plan.slotWidth).testTag("mission_home"), font,plan.contentInset)
        if (showVoice) {
            val label = stringResource(R.string.parts_listen)
            val pulse=remember { Animatable(1f) }
            LaunchedEffect(pulseListen,onListen!=null) {
                pulse.snapTo(1f)
                if (pulseListen && onListen!=null) repeat(3) {
                    pulse.animateTo(1.18f,tween(350))
                    pulse.animateTo(1f,tween(350))
                }
            }
            Button(
                onClick = { onListen?.invoke() },
                enabled = onListen != null,
                modifier = Modifier.size(52.dp, 48.dp).testTag("mission_listen")
                    .semantics { contentDescription = label },
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VelaPalette.Mint,
                    contentColor = VelaPalette.Night,
                    disabledContainerColor = VelaPalette.Purple,
                    disabledContentColor = VelaPalette.Mint.copy(alpha = .55f),
                ),
            ) {
                val ink = if (onListen != null) VelaPalette.Night else VelaPalette.Mint.copy(alpha = .55f)
                Canvas(Modifier.size(24.dp).graphicsLayer { scaleX=pulse.value;scaleY=pulse.value }) {
                    val w = size.width
                    val h = size.height
                    val body = Path().apply {
                        moveTo(w * .08f, h * .37f)
                        lineTo(w * .30f, h * .37f)
                        lineTo(w * .52f, h * .14f)
                        lineTo(w * .52f, h * .86f)
                        lineTo(w * .30f, h * .63f)
                        lineTo(w * .08f, h * .63f)
                        close()
                    }
                    drawPath(body, ink)
                    for (reach in listOf(.27f, .43f)) {
                        drawArc(ink, -48f, 96f, useCenter = false,
                            topLeft = Offset(w * (.52f - reach), h * (.50f - reach)),
                            size = Size(2 * w * reach, 2 * h * reach),
                            style = Stroke(1.7.dp.toPx()))
                    }
                }
            }
        }
        if (onMissions != null) {
            NavigationButton(R.string.missions, onMissions, Modifier.width(plan.slotWidth).testTag("missions_back"), font,plan.contentInset)
        }
        }
    }
}

@Composable
private fun NavigationButton(label: Int, onClick: () -> Unit, modifier: Modifier, font: TextUnit, contentInset: androidx.compose.ui.unit.Dp) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        border = BorderStroke(3.dp, VelaPalette.Pink),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = VelaPalette.Purple, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = contentInset, vertical = 8.dp),
    ) {
        VelaMeasuredText((if (label == R.string.home) "← " else "") + stringResource(label), fontSize = font, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}
