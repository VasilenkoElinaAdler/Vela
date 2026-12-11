package com.velaelina.cards

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput

/** Points taken from the approved TOP and SIDE artwork. */
internal fun partPoint(word: String, side: Boolean = false): Offset {
    val (x, y) = if (side) {
        when (word) {
            "FOQUE" -> 450f to 380f
            "VELA MAYOR" -> 260f to 325f
            "CASCO" -> 300f to 510f
            "ORZA" -> 330f to 575f
            "BOTAVARA" -> 210f to 444f
            "MÁSTIL" -> 374f to 175f
            else -> error("Unexpected side term: $word")
        }
    } else {
        when (word) {
            "PROA" -> 505f to 700f
            "POPA" -> 435f to 1306f
            "BABOR" -> 363f to 1090f
            "ESTRIBOR" -> 648f to 1090f
            "TIMÓN" -> 505f to 1380f
            "FOQUE" -> 553f to 850f
            "VELA MAYOR" -> 465f to 1040f
            else -> error("Unexpected top term: $word")
        }
    }
    return if (side) Offset(x / 592f, y / 638f) else Offset((x - 66f) / 879f, (y - 589f) / 899f)
}

internal fun SemanticsNodeInteraction.visibleDiagramPoint(point: Offset): Offset {
    var field = fetchSemanticsNode()
    // The image uses its entire measured size. Compose injects relative to the visible bounds.
    fun targetInRoot() = field.positionInRoot + Offset(point.x * field.size.width, point.y * field.size.height)
    if (!field.boundsInRoot.contains(targetInRoot())) {
        performScrollTo()
        field = fetchSemanticsNode()
    }
    val target = targetInRoot()
    val visible = field.boundsInRoot
    check(visible.contains(target)) { "Diagram point $point at $target is outside visible bounds $visible" }
    return target - visible.topLeft
}

internal fun SemanticsNodeInteraction.tapDiagramPoint(point: Offset): Offset {
    val local = visibleDiagramPoint(point)
    performTouchInput { click(local) }
    return local
}

internal fun SemanticsNodeInteraction.revealOnScreen(): SemanticsNodeInteraction {
    val node = fetchSemanticsNode()
    val visible = node.boundsInRoot
    // Account for pixel rounding when comparing the clipped bounds and measured size.
    if (visible.width + 1f < node.size.width || visible.height + 1f < node.size.height) {
        performScrollTo()
    }
    return assertIsDisplayed()
}
