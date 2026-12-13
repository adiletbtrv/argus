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
    val kyrgyz: Boolean = false
)

// Two clients let Argus use RHVoice without changing the system or TalkBack engine.
class AndroidVoiceAlertService(
    context: Context,
    private val cooldownPolicy: SpeechCooldownPolicy = SpeechCooldownPolicy(clock = SystemClock::elapsedRealtime)
) : VoiceAlertService {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("speech", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val current = MutableStateFlow(VoiceState())
    val state = current.asStateFlow()
    private var russian: TextToSpeech? = null
    private var kyrgyz: TextToSpeech? = null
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
        connect(ky = false)
    }

    @Synchronized
    private fun connect(ky: Boolean, engineName: String? = null) {
        if (closed) return
        lateinit var client: TextToSpeech
        client = TextToSpeech(app, { status ->
            main.post { initialized(client, status, ky, engineName) }
        }, engineName)
        pending = client
    }

    @Synchronized
    private fun initialized(client: TextToSpeech, status: Int, ky: Boolean, engineName: String?) {
        if (closed || pending !== client) return
        pending = null
        val ready = status == TextToSpeech.SUCCESS && runCatching {
            configure(client, if (ky) "ky" else "ru")
        }.getOrDefault(false)
        if (ready) {
            client.setOnUtteranceProgressListener(listener)
            client.setSpeechRate(if (ky) 1.0f else 1.05f)
            if (ky) kyrgyz = client else russian = client
        } else {
            client.shutdown()
        }
        if (!ky) {
            current.value = VoiceState(russianReady = ready)
            connect(ky = true)
            return
        }
        if (!ready && engineName == null && russian?.defaultEngine != RHVOICE &&
            app.packageManager.getLaunchIntentForPackage(RHVOICE) != null
        ) {
            connect(ky = true, engineName = RHVOICE)
            return
        }
        current.value = VoiceState(
            checking = false,
            russianReady = russian != null,
            kyrgyzReady = ready,
            kyrgyz = ready && (russian == null || prefs.getBoolean("kyrgyz", false))
        )
    }

    private fun configure(engine: TextToSpeech, language: String): Boolean {
        val locale = Locale.forLanguageTag(if (language == "ky") "ky-KG" else "ru-RU")
        val voices = engine.voices.orEmpty().filter {
            (it.locale.language == language || (language == "ky" && it.locale.language == "kir")) &&
                !it.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
        }.sortedWith(compareByDescending<Voice> { it.quality }.thenBy { it.latency }.thenBy { it.name })
        if (voices.any { engine.setVoice(it) == TextToSpeech.SUCCESS }) return true
        if (engine.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) return false
        val voice = engine.voice ?: return language == "ru"
        return voice.locale.language == language && !voice.isNetworkConnectionRequired &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()
    }

    @Synchronized
    fun refresh() {
        if (closed || pending != null) return
        current.value = current.value.copy(checking = true)
        if (russian == null) connect(ky = false) else if (kyrgyz == null) connect(ky = true)
        else current.value = current.value.copy(checking = false)
    }

    @Synchronized
    fun select(ky: Boolean) {
        if (closed || (if (ky) kyrgyz else russian) == null) return
        prefs.edit().putBoolean("kyrgyz", ky).apply()
        current.value = current.value.copy(kyrgyz = ky)
    }

    @Synchronized
    private fun finished(id: String?) {
        if (id != null) speaking.remove(id)
    }

    @Synchronized
    override fun speak(text: String, urgent: Boolean) {
        val trimmed = text.trim()
        val ky = current.value.kyrgyz
        val engine = (if (ky) kyrgyz else russian) ?: return
        if (trimmed.isEmpty() || !cooldownPolicy.shouldSpeak(
                (if (ky) "ky:" else "ru:") + trimmed, urgent, speaking.isNotEmpty()
            )
        ) return
        if (urgent) {
            (if (ky) russian else kyrgyz)?.stop()
            speaking.clear()
        }
        val id = "argus-${++sequence}"
        val speech = if (ky) KyrgyzSpeechText.render(trimmed) else RussianSpeechText.normalize(trimmed)
        val mode = if (urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        if (engine.speak(speech, mode, null, id) == TextToSpeech.SUCCESS) speaking.add(id)
    }

    @Synchronized
    override fun isSpeaking() = speaking.isNotEmpty()

    @Synchronized
    override fun stop() {
        russian?.stop()
        kyrgyz?.stop()
        speaking.clear()
        cooldownPolicy.reset()
    }

    @Synchronized
    override fun shutdown() {
        closed = true
        stop()
        listOfNotNull(russian, kyrgyz, pending).forEach { it.shutdown() }
        russian = null
        kyrgyz = null
        pending = null
    }

    companion object {
        const val RHVOICE = "com.github.olga_yakovleva.rhvoice.android"
    }
}
