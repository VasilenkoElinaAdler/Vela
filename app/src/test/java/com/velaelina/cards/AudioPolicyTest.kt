package com.velaelina.cards
import org.junit.Assert.*
import org.junit.Test

class AudioPolicyTest {
    @Test fun AUD03_oneEventPerAcceptedAnswer() {
        assertEquals("answer.correct",AudioEvents.feedback(true,null))
        assertEquals("answer.wrong",AudioEvents.feedback(false,null))
        assertEquals("seagull.ups",AudioEvents.feedback(false,GameReaction.ERROR))
        assertEquals("seagull.streak",AudioEvents.feedback(true,GameReaction.STREAK))
        assertEquals("mission.complete",AudioEvents.feedback(true,GameReaction.COMPLETE))
    }
    @Test fun AUD04_channelsAndPriorityAreIndependent() {
        val defaults=SoundPreferences()
        assertTrue(AudioPolicy.mayPlay(defaults,AudioChannel.VOICE,10,null))
        assertTrue(AudioPolicy.mayPlay(defaults,AudioChannel.EFFECTS,20,10))
        assertFalse(AudioPolicy.mayPlay(defaults,AudioChannel.VOICE,10,20))
        assertTrue(AudioPolicy.mayPlay(defaults,AudioChannel.EFFECTS,30,20))
        assertFalse(AudioPolicy.mayPlay(defaults,AudioChannel.EFFECTS,20,30))
        assertFalse(AudioPolicy.mayPlay(SoundPreferences(voice=false),AudioChannel.VOICE,10,null))
        assertTrue(AudioPolicy.mayPlay(SoundPreferences(voice=false),AudioChannel.EFFECTS,20,null))
        assertFalse(AudioPolicy.mayPlay(SoundPreferences(effects=false),AudioChannel.EFFECTS,20,null))
        assertTrue(AudioPolicy.mayPlay(SoundPreferences(effects=false),AudioChannel.VOICE,10,null))
    }
}
