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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

internal enum class WindCrossing(val labelRes: Int) {
    PROA(R.string.m06_tack),
    POPA(R.string.m06_gybe),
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

/** Existing handover layout and review animation, now reused by the real
 * TrainingLesson and legacy isolated preview. No progress is owned here.
 * Phase timing/markers remain review candidates, not newly approved pedagogy.
 */
@Composable
internal fun TackChangeField(
    exercise: TackChangeExercise, attemptId: String?, feedback: TrainingFeedback?,
    blocked: Boolean, onAnswer: (Boolean, Float, Float) -> Unit, modifier: Modifier = Modifier,
) {
    val artwork = sailingArtwork()
    val phase = remember(exercise,attemptId) { Animatable(0f) }
    var playing by remember(exercise,attemptId) { mutableStateOf(false) }
    var observed by remember(exercise,attemptId) { mutableStateOf(false) }
    var started by remember(exercise,attemptId) { mutableStateOf(false) }
    var playbackGeneration by remember(exercise,attemptId) { mutableIntStateOf(0) }
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) }
    val submit by rememberUpdatedState(onAnswer)
    val availability = LocalAnswerAvailability.current
    DisposableEffect(lifecycle,exercise,attemptId) {
        val observer=androidx.lifecycle.LifecycleEventObserver { _,event ->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                foreground=false; if(playing) { playing=false;playbackGeneration++ }; availability(false)
            } else if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME) foreground=true
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    SideEffect { availability(observed && !playing && !blocked && foreground) }
    LaunchedEffect(playing,playbackGeneration,exercise,attemptId,foreground) {
        if (playing && foreground) {
            val token=playbackGeneration
            phase.snapTo(0f)
            delay(400L)
            phase.animateTo(1f, tween(2800,easing=LinearEasing))
            delay(300L)
            if(playing && foreground && token==playbackGeneration && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                observed=true;playing=false
            }
        } else if(!observed) phase.snapTo(0f)
    }
    LaunchedEffect(feedback) {
        if (feedback?.correct==false) {
            observed=false
            phase.snapTo(0f)
        }
    }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        VelaFitText(stringResource(if (observed && !playing) R.string.m06_question else R.string.m06_observe),
            color=VelaPalette.Gold,fontSize=24.sp,textAlign=TextAlign.Center,
            plannedLines=if(observed && !playing) stringResource(R.string.layout_m06_question) else null)
        val playbackLabels=m06PlaybackLabels()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val plan=planVelaEqualText(playbackLabels,maxWidth,VelaTextGroups.maneuverPlayback,MaterialTheme.typography.labelLarge)
            val font=plan.font
            Button(onClick={
                if(foreground&&!blocked&&feedback==null) {
                    availability(false);observed=false;playbackGeneration++;playing=!playing;started=true
                }
            },enabled=foreground&&!blocked&&feedback==null,
                modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("m06_play").velaGroupFits(plan.fits),
                contentPadding=PaddingValues(horizontal=plan.contentInset,vertical=8.dp)) {
                VelaMeasuredText(playbackLabels[if(playing)1 else if(started)2 else 0],fontSize=font,textAlign=TextAlign.Center)
            }
        }
        SailingExerciseField(artwork,exercise.course,exercise.course,exercise.previewPose(phase.value),
            exercise.previewPose(1f),reverseArrow=exercise.mirrored) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val choices = listOf(WindCrossing.POPA, WindCrossing.PROA)
                val labels = choices.map { stringResource(it.labelRes) }
                val plan=planVelaEqualText(labels,maxWidth,VelaTextGroups.maneuverAnswers,MaterialTheme.typography.labelLarge)
                val font=plan.font
                Row(Modifier.fillMaxWidth().velaGroupFits(plan.fits),horizontalArrangement=Arrangement.SpaceBetween) {
                for ((i,choice) in choices.withIndex()) {
                    val selected=feedback!=null && kotlin.math.abs(feedback.x-(i+.5f)/2f)<.01f
                    val ink=if(!selected) VelaPalette.Lilac else if(feedback?.correct==true) VelaPalette.Correct else VelaPalette.Incorrect
                    OutlinedButton(onClick={
                        if(observed&&!playing&&!blocked&&foreground&&feedback==null) {
                            observed=false // synchronous guard against two taps
                            submit(choice==exercise.crossing,(i+.5f)/2f,.5f)
                        }
                    },enabled=observed&&!playing&&!blocked&&foreground&&feedback==null,
                        modifier=Modifier.width(plan.slotWidth).heightIn(min=48.dp).testTag("m06_choice_"+choice.name.lowercase()),
                        border=BorderStroke(1.5.dp,ink),shape=RoundedCornerShape(14.dp),
                        contentPadding=PaddingValues(4.dp)) {
                        Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            SailingBoat(artwork,exercise.previewPose(1f),Modifier.fillMaxWidth())
                            VelaMeasuredText(stringResource(choice.labelRes),color=VelaPalette.Gold, fontSize=font)
                        }
                    }
                }
                }
            }
        }
        if(feedback?.correct==true || blocked && observed) {
            VelaFitText(stringResource(if(exercise.crossing==WindCrossing.PROA) R.string.m06_tack else R.string.m06_gybe),
                color=VelaPalette.Gold)
        }
    }
}

@Composable
internal fun TackChangeScreen(
    exercise: TackChangeExercise,audio: AudioController,onHome: () -> Unit,onMissions: () -> Unit,
) {
    DisposableEffect(audio) { onDispose { audio.stop() } }
    val task=exercise.number.toString()
    val required=remember(exercise){setOf(task)}
    var progress by remember(exercise){mutableStateOf(GameProgress())}
    var feedback by remember(exercise){mutableStateOf<TrainingFeedback?>(null)}
    LaunchedEffect(feedback) {
        if(feedback?.correct==false) { delay(650L);feedback=null }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(8.dp),
        verticalArrangement=Arrangement.spacedBy(7.dp)) {
        MissionHeader(onHome,onMissions,progress,taskCount=4,mission=MissionRegistry.find("m06"))
        TackChangeField(exercise,null,feedback,progress.exhausted||progress.stars>0,
            onAnswer={correct,x,y->
                val next=GameRules.answer(progress,task,correct,required,awardOnCompletion=false)
                if(next!=progress) {
                    progress=next;feedback=TrainingFeedback(correct,x,y)
                    audio.playEffect(AudioEvents.feedback(correct,null))
                }
            },modifier=Modifier.weight(1f).missionOuterFrame().padding(8.dp))
        if(progress.exhausted)VelaFitText(stringResource(R.string.parts_no_lives),color=VelaPalette.Gold)
    }
}
