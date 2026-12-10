package com.velaelina.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.imageResource

internal data class SailingPose(
    val heading: Float,
    val opening: Float?,
    val mirrored: Boolean = false,
)

internal class SailingArtwork(val hull: ImageBitmap, val main: ImageBitmap, val jib: ImageBitmap)

@Composable
internal fun sailingArtwork(): SailingArtwork = SailingArtwork(
    ImageBitmap.imageResource(R.drawable.m05_hull),
    ImageBitmap.imageResource(R.drawable.m05_main),
    ImageBitmap.imageResource(R.drawable.m05_jib),
)

@Composable
internal fun SailingBoat(artwork: SailingArtwork, pose: SailingPose, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f)) {
        // The handover measures pixel indices. Compose places pixel centers at index + 0.5.
        val pivot = Offset(513f, 512.5f)
        val ratio = size.width / 1026f
        scale(ratio, ratio, Offset.Zero) {
            scale(if (pose.mirrored) -1f else 1f, 1f, pivot) {
                rotate(pose.heading, pivot) {
                    drawImage(artwork.hull)
                    pose.opening?.let { opening ->
                        rotate(-opening - 28.17244f, Offset(512.96166f, 493.91599f)) { drawImage(artwork.main) }
                        rotate(-opening + 44.47755f, Offset(513.07509f, 334.45563f)) { drawImage(artwork.jib) }
                    }
                }
            }
        }
    }
}
