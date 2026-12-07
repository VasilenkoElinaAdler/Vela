package com.velaelina.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun <Q : Any> TrainingLesson(
    mission: TrainingMission<Q>,
    store: GameProgressStore,
    audio: AudioController,
    onHome: () -> Unit,
    onMissions: () -> Unit,
    onNext: () -> Unit,
    onReload: () -> Unit,
    fresh: Boolean,
    onFreshStarted: () -> Unit,
    assetsReady: Boolean,
    reactionArt: Map<String, ImageBitmap>,
    word: (Q) -> String,
    voiceId: (Q) -> String,
    instruction: Int? = null,
    showOutlineBeforeReaction: Boolean = false,
    field: @Composable (Q, TrainingFeedback?, String?, (Boolean, Float, Float) -> Unit, Modifier) -> Unit,
) {
    DisposableEffect(audio) { onDispose { audio.stop() } }
    var initial by remember(mission, assetsReady) {
        mutableStateOf(if (!assetsReady) null
        else runCatching { if (fresh) store.newAttempt(mission) else store.resumeAttempt(mission) }.getOrNull())
    }
    LaunchedEffect(initial) { if (initial != null && fresh) onFreshStarted() }
    val restored = initial
    if (restored == null) {
        var confirmRestart by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MissionNavigation(onHome, onMissions)
            Text(stringResource(mission.titleRes), color = VelaPalette.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(if (assetsReady) R.string.save_error else R.string.parts_asset_error))
            Button(onClick = onReload, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.retry_loading))
            }
            if (assetsReady) {
                OutlinedButton(onClick = { confirmRestart = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("restart_unreadable_attempt")) {
                    Text(stringResource(R.string.parts_restart))
                }
            }
        }
        if (confirmRestart) {
            MissionRestartDialog(
                onDismiss = { confirmRestart = false },
                onConfirm = {
                    confirmRestart = false
                    initial = runCatching { store.newAttempt(mission) }.getOrNull()
                },
            )
        }
        return
    }

    var state by remember { mutableStateOf(restored) }
    var saveFailed by remember { mutableStateOf(false) }
    val feedback = state.feedback
    val reaction = feedback?.reaction
    var showReaction by remember(feedback) { mutableStateOf(reaction != null && !showOutlineBeforeReaction) }
    LaunchedEffect(feedback) {
        if (feedback != null) {
            val responseMs = if (feedback.correct) 520L else 650L
            if (reaction == null || showOutlineBeforeReaction) delay(responseMs)
            if (reaction != null) {
                showReaction = true
                delay(ReactionRules.DISPLAY_MS)
            }
            state = state.advance()
        }
    }
    fun accept(correct: Boolean, x: Float, y: Float) {
        if (saveFailed) return
        val next = state.answer(correct, x, y)
        if (next == state) return
        if (store.saveAccepted(state, next, mission)) {
            state = next
            audio.playEffect(AudioEvents.feedback(correct, next.feedback?.reaction))
        } else {
            audio.stop()
            saveFailed = true
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        MissionNavigation(onHome, onMissions)
        Text(stringResource(mission.titleRes), fontSize = 18.sp, color = VelaPalette.Gold, fontWeight = FontWeight.Bold)
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val minBody = (500f * maxOf(1f, fontScale)).dp
            val scroll = if (maxHeight < minBody) Modifier.verticalScroll(rememberScrollState()) else Modifier
            Column(Modifier.fillMaxWidth().then(scroll).height(maxOf(maxHeight, minBody))
                .border(3.dp, VelaPalette.Pink).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ProgressHeader(state.progress, mission.required)
                val body = Modifier.weight(1f).fillMaxWidth()
                val question = state.current
                when {
                    saveFailed -> {
                        Text(stringResource(R.string.save_error), textAlign = TextAlign.Center)
                        Button(onClick = onReload) { Text(stringResource(R.string.retry_loading)) }
                    }
                    showReaction && reaction != null -> ReactionPanel(reaction, reactionArt[reaction.artwork], body)
                    state.done -> TrainingResult(
                        state, reactionArt, onNext.takeIf { state.won && store.nextMission(mission) != null },
                        onMissions, onRetry = {
                            audio.stop()
                            runCatching { store.newAttempt(mission) }.onSuccess { state = it }.onFailure { saveFailed = true }
                        }, body,
                    )
                    question != null -> {
                        Text(word(question), modifier = Modifier.testTag("parts_word"), color = VelaPalette.Gold,
                            fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                        Button(onClick = { audio.playVoice(voiceId(question), "es") }, enabled = feedback == null,
                            modifier = Modifier.heightIn(min = 49.dp).border(2.dp, Color.White, RoundedCornerShape(18.dp)),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VelaPalette.Mint, contentColor = VelaPalette.Night)) {
                            Text(stringResource(R.string.parts_listen), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        val prompt = when (feedback?.correct) {
                            true -> R.string.bravo
                            false -> R.string.ups
                            null -> instruction
                        }
                        val fieldModifier = if (instruction != null && prompt != null) {
                            Text(stringResource(prompt),
                                color = if (feedback?.correct == true) VelaPalette.Gold else Color.White, fontSize = 15.sp,
                                fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                            body
                        } else {
                            val answer = prompt?.let { stringResource(it) }
                            if (answer == null) body else body.semantics { stateDescription = answer }
                        }
                        field(question, feedback, state.attemptId, ::accept, fieldModifier)
                    }
                }
            }
        }
    }
}

private val GameReaction.artwork: String get() = when (this) {
    GameReaction.ERROR -> "reaction_error.webp"
    GameReaction.STREAK -> "reaction_streak.webp"
    GameReaction.COMPLETE -> "reaction_finish.webp"
}

@Composable
private fun TrainingResult(
    state: TrainingAttempt<*>, reactionArt: Map<String, ImageBitmap>, onNext: (() -> Unit)?,
    onMissions: () -> Unit, onRetry: () -> Unit, modifier: Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.won) {
            ReactionPanel(GameReaction.COMPLETE, reactionArt[GameReaction.COMPLETE.artwork], Modifier.weight(1f).fillMaxWidth())
            Text(stringResource(R.string.progress_new_stars, state.progress.newStars), fontSize = 18.sp, color = VelaPalette.Gold)
            Text(stringResource(R.string.parts_practice_note), textAlign = TextAlign.Center, fontSize = 16.sp)
        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.parts_no_lives), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold,
                        color = VelaPalette.Gold, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.progress_new_stars, 0), fontSize = 22.sp, color = VelaPalette.Gold)
                }
            }
        }
        if (onNext != null) {
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("next_mission")) {
                Text(stringResource(R.string.next_mission), fontSize = 22.sp)
            }
        }
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
            Text(stringResource(if (state.won) R.string.parts_practice else R.string.parts_restart), fontSize = 22.sp)
        }
        OutlinedButton(onClick = onMissions, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("terminal_missions")) {
            Text(stringResource(R.string.missions), fontSize = 20.sp)
        }
    }
}
