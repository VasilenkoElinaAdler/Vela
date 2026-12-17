package com.velaelina.cards

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp

/** Presentation only: no padding, hit target, transform or measurement change. */
internal object MissionChrome {
    val outerWidth=3.dp
    val innerWidth=2.dp
    val radius=18.dp
    val shape=RoundedCornerShape(radius)
}
internal fun Modifier.missionOuterFrame() = border(MissionChrome.outerWidth,VelaPalette.Pink)
internal fun Modifier.missionInnerFrame() =
    clip(MissionChrome.shape).border(MissionChrome.innerWidth,VelaPalette.Lilac,MissionChrome.shape)

/** Letterboxed art: clip and draw the decoration on the actual artwork rect,
 * not on the input/semantics viewport. Original draw scope size is preserved. */
internal fun Modifier.missionArtworkFrame(rectOf:(Size)->Rect) = drawWithContent {
    val rect=rectOf(size)
    if(rect.width>0f && rect.height>0f) {
        val radius=MissionChrome.radius.toPx().coerceAtMost(minOf(rect.width,rect.height)/2f)
        val corner=CornerRadius(radius,radius)
        val outline=Path().apply { addRoundRect(RoundRect(rect,corner)) }
        clipPath(outline) { this@drawWithContent.drawContent() }
        val stroke=MissionChrome.innerWidth.toPx()
        val inset=stroke/2f
        if(rect.width>stroke && rect.height>stroke) {
            val r=(radius-inset).coerceAtLeast(0f)
            drawRoundRect(VelaPalette.Lilac,topLeft=Offset(rect.left+inset,rect.top+inset),
                size=Size(rect.width-stroke,rect.height-stroke),cornerRadius=CornerRadius(r,r),
                style=Stroke(stroke))
        }
    } else drawContent()
}
