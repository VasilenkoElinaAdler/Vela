package com.velaelina.cards

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** Real shared game loop; production registration waits for actual M05. */
@Composable
internal fun M06Lesson(
    mission:M06Mission,store:GameProgressStore,audio:AudioController,
    onHome:()->Unit,onMissions:()->Unit,onNext:()->Unit,
    fresh:Boolean,onFreshStarted:()->Unit,
) {
    val context=LocalContext.current.applicationContext
    var reload by remember { mutableIntStateOf(0) }
    val reactions=remember(context,reload){runCatching{readSharedReactionArt(context)}.getOrNull()}
    key(reload) {
        TrainingLesson(mission,store,audio,onHome,onMissions,onNext,onReload={reload++},
            fresh=fresh,onFreshStarted=onFreshStarted,assetsReady=reactions!=null,
            reactionArt=reactions.orEmpty(),word={""},voiceId={"m06.question"},
            acceptedVoiceId={if(it.crossing==WindCrossing.PROA) "m06.virada" else "m06.trasluchada"},
            showOutlineBeforeReaction=true,fieldOwnsScroll=true) { question,feedback,attemptId,onAnswer,modifier ->
            TackChangeField(question,attemptId,feedback,false,onAnswer,modifier)
        }
    }
}
