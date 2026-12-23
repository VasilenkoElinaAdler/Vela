package com.velaelina.cards

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.zip.ZipInputStream

internal val SharedReactionArt=setOf("reaction_error.webp","reaction_streak.webp","reaction_finish.webp")
/** Pure scoped archive reader: only current mission's dependencies are opened. */
internal fun readMissionAssets(mission:PartsMission,openArchive:(String)->java.io.InputStream):Map<String,ByteArray> {
    return readArtwork(mission.archives, SharedReactionArt + mission.art, openArchive)
}

private fun readArtwork(
    archives: List<String>, files: Set<String>, openArchive: (String) -> java.io.InputStream,
): Map<String, ByteArray> {
    val data=mutableMapOf<String,ByteArray>()
    for(archive in archives) {
        ZipInputStream(openArchive(archive)).use { zip ->
            while(true) {
                val entry=zip.nextEntry?:break
                if(entry.name in files) {
                    val bytes=zip.readBytes()
                    require(bytes.size in 1..1_000_000)
                    require(data.put(entry.name,bytes)==null)
                }
                zip.closeEntry()
            }
        }
    }
    require(data.keys==files)
    return data
}

internal fun readSharedReactionArt(context: Context): Map<String, ImageBitmap> =
    readArtwork(PartsMission.TOP.archives, SharedReactionArt, context.assets::open).decodeArtwork()

private fun Map<String, ByteArray>.decodeArtwork(): Map<String, ImageBitmap> = mapValues { (_, bytes) ->
    requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)).asImageBitmap()
}

@Composable
internal fun PartsLesson(
    mission: PartsMission, store: GameProgressStore, audio: AudioController,
    onHome: () -> Unit, onMissions: () -> Unit, onNext: () -> Unit,
    fresh: Boolean, onFreshStarted: () -> Unit,
) {
    val localizedContext = LocalContext.current
    val context = localizedContext.applicationContext
    var reload by remember { mutableIntStateOf(0) }
    val artwork = remember(context, mission, reload) {
        runCatching { readMissionAssets(mission, context.assets::open).decodeArtwork() }.getOrNull()
    }
    val bitmap = artwork?.get(mission.art)
    key(reload) {
        TrainingLesson(
            mission, store, audio, onHome, onMissions, onNext, onReload = { reload++ },
            fresh = fresh, onFreshStarted = onFreshStarted, assetsReady = bitmap != null,
            reactionArt = artwork.orEmpty(), word = { localizedContext.getString(it.labelRes) }, voiceId = BoatPart::voiceId,
            instruction = R.string.parts_instruction,
            adaptiveTextGroups=listOf(VelaTextGroupRequirement(
                mission.parts.map { localizedContext.getString(it.labelRes) },VelaTextGroups.lessonHeading,buttonStyle=false)),
        ) { question, feedback, _, onAnswer, modifier ->
            PartsField(mission, requireNotNull(bitmap), question, feedback, onAnswer, modifier)
        }
    }
}

@Composable
internal fun CoursesLesson(
    store: GameProgressStore, audio: AudioController,
    onHome: () -> Unit, onMissions: () -> Unit, onNext: () -> Unit,
    fresh: Boolean, onFreshStarted: () -> Unit,
) {
    val localizedContext = LocalContext.current
    val context = localizedContext.applicationContext
    var reload by remember { mutableIntStateOf(0) }
    val artwork = remember(context, reload) { M03Artwork.load(context) }
    val lastOrientation = remember(reload) { CourseOrientation() }
    val reactions = remember(context, reload) {
        runCatching {
            readArtwork(PartsMission.TOP.archives, SharedReactionArt, context.assets::open).decodeArtwork()
        }.getOrNull()
    }
    key(reload) {
        TrainingLesson(
            M03Mission, store, audio, onHome, onMissions, onNext, onReload = { reload++ },
            fresh = fresh, onFreshStarted = onFreshStarted, assetsReady = artwork != null && reactions != null,
            reactionArt = reactions.orEmpty(), word = { localizedContext.getString(it.course.labelRes) }, voiceId = M03Question::voiceId,
            showOutlineBeforeReaction = true,
            adaptiveTextGroups=listOf(VelaTextGroupRequirement(
                M03Course.entries.map { localizedContext.getString(it.labelRes) },VelaTextGroups.lessonHeading,buttonStyle=false)),
        ) { question, feedback, attemptId, onAnswer, modifier ->
            val initialStep = lastOrientation.step.takeIf { lastOrientation.attemptId == attemptId }
                ?: question.rotationStep
            SideEffect {
                lastOrientation.attemptId = attemptId
                lastOrientation.step = question.rotationStep
            }
            M03Field(requireNotNull(artwork), question, feedback, onAnswer, modifier, initialStep)
        }
    }
}

// Retain the last orientation while a shared reaction temporarily replaces the field.
private class CourseOrientation(var attemptId: String? = null, var step: Int = 0)

@Composable
private fun PartsField(
    mission: PartsMission, bitmap: ImageBitmap, question: BoatPart, feedback: TrainingFeedback?,
    onAnswer: (Boolean, Float, Float) -> Unit, modifier: Modifier,
) {
    val submit by rememberUpdatedState(onAnswer)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth, maxHeight * mission.aspectRatio)
        val shape = RoundedCornerShape(18.dp)
        val sideStyle = if (mission == PartsMission.SIDE) {
            Modifier.background(VelaPalette.Purple).missionInnerFrame()
        } else Modifier
        Box(Modifier.width(width).aspectRatio(mission.aspectRatio).clip(shape).then(sideStyle)
            .testTag("parts_field").pointerInput(question, feedback) {
                detectTapGestures { point ->
                    if (feedback == null) {
                        val x = point.x / size.width
                        val y = point.y / size.height
                        mission.hit(x, y)?.let { submit(it.part == question, x, y) }
                    }
                }
            }) {
            Image(bitmap, stringResource(mission.diagramRes), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            if (feedback != null) Canvas(Modifier.fillMaxSize()) {
                val center = Offset(feedback.x * size.width, feedback.y * size.height)
                val color = if (feedback.correct) VelaPalette.Gold else VelaPalette.Pink
                drawCircle(color.copy(alpha = .28f), radius = 22.dp.toPx(), center = center)
                drawCircle(color, radius = 22.dp.toPx(), center = center, style = Stroke(3.dp.toPx()))
            }
        }
    }
}
