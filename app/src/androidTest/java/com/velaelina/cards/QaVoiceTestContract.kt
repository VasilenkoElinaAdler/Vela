package com.velaelina.cards

import androidx.test.platform.app.InstrumentationRegistry

/** Independent expectation supplied by Gradle: do not infer mode from the catalogue under test. */
internal fun expectsQaVoicePack(): Boolean {
    val argument=InstrumentationRegistry.getArguments().getString("velaQaVoicePack")
    require(argument==null || argument=="true" || argument=="false") { "Invalid QA voice test contract: $argument" }
    return argument=="true"
}
