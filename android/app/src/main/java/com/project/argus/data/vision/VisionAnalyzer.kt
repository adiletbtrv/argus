package com.project.argus.data.vision

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.project.argus.domain.model.BoundingBox2D
import com.project.argus.domain.model.VisionFrameResult
import java.io.Closeable
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CameraX ImageAnalysis analyzer utilizing MediaPipe Tasks Object Detection (EfficientDet-Lite0 COCO)
 * and Google ML Kit Image Labeling.
 * Delegates detection post-processing and spatial heuristics to [VisionProcessor].
 */
class VisionAnalyzer(
    context: Context,
    private val processor: VisionProcessor = VisionResultProcessor(),
    private val requireObjectDetection: Boolean = false,
    private val onResult: (VisionFrameResult) -> Unit
) : ImageAnalysis.Analyzer, Closeable {

    // 1. Object Detector: identifies physical COCO obstacles with Bounding Boxes
    private val objectDetector = ObjectDetector.createFromOptions(
        context,
        ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(
                BaseOptions.builder()
                    .setModelAssetPath("efficientdet_lite0.tflite")
                    .build()
            )
            .setRunningMode(RunningMode.IMAGE)
            .setScoreThreshold(0.45f)
            .setMaxResults(7)
            .build()
    )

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
        var snapshotImage: MPImage? = null

        fun releaseFrame() {
            try {
                snapshotImage?.close()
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

                if (isClosed.get() || nativeClosed.get()) {
                    emptyList()
                } else {
                    val mpImage = BitmapImageBuilder(preparedBitmap).build()
                    if (requireObjectDetection) snapshotImage = mpImage
                    try {
                        synchronized(detectorLock) {
                            if (isClosed.get() || nativeClosed.get()) {
                                emptyList()
                            } else {
                                objectDetector.detect(mpImage).detections().map { detection ->
                                    val box = detection.boundingBox()
                                    val domainBox = BoundingBox2D(
                                        left = box.left,
                                        top = box.top,
                                        right = box.right,
                                        bottom = box.bottom
                                    )
                                    val labels = detection.categories().map {
                                        RawLabel(it.categoryName(), it.score())
                                    }
                                    val topName = labels.firstOrNull()?.text?.trim()?.lowercase(Locale.ROOT).orEmpty()
                                    val appearanceStats = if (topName in APPEARANCE_STATS_CLASSES) {
                                        BitmapAppearanceExtractor.extractFromBitmap(preparedBitmap, domainBox)
                                    } else {
                                        null
                                    }
                                    RawDetectedObject(
                                        boundingBox = domainBox,
                                        labels = labels,
                                        appearanceStats = appearanceStats
                                    )
                                }
                            }
                        }
                    } finally {
                        if (snapshotImage == null) mpImage.close()
                    }
                }
            } catch (error: Exception) {
                if (requireObjectDetection) throw error
                emptyList()
            }

            if (isClosed.get()) return

            val inputImage = if (requireObjectDetection) {
                // Keep snapshotImage alive until ML Kit finishes because closing it recycles the bitmap.
                val preparedBitmap = checkNotNull(bitmap)
                imageProxy.close()
                proxyClosed = true
                InputImage.fromBitmap(preparedBitmap, 0)
            } else {
                InputImage.fromMediaImage(checkNotNull(mediaImage), rotationDegrees)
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
                        )
                    }
                } catch (_: Exception) {
                    // A later frame can succeed. The snapshot owner bounds the total wait.
                    return@addOnCompleteListener
                } finally {
                    releaseFrame()
                }

                if (!isClosed.get()) onResult(frameResult)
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
