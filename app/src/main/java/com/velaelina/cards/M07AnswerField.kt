package com.velaelina.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Native layout matching preview/Vela_M07_Screen_v0.1.2.png:
 * one large framed image and one horizontal row of two equal choices (Decision 034).
 * Parent TrainingLesson owns accepted-event persistence; this field never
 * writes progress. Spoken highlight must come from actual playback events.
 */
@Composable
internal fun M07AnswerField(
    question: M07Prompt,
    feedback: TrainingFeedback?,
    spoken: SailSetting? = null,
    onAnswer: (Boolean, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val frame = Color(0xFFAA78D9)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = minOf(maxWidth, maxHeight * (M07Geometry.WIDTH / M07Geometry.HEIGHT))
            M07Field(question.pose, Modifier.width(width).missionInnerFrame())
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val labels = question.choices.map { stringResource(it.labelRes) }
            // Equal physical widths even when the remaining pixel count is odd.
            // Keep both outer edges; the single residual pixel belongs to the gap.
            val buttonWidth = with(LocalDensity.current) { ((maxWidth.roundToPx() - 7.dp.roundToPx()) / 2).coerceAtLeast(0).toDp() }
            val font = equalLabelFont(labels, buttonWidth - 8.dp, 22.sp, FontWeight.Bold) ?: 14.sp
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for ((index, choice) in question.choices.withIndex()) {
                    val selected = feedback != null &&
                        kotlin.math.abs(feedback.x - ((index + .5f) / question.choices.size)) < .01f
                    val speaking = feedback == null && spoken == choice
                    val borderColor = when {
                        selected && feedback?.correct == true -> Color(0xFF94F4B4)
                        selected && feedback?.correct == false -> Color(0xFFFFB4C7)
                        speaking -> Color(0xFFFFF0A4)
                        else -> frame
                    }
                    val surface = when {
                        selected && feedback?.correct == true -> Color(0xFF206946)
                        selected && feedback?.correct == false -> Color(0xFF942E50)
                        speaking -> Color(0xFF8954AA)
                        else -> Color(0xFF64358F)
                    }
                    OutlinedButton(
                        onClick = {
                            if (feedback == null) onAnswer(question.accepts(choice),
                                (index + .5f) / question.choices.size, .5f)
                        },
                        enabled = feedback == null,
                        modifier = Modifier.width(buttonWidth).heightIn(min = 58.dp)
                            .testTag("m07_choice_${choice.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(2.dp, borderColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = surface, contentColor = Color.White,
                            disabledContainerColor = surface, disabledContentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                    ) {
                        VelaMeasuredText(stringResource(choice.labelRes), fontSize = font,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
