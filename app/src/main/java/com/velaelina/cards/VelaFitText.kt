package com.velaelina.cards

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Measure real localized glyphs, not an estimate from the number of characters.
 * Equal choices use the longest label to pick the same font. No automatic wrap.
 * A minimum is maintained; callers with insufficient space need a layout change.
 */
@Composable
internal fun equalLabelFont(labels: List<String>, width: Dp, preferred: TextUnit,
    weight: FontWeight? = null): TextUnit {
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    val pixels = with(LocalDensity.current) { width.toPx() }
    if (!pixels.isFinite() || pixels <= 0f) return preferred
    val minimum = minOf(preferred.value, 14f)
    var size = preferred.value
    while (size > minimum) {
        val style = base.merge(TextStyle(fontSize = size.sp, fontWeight = weight))
        if (labels.all { text -> measurer.measure(AnnotatedString(text), style = style, softWrap = false).size.width <= pixels }) break
        size = (size - .5f).coerceAtLeast(minimum)
    }
    return size.sp
}

@Composable
internal fun VelaFitText(text: String, modifier: Modifier = Modifier,
    color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null, textAlign: TextAlign? = null) {
    val preferred = if (fontSize == TextUnit.Unspecified) LocalTextStyle.current.fontSize else fontSize
    BoxWithConstraints(modifier, contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
        val size = equalLabelFont(listOf(text), maxWidth, preferred, fontWeight)
        Text(text, color = color, fontSize = size, fontWeight = fontWeight, textAlign = textAlign, softWrap = false)
    }
}
