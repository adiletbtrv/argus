package com.project.argus.ui.eyesfree

import android.graphics.Bitmap
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.remember
import android.os.Handler
import android.os.Looper
import android.util.Size as AndroidSize
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.project.argus.data.vision.VisionAnalyzer
import com.project.argus.domain.model.VisionFrameResult
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val CAMERA_UNAVAILABLE_MESSAGE = "Камера недоступна"
private const val ANALYSIS_UNAVAILABLE_MESSAGE = "Не удалось запустить анализ камеры"
private const val CAPTURE_TIMEOUT_MESSAGE = "Не удалось получить и обработать кадр. Попробуйте еще раз"
private const val CAPTURE_TIMEOUT_MS = 7_000L
private const val CAMERA_WARMUP_NS = 350_000_000L
private const val REQUIRED_ANALYZED_FRAMES = 2

@Composable
fun OnDemandVisionCapture(
    modifier: Modifier,
    onPhoto: (Bitmap) -> Unit,
    onOneShotFrameAnalyzed: (VisionFrameResult) -> Unit,
    onCaptureError: (String) -> Unit = {}
) {

    val context = LocalContext.current
    val view = remember(context) { PreviewView(context).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FIT_CENTER
        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
    } }
    AndroidView(factory = { view }, modifier = modifier)
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentCallback by rememberUpdatedState(onOneShotFrameAnalyzed)
    val currentErrorCallback by rememberUpdatedState(onCaptureError)

    DisposableEffect(context, lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val mainHandler = Handler(Looper.getMainLooper())
        val cameraExecutor = Executors.newSingleThreadExecutor()
        val finished = AtomicBoolean(false)
        val analyzerRef = AtomicReference<VisionAnalyzer?>(null)
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build().apply { setSurfaceProvider(view.surfaceProvider) }
        var photo: Bitmap? = null
        var analysis: ImageAnalysis? = null
        var analyzedFrames = 0

        // Terminal events run on the main thread, including disposal and CameraX unbinding.
        lateinit var timeout: Runnable
        fun finish(): Boolean {
            if (!finished.compareAndSet(false, true)) return false

            mainHandler.removeCallbacks(timeout)
            analyzerRef.get()?.markClosing()
            analysis?.let { useCase ->
                useCase.clearAnalyzer()
                runCatching { provider?.unbind(useCase, preview) }
            }
            analysis = null
            provider = null

            // Shutdown runs behind any model initialization or frame processing already in flight.
            cameraExecutor.execute { runCatching { analyzerRef.getAndSet(null)?.close() } }
            cameraExecutor.shutdown()
            return true
        }

        fun reportFailure(message: String) {
            if (finish()) currentErrorCallback(message)
        }

        fun bind(cameraProvider: ProcessCameraProvider, analyzer: VisionAnalyzer) {
            provider = cameraProvider
            val resolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        AndroidSize(640, 480),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()
            val useCase = ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
            analysis = useCase
            var firstTimestampNs: Long? = null
            useCase.setAnalyzer(cameraExecutor) { frame ->
                val timestampNs = frame.imageInfo.timestamp
                val startNs = firstTimestampNs ?: timestampNs.also { firstTimestampNs = it }
                // Let automatic exposure and focus settle on this request's stream.
                if (finished.get() || timestampNs - startNs < CAMERA_WARMUP_NS) {
                    frame.close()
                } else {
                    analyzer.analyze(frame)
                }
            }
            cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, useCase)
        }

        fun openCamera(analyzer: VisionAnalyzer) {
            if (finished.get()) return
            runCatching {
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener({
                    if (!finished.get()) {
                        runCatching { bind(future.get(), analyzer) }
                            .onFailure { reportFailure(CAMERA_UNAVAILABLE_MESSAGE) }
                    }
                }, mainExecutor)
            }.onFailure { reportFailure(CAMERA_UNAVAILABLE_MESSAGE) }
        }

        timeout = Runnable { reportFailure(CAPTURE_TIMEOUT_MESSAGE) }
        mainHandler.postDelayed(timeout, CAPTURE_TIMEOUT_MS)

        cameraExecutor.execute {
            val analyzer = runCatching {
                VisionAnalyzer(context.applicationContext, requireObjectDetection = true, onSnapshot = { bitmap ->
                    if (!finished.get() && analyzedFrames + 1 == REQUIRED_ANALYZED_FRAMES) {
                        photo = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                    }
                }) { result ->
                    // Pair the snapshot and detections on the same serial analyzer thread.
                    if (++analyzedFrames == REQUIRED_ANALYZED_FRAMES) {
                        val snapshot = photo
                        mainExecutor.execute {
                            if (finish()) {
                                snapshot?.let(onPhoto)
                                currentCallback(result)
                            }
                        }
                    }
                }
            }.getOrElse {
                mainExecutor.execute { reportFailure(ANALYSIS_UNAVAILABLE_MESSAGE) }
                return@execute
            }
            analyzerRef.set(analyzer)
            mainExecutor.execute { openCamera(analyzer) }
        }

        onDispose { finish() }
    }
}
