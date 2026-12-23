package com.velaelina.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first

private val crossingChoices=listOf(R.string.m06_gybe,R.string.m06_tack)
private val tackQualityChoices=listOf(R.string.m06_quality_tack_moderate,R.string.m06_quality_tack_accentuated)
private val gybeQualityChoices=listOf(R.string.m06_quality_gybe_controlled,R.string.m06_quality_gybe_abrupt)

@Composable
internal fun m06PlaybackLabels()=listOf(stringResource(R.string.m06_play),stringResource(R.string.m06_stop),stringResource(R.string.m06_replay))

@Composable
private fun m06DisplayLabels(choices: List<Int>) =
    choices.map { stringResource(it) }.let { labels ->
        if(choices==crossingChoices) labels else labels.map { it.replaceFirst(' ','\n') }
    }

@Composable
internal fun m06TextRequirements()=listOf(
    VelaTextGroupRequirement(m06DisplayLabels(crossingChoices)+m06DisplayLabels(tackQualityChoices)+
        m06DisplayLabels(gybeQualityChoices),VelaTextGroups.maneuverAnswers),
    VelaTextGroupRequirement(m06PlaybackLabels(),VelaTextGroups.maneuverPlayback),
)

/** Rev.3 immutable playback: one yacht, two independent sail angles, two text choices.
 * Old persisted attempts use TackChangeField instead, with their original one-stage rule. */
@Composable
internal fun M06Rev3Field(question:TackChangeExercise,model:M06ModelRev3,control:M06FieldControl,
    feedback:TrainingFeedback?,onAnswer:(Boolean,Float,Float)->Unit,modifier:Modifier=Modifier) {
    val marker=control.state
    val task="m06.0${question.number}"
    val case=marker.caseFor(task);val mirrored=marker.mirrorFor(task)
    val track=remember(model,case,mirrored){model.trajectory(case,mirrored)}
    val art=sailingArtwork()
    var playing by remember(task,marker.attemptId){mutableStateOf(false)}
    var firstDraw by remember(task,marker.attemptId){mutableLongStateOf(-1L)}
    var finalDraw by remember(task,marker.attemptId){mutableLongStateOf(-1L)}
    var seconds by remember(task,marker.attemptId){mutableDoubleStateOf(if(marker.observed)track.duration else 0.0)}
    var pendingTap by remember(task,marker.attemptId,marker.revision,marker.generation){mutableStateOf(false)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    val availability=LocalAnswerAvailability.current
    val latestAvailability by rememberUpdatedState(availability)
    val latest by rememberUpdatedState(control)
    DisposableEffect(lifecycle,task,marker.attemptId) {
        val observer=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_PAUSE) { foreground=false;playing=false;if(!latest.state.observed)seconds=0.0;availability(false) }
            if(event==Lifecycle.Event.ON_RESUME) foreground=true
        };lifecycle.addObserver(observer);onDispose{latestAvailability(false);lifecycle.removeObserver(observer)}
    }
    val current=marker.taskId==task
    val ready=current && marker.observed && foreground && !playing && feedback==null && !pendingTap
    SideEffect{availability(ready)}
    LaunchedEffect(playing,foreground,task,marker.attemptId,marker.generation) {
        if(playing && foreground && current && marker.viewing && !marker.observed) {
            val expected=marker
            seconds=0.0
            fun visible()=foreground && playing && latest.state==expected &&
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            snapshotFlow{firstDraw}.first{it==expected.generation}
            if(!visible())return@LaunchedEffect
            val start=withFrameNanos{it}
            while(seconds<track.duration) {
                val now=withFrameNanos{it}
                if(!visible())return@LaunchedEffect
                seconds=((now-start)/1_000_000_000.0).coerceIn(0.0,track.duration)
            }
            // Never enable input before the final pose has actually been drawn.
            snapshotFlow{finalDraw}.first{it==expected.generation}
            withFrameNanos{it}
            val complete=expected.finishObservation(expected.generation)
            if(visible() && complete!=null)latest.observe(expected,complete)
            playing=false
        }
    }
    LaunchedEffect(feedback){if(feedback?.correct==false){playing=false;seconds=0.0}}
    val stage=if(feedback?.correct==true)2 else marker.stage
    val tack=case.startsWith("tack")
    val questionRes=if(stage==1)R.string.m06_question else if(tack)R.string.m06_quality_tack_question else R.string.m06_quality_gybe_question
    val questionLayout=if(stage==1)R.string.layout_m06_question else if(tack)R.string.layout_m06_quality_tack_question else R.string.layout_m06_quality_gybe_question
    val choices=if(stage==1)crossingChoices else if(tack)tackQualityChoices else gybeQualityChoices
    val tags=if(stage==1)listOf("m06_choice_popa","m06_choice_proa") else listOf("m06_quality_0","m06_quality_1")
    val correctIndex=if(stage==1){if(tack)1 else 0}else if(case=="tack_loss"||case=="loose")1 else 0
    BoxWithConstraints(modifier.fillMaxWidth()) {
    // Primary controls are measured before the drawing. Keep a safe scroll ancestor
    // for accessibility; at normal/large tested fonts the entire primary body fits.
    val bodyHeight=if(androidx.compose.ui.platform.LocalDensity.current.fontScale>1.3f) maxOf(maxHeight,560.dp) else maxHeight
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).height(bodyHeight),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        VelaFitText(stringResource(questionRes),color=VelaPalette.Gold,fontSize=24.sp,textAlign=TextAlign.Center,
            plannedLines=stringResource(questionLayout))
        val shape=RoundedCornerShape(18.dp)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
        val fieldWidth=minOf(maxWidth,440.dp,maxHeight*(360f/325f))
        Canvas(Modifier.width(fieldWidth).aspectRatio(360f/325f).clip(shape)
            .background(VelaPalette.Purple).border(2.dp,VelaPalette.Lilac,shape).testTag("m06_trajectory_field")) {
            val scale=size.width/360f
            // Wind is independent of galley/boat transformations and always points down.
            for(x in listOf(162f,180f,198f)) {
                val start=Offset(x*scale,5f*scale);val tip=Offset(x*scale,20f*scale)
                drawLine(VelaPalette.Gold,start,tip,2f*scale,StrokeCap.Round)
                drawLine(VelaPalette.Gold,tip-Offset(4f*scale,5f*scale),tip,2f*scale,StrokeCap.Round)
                drawLine(VelaPalette.Gold,tip-Offset(-4f*scale,5f*scale),tip,2f*scale,StrokeCap.Round)
            }
            val f=track.at(seconds)
            val sign=if(mirrored)-1f else 1f
            val pose=SailingPose(f.heading.toFloat()*sign,f.mainOpening.toFloat()*sign,mirrored,f.jibOpening.toFloat()*sign)
            val pivot=Offset((180f+5.1f*f.x.toFloat())*scale,((if(tack)269f else 76f)-5.1f*f.y.toFloat())*scale)
            val ratio=.145f*scale
            drawSailingBoat(art,pose,pivot-Offset(513f*ratio,512.5f*ratio),ratio)
            if(playing && foreground && current && marker.viewing && !marker.observed &&
                size.width>0f && size.height>0f && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                if(seconds==0.0 && firstDraw!=marker.generation)firstDraw=marker.generation
                if(seconds>=track.duration && finalDraw!=marker.generation)finalDraw=marker.generation
            }
        }
        }
        val playbackLabels=m06PlaybackLabels()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val plan=planVelaEqualText(playbackLabels,maxWidth,VelaTextGroups.maneuverPlayback,MaterialTheme.typography.labelLarge)
            val font=plan.font
            Button(onClick={
                if(foreground&&current&&feedback==null&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    if(playing) {
                        playing=false;seconds=0.0;availability(false)
                        val active=latest.state
                        active.cancelObservation()?.let{latest.observe(active,it)}
                    } else {
                        val active=latest.state
                        val start=active.beginObservation()
                        if(latest.observe(active,start)){availability(false);seconds=0.0;playing=true}
                    }
                }
            },enabled=foreground&&current&&feedback==null,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("m06_play").velaGroupFits(plan.fits),
              contentPadding=PaddingValues(horizontal=plan.contentInset,vertical=8.dp)) {
                VelaMeasuredText(playbackLabels[if(playing)1 else if(marker.hasStartedTask)2 else 0],fontSize=font,textAlign=TextAlign.Center)
            }
        }
        val labels=choices.map{stringResource(it)}
        val lines=m06DisplayLabels(choices)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val plan=planVelaEqualText(lines,maxWidth,VelaTextGroups.maneuverAnswers,MaterialTheme.typography.labelLarge)
            val buttonWidth=plan.slotWidth
            val font=plan.font
            Row(Modifier.fillMaxWidth().velaGroupFits(plan.fits),horizontalArrangement=Arrangement.SpaceBetween) {
                for(i in choices.indices){
                    val selected=feedback!=null&&kotlin.math.abs(feedback.x-(i+.5f)/2f)<.01f
                    val ink=if(!selected)VelaPalette.Lilac else if(feedback?.correct==true)VelaPalette.Correct else VelaPalette.Incorrect
                    OutlinedButton(onClick={if(ready&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){pendingTap=true;onAnswer(i==correctIndex,(i+.5f)/2f,.5f)}},enabled=ready,
                        modifier=Modifier.width(buttonWidth).heightIn(min=64.dp).testTag(tags[i]).semantics{contentDescription=labels[i]},
                        border=BorderStroke(1.5.dp,ink),shape=RoundedCornerShape(14.dp),contentPadding=PaddingValues(4.dp)) {
                        VelaMeasuredText(lines[i],color=VelaPalette.Gold,fontSize=font,textAlign=TextAlign.Center)
                    }
                }
            }
        }
        if(feedback?.correct==true){
            val (res,layout)=when(case){
                "tack"->R.string.m06_explain_tack to R.string.layout_m06_explain_tack
                "tack_loss"->R.string.m06_explain_tack_loss to R.string.layout_m06_explain_tack_loss
                "controlled"->R.string.m06_explain_gybe to R.string.layout_m06_explain_gybe
                else->R.string.m06_explain_gybe_abrupt to R.string.layout_m06_explain_gybe_abrupt
            }
            Box(Modifier.fillMaxWidth().heightIn(max=100.dp).verticalScroll(rememberScrollState())) {
                VelaFitText(stringResource(res),color=VelaPalette.Gold,textAlign=TextAlign.Center,plannedLines=stringResource(layout))
            }
        }
    }
}
}
