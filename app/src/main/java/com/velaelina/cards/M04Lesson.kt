package com.velaelina.cards

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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

// Owner-approved five visible phases; no modification to the steering model.
internal const val M04_DEMO_DURATION_MS = 5200L
internal data class M04DemoPose(val heading: Float, val rudder: Float)
internal fun m04DemoPose(elapsedMillis: Double): M04DemoPose {
    val t = elapsedMillis.coerceIn(0.0, M04_DEMO_DURATION_MS.toDouble())
    return when {
        t <= 1200.0 -> M04DemoPose(0f, 0f)
        t <= 1900.0 -> M04DemoPose(0f, (35.0 * (t - 1200.0) / 700.0).toFloat())
        t <= 3700.0 -> M04DemoPose((-25.0 * (t - 1900.0) / 1800.0).toFloat(), 35f)
        t <= 4100.0 -> M04DemoPose(-25f, (35.0 * (4100.0 - t) / 400.0).toFloat())
        else -> M04DemoPose(-25f, 0f)
    }
}

@Composable
private fun SteeringLessonField(question:SteeringTask,attemptId:String,store:GameProgressStore,
    feedback:TrainingFeedback?,onAnswer:(Boolean,Float,Float)->Unit,modifier:Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val language = store.language
    var complete by remember(attemptId, language) { mutableStateOf(store.introSeen(M04Mission, attemptId)) }
    var resumed by remember(lifecycle, attemptId, language) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var generation by remember(lifecycle, attemptId, language) { mutableIntStateOf(0) }
    var elapsedNanos by remember(attemptId, language) { mutableLongStateOf(0L) }
    var firstDraw by remember(attemptId, language) { mutableIntStateOf(-1) }
    var resultDraw by remember(attemptId, language) { mutableIntStateOf(-1) }
    var interactiveDraw by remember(attemptId, language) { mutableIntStateOf(-1) }
    DisposableEffect(lifecycle, attemptId, language) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    if (resumed) {
                        resumed = false
                        generation++
                        elapsedNanos = 0L
                        firstDraw = -1
                        resultDraw = -1
                        interactiveDraw = -1
                    }
                }
                Lifecycle.Event.ON_RESUME -> resumed = true
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val availability = LocalAnswerAvailability.current
    // Only a rendered interactive field may open active timing/input.
    val answerAvailable = complete && resumed && interactiveDraw == generation
    SideEffect { availability(answerAvailable) }

    LaunchedEffect(attemptId, language, lifecycle, generation, resumed, firstDraw, complete) {
        if (complete || !resumed || firstDraw != generation) return@LaunchedEffect
        val currentGeneration = generation
        fun visible() = resumed && generation == currentGeneration &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        // Start only on a frame after drawing the complete neutral field. Loading
        // and background time cannot consume the initial 1200 ms perception hold.
        val start = withFrameNanos { it }
        var resultSince: Long? = null
        while (visible()) {
            val now = withFrameNanos { it }
            if (!visible()) return@LaunchedEffect
            elapsedNanos = (now - start).coerceIn(0L, M04_DEMO_DURATION_MS * 1_000_000L)
            // Require a drawn final pose and a full visible 1100ms result hold;
            // a delayed frame may not silently shorten the result phase.
            if (resultDraw == currentGeneration && resultSince == null) resultSince = now
            if (elapsedNanos >= M04_DEMO_DURATION_MS * 1_000_000L &&
                resultSince?.let { now - it >= 1_100_000_000L } == true) break
        }
        if (visible() && store.markIntroSeen(M04Mission, attemptId)) complete = true
        // Failed/stale durable marker: keep the demonstration and input blocked.
        // Exit/re-entry or a foreground restart safely retries; do not mutate progress.
    }
    val renderedGeneration = generation
    val renderedDemo = !complete
    val renderedMillis = elapsedNanos / 1_000_000.0
    val pose = m04DemoPose(renderedMillis)
    Column(modifier.drawWithContent {
        drawContent()
        if (size.width > 0f && size.height > 0f && resumed && generation == renderedGeneration &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            if (renderedDemo) {
                if (renderedMillis == 0.0 && firstDraw != renderedGeneration) firstDraw = renderedGeneration
                if (renderedMillis >= 4100.0 && resultDraw != renderedGeneration) resultDraw = renderedGeneration
            } else if (interactiveDraw != renderedGeneration) interactiveDraw = renderedGeneration
        }
    }, horizontalAlignment=Alignment.CenterHorizontally,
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
            if(!complete) {
                SteeringField(pose.heading,pose.rudder,-25f,field,demoArrow=true)
            } else {
                key(question,attemptId) {
                    SteeringInteraction(question.start,question.goal,blocked=!answerAvailable || feedback!=null,
                        resetKey=feedback?.correct==false,
                        onRelease={ heading -> if (answerAvailable && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                            question.assess(heading)?.let{onAnswer(it,.5f,.5f)} }) { heading,rudder,input ->
                        SteeringField(heading,rudder,question.goal,field.then(input))
                    }
                }
            }
        }
    }
}
