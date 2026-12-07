package com.velaelina.cards

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal val m03Canvas = Size(1271f, 1238f)
internal val m03Pivot = Offset(629.5f, 610.5f)

internal data class M03Zone(
    val id: String,
    val anchor: Offset,
    val polygon: List<Offset>
) {
    fun contains(point: Offset): Boolean {
        var inside = false
        var previous = polygon.last()
        for (next in polygon) {
            val dx = next.x - previous.x
            val dy = next.y - previous.y
            // A small numeric epsilon only compensates for inverse transform rounding.
            val epsilon = 0.001f
            val cross = dx * (point.y - previous.y) - dy * (point.x - previous.x)
            if (abs(cross) <= epsilon * max(1f, abs(dx) + abs(dy)) &&
                point.x >= min(previous.x, next.x) - epsilon && point.x <= max(previous.x, next.x) + epsilon &&
                point.y >= min(previous.y, next.y) - epsilon && point.y <= max(previous.y, next.y) + epsilon
            ) {
                return true
            }
            if ((previous.y > point.y) != (next.y > point.y) &&
                point.x < previous.x + (point.y - previous.y) * dx / dy
            ) {
                inside = !inside
            }
            previous = next
        }
        return inside
    }
}

internal class M03Transform(size: Size) {
    val scale = min(size.width / m03Canvas.width, size.height / m03Canvas.height)
    val origin = Offset(
        (size.width - m03Canvas.width * scale) / 2f,
        (size.height - m03Canvas.height * scale) / 2f
    )

    fun screen(point: Offset, degrees: Float): Offset =
        origin + rotate(point, degrees) * scale

    fun hit(
        point: Offset,
        degrees: Float,
        zones: List<M03Zone>,
        acceptsInput: Boolean
    ): M03Zone? {
        if (!acceptsInput || scale <= 0f) return null
        val artworkPoint = (point - origin) / scale
        if (artworkPoint.x !in 0f..m03Canvas.width || artworkPoint.y !in 0f..m03Canvas.height) return null
        val reference = rotate(artworkPoint, -degrees)
        return zones.firstOrNull { it.contains(reference) }
    }

    private fun rotate(point: Offset, degrees: Float): Offset {
        val radians = degrees.toDouble() * kotlin.math.PI / 180.0
        val sine = sin(radians)
        val cosine = cos(radians)
        val delta = point - m03Pivot
        return m03Pivot + Offset(
            (delta.x * cosine - delta.y * sine).toFloat(),
            (delta.x * sine + delta.y * cosine).toFloat()
        )
    }
}
