package com.velaelina.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.imageResource

internal data class SailingPose(
    val heading: Float,
    val opening: Float?,
    val mirrored: Boolean = false,
    val jibOpening: Float? = opening,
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
        drawSailingBoat(artwork,pose,Offset.Zero,size.width/1026f)
    }
}

/** Additive shared drawing entry point: legacy calls use identical pivot/scale and jib angle. */
internal fun DrawScope.drawSailingBoat(artwork:SailingArtwork,pose:SailingPose,topLeft:Offset,ratio:Float) {
    val pivot=Offset(513f,512.5f)
    translate(topLeft.x,topLeft.y) {
        scale(ratio, ratio, Offset.Zero) {
            scale(if (pose.mirrored) -1f else 1f, 1f, pivot) {
                rotate(pose.heading, pivot) {
                    drawImage(artwork.hull)
                    pose.opening?.let { opening ->
                        rotate(-opening - 28.17244f, Offset(512.96166f, 493.91599f)) { drawImage(artwork.main) }
                        pose.jibOpening?.let { jib -> rotate(-jib + 44.47755f, Offset(513.07509f, 334.45563f)) { drawImage(artwork.jib) } }
                    }
                }
            }
        }
    }
}
