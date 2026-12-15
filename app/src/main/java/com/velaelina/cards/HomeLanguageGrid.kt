package com.velaelina.cards

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Approved language grid, using the same read snapshot as the global HOME total. */
@Composable
internal fun HomeLanguageGrid(context: Context, active: AppLanguage, onSelect: (AppLanguage) -> Unit,
    scores: HomeScoreSnapshot = GameProgressStore(context, active).homeScores()) {
    val preview = AppLanguage.developmentPreview(context)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppLanguage.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { language ->
                    val selected = language == active
                    val enabled = preview || language == AppLanguage.ES
                    val score = scores.perLocale[language]
                    val label = stringResource(language.labelRes)
                    val progress = score?.let { stringResource(R.string.mission_permanent, it, MissionRegistry.taskIds.size) }
                    val ink = if (selected) VelaPalette.Night else Color.White
                    Box(Modifier.weight(1f).heightIn(min = 86.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (selected) VelaPalette.Mint else VelaPalette.Purple)
                        .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(language) })
                        .testTag("home_language_" + language.tag)
                        .semantics { if (progress != null) stateDescription = progress },
                        contentAlignment = Alignment.Center) {
                        if (selected) Box(Modifier.align(Alignment.TopCenter).padding(top = 5.dp)
                            .width(48.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(VelaPalette.Pink))
                        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            VelaFitText(label, color = ink, fontSize = 20.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                            VelaFitText(score?.let { "★ $it/${MissionRegistry.taskIds.size}" } ?: stringResource(R.string.save_error),
                                color = if (selected) VelaPalette.Night else VelaPalette.Gold, fontSize = 18.sp,
                                textAlign = TextAlign.Center, plannedLines = if (score == null) stringResource(R.string.layout_save_error) else null)
                        }
                    }
                }
            }
        }
    }
}
