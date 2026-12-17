package com.project.argus.data.vision

import com.project.argus.domain.model.BoundingBox2D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteRtDetectionDecoderTest {
    @Test
    fun convertsClippedYxyxCoordinatesAndZeroBasedCocoIndex() {
        val result = decodeCocoDetections(
            scores = floatArrayOf(0.8f),
            boxes = arrayOf(floatArrayOf(-0.2f, 0.25f, 0.5f, 1.2f)),
            classes = floatArrayOf(0f),
            count = 1,
            labels = listOf("person"),
            frameWidth = 480,
            frameHeight = 640
        ).single()
        assertEquals(BoundingBox2D(120f, 0f, 480f, 320f), result.boundingBox)
        assertEquals(listOf(RawLabel("person", 0.8f)), result.labels)
    }

    @Test
    fun rejectsInvalidOrLowConfidenceDetectionsAndHonorsCount() {
        val valid = floatArrayOf(0f, 0f, 0.5f, 0.5f)
        val result = decodeCocoDetections(
            scores = floatArrayOf(0.4f, 0.8f, 0.8f, 0.8f, 0.8f),
            boxes = arrayOf(valid, valid, valid, valid, valid),
            classes = floatArrayOf(0f, 1f, Float.NaN, -1f, 0f),
            count = 4,
            labels = listOf("person", "???"),
            frameWidth = 480,
            frameHeight = 640
        )
        assertTrue(result.isEmpty())
    }
}
