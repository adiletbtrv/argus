package com.project.argus.data.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceStreamTest {
    @Test fun partialWritesPreserveEveryFrame() {
        val samples = ShortArray(1201) { it.toShort() }
        var received = 0
        assertEquals(samples.size, streamPcm(samples, { true }) { data, offset, length ->
            assertEquals(received, offset)
            assertEquals(received.toShort(), data[offset])
            minOf(length, 111).also { received += it }
        })
    }

    @Test fun urgentAlertCancelsQueuedAudioAtNextChunk() {
        var active = true
        assertEquals(480, streamPcm(ShortArray(4800), { active }) { _, _, length ->
            active = false
            length
        })
    }

    @Test(expected = IllegalStateException::class)
    fun stalledOutputDoesNotLoopForever() {
        streamPcm(ShortArray(1), { true }) { _, _, _ -> 0 }
    }
}
