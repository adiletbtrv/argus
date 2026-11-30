package com.project.argus.ui.eyesfree

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

// Lifecycle-safe wrapper around Android SpeechRecognizer configured for Russian destination input.
class VoiceRouteController(
    private val context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onResult: (String) -> Unit,
    private val onUnavailable: () -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    fun startListening() {
        val appContext = context.applicationContext
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onListeningChanged(false)
            onUnavailable()
            return
        }

        val instance = recognizer ?: runCatching {
            SpeechRecognizer.createSpeechRecognizer(appContext)?.also { created ->
                created.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        onListeningChanged(true)
                    }

                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        onListeningChanged(false)
                    }

                    override fun onError(error: Int) {
                        onListeningChanged(false)
                        if (error == SpeechRecognizer.ERROR_CLIENT ||
                            error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                            error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                        ) {
                            onUnavailable()
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        onListeningChanged(false)
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull()?.trim().orEmpty()
                        if (spoken.isNotEmpty()) {
                            onResult(spoken)
                        } else {
                            onUnavailable()
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                recognizer = created
            }
        }.getOrNull()

        if (instance == null) {
            onListeningChanged(false)
            onUnavailable()
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        runCatching {
            onListeningChanged(true)
            instance.startListening(intent)
        }.onFailure {
            onListeningChanged(false)
            onUnavailable()
        }
    }

    fun destroy() {
        onListeningChanged(false)
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }
}

@Composable
fun rememberVoiceRouteController(
    onListeningChanged: (Boolean) -> Unit,
    onDestinationRecognized: (String) -> Unit,
    onUnavailable: () -> Unit
): VoiceRouteController {
    val context = LocalContext.current
    val currentListeningChanged by rememberUpdatedState(onListeningChanged)
    val currentOnResult by rememberUpdatedState(onDestinationRecognized)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)

    val controller = remember(context) {
        VoiceRouteController(
            context = context,
            onListeningChanged = { currentListeningChanged(it) },
            onResult = { currentOnResult(it) },
            onUnavailable = { currentOnUnavailable() }
        )
    }

    DisposableEffect(controller) {
        onDispose {
            controller.destroy()
        }
    }

    return controller
}
