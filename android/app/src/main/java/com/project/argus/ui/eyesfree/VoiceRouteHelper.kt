package com.project.argus.ui.eyesfree

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

internal enum class VoiceRouteError {
    NO_MATCH, LANGUAGE_UNAVAILABLE, MICROPHONE_PERMISSION, NETWORK, SERVICE_UNAVAILABLE
}

internal fun voiceRouteLanguageTag(appLanguage: String): String =
    when (appLanguage.lowercase()) {
        "ky" -> "ky-KG"
        "en" -> "en-US"
        else -> "ru-RU"
    }

internal fun voiceRouteCandidates(results: List<String>?): List<String> =
    results.orEmpty().asSequence().map(String::trim).filter(String::isNotBlank)
        .distinctBy { it.lowercase() }.take(3).toList()

internal fun voiceRouteError(error: Int): VoiceRouteError = when (error) {
    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceRouteError.NO_MATCH
    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE, SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
        VoiceRouteError.LANGUAGE_UNAVAILABLE
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceRouteError.MICROPHONE_PERMISSION
    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceRouteError.NETWORK
    else -> VoiceRouteError.SERVICE_UNAVAILABLE
}

internal class VoiceRouteController(
    private val context: Context,
    private val languageTag: String,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onResult: (List<String>) -> Unit,
    private val onError: (VoiceRouteError) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val timeout = Runnable {
        destroy()
        onError(VoiceRouteError.NO_MATCH)
    }

    fun startListening() {
        if (recognizer != null) return
        val instance = runCatching {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }
        }.getOrNull()

        if (instance == null) {
            onError(VoiceRouteError.SERVICE_UNAVAILABLE)
            return
        }

        recognizer = instance
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        runCatching {
            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onError(error: Int) {
                    if (recognizer !== instance) return
                    destroy()
                    this@VoiceRouteController.onError(voiceRouteError(error))
                }

                override fun onResults(results: Bundle?) {
                    if (recognizer !== instance) return
                    destroy()
                    val candidates = voiceRouteCandidates(
                        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    )
                    if (candidates.isEmpty()) {
                        this@VoiceRouteController.onError(VoiceRouteError.NO_MATCH)
                    } else {
                        onResult(candidates)
                    }
                }
            })
            onListeningChanged(true)
            handler.postDelayed(timeout, 15_000)
            instance.startListening(intent)
        }.onFailure {
            destroy()
            onError(
                if (it is SecurityException) VoiceRouteError.MICROPHONE_PERMISSION
                else VoiceRouteError.SERVICE_UNAVAILABLE
            )
        }
    }

    fun destroy() {
        val instance = recognizer ?: return
        recognizer = null
        handler.removeCallbacks(timeout)
        runCatching { instance.destroy() }
        onListeningChanged(false)
    }
}

@Composable
internal fun rememberVoiceRouteController(
    appLanguage: String,
    onListeningChanged: (Boolean) -> Unit,
    onDestinationRecognized: (List<String>) -> Unit,
    onError: (VoiceRouteError) -> Unit
): VoiceRouteController {
    val context = LocalContext.current.applicationContext
    val languageTag = voiceRouteLanguageTag(appLanguage)
    val currentListeningChanged by rememberUpdatedState(onListeningChanged)
    val currentOnResult by rememberUpdatedState(onDestinationRecognized)
    val currentOnError by rememberUpdatedState(onError)

    val controller = remember(context, languageTag) {
        VoiceRouteController(
            context = context,
            languageTag = languageTag,
            onListeningChanged = { currentListeningChanged(it) },
            onResult = { currentOnResult(it) },
            onError = { currentOnError(it) }
        )
    }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }

    return controller
}
