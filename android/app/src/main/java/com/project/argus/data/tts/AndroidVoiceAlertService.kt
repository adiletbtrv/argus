package com.project.argus.data.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.project.argus.domain.tts.SpeechCooldownPolicy
import com.project.argus.domain.tts.VoiceAlertService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceState(
    val checking: Boolean = true,
    val russianReady: Boolean = false,
    val kyrgyzReady: Boolean = false,
    val kyrgyz: Boolean = false,
    val profile: String = "Nazgul",
    val speed: Float = 1f,
    val russianVoices: List<String> = emptyList(),
    val russianVoice: String? = null
)

class AndroidVoiceAlertService(
    context: Context,
    private val cooldownPolicy: SpeechCooldownPolicy = SpeechCooldownPolicy(clock = SystemClock::elapsedRealtime)
) : VoiceAlertService {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("speech", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val current = MutableStateFlow(VoiceState(
        kyrgyz = prefersKyrgyz(app),
        profile = if (prefs.getString("profile", "") == "Azamat") "Azamat" else "Nazgul",
        speed = prefs.getFloat("speed", 1f)
    ))
    val state = current.asStateFlow()
    private var russian: TextToSpeech? = null
    private val embedded = EmbeddedKyrgyzVoice(app)
    private var pending: TextToSpeech? = null
    private var closed = false
    private var sequence = 0L
    private val speaking = mutableSetOf<String>()

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) = Unit
        override fun onDone(id: String?) = finished(id)
        override fun onStop(id: String?, interrupted: Boolean) = finished(id)
        @Deprecated("Legacy TTS callback")
        override fun onError(id: String?) = finished(id)
        override fun onError(id: String?, errorCode: Int) = finished(id)
    }

    init {
        refresh()
    }

    @Synchronized
    fun refresh() {
        if (closed || pending != null) return
        current.value = current.value.copy(checking = true)
        embedded.prepare { ready ->
            synchronized(this) {
                if (!closed) current.value = current.value.copy(checking = false, kyrgyzReady = ready)
            }
        }
        if (russian != null) return
        lateinit var client: TextToSpeech
        client = TextToSpeech(app) { status ->
            main.post { initialized(client, status) }
        }
        pending = client
    }

    @Synchronized
    private fun initialized(client: TextToSpeech, status: Int) {
        if (closed || pending !== client) return
        pending = null
        val preferred = prefs.getString("russianVoice", null)
        val voices = runCatching {
            client.voices.orEmpty().filter {
                it.locale.language == "ru" && !it.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
            }.sortedWith(compareByDescending<Voice> { it.name == preferred }
                .thenByDescending { it.quality }.thenBy { it.latency }.thenBy { it.name })
        }.getOrDefault(emptyList())
        val ready = status == TextToSpeech.SUCCESS && runCatching {
            voices.any { client.setVoice(it) == TextToSpeech.SUCCESS } ||
                (client.setLanguage(Locale.forLanguageTag("ru-RU")) >= TextToSpeech.LANG_AVAILABLE &&
                    client.voice?.let { it.locale.language == "ru" && !it.isNetworkConnectionRequired &&
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() } == true)
        }.getOrDefault(false)
        if (!ready) {
            client.shutdown()
            return
        }
        client.setOnUtteranceProgressListener(listener)
        client.setSpeechRate(current.value.speed)
        russian = client
        current.value = current.value.copy(russianReady = true,
            russianVoices = voices.map { it.name }, russianVoice = client.voice?.name)
    }

    @Synchronized
    fun select(ky: Boolean) {
        if (closed || current.value.kyrgyz == ky) return
        if (speaking.isEmpty()) cooldownPolicy.reset()
        prefs.edit().putBoolean("kyrgyz", ky).apply()
        current.value = current.value.copy(kyrgyz = ky)
    }

    @Synchronized
    fun setSpeed(speed: Float) {
        if (speed !in 0.7f..1.5f) return
        prefs.edit().putFloat("speed", speed).apply()
        russian?.setSpeechRate(speed)
        current.value = current.value.copy(speed = speed)
    }

    @Synchronized
    fun setVoice(name: String) {
        if (current.value.kyrgyz) {
            if (name !in listOf("Nazgul", "Azamat")) return
            prefs.edit().putString("profile", name).apply()
            current.value = current.value.copy(profile = name)
        } else {
            val client = russian ?: return
            if (name !in current.value.russianVoices) return
            val voice = client.voices.firstOrNull { it.name == name } ?: return
            if (client.setVoice(voice) != TextToSpeech.SUCCESS) return
            prefs.edit().putString("russianVoice", name).apply()
            current.value = current.value.copy(russianVoice = name)
        }
    }

    @Synchronized
    private fun finished(id: String?) {
        if (id != null) speaking.remove(id)
    }

    @Synchronized
    override fun speak(text: String, urgent: Boolean) {
        val trimmed = text.trim()
        val ky = current.value.kyrgyz
        if (closed) return
        val useEmbedded = ky && (current.value.kyrgyzReady || current.value.checking)
        if (!useEmbedded && russian == null) return
        if (trimmed.isEmpty() || !cooldownPolicy.shouldSpeak(
                (if (ky) "ky:" else "ru:") + trimmed, urgent, speaking.isNotEmpty()
            )
        ) return
        if (urgent) {
            russian?.stop()
            embedded.stop()
            speaking.clear()
        }
        val id = "argus-${++sequence}"
        if (useEmbedded) {
            speaking.add(id)
            embedded.speak(KyrgyzSpeechText.render(trimmed), current.value.profile, current.value.speed) { ok ->
                synchronized(this) {
                    if (speaking.remove(id) && !ok && !closed) {
                        current.value = current.value.copy(kyrgyzReady = false)
                        if (urgent) speakRussian(trimmed, true, id)
                    }
                }
            }
        } else {
            speakRussian(trimmed, urgent, id)
        }
    }

    private fun speakRussian(text: String, urgent: Boolean, id: String) {
        val mode = if (urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        if (russian?.speak(RussianSpeechText.normalize(text), mode, null, id) == TextToSpeech.SUCCESS) {
            speaking.add(id)
        }
    }

    @Synchronized
    override fun isSpeaking() = speaking.isNotEmpty()

    @Synchronized
    override fun stop() {
        russian?.stop()
        embedded.stop()
        speaking.clear()
        cooldownPolicy.reset()
    }

    @Synchronized
    override fun shutdown() {
        closed = true
        stop()
        listOfNotNull(russian, pending).forEach { it.shutdown() }
        russian = null
        embedded.shutdown()
        pending = null
    }

    companion object {
        fun prefersKyrgyz(context: Context): Boolean =
            context.getSharedPreferences("speech", Context.MODE_PRIVATE)
                .getBoolean("kyrgyz", context.resources.configuration.locales[0].language == "ky")
    }
}
