package com.velaelina.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun M03Field(
    artwork: M03Artwork,
    question: M03Question,
    feedback: TrainingFeedback?,
    onAnswer: (Boolean, Float, Float) -> Unit,
    modifier: Modifier,
    initialStep: Int = question.rotationStep,
) {
    val localizedContext = LocalContext.current
    val targetDegrees = question.rotationStep * 45f
    val rotation = remember { Animatable(initialStep * 45f) }
    LaunchedEffect(targetDegrees) {
        val distance = shortestRotation(rotation.value, targetDegrees)
        if (distance != 0f) rotation.animateTo(rotation.value + distance, tween(600))
        rotation.snapTo(targetDegrees)
    }

    val degrees = rotation.value
    val ready = feedback == null && !rotation.isRunning && shortestRotation(degrees, targetDegrees) == 0f
    val availability = LocalAnswerAvailability.current
    SideEffect { availability(ready) }
    val select: (M03Zone) -> Unit = { zone ->
        onAnswer(question.course.accepts(zone.id), zone.anchor.x / m03Canvas.width, zone.anchor.y / m03Canvas.height)
    }
    val handleTap by rememberUpdatedState<(Offset, IntSize) -> Unit> { tap, size ->
        M03Transform(Size(size.width.toFloat(), size.height.toFloat()))
            .hit(tap, degrees, artwork.zones, ready)
            ?.let(select)
    }
    val pulse by rememberInfiniteTransition(label = "M03 wind").animateFloat(
        initialValue = 1f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "M03 arrows"
    )
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier
            .testTag("m03_field")
            .onSizeChanged { fieldSize = it }
            .pointerInput(artwork) {
                detectTapGestures { handleTap(it, size) }
            }
    ) {
        Canvas(Modifier.fillMaxSize().missionArtworkFrame { viewport ->
            val t=M03Transform(viewport)
            Rect(t.origin,Size(m03Canvas.width*t.scale,m03Canvas.height*t.scale))
        }) {
            val transform = M03Transform(size)
            translate(transform.origin.x, transform.origin.y) {
                scale(transform.scale, Offset.Zero) {
                    drawImage(artwork.background.bitmap, artwork.background.origin)
                    rotate(degrees, m03Pivot) {
                        drawImage(artwork.ring.bitmap, artwork.ring.origin)
                        drawImage(artwork.windCircle.bitmap, artwork.windCircle.origin)
                        scale(pulse, artwork.arrows.center) {
                            drawImage(artwork.arrows.bitmap, artwork.arrows.origin)
                        }
                    }
                }
            }
            if (feedback != null) {
                drawM03Feedback(artwork.zones, feedback, transform, degrees)
            }
        }

        if (fieldSize != IntSize.Zero) {
            val transform = M03Transform(Size(fieldSize.width.toFloat(), fieldSize.height.toFloat()))
            artwork.zones.forEach { zone ->
                val anchor = transform.screen(zone.anchor, degrees)
                Box(
                    Modifier
                        .offset {
                            IntOffset(anchor.x.roundToInt() - 24.dp.roundToPx(), anchor.y.roundToInt() - 24.dp.roundToPx())
                        }
                        .size(48.dp)
                        .testTag("m03_${zone.id}")
                        .semantics {
                            contentDescription = localizedContext.getString(R.string.boat_number, zone.id.takeLast(1).toInt())
                            role = Role.Button
                            if (ready) onClick { select(zone); true } else disabled()
                        }
                )
            }
        }
    }
}

private fun shortestRotation(from: Float, to: Float): Float =
    ((to - from + 540f) % 360f) - 180f

private fun DrawScope.drawM03Feedback(
    zones: List<M03Zone>,
    feedback: TrainingFeedback,
    transform: M03Transform,
    degrees: Float
) {
    val anchor = Offset(feedback.x * m03Canvas.width, feedback.y * m03Canvas.height)
    val boat = zones.firstOrNull { it.contains(anchor) } ?: return
    val path = Path().apply {
        val start = transform.screen(boat.polygon.first(), degrees)
        moveTo(start.x, start.y)
        boat.polygon.drop(1).forEach {
            val point = transform.screen(it, degrees)
            lineTo(point.x, point.y)
        }
        close()
    }
    val color = if (feedback.correct) VelaPalette.Correct else VelaPalette.Incorrect
    drawPath(path, color.copy(alpha = 0.3f), style = Stroke(6.dp.toPx()))
    drawPath(path, color, style = Stroke(2.dp.toPx()))

    val radial = anchor - m03Pivot
    val tangent = Offset(-radial.y, radial.x) / radial.getDistance()
    val center = transform.screen(anchor + tangent * 108f, degrees)
    drawCircle(VelaPalette.Night, 10.dp.toPx(), center)
    drawCircle(color, 10.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
    val arm = 4.dp.toPx()
    fun line(from: Offset, to: Offset) =
        drawLine(color, center + from, center + to, 2.dp.toPx(), cap = StrokeCap.Round)

    if (feedback.correct) {
        line(Offset(-arm, 0f), Offset(-arm / 3f, arm * .7f))
        line(Offset(-arm / 3f, arm * .7f), Offset(arm, -arm * .75f))
    } else {
        line(Offset(-arm, -arm), Offset(arm, arm))
        line(Offset(-arm, arm), Offset(arm, -arm))
    }
}
