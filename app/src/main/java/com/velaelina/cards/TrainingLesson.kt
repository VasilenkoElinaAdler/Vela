package com.velaelina.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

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
    fieldOwnsScroll: Boolean = false,
    correctOutlineMs: Long = 520L,
    voiceSequence: ((Q) -> List<String>)? = null,
    onSpeaking: (String?) -> Unit = {},
    compactChoiceLayout: Boolean = false,
    repeatCorrectVoice: Boolean = false,
    firstVoiceHint: Boolean = false,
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
            MissionHeader(onHome, onMissions)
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
    var answerVoicePending by remember { mutableStateOf(false) }
    var voiceAttention by remember(mission) { mutableStateOf(firstVoiceHint && !store.voiceHintSeen(mission)) }
    val feedback = state.feedback
    val reaction = feedback?.reaction
    var showReaction by remember(feedback) { mutableStateOf(reaction != null && !showOutlineBeforeReaction) }
    LaunchedEffect(feedback) {
        if (feedback != null) {
            val responseMs = if (feedback.correct) correctOutlineMs else 650L
            if (reaction == null || showOutlineBeforeReaction) delay(responseMs)
            if (reaction != null) {
                showReaction = true
                delay(ReactionRules.DISPLAY_MS)
            }
            if (answerVoicePending) {
                withTimeoutOrNull(6000L) { snapshotFlow { answerVoicePending }.first { !it } }
                if (answerVoicePending) { audio.stop(); answerVoicePending=false }
            }
            state = state.advance()
        }
    }
    fun accept(correct: Boolean, x: Float, y: Float) {
        if (saveFailed) return
        val next = state.answer(correct, x, y)
        if (next == state) return
        if (store.saveAccepted(state, next, mission)) {
            val correctTerm=state.current?.let(voiceId)
            state = next
            voiceAttention=false
            if (voiceSequence != null) audio.stop()
            val event=AudioEvents.feedback(correct, next.feedback?.reaction)
            if (repeatCorrectVoice && correct && correctTerm!=null && audio.canPlayVoice(correctTerm,"es")) {
                answerVoicePending=true
                audio.playFeedbackThenVoice(event,correctTerm,"es",onSpeaking) { answerVoicePending=false }
            } else audio.playEffect(event)
        } else {
            audio.stop()
            saveFailed = true
        }
    }

    val terms = state.current?.let { q -> voiceSequence?.invoke(q) ?: listOf(voiceId(q)) }.orEmpty()
    val listen = terms.takeIf { it.isNotEmpty() && !saveFailed && feedback == null && !state.done && it.all { id -> audio.canPlayVoice(id,"es") } }
    LaunchedEffect(voiceAttention,listen!=null) {
        if (voiceAttention && listen!=null) store.markVoiceHintSeen(mission)
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        MissionHeader(onHome, onMissions, state.progress, mission.required.size,
            pulseListen = voiceAttention && listen!=null,
            onListen = listen?.let { ids -> {
                voiceAttention=false
                if (voiceSequence != null) audio.playVoiceSequence(ids,"es",onSpeaking)
                else audio.playVoice(ids.single(),"es")
                Unit
            } })
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // A field with its own scrolling must be bounded by the actual viewport.
            // Otherwise a nested outer scroll clips the inner answer controls on Compact.
            val innerScroll = fieldOwnsScroll && !saveFailed && !state.done && !(showReaction && reaction != null)
            val minBody = if (innerScroll) maxHeight else ((if (compactChoiceLayout) 260f else 500f) * maxOf(1f, fontScale)).dp
            val scroll = if (!innerScroll && maxHeight < minBody) Modifier.verticalScroll(rememberScrollState()) else Modifier
            Column(Modifier.fillMaxWidth().then(scroll).height(maxOf(maxHeight, minBody))
                .then(if (compactChoiceLayout) Modifier else Modifier.border(3.dp, VelaPalette.Pink))
                .padding(horizontal = if (compactChoiceLayout) 4.dp else 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                        val heading = word(question)
                        if (heading.isNotEmpty()) Text(heading, modifier = Modifier.testTag("parts_word"), color = if (compactChoiceLayout) Color(0xFFFFF0D0) else VelaPalette.Gold,
                            fontSize = if (compactChoiceLayout) 24.sp else 34.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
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
