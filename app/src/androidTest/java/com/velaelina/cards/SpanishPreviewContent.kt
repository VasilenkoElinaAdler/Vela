package com.velaelina.cards

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** Isolated renderer tests use explicit ES regardless of emulator locale or earlier tests.
 * Only the test composition is affected; no app preference or product route is changed.
 */
internal fun ComponentActivity.setSpanishPreviewContent(content: @Composable () -> Unit) {
    val localized = AppLanguage.ES.localizedContext(this)
    setContent {
        CompositionLocalProvider(LocalContext provides localized,
            LocalConfiguration provides localized.resources.configuration, content = content)
    }
}
