package com.project.argus

import androidx.test.platform.app.InstrumentationRegistry
import com.project.argus.data.tts.EmbeddedKyrgyzVoice
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

class EmbeddedVoiceTest {
    @Test fun bothBundledVoicesCanPlayKyrgyzWithoutASeparateService() {
        val voice = EmbeddedKyrgyzVoice(InstrumentationRegistry.getInstrumentation().targetContext)
        val results = ArrayBlockingQueue<Boolean>(1)
        try {
            voice.prepare { results.offer(it) }
            assertTrue(results.poll(45, TimeUnit.SECONDS) == true)
            for (profile in listOf("Nazgul", "Azamat")) {
                voice.speak("Чүй проспекти. Оңго бурулуңуз.", profile, 1f) { results.offer(it) }
                assertTrue(profile, results.poll(20, TimeUnit.SECONDS) == true)
            }
        } finally {
            voice.shutdown()
        }
    }
}
