package com.velaelina.cards

import androidx.compose.foundation.BorderStroke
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
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(10.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        MissionNavigation(onHome)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            VelaFitText(stringResource(R.string.missions),color=VelaPalette.Gold,fontSize=30.sp,fontWeight=FontWeight.ExtraBold)
            val total = runCatching { store.totalScore() }.getOrNull()
            VelaFitText(if (total == null) stringResource(R.string.save_error)
                else stringResource(R.string.progress_permanent_stars, total),color=VelaPalette.Gold,fontSize=18.sp,
                plannedLines = if (total == null) stringResource(R.string.layout_save_error) else null)
            MissionRegistry.missions.forEach { mission ->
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
                Surface(color=VelaPalette.Purple,shape=RoundedCornerShape(18.dp),border=BorderStroke(2.dp,VelaPalette.Pink)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        VelaFitText(stringResource(mission.titleRes),color=VelaPalette.Gold,fontSize=23.sp,fontWeight=FontWeight.Bold,
                            plannedLines=plannedMissionTitle(mission.titleRes))
                        VelaFitText(stringResource(status),color=VelaPalette.Lilac,
                            plannedLines=if(status==R.string.save_error) stringResource(R.string.layout_save_error) else null)
                        if(mastered&&active)VelaFitText(stringResource(R.string.mission_mastered),color=VelaPalette.Mint)
                        runCatching { store.score(mission) }.getOrNull()?.let { score ->
                            VelaFitText(stringResource(R.string.mission_permanent, score,mission.required.size),color=VelaPalette.Gold)
                        }
                        if(!unlocked) {
                            val names=mutableListOf<String>()
                            val plannedNames=mutableListOf<String>()
                            mission.prerequisites.mapNotNull(MissionRegistry::find).forEach { m ->
                                val name = stringResource(m.titleRes)
                                names.add(name)
                                plannedNames.add(plannedMissionTitle(m.titleRes) ?: name)
                            }
                            val prereq=names.joinToString(", ")
                            VelaFitText(stringResource(R.string.mission_prerequisite,prereq),color=VelaPalette.Lilac,
                                plannedLines=stringResource(R.string.layout_mission_prerequisite,plannedNames.joinToString(",\n")))
                        }
                        Button(onClick={onSelect(mission)},enabled=unlocked,
                            modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).testTag("mission_"+mission.storageKey)) {
                            VelaFitText(stringResource(when {
                                active->R.string.continue_game
                                started->R.string.mission_view_result
                                else->R.string.home_play
                            }),fontSize=20.sp,fontWeight=FontWeight.Bold)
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
        text = { VelaFitText(message, plannedLines = messageLines) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_restart")) {
                VelaFitText(restart)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { VelaFitText(cancel) } },
    )
}
