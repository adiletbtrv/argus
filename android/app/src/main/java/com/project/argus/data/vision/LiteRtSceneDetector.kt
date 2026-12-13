package com.project.argus.data.vision

import android.content.Context
import android.graphics.Bitmap
import com.project.argus.domain.model.BoundingBox2D
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Bundled EfficientDet-Lite2 COCO detector. The model's detection postprocessing
 * op decodes anchors and applies non-maximum suppression inside LiteRT.
 */
internal class LiteRtSceneDetector(context: Context) : Closeable {
    private val labels = context.assets.open(LABELS_ASSET).bufferedReader().use { it.readLines() }
    private val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
    private val input = ByteBuffer.allocateDirect(pixels.size * 3).order(ByteOrder.nativeOrder())
    private val boxes = Array(1) { Array(DETECTION_CAPACITY) { FloatArray(4) } }
    private val classes = Array(1) { FloatArray(DETECTION_CAPACITY) }
    private val scores = Array(1) { FloatArray(DETECTION_CAPACITY) }
    private val count = FloatArray(1)
    private val outputs = mapOf<Int, Any>(0 to boxes, 1 to classes, 2 to scores, 3 to count)
    private val interpreter = Interpreter(loadModel(context), Interpreter.Options().setNumThreads(2))

    init {
        try {
            interpreter.allocateTensors()
            val tensor = interpreter.getInputTensor(0)
            check(tensor.dataType() == DataType.UINT8)
            check(tensor.shape().contentEquals(intArrayOf(1, INPUT_SIZE, INPUT_SIZE, 3)))
            val expectedOutputShapes = listOf(
                intArrayOf(1, DETECTION_CAPACITY, 4),
                intArrayOf(1, DETECTION_CAPACITY),
                intArrayOf(1, DETECTION_CAPACITY),
                intArrayOf(1)
            )
            check(interpreter.outputTensorCount == expectedOutputShapes.size)
            expectedOutputShapes.forEachIndexed { index, shape ->
                val output = interpreter.getOutputTensor(index)
                check(output.dataType() == DataType.FLOAT32 && output.shape().contentEquals(shape))
            }
            check(labels.size == 90)
        } catch (error: Exception) {
            interpreter.close()
            throw error
        }
    }

    fun detect(bitmap: Bitmap): List<RawDetectedObject> {
        val resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true)
        try {
            resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        } finally {
            if (resized !== bitmap) resized.recycle()
        }

        input.clear()
        for (pixel in pixels) {
            input.put((pixel shr 16).toByte())
            input.put((pixel shr 8).toByte())
            input.put(pixel.toByte())
        }
        input.rewind()

        interpreter.runForMultipleInputsOutputs(arrayOf(input), outputs)

        return decodeCocoDetections(
            scores[0], boxes[0], classes[0], count[0].toInt(), labels, bitmap.width, bitmap.height
        )
    }

    override fun close() = interpreter.close()

    private companion object {
        const val MODEL_ASSET = "efficientdet_lite2.tflite"
        const val LABELS_ASSET = "efficientdet_lite2_labels.txt"
        const val INPUT_SIZE = 448
        const val DETECTION_CAPACITY = 25

        fun loadModel(context: Context): ByteBuffer =
            context.assets.openFd(MODEL_ASSET).use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { stream ->
                    stream.channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.length)
                }
            }
    }
}

internal fun decodeCocoDetections(
    scores: FloatArray,
    boxes: Array<FloatArray>,
    classes: FloatArray,
    count: Int,
    labels: List<String>,
    frameWidth: Int,
    frameHeight: Int
): List<RawDetectedObject> = buildList {
    val boundedCount = count.coerceIn(0, minOf(scores.size, boxes.size, classes.size))
    for (index in 0 until boundedCount) {
        val score = scores[index]
        if (!score.isFinite() || score < 0.45f) continue

        val classId = classes[index]
        if (!classId.isFinite() || classId < 0f || classId != classId.toInt().toFloat()) continue
        val label = labels.getOrNull(classId.toInt()) ?: continue
        if (label.isBlank() || label == "???") continue

        val coordinates = boxes[index]
        if (coordinates.size != 4 || coordinates.any { !it.isFinite() }) continue
        val (top, left, bottom, right) = coordinates
        val bounds = BoundingBox2D(
            left = left.coerceIn(0f, 1f) * frameWidth,
            top = top.coerceIn(0f, 1f) * frameHeight,
            right = right.coerceIn(0f, 1f) * frameWidth,
            bottom = bottom.coerceIn(0f, 1f) * frameHeight
        )
        if (bounds.right <= bounds.left || bounds.bottom <= bounds.top) continue
        add(RawDetectedObject(boundingBox = bounds, labels = listOf(RawLabel(label, score))))
    }
}
