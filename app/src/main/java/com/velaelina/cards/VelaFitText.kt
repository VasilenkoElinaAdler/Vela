package com.velaelina.cards

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

internal val VelaTextFits = SemanticsPropertyKey<Boolean>("VelaTextFits")
internal val VelaTextScale = SemanticsPropertyKey<Float>("VelaTextScale")
private var SemanticsPropertyReceiver.velaTextFits by VelaTextFits

/** Actual glyph measurement, including font scale. Equal choices share the longest-label font.
 * No soft wrapping, ellipsis, or shrinking below the readable minimum.
 * A null font means the complete label does not fit at the readable minimum.
 * In that case preserve all characters in an accessible horizontal scroll and report false;
 * acceptance requires fitting the supported screen profiles, not just scrollability.
 */
@Composable
internal fun labelsFit(labels: List<String>, width: Dp, size: TextUnit,
    weight: FontWeight? = null, base: TextStyle = LocalTextStyle.current): Boolean {
    val measurer = rememberTextMeasurer()
    val pixels = with(LocalDensity.current) { width.toPx() }
    if (!pixels.isFinite()) return true
    if (pixels <= 0f) return false
    val style = base.merge(TextStyle(fontSize = size, fontWeight = weight))
    return labels.all { text ->
        measurer.measure(AnnotatedString(text), style = style, softWrap = false).size.width <= pixels
    }
}

@Composable
internal fun equalLabelFont(labels: List<String>, width: Dp, preferred: TextUnit,
    weight: FontWeight? = null, base: TextStyle = LocalTextStyle.current): TextUnit? {
    val measurer = rememberTextMeasurer()
    val pixels = with(LocalDensity.current) { width.toPx() }
    if (!pixels.isFinite()) return preferred
    if (pixels <= 0f) return null
    val minimum = velaReadableFloor(preferred).value
    var size = preferred.value
    while (true) {
        val style = base.merge(TextStyle(fontSize = size.sp, fontWeight = weight))
        if (labels.all { text -> measurer.measure(AnnotatedString(text), style = style, softWrap = false).size.width <= pixels }) return size.sp
        if (size <= minimum) return null
        size = (size - .5f).coerceAtLeast(minimum)
    }
}

@Composable
internal fun VelaMeasuredText(text: String, modifier: Modifier = Modifier,
    color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null, textAlign: TextAlign? = null) = VelaGeometryScope {
    val inherited = LocalTextStyle.current.fontSize
    val actual = if (fontSize != TextUnit.Unspecified) fontSize
        else if (inherited != TextUnit.Unspecified) inherited else 16.sp
    BoxWithConstraints(modifier, contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
        val widthFits = labelsFit(listOf(text), maxWidth, actual, fontWeight)
        var fits by remember(text, actual, maxWidth, widthFits) { mutableStateOf(false) }
        val scale = LocalDensity.current.fontScale
        val textModifier = Modifier.semantics {
            velaTextFits = widthFits && fits
            this[VelaTextScale] = scale
        }
        if (widthFits) {
            Text(text, modifier = textModifier, color = color, fontSize = actual,
                fontWeight = fontWeight, textAlign = textAlign, softWrap = false,
                onTextLayout = { result -> fits = !result.hasVisualOverflow && result.lineCount == text.count { it == '\n' } + 1 })
        } else {
            // Do not clip or pretend that a too-narrow slot meets the no-overflow gate.
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                Text(text, modifier = textModifier, color = color, fontSize = actual,
                    fontWeight = fontWeight, textAlign = textAlign, softWrap = false)
            }
        }
    }
}

@Composable
internal fun VelaFitText(text: String, modifier: Modifier = Modifier,
    color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null, textAlign: TextAlign? = null,
    plannedLines: String? = null) = VelaGeometryScope {
    val inherited = LocalTextStyle.current.fontSize
    val preferred = if (fontSize != TextUnit.Unspecified) fontSize
        else if (inherited != TextUnit.Unspecified) inherited else 16.sp
    BoxWithConstraints(modifier.semantics(mergeDescendants = true) {},
        contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
        val minimum = velaReadableFloor(preferred)
        val usePlan = plannedLines != null && !labelsFit(listOf(text), maxWidth, minimum, fontWeight)
        val displayed = if (usePlan) requireNotNull(plannedLines) else text
        val size = equalLabelFont(listOf(displayed), maxWidth, preferred, fontWeight) ?: minimum
        VelaMeasuredText(displayed, color = color, fontSize = size, fontWeight = fontWeight, textAlign = textAlign)
    }
}

@Composable
internal fun plannedMissionTitle(resource: Int): String? = when (resource) {
    R.string.m05_title -> stringResource(R.string.layout_m05_title)
    R.string.m06_title -> stringResource(R.string.layout_m06_title)
    else -> null
}
