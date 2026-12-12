package com.velaelina.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

/** Working fixtures and assessment from the original M04 specification / art
 * handover. Technical review candidate, not final pedagogical acceptance.
 */
internal enum class SteeringTask(val id:String,val start:Float,val goal:Float) {
    PORT_BASIC("steering.port.basic",0f,-25f),
    STARBOARD_BASIC("steering.starboard.basic",0f,25f),
    PORT_ROTATED("steering.port.rotated",25f,-25f),
    STARBOARD_ROTATED("steering.starboard.rotated",-25f,25f);

    private fun difference(a:Float,b:Float)=((a-b)%360f+540f)%360f-180f
    // Handover proposal: assess deliberate release; neutral/unfinished actions
    // do not cost a heart, clearly opposite movement (>=10°) does.
    fun assess(heading:Float):Boolean? {
        if(abs(difference(heading,goal))<=8f)return true
        val movement=difference(heading,start)
        if(abs(movement)>=10f && sign(movement)!=sign(difference(goal,start)))return false
        return null
    }
}

internal object M04Mission:TrainingMission<SteeringTask> {
    override val storageKey="m04"
    override val titleRes=R.string.m04_title
    override val prerequisites=setOf(M03Mission.storageKey)
    override val required=SteeringTask.entries.map{it.id}.toSet()
    override fun taskId(question:SteeringTask)=question.id
    override fun encode(question:SteeringTask)=question.id
    override fun decode(token:String)=SteeringTask.entries.firstOrNull{it.id==token}
    override fun validOrder(order:List<SteeringTask>)=order.size==required.size && order.map(::taskId).toSet()==required
    override fun newOrder(previous:List<SteeringTask>):List<SteeringTask> {
        val next=SteeringTask.entries.shuffled(Random.Default)
        return if(next==previous)next.drop(1)+next.first() else next
    }
}

@Composable
internal fun M04Lesson(store:GameProgressStore,audio:AudioController,onHome:()->Unit,
    onMissions:()->Unit,onNext:()->Unit,fresh:Boolean,onFreshStarted:()->Unit) {
    val context=LocalContext.current.applicationContext
    var reload by remember { mutableIntStateOf(0) }
    val reactions=remember(context,reload){runCatching{readSharedReactionArt(context)}.getOrNull()}
    key(reload) {
        TrainingLesson(M04Mission,store,audio,onHome,onMissions,onNext,onReload={reload++},
            fresh=fresh,onFreshStarted=onFreshStarted,assetsReady=reactions!=null,
            reactionArt=reactions.orEmpty(),word={""},voiceId={"m04.question"},
            voiceSequence={listOf("m04.question","m04.target")},
            showOutlineBeforeReaction=true,fieldOwnsScroll=true) { question,feedback,attemptId,onAnswer,modifier ->
            SteeringLessonField(question,requireNotNull(attemptId),store,feedback,onAnswer,modifier)
        }
    }
}

@Composable
private fun SteeringLessonField(question:SteeringTask,attemptId:String,store:GameProgressStore,
    feedback:TrainingFeedback?,onAnswer:(Boolean,Float,Float)->Unit,modifier:Modifier) {
    var demo by remember(attemptId){mutableStateOf(!store.introSeen(M04Mission,attemptId))}
    val availability = LocalAnswerAvailability.current
    // Read the state in this composition. BoxWithConstraints has its own composition,
    // so reading it only inside that field would not rerun this availability effect.
    val answerAvailable = !demo
    SideEffect { availability(answerAvailable) }
    val phase=remember(attemptId){Animatable(0f)}
    LaunchedEffect(attemptId) {
        if(demo) {
            delay(400L)
            phase.animateTo(1f,tween(1100,easing=LinearEasing))
            delay(350L)
            store.markIntroSeen(M04Mission,attemptId)
            demo=false
        }
    }
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(5.dp)) {
        val prompt=when(feedback?.correct) {
            true->R.string.bravo
            false->R.string.ups
            null->R.string.m04_steer_prompt
        }
        VelaFitText(stringResource(prompt),color=VelaPalette.Gold,
            fontSize=24.sp,textAlign=TextAlign.Center)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
            val width=minOf(maxWidth,maxHeight*(767f/1014f))
            val field=Modifier.width(width)
            if(!answerAvailable) {
                SteeringField(-25f*phase.value,if(phase.value in 0.01f..0.99f)35f else 0f,
                    -25f,field,demoArrow=true)
            } else {
                key(question,attemptId) {
                    SteeringInteraction(question.start,question.goal,blocked=feedback!=null,
                        resetKey=feedback?.correct==false,
                        onRelease={ heading -> question.assess(heading)?.let{onAnswer(it,.5f,.5f)} }) { heading,rudder,input ->
                        SteeringField(heading,rudder,question.goal,field.then(input))
                    }
                }
            }
        }
    }
}
