package com.project.argus

import androidx.test.platform.app.InstrumentationRegistry
import com.project.argus.data.tts.EmbeddedVoice
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

class EmbeddedVoiceTest {
    @Test fun bothBundledVoicesCanPlayKyrgyzWithoutASeparateService() {
        verify(EmbeddedVoice.Pack.KYRGYZ, "Чүй проспекти. Оңго бурулуңуз.")
    }

    @Test fun bundledRussianWorksWithoutAndroidTts() {
        verify(EmbeddedVoice.Pack.RUSSIAN, "Стоп, препятствие сорок пять сантиметров.")
    }

    private fun verify(pack: EmbeddedVoice.Pack, phrase: String) {
        val voice = EmbeddedVoice(InstrumentationRegistry.getInstrumentation().targetContext, pack)
        val results = ArrayBlockingQueue<Boolean>(1)
        try {
            voice.prepare { results.offer(it) }
            assertTrue(results.poll(45, TimeUnit.SECONDS) == true)
            for (profile in pack.profiles) {
                voice.speak(phrase, profile, 1f) { results.offer(it) }
                assertTrue(profile, results.poll(20, TimeUnit.SECONDS) == true)
            }
        } finally {
            voice.shutdown()
        }
    }
}
