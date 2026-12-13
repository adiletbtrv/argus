package com.project.argus.data.tts

import android.content.Context
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.project.argus.domain.tts.SpeechCooldownPolicy
import com.project.argus.domain.tts.VoiceAlertService
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Android implementation of [VoiceAlertService] utilizing Android TextToSpeech with Russian locale
 * and monotonic cooldown filtering via [SpeechCooldownPolicy].
 */
class AndroidVoiceAlertService(
    context: Context,
    private val cooldownPolicy: SpeechCooldownPolicy = SpeechCooldownPolicy(
        clock = SystemClock::elapsedRealtime
    )
) : VoiceAlertService, TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)

    private val isReady = AtomicBoolean(false)
    private val isSpeaking = AtomicBoolean(false)
    private val utteranceSequence = AtomicLong(0L)

    companion object {
        private const val TAG = "VoiceAlertService"
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            configureRussianVoice(engine)
            engine.setSpeechRate(1.05f)

            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeaking.set(true)
                }

                override fun onDone(utteranceId: String?) {
                    isSpeaking.set(false)
                }

                @Deprecated("Deprecated in Java", ReplaceWith("Unit"))
                override fun onError(utteranceId: String?) {
                    isSpeaking.set(false)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    isSpeaking.set(false)
                    Log.w(TAG, "TTS Utterance error: $errorCode for $utteranceId")
                }
            })

            isReady.set(true)
            Log.d(TAG, "TTS initialized successfully.")
        } else {
            Log.e(TAG, "TTS initialization failed with status $status")
        }
    }

    private fun configureRussianVoice(engine: TextToSpeech) {
        val russian = Locale.forLanguageTag("ru-RU")
        val offlineVoices = engine.voices.orEmpty()
            .filter { voice ->
                voice.locale.language == russian.language &&
                    !voice.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()
            }
            .sortedWith(
                compareByDescending<Voice> { it.quality }
                    .thenByDescending { it.locale.country == russian.country }
                    .thenBy { it.latency }
                    .thenBy { it.name }
            )
        if (offlineVoices.any { engine.setVoice(it) == TextToSpeech.SUCCESS }) return

        val result = engine.setLanguage(russian)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "Russian TTS not supported, falling back to default locale")
            engine.setLanguage(Locale.getDefault())
        }
    }

    @Synchronized
    override fun speak(text: String, urgent: Boolean) {
        val trimmed = text.trim()
        if (!isReady.get() || trimmed.isEmpty()) return

        if (!cooldownPolicy.shouldSpeak(trimmed, urgent = urgent, isCurrentlySpeaking = isSpeaking.get())) {
            return
        }

        val seq = utteranceSequence.incrementAndGet()
        val spokenText = RussianSpeechText.normalize(trimmed)
        if (urgent) {
            tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "URGENT_$seq")
        } else {
            tts?.speak(spokenText, TextToSpeech.QUEUE_ADD, null, "INFO_$seq")
        }
    }

    override fun isSpeaking(): Boolean = isSpeaking.get()

    override fun stop() {
        tts?.stop()
        isSpeaking.set(false)
        cooldownPolicy.reset()
    }

    override fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error shutting down TTS", e)
        } finally {
            tts = null
            isReady.set(false)
            isSpeaking.set(false)
            cooldownPolicy.reset()
        }
    }
}
