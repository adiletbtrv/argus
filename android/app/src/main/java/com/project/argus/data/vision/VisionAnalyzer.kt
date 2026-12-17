package com.project.argus.data.vision

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.project.argus.domain.model.VisionFrameResult
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CameraX analyzer with bundled LiteRT EfficientDet-Lite2 and ML Kit scene labels.
 * Delegates detection post-processing and spatial heuristics to [VisionProcessor].
 */
class VisionAnalyzer(
    context: Context,
    private val processor: VisionProcessor = VisionResultProcessor(),
    private val requireObjectDetection: Boolean = false,
    private val onSnapshot: ((Bitmap) -> Unit)? = null,
    private val onResult: (VisionFrameResult) -> Unit
) : ImageAnalysis.Analyzer, Closeable {

    private val objectDetector = LiteRtSceneDetector(context)

    // 2. Image Labeler: detects environmental context (Stairs, Furniture, Wall, Door)
    private val imageLabeler = try {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.40f)
                .build()
        )
    } catch (error: Exception) {
        runCatching { objectDetector.close() }
        throw error
    }

    private var lastAnalyzedAtMs: Long? = null
    private val frameIntervalMs = 180L // ~5.5 FPS for optimal battery and performance
    private val isClosed = AtomicBoolean(false)
    private val nativeClosed = AtomicBoolean(false)
    private val isProcessing = AtomicBoolean(false)
    private val detectorLock = Any()

    fun markClosing() {
        isClosed.set(true)
    }

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed.get()) {
            imageProxy.close()
            return
        }

        val currentTimestamp = System.currentTimeMillis()
        val nowMs = SystemClock.elapsedRealtime()
        val lastFrameMs = lastAnalyzedAtMs
        if (lastFrameMs != null && nowMs - lastFrameMs < frameIntervalMs) {
            imageProxy.close()
            return
        }

        val mediaImage = if (requireObjectDetection) null else imageProxy.image
        if (!requireObjectDetection && mediaImage == null) {
            imageProxy.close()
            return
        }

        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        var delegatedToLabeler = false
        var proxyClosed = false
        var rawBitmap: Bitmap? = null
        var bitmap: Bitmap? = null

        fun releaseFrame() {
            try {
                bitmap?.takeUnless { it.isRecycled }?.recycle()
                rawBitmap?.takeUnless { it.isRecycled }?.recycle()
                if (!proxyClosed) imageProxy.close()
            } finally {
                isProcessing.set(false)
            }
        }

        try {
            lastAnalyzedAtMs = nowMs
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees

            val isRotated = rotationDegrees == 90 || rotationDegrees == 270
            val imageWidth = if (isRotated) imageProxy.height else imageProxy.width
            val imageHeight = if (isRotated) imageProxy.width else imageProxy.height

            val rawObjects = try {
                val createdRaw = imageProxy.toBitmap()
                rawBitmap = createdRaw
                val preparedBitmap = if (rotationDegrees != 0) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                    val rotated = Bitmap.createBitmap(
                        createdRaw,
                        0,
                        0,
                        createdRaw.width,
                        createdRaw.height,
                        matrix,
                        true
                    )
                    if (rotated !== createdRaw) {
                        createdRaw.recycle()
                        rawBitmap = null
                    }
                    rotated
                } else {
                    createdRaw
                }
                bitmap = preparedBitmap

                synchronized(detectorLock) {
                    if (isClosed.get()) return
                    objectDetector.detect(preparedBitmap).map { detection ->
                        if (detection.labels.single().text in APPEARANCE_STATS_CLASSES) {
                            detection.copy(
                                appearanceStats = BitmapAppearanceExtractor.extractFromBitmap(
                                    preparedBitmap, detection.boundingBox
                                )
                            )
                        } else {
                            detection
                        }
                    }
                }
            } catch (error: Exception) {
                if (requireObjectDetection) throw error
                emptyList()
            }

            if (isClosed.get()) return

            val inputImage = if (requireObjectDetection) {
                // ML Kit retains the bitmap until its asynchronous callback finishes.
                val preparedBitmap = checkNotNull(bitmap)
                imageProxy.close()
                proxyClosed = true
                InputImage.fromBitmap(preparedBitmap, 0)
            } else {
                InputImage.fromMediaImage(checkNotNull(mediaImage), rotationDegrees)
            }

            val dark = requireObjectDetection && checkNotNull(bitmap).let { frame ->
                var sum = 0
                for (x in 1..8) for (y in 1..8) {
                    val rgb = frame.getPixel(x * frame.width / 9, y * frame.height / 9)
                    sum += (android.graphics.Color.red(rgb) + 2 * android.graphics.Color.green(rgb) +
                        android.graphics.Color.blue(rgb)) / 4
                }
                sum < 24 * 64
            }
            imageLabeler.process(inputImage).addOnCompleteListener { task ->
                val frameResult = try {
                    if (isClosed.get() || !task.isSuccessful) return@addOnCompleteListener

                    val rawLabels = task.result.map { RawLabel(it.text, it.confidence) }
                    synchronized(detectorLock) {
                        if (isClosed.get()) return@addOnCompleteListener
                        processor.process(
                            detectedObjects = rawObjects,
                            imageLabels = rawLabels,
                            imageWidth = imageWidth,
                            imageHeight = imageHeight,
                            timestamp = currentTimestamp
                        ).also {
                            if (requireObjectDetection) onSnapshot?.invoke(checkNotNull(bitmap))
                        }
                    }
                } catch (_: Exception) {
                    // A later frame can succeed. The snapshot owner bounds the total wait.
                    return@addOnCompleteListener
                } finally {
                    releaseFrame()
                }

                if (!isClosed.get()) onResult(frameResult.copy(lowLight = dark))
            }
            delegatedToLabeler = true
        } catch (_: Exception) {
            // Skip this frame and release it so CameraX can deliver the next one.
        } finally {
            if (!delegatedToLabeler) releaseFrame()
        }
    }

    override fun close() {
        isClosed.set(true)
        if (!nativeClosed.compareAndSet(false, true)) return
        synchronized(detectorLock) {
            runCatching { processor.reset() }
            runCatching { objectDetector.close() }
        }
        runCatching { imageLabeler.close() }
    }

    companion object {
        private val APPEARANCE_STATS_CLASSES = setOf(
            "person",
            "dog",
            "cat",
            "bird",
            "horse",
            "sheep",
            "cow",
            "bear"
        )
    }
}
