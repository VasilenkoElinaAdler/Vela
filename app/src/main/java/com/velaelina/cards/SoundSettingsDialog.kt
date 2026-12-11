package com.velaelina.cards

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun SoundSettingsDialog(settings:SoundPreferences,onChange:(SoundPreferences)->Unit,onClose:()->Unit) {
    AlertDialog(onDismissRequest=onClose,title={VelaFitText(stringResource(R.string.audio_settings))},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    VelaFitText(stringResource(R.string.audio_voice),modifier=Modifier.weight(1f))
                    Switch(checked=settings.voice,onCheckedChange={onChange(settings.copy(voice=it))},modifier=Modifier.testTag("audio_voice"))
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    VelaFitText(stringResource(R.string.audio_effects),modifier=Modifier.weight(1f))
                    Switch(checked=settings.effects,onCheckedChange={onChange(settings.copy(effects=it))},modifier=Modifier.testTag("audio_effects"))
                }
            }
        },confirmButton={TextButton(onClick=onClose){VelaFitText(stringResource(R.string.audio_close))}})
}
