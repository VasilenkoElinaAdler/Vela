package com.velaelina.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One image and three equal choices. The parent TrainingLesson owns attempts,
 * feedback and accepted-event persistence; this field never writes progress.
 * A spoken highlight is supplied only by the actual audio-playing callback.
 */
@Composable
internal fun M07AnswerField(
    question: M07Question,
    feedback: TrainingFeedback?,
    spoken: SailSetting? = null,
    onAnswer: (Boolean, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = minOf(maxWidth, maxHeight * (M07Geometry.WIDTH / M07Geometry.HEIGHT))
            M07Field(question, Modifier.width(width))
        }
        for ((index, choice) in SailSetting.entries.withIndex()) {
            val selected = feedback != null &&
                kotlin.math.abs(feedback.y - ((index + .5f) / SailSetting.entries.size)) < .01f
            val borderColor = when {
                selected && feedback?.correct == true -> VelaPalette.Correct
                selected && feedback?.correct == false -> VelaPalette.Incorrect
                feedback == null && spoken == choice -> VelaPalette.Mint
                else -> VelaPalette.Lilac
            }
            OutlinedButton(
                onClick = {
                    if (feedback == null) onAnswer(question.accepts(choice), .5f,
                        (index + .5f) / SailSetting.entries.size)
                },
                enabled = feedback == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("m07_choice_${choice.name.lowercase()}"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, borderColor),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = VelaPalette.Purple, contentColor = Color.White,
                    disabledContainerColor = VelaPalette.Purple,
                    disabledContentColor = VelaPalette.Lilac),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(stringResource(choice.labelRes), fontSize = 21.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}
