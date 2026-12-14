package com.velaelina.cards

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

/** Exact eight-row working catalogue recovered from DEV_STORY_M05.md §4
 * in handover v1.1.0. Rows/distractors are a technical review candidate;
 * no final pedagogical acceptance or new Decision is implied.
 * A negative opening denotes the opposite side on the same heading.
 */
internal enum class CourseExercise(val id:String,val transition:CourseChange,val mirrored:Boolean,val wrongOpening:Float) {
    E01("course_change.01",CourseChange.LARGO_TRAVES,false,75f),
    E02("course_change.02",CourseChange.TRAVES_CENIDA,true,45f),
    E03("course_change.03",CourseChange.CENIDA_TRAVES,false,15f),
    E04("course_change.04",CourseChange.TRAVES_LARGO,true,45f),
    E05("course_change.05",CourseChange.LARGO_CENIDA,false,75f),
    E06("course_change.06",CourseChange.CENIDA_LARGO,true,15f),
    E07("course_change.07",CourseChange.LARGO_CENIDA,true,-15f),
    E08("course_change.08",CourseChange.CENIDA_LARGO,false,-75f);
    fun pose(correct:Boolean)=if(correct)transition.correctPose(mirrored)
        else SailingPose(transition.endHeading,wrongOpening,mirrored)
}

internal data class CoursePrompt(val task:CourseExercise,val correctOnLeft:Boolean) {
    fun isCorrect(index:Int)=(index==0)==correctOnLeft
}

internal object M05Mission:TrainingMission<CoursePrompt> {
    override val storageKey="m05"
    override val titleRes=R.string.m05_title
    override val prerequisites=setOf(M04Mission.storageKey)
    override val required=CourseExercise.entries.map{it.id}.toSet()
    override fun taskId(question:CoursePrompt)=question.task.id
    override fun encode(question:CoursePrompt)=question.task.id+if(question.correctOnLeft)":L" else ":R"
    override fun decode(token:String):CoursePrompt? {
        val p=token.split(':')
        if(p.size!=2||p[1] !in setOf("L","R"))return null
        return CoursePrompt(CourseExercise.entries.firstOrNull{it.id==p[0]}?:return null,p[1]=="L")
    }
    override fun validOrder(order:List<CoursePrompt>)=order.size==required.size&&order.map(::taskId).toSet()==required
    override fun newOrder(previous:List<CoursePrompt>):List<CoursePrompt> {
        val rng=Random.Default
        val next=CourseExercise.entries.shuffled(rng)
        val tasks=if(next==previous.map{it.task})next.drop(1)+next.first() else next
        return tasks.map{CoursePrompt(it,rng.nextBoolean())}
    }
}

@Composable
internal fun M05Lesson(store:GameProgressStore,audio:AudioController,onHome:()->Unit,onMissions:()->Unit,
    onNext:()->Unit,fresh:Boolean,onFreshStarted:()->Unit) {
    val context=LocalContext.current.applicationContext
    var reload by remember{mutableIntStateOf(0)}
    val reactions=remember(context,reload){runCatching{readSharedReactionArt(context)}.getOrNull()}
    key(reload) {
        TrainingLesson(M05Mission,store,audio,onHome,onMissions,onNext,onReload={reload++},
            fresh=fresh,onFreshStarted=onFreshStarted,assetsReady=reactions!=null,
            reactionArt=reactions.orEmpty(),word={""},voiceId={"m05.question"},
            voiceSequence={listOf("m05.question","m05.choose")},
            showOutlineBeforeReaction=true,fieldOwnsScroll=true,correctOutlineMs=1100L) { question,feedback,_,onAnswer,modifier ->
            key(question) { CourseExerciseField(question,feedback,onAnswer,modifier) }
        }
    }
}

@Composable
private fun CourseExerciseField(question:CoursePrompt,feedback:TrainingFeedback?,
    onAnswer:(Boolean,Float,Float)->Unit,modifier:Modifier) {
    val task=question.task
    val art=sailingArtwork()
    val fraction by animateFloatAsState(if(feedback?.correct==true)1f else 0f,
        tween(1000),label="course change")
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        VelaFitText(stringResource(R.string.m05_question),color=VelaPalette.Gold,fontSize=24.sp,textAlign=TextAlign.Center)
        SailingExerciseField(art,task.transition.from,task.transition.to,
            task.transition.pose(fraction,task.mirrored),task.transition.target(task.mirrored),
            // Vertical arc describes cazar/lascar; horizontal reflection only
            // changes the reading direction of the already mirrored poses.
            reverseArrow=!task.transition.cazar, observeM05Upper=true,
            m05RightToLeft=task.mirrored) {
            VelaFitText(stringResource(R.string.m05_choose),color=Color.White,textAlign=TextAlign.Center)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                repeat(2){index ->
                    val correct=question.isCorrect(index)
                    val selected=feedback!=null&&kotlin.math.abs(feedback.x-(index+.5f)/2f)<.01f
                    val ink=if(!selected)VelaPalette.Lilac else if(feedback?.correct==true)VelaPalette.Correct else VelaPalette.Incorrect
                    val label=stringResource(if(index==0)R.string.m05_left else R.string.m05_right)
                    OutlinedButton(onClick={if(feedback==null)onAnswer(correct,(index+.5f)/2f,.5f)},
                        enabled=feedback==null,modifier=Modifier.weight(1f).heightIn(min=48.dp)
                            .testTag("m05_choice_${index}").semantics{contentDescription=label},
                        border=BorderStroke(1.5.dp,ink),shape=RoundedCornerShape(14.dp),
                        contentPadding=PaddingValues(4.dp)) {
                        SailingBoat(art,task.pose(correct),Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
