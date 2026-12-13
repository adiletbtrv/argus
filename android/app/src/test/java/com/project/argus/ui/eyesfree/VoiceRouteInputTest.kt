package com.project.argus.ui.eyesfree

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceRouteInputTest {
    @Test
    fun usesKyrgyzForKyrgyzUiAndRussianOtherwise() {
        assertEquals("ky-KG", voiceRouteLanguageTag("ky"))
        assertEquals("ru-RU", voiceRouteLanguageTag("ru"))
        assertEquals("ru-RU", voiceRouteLanguageTag("en"))
    }

    @Test
    fun candidatesKeepOrderAndNativeLettersAndDropEmptyOrDuplicateValues() {
        val candidates = listOf(" ", "  Чүй проспекти ", "чүй проспекти", "Өрнөк", "Сүйүмбаев", "Айтматов")
        assertEquals(listOf("Чүй проспекти", "Өрнөк", "Сүйүмбаев"), voiceRouteCandidates(candidates))
        assertEquals(emptyList<String>(), voiceRouteCandidates(null))
    }

    @Test
    fun errorsDistinguishUnsupportedLanguageAndRecoverableFailures() {
        assertEquals(VoiceRouteError.LANGUAGE_UNAVAILABLE, voiceRouteError(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED))
        assertEquals(VoiceRouteError.LANGUAGE_UNAVAILABLE, voiceRouteError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE))
        assertEquals(VoiceRouteError.NO_MATCH, voiceRouteError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertEquals(VoiceRouteError.NO_MATCH, voiceRouteError(SpeechRecognizer.ERROR_NO_MATCH))
        assertEquals(VoiceRouteError.NETWORK, voiceRouteError(SpeechRecognizer.ERROR_NETWORK_TIMEOUT))
        assertEquals(VoiceRouteError.MICROPHONE_PERMISSION, voiceRouteError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertEquals(VoiceRouteError.SERVICE_UNAVAILABLE, voiceRouteError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
    }
}
