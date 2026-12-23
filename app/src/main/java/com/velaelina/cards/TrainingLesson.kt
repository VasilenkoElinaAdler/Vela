package com.velaelina.cards

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

// Only fields with a blocking demonstration supply their answer availability.
internal val LocalAnswerAvailability = compositionLocalOf<(Boolean) -> Unit> { {} }
internal data class M06FieldControl(val state:M06AttemptState,val observe:(M06AttemptState,M06AttemptState)->Boolean)
internal val LocalM06FieldControl = compositionLocalOf<M06FieldControl?> { null }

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
    acceptedVoiceId: ((Q) -> String)? = null,
    firstVoiceHint: Boolean = false,
    clock: () -> Long = SystemClock::elapsedRealtime,
    field: @Composable (Q, TrainingFeedback?, String?, (Boolean, Float, Float) -> Unit, Modifier) -> Unit,
) {
    DisposableEffect(audio) { onDispose { audio.stop() } }
    var initial by remember(mission, assetsReady) {
        mutableStateOf(if (!assetsReady) null
        else runCatching { if (fresh) store.newAttempt(mission) else store.resumeAttempt(mission, recoverInterruptedTiming = true) }.getOrNull())
    }
    LaunchedEffect(initial) { if (initial != null && fresh) onFreshStarted() }
    val restored = initial
    if (restored == null) {
        var confirmRestart by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MissionHeader(onHome, onMissions)
            Column(Modifier.fillMaxWidth().missionOuterFrame(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            VelaFitText(stringResource(mission.titleRes), color = VelaPalette.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold, plannedLines = plannedMissionTitle(mission.titleRes))
            VelaFitText(stringResource(if (assetsReady) R.string.save_error else R.string.parts_asset_error),
                plannedLines = stringResource(if (assetsReady) R.string.layout_save_error else R.string.layout_parts_asset_error))
            Button(onClick = onReload, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                VelaFitText(stringResource(R.string.retry_loading))
            }
            if (assetsReady) {
                OutlinedButton(onClick = { confirmRestart = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("restart_unreadable_attempt")) {
                    VelaFitText(stringResource(R.string.parts_restart))
                }
            }
            }
        }
        if (confirmRestart) {
            MissionRestartDialog(
                onDismiss = { confirmRestart = false },
                onConfirm = {
                    confirmRestart = false
                    initial = runCatching { store.newAttempt(mission, replaceUnreadable = true) }.getOrNull()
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
    val fieldReportsAvailability = mission == M03Mission || mission == M04Mission || mission is M06Mission
    var fieldAvailable by remember(state.current, state.attemptId) { mutableStateOf(!fieldReportsAvailability) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var runningSince by remember(state.attemptId) { mutableStateOf<Long?>(null) }

    fun closeInterval(): TrainingAttempt<Q> {
        val since = runningSince ?: return state
        val now = clock()
        runningSince = null
        return state.copy(progress = state.progress.copy(
            activeMillis = state.progress.activeMillis?.takeIf { now >= since }?.plus(now - since),
            timingOpen = false,
        ))
    }

    fun pauseTiming() {
        if (runningSince == null) return
        val paused = closeInterval()
        if (store.saveTiming(paused, mission)) state = paused
        else saveFailed = true
    }

    fun refreshTiming() {
        val active = foreground && fieldAvailable && !saveFailed &&
            state.feedback == null && !state.done && !answerVoicePending
        if (!active) {
            pauseTiming()
        } else if (runningSince == null) {
            val startedAt = clock()
            val running = state.copy(progress = state.progress.copy(timingOpen = true))
            if (store.saveTiming(running, mission)) {
                state = running
                runningSince = startedAt
            } else saveFailed = true
        }
    }

    val latestPause by rememberUpdatedState(::pauseTiming)
    val latestRefresh by rememberUpdatedState(::refreshTiming)
    DisposableEffect(lifecycle, mission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    foreground = true
                    latestRefresh()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    foreground = false
                    if(state.m06!=null) audio.stop()
                    latestPause()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            latestPause()
            lifecycle.removeObserver(observer)
        }
    }
    SideEffect { refreshTiming() }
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
    fun observeM06(expected:M06AttemptState,next:M06AttemptState):Boolean {
        if(state.m06!=expected || saveFailed || !foreground || state.feedback!=null || state.done) return false
        if(!next.observed) { fieldAvailable=false; pauseTiming(); if(next==expected.beginObservation())audio.stop() }
        if(saveFailed)return false
        if(!runCatching { store.commitM06Observation(state,next,mission) }.getOrDefault(false)) {
            saveFailed=true;audio.stop();return false
        }
        state=state.copy(m06=next)
        return true
    }
    fun accept(attemptId: String?, revision: Int, marker:M06AttemptState?, correct: Boolean, x: Float, y: Float) {
        if (state.attemptId != attemptId || state.revision != revision ||
            saveFailed || !foreground || state.feedback != null || state.done || state.m06!=marker || (marker!=null&&!fieldAvailable)
        ) return
        // The field guards its own hit zones and animation. If an event arrives before
        // a clock interval is established, preserve the answer without claiming a time.
        val timed = if (runningSince != null) closeInterval()
            else state.copy(progress = state.progress.copy(activeMillis = null, timingOpen = false))
        val next = timed.answer(correct, x, y)
        if (next == timed) return
        val committed = runCatching { store.commitAnswer(state, next, mission) }.getOrNull()
        if (committed != null) {
            val correctTerm=state.current?.let(voiceId)
            val acceptedTerm=if(correct) state.current?.let { q ->
                if(marker!=null && marker.stage==2) when(marker.caseFor(mission.taskId(q))) {
                    "tack" -> "m06.explain.tack"
                    "tack_loss" -> "m06.explain.tack_loss"
                    "controlled" -> "m06.explain.gybe"
                    else -> "m06.explain.gybe_abrupt"
                } else acceptedVoiceId?.invoke(q)
            } else null
            state = committed
            voiceAttention=false
            // Accepted first stage deliberately has no positive feedback/series event.
            if(marker!=null && next.feedback==null) { audio.stop(); return }
            if(marker!=null)fieldAvailable=false
            if (voiceSequence != null) audio.stop()
            val event=AudioEvents.feedback(correct, next.feedback?.reaction)
            val feedbackVoice=AudioEvents.feedbackVoice(correct,next.feedback?.reaction)
            val locale=store.language.tag
            val qaVoices=audio.library?.languages == AppLanguage.entries.map { it.tag }.toSet()
            if (repeatCorrectVoice && correct && correctTerm!=null && audio.canPlayVoice(correctTerm,locale)) {
                answerVoicePending=true
                val voices=if(qaVoices) listOf(correctTerm,feedbackVoice) else listOf(correctTerm)
                audio.playFeedbackThenVoices(event,voices,locale,onSpeaking) { answerVoicePending=false }
            } else if (qaVoices && marker!=null && correct && acceptedTerm!=null) {
                answerVoicePending=true
                audio.playFeedbackThenVoices(event,listOf(acceptedTerm,feedbackVoice),locale) { answerVoicePending=false }
            } else if (qaVoices) {
                audio.playFeedbackThenVoices(event,listOfNotNull(acceptedTerm,feedbackVoice),locale) {}
            } else if (store.language == AppLanguage.ES) audio.playEffect(event)
        } else {
            audio.stop()
            saveFailed = true
        }
    }

    val terms = state.current?.let { q ->
        val step=state.m06
        if(step!=null && step.stage==2) listOf(if(step.caseFor(mission.taskId(q)).startsWith("tack"))
            "m06.quality.tack.question" else "m06.quality.gybe.question")
        else voiceSequence?.invoke(q) ?: listOf(voiceId(q))
    }.orEmpty()
    val listen = terms.takeIf { it.isNotEmpty() && !saveFailed && feedback == null && !state.done && it.all { id -> audio.canPlayVoice(id,store.language.tag) } }
    LaunchedEffect(voiceAttention,listen!=null) {
        if (voiceAttention && listen!=null) store.markVoiceHintSeen(mission)
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        MissionHeader(onHome, onMissions, state.progress, mission.required.size, mission = mission,
            pulseListen = voiceAttention && listen!=null,
            onListen = listen?.let { ids -> {
                voiceAttention=false
                if (voiceSequence != null) audio.playVoiceSequence(ids,store.language.tag,onSpeaking)
                else audio.playVoice(ids.single(),store.language.tag)
                Unit
            } })
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // A field with its own scrolling must be bounded by the actual viewport.
            // Otherwise a nested outer scroll clips the inner answer controls on Compact.
            val innerScroll = fieldOwnsScroll && !saveFailed && !state.done && !(showReaction && reaction != null)
            val minBody = if (innerScroll) maxHeight else ((if (compactChoiceLayout) 260f else 500f) * maxOf(1f, fontScale)).dp
            val scroll = if (!innerScroll && maxHeight < minBody) Modifier.verticalScroll(rememberScrollState()) else Modifier
            // D040/D049: at the narrow enlarged-font M06 viewport recover 16 dp
            // from the decorative inset (8 dp per equal answer). The 3 dp frame,
            // 8 dp outer margin, answer gap, readable font floor and equal edges
            // of the play/answer group remain unchanged. Other profiles are unchanged.
            val horizontalInset = when {
                compactChoiceLayout -> 4.dp
                mission is M06Mission && innerScroll && maxWidth < 320.dp && fontScale > 1f -> 4.dp
                else -> 12.dp
            }
            Column(Modifier.fillMaxWidth().then(scroll).height(maxOf(maxHeight, minBody))
                .missionOuterFrame()
                .padding(horizontal = horizontalInset, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val body = Modifier.weight(1f).fillMaxWidth()
                val question = state.current
                when {
                    saveFailed -> {
                        VelaFitText(stringResource(R.string.save_error), textAlign = TextAlign.Center, plannedLines = stringResource(R.string.layout_save_error))
                        Button(onClick = onReload) { VelaFitText(stringResource(R.string.retry_loading)) }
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
                        if (heading.isNotEmpty()) VelaFitText(heading, modifier = Modifier.testTag("parts_word"), color = if (compactChoiceLayout) Color(0xFFFFF0D0) else VelaPalette.Gold,
                            fontSize = if (compactChoiceLayout) 24.sp else 34.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                        val prompt = when (feedback?.correct) {
                            true -> R.string.bravo
                            false -> R.string.ups
                            null -> instruction
                        }
                        val fieldModifier = if (instruction != null && prompt != null) {
                            val promptText = stringResource(prompt)
                            // D040: predefined whole-word lines for the approved M01/M02
                            // instruction; not automatic wrapping or a new translation.
                            val plannedPrompt = if (prompt == R.string.parts_instruction) {
                                val firstLineWords = when (store.language) {
                                    AppLanguage.ES -> 3 // Toca la parte / correcta del barco.
                                    AppLanguage.EN -> 4 // Tap the correct part / of the boat.
                                    AppLanguage.FR -> 4 // Touche la bonne partie / du bateau.
                                    AppLanguage.RU -> 3 // Нажми на нужную / часть яхты.
                                }
                                val words = promptText.split(' ')
                                words.take(firstLineWords).joinToString(" ") + "\n" +
                                    words.drop(firstLineWords).joinToString(" ")
                            } else null
                            VelaFitText(promptText,
                                color = if (feedback?.correct == true) VelaPalette.Gold else Color.White, fontSize = 15.sp,
                                fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, plannedLines = plannedPrompt)
                            body
                        } else {
                            val answer = prompt?.let { stringResource(it) }
                            if (answer == null) body else body.semantics { stateDescription = answer }
                        }
                        val attemptId = state.attemptId
                        val revision = state.revision
                        val marker=state.m06
                        CompositionLocalProvider(LocalM06FieldControl provides marker?.let { M06FieldControl(it,::observeM06) },
                            LocalAnswerAvailability provides { available ->
                            fieldAvailable = available
                            refreshTiming()
                        }) {
                            field(question, feedback, attemptId, { correct, x, y ->
                                accept(attemptId, revision, marker, correct, x, y)
                            }, fieldModifier)
                        }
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

        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VelaFitText(stringResource(R.string.parts_no_lives), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold,
                        color = VelaPalette.Gold, textAlign = TextAlign.Center)

                }
            }
        }
        state.progress.result?.let { result ->
            VelaFitText(stringResource(R.string.mission_result_score, result.score, result.delta),
                fontSize = 18.sp, color = VelaPalette.Gold)
            if (state.won) {
                result.seconds?.let {
                    VelaFitText(stringResource(R.string.mission_result_time, it / 60, it % 60))
                }
                if (result.record) VelaFitText(stringResource(R.string.mission_result_record))
            }
        }
        if (onNext != null) {
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("next_mission")) {
                VelaFitText(stringResource(R.string.next_mission) + " →", fontSize = 22.sp)
            }
        }
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
            VelaFitText(stringResource(R.string.parts_practice), fontSize = 22.sp)
        }
        OutlinedButton(onClick = onMissions, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("terminal_missions")) {
            VelaFitText(stringResource(R.string.missions), fontSize = 20.sp)
        }
    }
}
