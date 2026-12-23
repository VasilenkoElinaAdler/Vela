package com.velaelina.cards

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

/** Common game engine attachment, unlocked only after the actual M06.
 * The explicitly opted-in Decision 041 QA pack uses the same stable voice IDs.
 */
@Composable
internal fun M07Lesson(
    mission: M07Mission, store: GameProgressStore, audio: AudioController,
    onHome: () -> Unit, onMissions: () -> Unit, onNext: () -> Unit,
    fresh: Boolean, onFreshStarted: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val questionText = stringResource(R.string.m07_question)
    var reload by remember { mutableIntStateOf(0) }
    val reactions = remember(context,reload) { runCatching { readSharedReactionArt(context) }.getOrNull() }
    var spoken by remember(reload) { mutableStateOf<String?>(null) }
    key(reload) {
        TrainingLesson(
            mission,store,audio,onHome,onMissions,onNext,onReload={ reload++ },
            fresh=fresh,onFreshStarted=onFreshStarted,assetsReady=reactions!=null,
            reactionArt=reactions.orEmpty(),word={ questionText },voiceId={ it.pose.setting.voiceId },
            voiceSequence={ it.voiceTerms },onSpeaking={ spoken=it },
            compactChoiceLayout=true,showOutlineBeforeReaction=true,adaptiveTextGroups=m07TextRequirements(),
            repeatCorrectVoice=true,firstVoiceHint=true,
        ) { question,feedback,_,onAnswer,modifier ->
            M07AnswerField(question,feedback,
                spoken=SailSetting.entries.firstOrNull { it.voiceId==spoken },
                onAnswer=onAnswer,modifier=modifier)
        }
    }
}
