package com.velaelina.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun MissionCatalogue(store:GameProgressStore,onHome:()->Unit,onSelect:(TrainingMission<*>)->Unit,onRestart:(TrainingMission<*>)->Unit) {
    var reset by remember { mutableStateOf<TrainingMission<*>?>(null) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        MissionNavigation(onHome)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            VelaFitText(stringResource(R.string.missions),color=VelaPalette.Gold,fontSize=30.sp,fontWeight=FontWeight.ExtraBold)
            val total = runCatching { store.totalScore() }.getOrNull()
            VelaFitText(if (total == null) stringResource(R.string.save_error)
                else "★ $total/${MissionRegistry.taskIds.size}",color=VelaPalette.Gold,fontSize=18.sp,
                plannedLines = if (total == null) stringResource(R.string.layout_save_error) else null)
            val configuration = LocalConfiguration.current
            val compact = configuration.screenWidthDp < 400 || configuration.fontScale > 1.2f
            MissionRegistry.missions.forEachIndexed { index, mission ->
                val unlocked=store.isUnlocked(mission)
                val progress = runCatching { store.load(mission) }.getOrNull()
                val started = progress != null && runCatching { store.started(mission) }.getOrDefault(false)
                val mastered = progress != null && runCatching { store.masteredInLocale(mission) }.getOrDefault(false)
                val active = started && progress?.outcome == null
                val status=when {
                    !unlocked->R.string.mission_locked
                    progress == null -> R.string.save_error
                    active->R.string.mission_in_progress
                    progress.outcome == AttemptOutcome.LOSS->R.string.mission_failed
                    mastered->R.string.mission_mastered
                    else->R.string.mission_available
                }
                val missionScore = runCatching { store.score(mission) }.getOrNull()
                val action = @Composable {
                    val label=stringResource(when {
                        active->R.string.continue_game
                        started->R.string.mission_view_result
                        else->R.string.home_play
                    })
                    val modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("mission_"+mission.storageKey)
                    if(unlocked && started && !active) {
                        OutlinedButton(onClick={onSelect(mission)},modifier=modifier,
                            border=BorderStroke(2.dp,VelaPalette.Mint),
                            colors=ButtonDefaults.outlinedButtonColors(contentColor=VelaPalette.Mint)) {
                            C02CardText(label,fontSize=18.sp,weight=FontWeight.Bold,align=TextAlign.Center)
                        }
                    } else {
                        Button(onClick={onSelect(mission)},enabled=unlocked,modifier=modifier,
                            colors=ButtonDefaults.buttonColors(containerColor=VelaPalette.Mint,contentColor=VelaPalette.Night,
                                disabledContainerColor=VelaPalette.Muted,disabledContentColor=VelaPalette.Night)) {
                            C02CardText(label,fontSize=18.sp,weight=FontWeight.Bold,align=TextAlign.Center)
                        }
                    }
                }
                val points = @Composable {
                    C02CardText(missionScore?.let { "★ $it/${mission.required.size}" } ?: stringResource(R.string.save_error),
                        color=VelaPalette.Gold,fontSize=18.sp,weight=FontWeight.Bold)
                }
                Surface(color=VelaPalette.Purple,shape=RoundedCornerShape(18.dp),border=BorderStroke(2.dp,VelaPalette.Pink)) {
                    Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),
                            verticalAlignment=Alignment.Top) {
                            Column(Modifier.width(80.dp),horizontalAlignment=Alignment.CenterHorizontally,
                                verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                val description=when(index) {
                                    0->stringResource(R.string.parts_diagram)
                                    1->stringResource(R.string.parts_side_diagram)
                                    else->null
                                }
                                Image(painterResource(C02Icons[index]),description,
                                    Modifier.size(80.dp).testTag("c02_icon_"+mission.storageKey),contentScale=ContentScale.Fit)
                                C02CardText((index+1).toString().padStart(2,'0'),modifier=Modifier.testTag("c02_number_"+mission.storageKey),
                                    color=VelaPalette.Gold,fontSize=18.sp,weight=FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                C02CardText(stringResource(mission.titleRes),color=VelaPalette.Gold,fontSize=23.sp,weight=FontWeight.Bold)
                                C02CardText(stringResource(status),color=VelaPalette.Lilac)
                                if(mastered&&active)C02CardText(stringResource(R.string.mission_mastered),color=VelaPalette.Mint)
                                if(!unlocked) {
                                    val names=mutableListOf<String>()
                                    mission.prerequisites.mapNotNull(MissionRegistry::find).forEach { m ->
                                        names.add(stringResource(m.titleRes))
                                    }
                                    C02CardText(stringResource(R.string.mission_prerequisite,names.joinToString(", ")),color=VelaPalette.Lilac)
                                }
                                if(!compact) {
                                    points()
                                    action()
                                }
                            }
                        }
                        if(compact) {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.weight(0.7f)) { points() }
                                Box(Modifier.weight(1.3f)) { action() }
                            }
                        }
                        if(unlocked&&active) OutlinedButton(onClick={reset=mission},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("restart_"+mission.storageKey)) {
                            VelaFitText(stringResource(R.string.parts_restart))
                        }
                    }
                }
            }
        }
    }
    reset?.let { mission ->
        MissionRestartDialog(onDismiss = { reset = null }, onConfirm = { reset = null; onRestart(mission) }, loss = store.restartLoss(mission))
    }
}

private val C02Icons = listOf(R.drawable.c02_m01,R.drawable.c02_m02,R.drawable.c02_m03,
    R.drawable.c02_m04,R.drawable.c02_m05,R.drawable.c02_m06,R.drawable.c02_m07)

/** Catalogue labels may grow by whole lines; no ellipsis or fixed card height. */
@Composable
private fun C02CardText(text: String, modifier: Modifier=Modifier, color:Color=Color.Unspecified,
    fontSize:androidx.compose.ui.unit.TextUnit=16.sp, weight:FontWeight?=null, align:TextAlign?=null) {
    var fits by remember(text) { mutableStateOf(false) }
    Text(text,modifier=modifier.semantics { this[VelaTextFits]=fits },color=color,
        fontSize=fontSize,fontWeight=weight,textAlign=align,softWrap=true,
        onTextLayout={ result->
            // C02 catalogue may use whole lines. A split inside an approved word
            // is never a successful layout, even if Compose reports no overflow.
            fits=!result.hasVisualOverflow && (0 until result.lineCount-1).all { line ->
                val end=result.getLineEnd(line,visibleEnd=false)
                end<=0 || end>=text.length || text[end-1].isWhitespace() || text[end].isWhitespace()
            }
        })
}

@Composable
internal fun MissionRestartDialog(onDismiss: () -> Unit, onConfirm: () -> Unit, loss: Int = 0) {
    // Resolve resources in the owning app locale before entering the dialog window.
    val restart = stringResource(R.string.parts_restart)
    val message = stringResource(R.string.mission_restart_confirm, loss)
    val messageLines = stringResource(R.string.layout_mission_restart_confirm, loss)
    val cancel = stringResource(R.string.cancel)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { VelaFitText(restart) },
        text = { VelaFitText(message, modifier = Modifier.fillMaxWidth().testTag("restart_warning"), plannedLines = messageLines) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_restart")) {
                VelaFitText(restart)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { VelaFitText(cancel) } },
    )
}
