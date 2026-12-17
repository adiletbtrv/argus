package com.project.argus.data.tts

import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat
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
    val annaReady: Boolean = false,
    val androidReady: Boolean = false,
    val kyrgyzReady: Boolean = false,
    val english: Boolean = false,
    val englishVoice: String? = null,
    val kyrgyz: Boolean = false,
    val profile: String = "Nazgul",
    val speed: Float = 1f,
    val androidVoices: List<String> = emptyList(),
    val preferredRussian: String? = null
) {
    val russianReady get() = annaReady || androidReady
    val russianVoices get() = (if (annaReady) listOf(ANNA) else emptyList()) + androidVoices
    val russianVoice get() = preferredRussian?.takeIf { it in russianVoices } ?: russianVoices.firstOrNull()

    // Queue the first phrase behind unpacking, including on phones without Android TTS.
    val useAnna get() = russianVoice == ANNA || (checking && (preferredRussian == null || preferredRussian == ANNA || !androidReady))

    companion object {
        const val ANNA = "argus:ru:anna"
    }
}

class AndroidVoiceAlertService(
    context: Context,
    private val cooldownPolicy: SpeechCooldownPolicy = SpeechCooldownPolicy(clock = SystemClock::elapsedRealtime)
) : VoiceAlertService {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("speech", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val current = MutableStateFlow(VoiceState(
        english = prefersEnglish(app),
        kyrgyz = !prefersEnglish(app) && prefersKyrgyz(app),
        preferredRussian = prefs.getString("selectedRussianV2", null),
        profile = if (prefs.getString("profile", "") == "Azamat") "Azamat" else "Nazgul",
        speed = prefs.getFloat("speed", 1f)
    ))
    val state = current.asStateFlow()
    private var russian: TextToSpeech? = null
    private val embedded = EmbeddedVoice(app, EmbeddedVoice.Pack.KYRGYZ)
    private val anna = EmbeddedVoice(app, EmbeddedVoice.Pack.RUSSIAN)
    private var pending: TextToSpeech? = null
    private var closed = false
    private var sequence = 0L
    private val speaking = mutableSetOf<String>()

    private val audio = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private var focus: AudioFocusRequest? = null
    var onAudioInterrupted: () -> Unit = {}
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) interruptPlayback()
        }
    }

    private fun interruptPlayback() {
        stop()
        // Never call back into the priority router while holding the output lock.
        onAudioInterrupted()
    }

    private fun acquireFocus(): Boolean {
        if (focus != null) return true
        lateinit var request: AudioFocusRequest
        request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ change ->
                if (change < 0 && synchronized(this) { focus === request }) interruptPlayback()
            }, main).build()
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        focus = request
        return true
    }

    private fun releaseIfIdle() {
        if (speaking.isNotEmpty()) return
        focus?.let { audio.abandonAudioFocusRequest(it) }
        focus = null
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) = Unit
        override fun onDone(id: String?) = finished(id)
        override fun onStop(id: String?, interrupted: Boolean) = finished(id)
        @Deprecated("Legacy TTS callback")
        override fun onError(id: String?) = finished(id)
        override fun onError(id: String?, errorCode: Int) = finished(id)
    }

    init {
        ContextCompat.registerReceiver(app, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
    }

    @Synchronized
    fun refresh() {
        if (closed) return
        current.value = current.value.copy(checking = true)
        var remaining = 2
        anna.prepare { ready ->
            synchronized(this) {
                if (!closed) current.value = current.value.copy(checking = --remaining > 0, annaReady = ready)
            }
        }
        embedded.prepare { ready ->
            synchronized(this) {
                if (!closed) current.value = current.value.copy(checking = --remaining > 0, kyrgyzReady = ready)
            }
        }
        if (russian != null || pending != null) return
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
        val preferred = current.value.preferredRussian
        val installed = runCatching {
            client.voices.orEmpty().filter {
                !it.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
            }.sortedWith(compareByDescending<Voice> { it.name == preferred }
                .thenByDescending { it.quality }.thenBy { it.latency }.thenBy { it.name })
        }.getOrDefault(emptyList())
        val voices = installed.filter { it.locale.language == "ru" }
        val english = installed.firstOrNull { it.locale.language == "en" && status == TextToSpeech.SUCCESS }
        val ready = status == TextToSpeech.SUCCESS && runCatching {
            voices.any { client.setVoice(it) == TextToSpeech.SUCCESS } ||
                (client.setLanguage(Locale.forLanguageTag("ru-RU")) >= TextToSpeech.LANG_AVAILABLE &&
                    client.voice?.let { it.locale.language == "ru" && !it.isNetworkConnectionRequired &&
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() } == true)
        }.getOrDefault(false)
        if (!ready && english == null) {
            client.shutdown()
            return
        }
        client.setAudioAttributes(attributes)
        client.setOnUtteranceProgressListener(listener)
        client.setSpeechRate(current.value.speed)
        russian = client
        current.value = current.value.copy(androidReady = ready, englishVoice = english?.name,
            androidVoices = (listOfNotNull(client.voice?.name?.takeIf { ready }) + voices.map { it.name }).distinct())
    }

    @Synchronized
    fun select(ky: Boolean, english: Boolean = false) {
        if (closed) return
        if (speaking.isEmpty()) cooldownPolicy.reset()
        prefs.edit().putBoolean("kyrgyz", ky).putBoolean("english", english).apply()
        current.value = current.value.copy(kyrgyz = ky, english = english)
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
            if (name !in current.value.russianVoices) return
            if (name != VoiceState.ANNA) {
                val client = russian ?: return
                val voice = client.voices.orEmpty().firstOrNull { it.name == name } ?: return
                if (client.setVoice(voice) != TextToSpeech.SUCCESS) return
            }
            prefs.edit().putString("selectedRussianV2", name).apply()
            current.value = current.value.copy(preferredRussian = name)
        }
    }

    @Synchronized
    private fun finished(id: String?) {
        if (id != null) speaking.remove(id)
        releaseIfIdle()
    }

    @Synchronized
    override fun speak(text: String, urgent: Boolean) {
        val trimmed = text.trim()
        val ky = current.value.kyrgyz
        if (closed) return
        val useKyrgyz = ky && (current.value.kyrgyzReady || current.value.checking)
        val useEmbedded = useKyrgyz || current.value.useAnna
        if (!useEmbedded && russian == null) return
        if (trimmed.isEmpty() || !cooldownPolicy.shouldSpeak(
                (if (ky) "ky:" else "ru:") + trimmed, urgent, speaking.isNotEmpty()
            )
        ) return
        if (!acquireFocus()) return
        if (urgent) {
            russian?.stop()
            embedded.stop()
            anna.stop()
            speaking.clear()
        }
        val id = "argus-${++sequence}"
        if (current.value.english && current.value.englishVoice != null &&
            speakSystem(EnglishSpeechText.render(trimmed), current.value.englishVoice, urgent, id)
        ) return
        if (useEmbedded) {
            speaking.add(id)
            val player = if (useKyrgyz) embedded else anna
            val phrase = if (useKyrgyz) KyrgyzSpeechText.render(trimmed) else RussianSpeechText.normalize(trimmed)
            val profile = if (useKyrgyz) current.value.profile else "Anna"
            player.speak(phrase, profile, current.value.speed) { ok ->
                synchronized(this) {
                    if (speaking.remove(id) && !ok && !closed) {
                        current.value = if (useKyrgyz) current.value.copy(kyrgyzReady = false)
                            else current.value.copy(annaReady = false)
                        if (useKyrgyz && current.value.annaReady) {
                            speaking.add(id)
                            anna.speak(RussianSpeechText.normalize(trimmed), "Anna", current.value.speed) {
                                finished(id)
                            }
                        } else {
                            speakRussian(trimmed, urgent, id)
                        }
                    }
                    releaseIfIdle()
                }
            }
        } else {
            speakRussian(trimmed, urgent, id)
        }
        releaseIfIdle()
    }

    private fun speakRussian(text: String, urgent: Boolean, id: String) {
        if (current.value.androidReady) {
            speakSystem(RussianSpeechText.normalize(text),
                current.value.russianVoice?.takeUnless { it == VoiceState.ANNA }
                    ?: current.value.androidVoices.firstOrNull(), urgent, id)
        }
    }

    private fun speakSystem(text: String, name: String?, urgent: Boolean, id: String): Boolean {
        val client = russian ?: return false
        if (client.voice?.name != name) {
            val selected = client.voices.orEmpty().firstOrNull { it.name == name } ?: return false
            if (client.setVoice(selected) != TextToSpeech.SUCCESS) return false
        }
        val mode = if (urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        if (client.speak(text, mode, null, id) != TextToSpeech.SUCCESS) return false
        speaking.add(id)
        return true
    }

    @Synchronized
    override fun isSpeaking() = speaking.isNotEmpty()

    @Synchronized
    override fun stop() {
        russian?.stop()
        embedded.stop()
        anna.stop()
        speaking.clear()
        releaseIfIdle()
        cooldownPolicy.reset()
    }

    @Synchronized
    override fun shutdown() {
        if (closed) return
        closed = true
        app.unregisterReceiver(noisy)
        stop()
        listOfNotNull(russian, pending).forEach { it.shutdown() }
        russian = null
        embedded.shutdown()
        anna.shutdown()
        pending = null
    }

    companion object {
        fun prefersEnglish(context: Context): Boolean =
            context.getSharedPreferences("speech", Context.MODE_PRIVATE).getBoolean("english", false)

        fun prefersKyrgyz(context: Context): Boolean =
            context.getSharedPreferences("speech", Context.MODE_PRIVATE)
                .getBoolean("kyrgyz", context.resources.configuration.locales[0].language == "ky")
    }
}
