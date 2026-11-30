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

// Binds CameraX ImageAnalysis only while a single-frame snapshot is requested, then releases camera immediately.
@Composable
fun OnDemandVisionCapture(
    enabled: Boolean,
    onOneShotFrameAnalyzed: (VisionFrameResult) -> Unit
) {
    if (!enabled) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentCallback by rememberUpdatedState(onOneShotFrameAnalyzed)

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

        lateinit var analyzer: VisionAnalyzer
        analyzer = VisionAnalyzer(context) { frameResult ->
            if (capturedOneFrame.compareAndSet(false, true)) {
                analyzer.markClosing()
                analysisRef.getAndSet(null)?.clearAnalyzer()
                mainExecutor.execute {
                    runCatching { providerRef.get()?.unbindAll() }
                    currentCallback(frameResult)
                }
            }
        }

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            if (cameraExecutor.isShutdown || capturedOneFrame.get()) return@addListener
            val cameraProvider = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
            providerRef.set(cameraProvider)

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
                    analysis.setAnalyzer(cameraExecutor, analyzer)
                }

            runCatching {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    imageAnalysis
                )
            }
        }, mainExecutor)

        onDispose {
            capturedOneFrame.set(true)
            analyzer.markClosing()
            analysisRef.getAndSet(null)?.clearAnalyzer()
            runCatching { providerRef.getAndSet(null)?.unbindAll() }
            runCatching {
                cameraExecutor.execute { analyzer.close() }
            }.onFailure {
                analyzer.close()
            }
            cameraExecutor.shutdown()
        }
    }
}
