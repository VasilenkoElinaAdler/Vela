package com.velaelina.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

internal enum class WindCrossing(val labelRes: Int) {
    PROA(R.string.m06_bow),
    POPA(R.string.m06_stern),
}

/** Catalogue references for the handover review, before stable persistence IDs are assigned. */
internal enum class TackChangeExercise(
    val number: Int,
    val crossing: WindCrossing,
    val mirrored: Boolean,
) {
    VIRADA(1, WindCrossing.PROA, false),
    VIRADA_MIRRORED(2, WindCrossing.PROA, true),
    TRASLUCHADA(3, WindCrossing.POPA, false),
    TRASLUCHADA_MIRRORED(4, WindCrossing.POPA, true);

    val course get() = if (crossing == WindCrossing.PROA) M03Course.CENIDA else M03Course.LARGO

    // Intermediate values are for reviewing the layout and motion, pending pedagogical approval.
    fun previewPose(fraction: Float): SailingPose {
        val t = fraction.coerceIn(0f, 1f)
        val startHeading = if (crossing == WindCrossing.PROA) -45f else 135f
        val startOpening = if (crossing == WindCrossing.PROA) -15f else 75f
        val opening = if (crossing == WindCrossing.PROA) {
            startOpening * (1f - 2f * t)
        } else {
            when {
                t < .44f -> 75f + (34f - 75f) * (t / .44f)
                t <= .56f -> 34f - 68f * ((t - .44f) / .12f)
                else -> -34f + (-75f + 34f) * ((t - .56f) / .44f)
            }
        }
        return SailingPose(startHeading + 90f * t, opening, mirrored)
    }
}

@Composable
internal fun TackChangeScreen(
    exercise: TackChangeExercise,
    audio: AudioController,
    onHome: () -> Unit,
    onMissions: () -> Unit,
) {
    DisposableEffect(audio) { onDispose { audio.stop() } }
    val artwork = sailingArtwork()
    val phase = remember(exercise) { Animatable(0f) }
    var playing by remember(exercise) { mutableStateOf(false) }
    var observed by remember(exercise) { mutableStateOf(false) }
    val task = exercise.number.toString()
    val required = remember(exercise) { setOf(task) }
    var progress by remember(exercise) { mutableStateOf(GameProgress()) }

    LaunchedEffect(playing, exercise) {
        if (playing) {
            phase.snapTo(0f)
            delay(400L)
            phase.animateTo(1f, tween(2800, easing = LinearEasing))
            delay(300L)
            observed = true
            playing = false
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        MissionNavigation(onHome, onMissions)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.m06_title), color = VelaPalette.Gold, fontSize = 18.sp)
            ProgressHeader(progress, total = 4)
            Text(
                stringResource(if (observed && !playing) R.string.m06_question else R.string.m06_observe),
                color = VelaPalette.Gold, fontSize = 24.sp, textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { observed = false; playing = true },
                    enabled = !playing && !progress.exhausted && progress.stars == 0,
                ) {
                    Text(stringResource(if (observed) R.string.m06_replay else R.string.m06_play))
                }
                if (observed) {
                    Button(onClick = {}, enabled = false) { Text(stringResource(R.string.parts_listen)) }
                }
            }
            SailingExerciseField(
                artwork, exercise.course, exercise.course, exercise.previewPose(phase.value),
                exercise.previewPose(1f), reverseArrow = exercise.mirrored,
            ) {
                Text(stringResource(R.string.m05_choose), color = Color.White, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (choice in WindCrossing.entries) {
                        OutlinedButton(
                            onClick = {
                                if (observed && !playing) {
                                    val correct = choice == exercise.crossing
                                    val next = GameRules.answer(progress, task, correct, required, awardOnCompletion = false)
                                    if (next != progress) {
                                        progress = next
                                        audio.playEffect(AudioEvents.feedback(correct, null))
                                        if (!correct) observed = false
                                    }
                                }
                            },
                            enabled = observed && !playing && !progress.exhausted && progress.stars == 0,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.5.dp, VelaPalette.Lilac),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(4.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                SailingBoat(artwork, exercise.previewPose(1f), Modifier.fillMaxWidth())
                                Text(stringResource(choice.labelRes), color = VelaPalette.Gold)
                            }
                        }
                    }
                }
            }
            if (progress.stars == 1) {
                Text(stringResource(if (exercise.crossing == WindCrossing.PROA) R.string.m06_tack else R.string.m06_gybe),
                    color = VelaPalette.Gold)
            } else if (progress.exhausted) {
                Text(stringResource(R.string.parts_no_lives), color = VelaPalette.Gold)
            }
        }
    }
}
