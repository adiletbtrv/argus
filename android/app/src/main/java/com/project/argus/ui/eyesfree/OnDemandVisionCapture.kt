package com.project.argus.ui.eyesfree

import android.util.Size as AndroidSize
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.project.argus.data.vision.VisionAnalyzer
import com.project.argus.domain.model.VisionFrameResult
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val CAMERA_UNAVAILABLE_MESSAGE = "Камера недоступна"

// Binds CameraX ImageAnalysis only while a single-frame snapshot is requested, then releases camera immediately.
@Composable
fun OnDemandVisionCapture(
    enabled: Boolean,
    onOneShotFrameAnalyzed: (VisionFrameResult) -> Unit,
    onCaptureError: (String) -> Unit = {}
) {
    if (!enabled) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentCallback by rememberUpdatedState(onOneShotFrameAnalyzed)
    val currentErrorCallback by rememberUpdatedState(onCaptureError)

    Box(
        modifier = Modifier
            .size(1.dp)
            .clearAndSetSemantics { }
    )

    DisposableEffect(context, lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraExecutor = Executors.newSingleThreadExecutor()
        val capturedOneFrame = AtomicBoolean(false)
        val analysisRef = AtomicReference<ImageAnalysis?>(null)
        val providerRef = AtomicReference<ProcessCameraProvider?>(null)
        val analyzerRef = AtomicReference<VisionAnalyzer?>(null)

        fun closeAnalyzerAndExecutor() {
            analysisRef.getAndSet(null)?.clearAnalyzer()
            val activeAnalyzer = analyzerRef.getAndSet(null)
            if (activeAnalyzer != null) {
                activeAnalyzer.markClosing()
                if (!cameraExecutor.isShutdown) {
                    runCatching {
                        cameraExecutor.execute { runCatching { activeAnalyzer.close() } }
                    }.onFailure {
                        runCatching { activeAnalyzer.close() }
                    }
                } else {
                    runCatching { activeAnalyzer.close() }
                }
            }
            cameraExecutor.shutdown()
        }

        fun reportFailure(reason: String = CAMERA_UNAVAILABLE_MESSAGE) {
            closeAnalyzerAndExecutor()
            val shouldNotify = capturedOneFrame.compareAndSet(false, true)
            mainExecutor.execute {
                runCatching { providerRef.getAndSet(null)?.unbindAll() }
                if (shouldNotify) {
                    currentErrorCallback(reason)
                }
            }
        }

        val createdAnalyzer = runCatching {
            VisionAnalyzer(context) { frameResult ->
                if (capturedOneFrame.compareAndSet(false, true)) {
                    analyzerRef.get()?.markClosing()
                    analysisRef.getAndSet(null)?.clearAnalyzer()
                    mainExecutor.execute {
                        runCatching { providerRef.getAndSet(null)?.unbindAll() }
                        closeAnalyzerAndExecutor()
                        currentCallback(frameResult)
                    }
                }
            }
        }.onSuccess { instance ->
            analyzerRef.set(instance)
        }.getOrElse {
            reportFailure()
            return@DisposableEffect onDispose {
                closeAnalyzerAndExecutor()
            }
        }

        val providerFuture = runCatching {
            ProcessCameraProvider.getInstance(context)
        }.getOrElse {
            reportFailure()
            return@DisposableEffect onDispose {
                closeAnalyzerAndExecutor()
            }
        }

        providerFuture.addListener({
            if (cameraExecutor.isShutdown || capturedOneFrame.get()) return@addListener
            val cameraProvider = runCatching { providerFuture.get() }.getOrElse {
                reportFailure()
                return@addListener
            }
            providerRef.set(cameraProvider)

            runCatching {
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            AndroidSize(640, 480),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build()
                    .also { analysis ->
                        analysisRef.set(analysis)
                        analysis.setAnalyzer(cameraExecutor, createdAnalyzer)
                    }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    imageAnalysis
                )
            }.onFailure {
                reportFailure()
            }
        }, mainExecutor)

        onDispose {
            capturedOneFrame.set(true)
            runCatching { providerRef.getAndSet(null)?.unbindAll() }
            closeAnalyzerAndExecutor()
        }
    }
}
