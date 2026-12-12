package com.velaelina.cards
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AudioSettingsTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun AUD04_independentSwitchesPersistAndGameplayRemainsAvailable() {
        rule.runOnIdle{context.getSharedPreferences("vela_audio",Context.MODE_PRIVATE).edit().clear().commit()}
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("audio_settings").performScrollTo().performClick()
        rule.onNodeWithTag("audio_voice").assertIsOn().performClick().assertIsOff()
        rule.onNodeWithTag("audio_effects").assertIsOn()
        rule.onNodeWithText("Cerrar").performClick()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("audio_settings").performScrollTo().performClick()
        rule.onNodeWithTag("audio_voice").assertIsOff()
        rule.onNodeWithTag("audio_effects").assertIsOn().performClick().assertIsOff()
        rule.onNodeWithTag("audio_voice").performClick().assertIsOn()
        rule.onNodeWithText("Cerrar").performClick()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("audio_settings").performScrollTo().performClick()
        rule.onNodeWithTag("audio_voice").assertIsOn()
        rule.onNodeWithTag("audio_effects").assertIsOff().performClick().assertIsOn()
        rule.onNodeWithText("Cerrar").performClick()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
        rule.onNodeWithTag("mission_top").assertIsEnabled()
        rule.onNodeWithText("← Inicio").performClick()
    }
    @Test fun AUD05_disabledChannelsDoNotCreatePlayback() {
        rule.runOnIdle{
            val audio=AudioController(context)
            val original=audio.settings
            try {
                audio.setSettings(SoundPreferences(false,false))
                assertFalse(audio.playVoice("proa","es"))
                assertFalse(audio.playEffect(AudioEvents.CORRECT))
                audio.setSettings(SoundPreferences(true,true))
                assertFalse(audio.playVoice("missing","es"))
                assertFalse(audio.playVoice("proa","zz"))
                assertFalse(audio.playEffect("reward.captain"))
            } finally { audio.stop();audio.setSettings(original) }
        }
    }
    @Test fun AUD035_feedbackVoiceCompletionAndCancellation() {
        val audio=AudioController(context)
        val original=audio.settings
        val events=java.util.concurrent.CopyOnWriteArrayList<String>()
        try {
            rule.runOnIdle {
                audio.setSettings(SoundPreferences(true,true))
                assertTrue(audio.canPlayVoice("proa","es"))
                audio.playFeedbackThenVoice(AudioEvents.CORRECT,"proa","es",{ events.add(it ?: "end") }) { events.add("done") }
            }
            rule.waitUntil(15000) { events.lastOrNull()=="done" }
            assertEquals(listOf("proa","end","done"),events.toList())
            rule.runOnIdle {
                events.clear()
                audio.playFeedbackThenVoice(AudioEvents.CORRECT,"proa","es",{ events.add(it ?: "end") }) { events.add("cancel") }
                audio.stop()
            }
            assertEquals(listOf("end","cancel"),events.toList())
            rule.runOnIdle {
                events.clear()
                audio.setSettings(SoundPreferences(false,false))
                audio.playFeedbackThenVoice(AudioEvents.CORRECT,"proa","es") { events.add("disabled") }
            }
            assertEquals(listOf("disabled"),events.toList())
            rule.runOnIdle {
                events.clear()
                audio.setSettings(SoundPreferences(true,false))
                audio.playFeedbackThenVoice(AudioEvents.CORRECT,"proa","es",{ events.add(it ?: "end") }) { events.add("done") }
            }
            rule.waitUntil(15000) { events.lastOrNull()=="done" }
            assertEquals(listOf("proa","end","done"),events.toList())
        } finally { rule.runOnIdle { audio.stop();audio.setSettings(original) } }
    }

    @Test fun QAV03_fourLanguageSequencesPlayAndCancelWithoutFallback() {
        val audio=AudioController(context)
        val original=audio.settings
        val events=java.util.concurrent.CopyOnWriteArrayList<String>()
        val terms=listOf("m04.question","m04.target")
        try {
            val qa=expectsQaVoicePack()
            for(lang in listOf("es","en","fr","ru")) {
                rule.runOnIdle {
                    events.clear()
                    audio.setSettings(SoundPreferences(true,true))
                    if(qa) {
                        assertTrue(terms.all{audio.canPlayVoice(it,lang)})
                        assertTrue(audio.playVoiceSequence(terms,lang){events.add(it?:"end")})
                    } else {
                        assertTrue(terms.none{audio.canPlayVoice(it,lang)})
                        assertFalse(audio.playVoiceSequence(terms,lang){events.add(it?:"end")})
                    }
                }
                if(qa) {
                    rule.waitUntil(15000){events.lastOrNull()=="end"}
                    assertEquals(listOf("m04.question","m04.target","end"),events.toList())
                    rule.runOnIdle {
                        events.clear()
                        assertTrue(audio.playVoiceSequence(terms,lang){events.add(it?:"end")})
                        audio.stop()
                    }
                    assertEquals(listOf("m04.question","end"),events.toList())
                } else assertTrue(events.isEmpty())
            }
            rule.runOnIdle {
                assertFalse(audio.playVoice("proa","zz"))
                audio.setSettings(SoundPreferences(false,true))
                assertFalse(audio.playVoice("proa","fr"))
            }
        } finally {rule.runOnIdle{audio.stop();audio.setSettings(original)}}
    }
    @Test fun AUD034_realSequenceOrderAndCancellation() {
        val audio=AudioController(context)
        val original=audio.settings
        val events=java.util.concurrent.CopyOnWriteArrayList<String>()
        val terms=listOf("proa","popa") // Existing bundled ES clips, not unlicensed M07 test files.
        try {
            rule.runOnIdle {
                audio.setSettings(SoundPreferences(true,true))
                assertTrue(terms.all { audio.canPlayVoice(it,"es") })
                assertTrue(audio.playVoiceSequence(terms,"es") { events.add(it ?: "end") })
            }
            rule.waitUntil(15000) { events.lastOrNull()=="end" }
            assertEquals(listOf("proa","popa","end"),events.toList())
            rule.runOnIdle {
                events.clear()
                assertTrue(audio.playVoiceSequence(terms,"es") { events.add(it ?: "end") })
                audio.stop()
            }
            assertEquals(listOf("proa","end"),events.toList())
            rule.runOnIdle {
                events.clear()
                audio.setSettings(SoundPreferences(false,true))
                assertFalse(audio.playVoiceSequence(terms,"es") { events.add(it ?: "end") })
            }
            assertTrue(events.isEmpty())
        } finally {
            rule.runOnIdle { audio.stop();audio.setSettings(original) }
        }
    }
}
