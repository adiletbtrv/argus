package com.project.argus.domain.tts

interface SpeechOutput {

    // Speaks the given announcement prompt; urgent = true interrupts ongoing speech.
    fun speak(text: String, urgent: Boolean = false)

    // Returns true if an utterance is currently being spoken.
    fun isSpeaking(): Boolean = false

    // Stops any currently ongoing speech utterance.
    fun stop()
}
