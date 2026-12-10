package com.velaelina.cards

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class M07AnswerFieldTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun M07_03_04_sixQuestionsAndTwoEqualAnswersOnBothSides() {
        val question = mutableStateOf(M07Prompt(M07Question.CAZADA_BABOR,true))
        val feedback = mutableStateOf<TrainingFeedback?>(null)
        val events = mutableListOf<Boolean>()
        rule.runOnIdle {
            rule.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme(), typography = VelaTypography) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
                        MissionHeader({}, {}, GameProgress(), taskCount = 6)
                        Text("¿Cómo está la vela?")
                        M07AnswerField(question.value, feedback.value, onAnswer = { correct, x, y ->
                            events += correct
                            feedback.value = TrainingFeedback(correct, x, y)
                        }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        val correct = listOf("cazada","cazada","intermedia","intermedia","lascada","lascada")
        val wrong = listOf("intermedia","lascada","cazada","lascada","intermedia","cazada")
        for ((index,q) in M07Question.entries.withIndex()) for (left in listOf(true,false)) {
            rule.runOnIdle { question.value = M07Prompt(q,left); feedback.value = null }
            rule.onNodeWithTag("m07_field").assertIsDisplayed()
            val labels=if(left)listOf(correct[index],wrong[index]) else listOf(wrong[index],correct[index])
            val absent=listOf("cazada","intermedia","lascada").single { it !in labels }
            rule.onNodeWithTag("m07_choice_$absent").assertDoesNotExist()
            val nodes = labels.map { rule.onNodeWithTag("m07_choice_$it").assertIsDisplayed().assertIsEnabled() }
            val bounds = nodes.map { it.getUnclippedBoundsInRoot() }
            assertTrue(bounds.all { (it.bottom-it.top).value >= 48f })
            assertTrue(bounds.all { kotlin.math.abs(((it.right-it.left)-(bounds[0].right-bounds[0].left)).value) <= 1f })
            assertTrue(bounds.all { kotlin.math.abs((it.top-bounds[0].top).value) <= 1f })
            assertTrue(bounds.zipWithNext().all { (left,right) -> left.right <= right.left })
            val before = events.size
            nodes[if(left)1 else 0].performClick()
            rule.runOnIdle { assertEquals(before+1,events.size); assertFalse(events.last()) }
            nodes.forEach { it.assertIsNotEnabled() }
            rule.runOnIdle { feedback.value = null }
            nodes[if(left)0 else 1].performClick()
            rule.runOnIdle { assertEquals(before+2,events.size); assertTrue(events.last()) }
            nodes.forEach { it.assertIsNotEnabled() }
        }
    }
}
