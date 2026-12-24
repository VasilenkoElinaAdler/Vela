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
    val model=remember(context,reload){runCatching { context.resources.openRawResource(R.raw.m06_trajectories_rev3).reader().use(M06ModelRev3::read) }.getOrNull()}
    key(reload) {
        TrainingLesson(mission,store,audio,onHome,onMissions,onNext,onReload={reload++},
            fresh=fresh,onFreshStarted=onFreshStarted,assetsReady=reactions!=null && model!=null,
            reactionArt=reactions.orEmpty(),word={""},voiceId={"m06.question"},
            acceptedVoiceId={if(it.crossing==WindCrossing.PROA) "m06.virada" else "m06.trasluchada"},
            showOutlineBeforeReaction=true,fieldOwnsScroll=true,adaptiveTextGroups=m06TextRequirements()) { question,feedback,attemptId,onAnswer,modifier ->
            val control=LocalM06FieldControl.current
            if(control==null) TackChangeField(question,attemptId,feedback,false,onAnswer,modifier)
            else M06Rev3Field(question,requireNotNull(model),control,feedback,onAnswer,modifier)
        }
    }
}
