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

/** Shared navigation controls; same existing palette and typography. */
@Composable
internal fun MissionNavigation(onHome:()->Unit,onMissions:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick=onHome,modifier=Modifier.weight(1f).heightIn(min=48.dp),
            border=BorderStroke(3.dp,VelaPalette.Pink),
            colors=ButtonDefaults.outlinedButtonColors(containerColor=VelaPalette.Purple,contentColor=Color.White)) {
            Text(stringResource(R.string.home),fontSize=19.sp,fontWeight=FontWeight.Bold)
        }
        if(onMissions!=null) OutlinedButton(onClick=onMissions,modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("missions_back"),
            border=BorderStroke(3.dp,VelaPalette.Pink),
            colors=ButtonDefaults.outlinedButtonColors(containerColor=VelaPalette.Purple,contentColor=Color.White)) {
            Text(stringResource(R.string.missions),fontSize=19.sp,fontWeight=FontWeight.Bold)
        }
    }
}

@Composable
internal fun MissionCatalogue(store:GameProgressStore,onHome:()->Unit,onSelect:(TrainingMission<*>)->Unit,onRestart:(TrainingMission<*>)->Unit) {
    var reset by remember { mutableStateOf<TrainingMission<*>?>(null) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(10.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        MissionNavigation(onHome)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.missions),color=VelaPalette.Gold,fontSize=30.sp,fontWeight=FontWeight.ExtraBold)
            Text(stringResource(R.string.progress_permanent_stars,store.load().permanentStars),color=VelaPalette.Gold,fontSize=18.sp)
            MissionRegistry.missions.forEach { mission ->
                val unlocked=store.isUnlocked(mission)
                val p=store.load(mission)
                val started=store.started(mission)
                val mastered=p.earned.containsAll(mission.required)
                val active=started&&!p.exhausted&&!p.mastered(mission.required)
                val status=when {
                    !unlocked->R.string.mission_locked
                    active->R.string.mission_in_progress
                    mastered->R.string.mission_mastered
                    p.exhausted->R.string.mission_failed
                    else->R.string.mission_available
                }
                Surface(color=VelaPalette.Purple,shape=RoundedCornerShape(18.dp),border=BorderStroke(2.dp,VelaPalette.Pink)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(mission.titleRes),color=VelaPalette.Gold,fontSize=23.sp,fontWeight=FontWeight.Bold)
                        Text(stringResource(status),color=VelaPalette.Lilac)
                        if(mastered&&active)Text(stringResource(R.string.mission_mastered),color=VelaPalette.Mint)
                        Text(stringResource(R.string.mission_permanent,p.earned.intersect(mission.required).size,mission.required.size),color=VelaPalette.Gold)
                        if(!unlocked) {
                            val names=mutableListOf<String>()
                            mission.prerequisites.mapNotNull(MissionRegistry::find).forEach { m -> names.add(stringResource(m.titleRes)) }
                            val prereq=names.joinToString(", ")
                            Text(stringResource(R.string.mission_prerequisite,prereq),color=VelaPalette.Lilac)
                        }
                        Button(onClick={onSelect(mission)},enabled=unlocked,
                            modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).testTag("mission_"+mission.storageKey)) {
                            Text(stringResource(when {
                                active->R.string.continue_game
                                started->R.string.mission_view_result
                                else->R.string.home_play
                            }),fontSize=20.sp,fontWeight=FontWeight.Bold)
                        }
                        if(unlocked&&active) OutlinedButton(onClick={reset=mission},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("restart_"+mission.storageKey)) {
                            Text(stringResource(R.string.parts_restart))
                        }
                    }
                }
            }
        }
    }
    reset?.let { mission ->
        MissionRestartDialog(onDismiss = { reset = null }, onConfirm = { reset = null; onRestart(mission) })
    }
}

@Composable
internal fun MissionRestartDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.parts_restart)) },
        text = { Text(stringResource(R.string.mission_restart_confirm)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_restart")) {
                Text(stringResource(R.string.parts_restart))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
