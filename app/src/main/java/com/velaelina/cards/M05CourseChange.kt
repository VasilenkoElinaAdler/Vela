package com.velaelina.cards

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** First authorized review exercise only: LARGO -> CEÑIDA. Handover v1.1.0.
 * A mirror is a view of the same question, not another task or permanent award.
 * No other proposed question/distractor is activated by this component.
 */
internal object M05FirstExercise {
    const val START_HEADING = 135f
    const val END_HEADING = 45f
    fun animatedPose(heading: Float, mirrored: Boolean): SailingPose {
        require(heading in END_HEADING..START_HEADING)
        // 135/75 -> 90/45 -> 45/15, fixed wind and the same two sail pivots.
        return SailingPose(heading, CourseChange.openingAt(heading), mirrored)
    }
    fun targetPose(mirrored: Boolean) = SailingPose(END_HEADING, null, mirrored)
    fun answerPose(correct: Boolean, mirrored: Boolean) =
        SailingPose(END_HEADING, if (correct) 15f else 75f, mirrored)
}

/** The wrong opening is supplied explicitly by a review fixture/approved task.
 * No default distractor is inferred for an unapproved exercise. */
internal data class M05ReviewExercise(val transition:CourseChange,val wrongOpening:Float) {
    init { require(wrongOpening in setOf(15f,45f,75f) && wrongOpening!=transition.correctPose().opening) }
    fun answerPose(correct:Boolean,mirrored:Boolean)=if(correct)transition.correctPose(mirrored)
        else SailingPose(transition.endHeading,wrongOpening,mirrored)
    companion object { val FIRST=M05ReviewExercise(CourseChange.LARGO_CENIDA,75f) }
}

@Composable
internal fun CourseChangeScreen(
    audio: AudioController, onHome: () -> Unit, onMissions: () -> Unit,
    mirrored: Boolean = false,
    review: M05ReviewExercise = M05ReviewExercise.FIRST,
) {
    DisposableEffect(audio) { onDispose { audio.stop() } }
    val artwork = sailingArtwork()
    var lives by rememberSaveable(mirrored,review.transition.reference,review.wrongOpening) { mutableIntStateOf(GameRules.INITIAL_HEARTS) }
    var correct by rememberSaveable(mirrored,review.transition.reference,review.wrongOpening) { mutableStateOf(false) }
    var correctOnLeft by rememberSaveable(mirrored,review.transition.reference,review.wrongOpening) { mutableStateOf(kotlin.random.Random.nextBoolean()) }
    var showingError by rememberSaveable(mirrored,review.transition.reference,review.wrongOpening) { mutableStateOf(false) }
    val showSeriesReaction = showingError &&
        GameRules.INITIAL_HEARTS - lives == ReactionRules.WRONG_THRESHOLD
    LaunchedEffect(showingError) {
        if (showingError) {
            delay(if (showSeriesReaction) ReactionRules.DISPLAY_MS else 650L)
            showingError = false
        }
    }
    val task=review.transition.reference
    val progress = GameProgress(
        lives = lives, completed = if (correct) setOf(task) else emptySet(), stars = if (correct) 1 else 0,
    )
    val fraction by animateFloatAsState(if(correct)1f else 0f,tween(),label="course heading")

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().background(VelaPalette.Night).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        MissionHeader(onHome, onMissions, progress, taskCount = 8, mission=M05Mission)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).missionOuterFrame().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VelaFitText(stringResource(R.string.m05_question), color = VelaPalette.Gold,
                fontSize = 24.sp, textAlign = TextAlign.Center)
            SailingExerciseField(
                artwork,review.transition.from,review.transition.to,
                review.transition.pose(fraction,mirrored),review.transition.target(mirrored),
                // Mirrored arrow remains a layout review candidate, not final pedagogy.
                reverseArrow = mirrored,
            ) {
                VelaFitText(stringResource(if (showSeriesReaction) R.string.ups else R.string.m05_choose),
                    color = Color.White, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (left in listOf(true, false)) {
                        val isCorrect = left == correctOnLeft
                        OutlinedButton(
                            onClick = {
                                if (showingError || correct || lives == 0) return@OutlinedButton
                                val current = GameProgress(lives = lives)
                                val next = GameRules.answer(current, task, isCorrect,
                                    setOf(task), awardOnCompletion = false)
                                val previousErrors = (GameRules.INITIAL_HEARTS - lives) % ReactionRules.WRONG_THRESHOLD
                                val (_, reaction) = AnswerSeries(wrong = previousErrors).accept(isCorrect)
                                lives = next.lives
                                correct = next.stars > 0
                                audio.playEffect(AudioEvents.feedback(isCorrect, reaction))
                                showingError = !isCorrect && lives > 0
                            },
                            enabled = !correct && lives > 0 && !showingError,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, VelaPalette.Lilac),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = VelaPalette.Night.copy(alpha = .45f)),
                            contentPadding = PaddingValues(4.dp),
                        ) {
                            val label = stringResource(if (left) R.string.m05_left else R.string.m05_right)
                            Box(Modifier.fillMaxWidth().semantics { contentDescription = label }) {
                                SailingBoat(artwork, review.answerPose(isCorrect, mirrored), Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
            if (correct || lives == 0) {
                if (lives == 0) VelaFitText(stringResource(R.string.parts_no_lives))
                Button(onClick = {
                    audio.stop()
                    lives = GameRules.INITIAL_HEARTS
                    correct = false
                    correctOnLeft = !correctOnLeft
                }) {
                    VelaFitText(stringResource(R.string.parts_restart))
                }
            }
        }
    }
}

@Composable
internal fun SailingExerciseField(
    artwork: SailingArtwork,
    from: M03Course,
    to: M03Course,
    startingPose: SailingPose,
    endingPose: SailingPose,
    reverseArrow: Boolean = false,
    observeM05Upper: Boolean = false,
    m05RightToLeft: Boolean = false,
    choices: @Composable ColumnScope.() -> Unit,
) {
    val shape = MissionChrome.shape
    Column(
        Modifier.widthIn(max = 440.dp).fillMaxWidth()
            .background(VelaPalette.Purple, shape)
            .missionInnerFrame().padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        WindArrows(Modifier.width(64.dp).height(28.dp).m05UpperTag(observeM05Upper, "wind"))
        VelaFitText(stringResource(R.string.m05_wind), color = VelaPalette.Gold)
        CourseLabels(from, to, observeM05Upper, m05RightToLeft)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val leftPose = if (m05RightToLeft) endingPose else startingPose
            val rightPose = if (m05RightToLeft) startingPose else endingPose
            CourseBoat(artwork, leftPose, Modifier.weight(1f).m05UpperTag(observeM05Upper, if (m05RightToLeft) "target" else "start"))
            TurnArrow(Modifier.width(40.dp).height(32.dp).m05UpperTag(observeM05Upper, "arrow").graphicsLayer {
                scaleX = if (m05RightToLeft) -1f else 1f
                scaleY = if (reverseArrow) -1f else 1f
            })
            CourseBoat(artwork, rightPose, Modifier.weight(1f).m05UpperTag(observeM05Upper, if (m05RightToLeft) "start" else "target"))
        }
        choices()
    }
}

/** Captions use the entire field width, not the narrower boat slots beside the arrow.
 * Keep the full approved words and the from/to ordering, even at large font scale.
 */
@Composable
private fun CourseLabels(from: M03Course, to: M03Course, observeM05Upper: Boolean, rightToLeft: Boolean) {
    val labels = if (rightToLeft) listOf(stringResource(to.labelRes), stringResource(from.labelRes))
        else listOf(stringResource(from.labelRes), stringResource(to.labelRes))
    val roles = if (rightToLeft) listOf("target_label", "start_label") else listOf("start_label", "target_label")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val plan=planVelaEqualText(M03Course.entries.map { stringResource(it.labelRes) },
            maxWidth,VelaTextGroups.courseCaptions)
        if (plan.fits) {
            val font=plan.font
            Row(Modifier.fillMaxWidth().velaGroupFits(true),horizontalArrangement=Arrangement.SpaceBetween) {
                for ((index, label) in labels.withIndex()) {
                    VelaMeasuredText(label, Modifier.width(plan.slotWidth).m05UpperTag(observeM05Upper, roles[index]), color = VelaPalette.Lilac,
                        fontSize = font, textAlign = TextAlign.Center)
                }
            }
        } else {
            // At extreme widths/font scales, separate the captions vertically.
            // Start/end alignment still associates each caption with its own boat.
            Column(Modifier.fillMaxWidth()) {
                VelaFitText(labels[0], Modifier.align(Alignment.Start).m05UpperTag(observeM05Upper, roles[0]), color = VelaPalette.Lilac,
                    fontSize = 16.sp)
                VelaFitText(labels[1], Modifier.align(Alignment.End).m05UpperTag(observeM05Upper, roles[1]), color = VelaPalette.Lilac,
                    fontSize = 16.sp)
            }
        }
    }
}

private fun Modifier.m05UpperTag(enabled: Boolean, role: String): Modifier =
    if (enabled) testTag("m05_upper_$role") else this

@Composable
private fun CourseBoat(artwork: SailingArtwork, pose: SailingPose, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        SailingBoat(artwork, pose, Modifier.fillMaxWidth())
    }
}

@Composable
private fun WindArrows(modifier: Modifier) {
    Canvas(modifier) {
        val width = 2.dp.toPx()
        for (index in 1..3) {
            val x = size.width * index / 4f
            val tip = Offset(x, size.height * .8f)
            drawLine(VelaPalette.Gold, Offset(x, size.height * .1f), tip, width, StrokeCap.Round)
            drawLine(VelaPalette.Gold, tip - Offset(4.dp.toPx(), 5.dp.toPx()), tip, width, StrokeCap.Round)
            drawLine(VelaPalette.Gold, tip - Offset(-4.dp.toPx(), 5.dp.toPx()), tip, width, StrokeCap.Round)
        }
    }
}

@Composable
private fun TurnArrow(modifier: Modifier) {
    Canvas(modifier) {
        val curve = Path().apply {
            moveTo(size.width * .03f, size.height * .33f)
            quadraticTo(size.width * .50f, size.height * .90f, size.width * .91f, size.height * .33f)
        }
        drawPath(curve, VelaPalette.Lilac, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        val tip = Path().apply {
            moveTo(size.width * .75f, size.height * .28f)
            lineTo(size.width * .98f, size.height * .24f)
            lineTo(size.width * .95f, size.height * .51f)
            close()
        }
        drawPath(tip, VelaPalette.Lilac)
    }
}
