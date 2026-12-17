package com.project.argus.data.tts

import org.junit.Assert.*
import org.junit.Test

class VoiceStateTest {
    @Test fun firstRussianPhraseQueuesEvenWithoutAndroidSpeech() {
        assertTrue(VoiceState().useAnna)
        val ready = VoiceState(annaReady = true, checking = false)
        assertTrue(ready.russianReady)
        assertEquals(VoiceState.ANNA, ready.russianVoice)
    }

    @Test fun installedAndroidVoicesDoNotReplaceAnnaWithoutAnExplicitChoice() {
        val state = VoiceState(annaReady = true, androidReady = true, checking = false,
            androidVoices = listOf("local"))
        assertTrue(state.useAnna)
        assertFalse(state.copy(preferredRussian = "local").useAnna)
        assertTrue(state.copy(preferredRussian = "removed").useAnna)
    }

    @Test fun androidRemainsAvailableIfUnpackingFails() {
        val state = VoiceState(checking = false, androidReady = true, androidVoices = listOf("ru"))
        assertFalse(state.useAnna)
        assertTrue(state.russianReady)
        assertEquals("ru", state.russianVoice)
        assertFalse(VoiceState(checking = false).russianReady)
    }
}
