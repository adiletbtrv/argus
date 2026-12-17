package com.project.argus.domain.audio

import com.project.argus.domain.haptic.HapticCooldownGate
import com.project.argus.domain.haptic.HapticFeedbackService
import com.project.argus.domain.tts.SpeechOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AudioPriorityRouterTest {

    private class RecordingSpeechOutput : SpeechOutput {
        val calls = mutableListOf<Pair<String, Boolean>>()
        var currentlySpeaking = false

        override fun speak(text: String, urgent: Boolean) {
            calls.add(text to urgent)
            currentlySpeaking = true
        }

        override fun isSpeaking(): Boolean = currentlySpeaking

        override fun stop() {
            currentlySpeaking = false
        }
    }

    private class CountingHapticService : HapticFeedbackService {
        var count = 0
        override fun vibrateUrgent() {
            count++
        }
    }

    private var nowMs = 0L
    private lateinit var speech: RecordingSpeechOutput
    private lateinit var haptics: CountingHapticService
    private lateinit var router: AudioPriorityRouter

    @Before
    fun setUp() {
        nowMs = 1_000L
        speech = RecordingSpeechOutput()
        haptics = CountingHapticService()
        router = AudioPriorityRouter(
            speechOutput = speech,
            criticalCooldownGate = HapticCooldownGate(cooldownMs = 1500L, clock = { nowMs }),
            hapticFeedbackService = haptics,
            p1ProtectionWindowMs = 1500L,
            clock = { nowMs }
        )
    }

    @Test
    fun routeSonarDistance_below60cm_triggersUrgentP1FlushAndHapticWith1500msCooldown() {
        assertTrue(router.routeSonarDistance(42))
        assertEquals(listOf("Стоп, препятствие 42 см" to true), speech.calls)
        assertEquals(1, haptics.count)

        // Inside 1500 ms cooldown -> suppressed
        nowMs = 2_499L
        assertFalse(router.routeSonarDistance(30))
        assertEquals(1, speech.calls.size)
        assertEquals(1, haptics.count)

        // At 1500 ms boundary -> triggers again
        nowMs = 2_500L
        assertTrue(router.routeSonarDistance(28))
        assertEquals(2, speech.calls.size)
        assertEquals("Стоп, препятствие 28 см" to true, speech.calls.last())
        assertEquals(2, haptics.count)
    }

    @Test
    fun routeSonarDistance_atOrAbove60cmOrFreePath_doesNotTriggerP1() {
        assertFalse(router.routeSonarDistance(60))
        assertFalse(router.routeSonarDistance(120))
        assertFalse(router.routeSonarDistance(0))
        assertFalse(router.routeSonarDistance(-1))
        assertTrue(speech.calls.isEmpty())
        assertEquals(0, haptics.count)
    }

    @Test
    fun route_blankText_returnsFalseForAllPriorities() {
        assertFalse(router.route("   ", AudioPriority.P1_CRITICAL))
        assertFalse(router.route("", AudioPriority.P2_NAVIGATION))
        assertFalse(router.route("\n", AudioPriority.P3_ON_DEMAND))
        assertTrue(speech.calls.isEmpty())
    }

    @Test
    fun route_p2Navigation_doesNotInterruptActiveOrProtectedP1() {
        assertTrue(router.route("Стоп, препятствие 35 см", AudioPriority.P1_CRITICAL))

        // Inside 1500 ms P1 protection window -> P2 is blocked even if TTS finished speaking
        speech.currentlySpeaking = false
        nowMs = 2_200L
        assertFalse(router.route("Поверните направо через 30 метров", AudioPriority.P2_NAVIGATION))

        // Past 1500 ms window, but P1 utterance is still speaking -> still blocked
        nowMs = 2_600L
        speech.currentlySpeaking = true
        assertFalse(router.route("Поверните направо через 30 метров", AudioPriority.P2_NAVIGATION))

        // Past window and P1 finished -> P2 succeeds with urgent = false
        speech.currentlySpeaking = false
        assertTrue(router.route("Поверните направо через 30 метров", AudioPriority.P2_NAVIGATION))
        assertEquals("Поверните направо через 30 метров" to false, speech.calls.last())
    }

    @Test
    fun route_p3OnDemand_neverInterruptsP1OrP2_butSpeaksWhenSilent() {
        // Silent initially (even at timestamp 0) -> P3 passes
        nowMs = 0L
        assertTrue(router.route("Впереди стул и дверь", AudioPriority.P3_ON_DEMAND))
        assertEquals("Впереди стул и дверь" to false, speech.calls.last())

        // P2 navigation starts speaking -> P3 must NOT interrupt P2
        speech.currentlySpeaking = false
        nowMs = 2_000L
        assertTrue(router.route("Идите прямо 80 метров", AudioPriority.P2_NAVIGATION))
        speech.currentlySpeaking = true
        assertFalse(router.route("Слева скамейка", AudioPriority.P3_ON_DEMAND))

        // Once P2 finishes speaking -> P3 passes
        speech.currentlySpeaking = false
        assertTrue(router.route("Слева скамейка", AudioPriority.P3_ON_DEMAND))

        // P1 critical fires -> P3 blocked during P1 protection window even when silent
        nowMs = 5_000L
        assertTrue(router.route("Осторожно, впереди лестница!", AudioPriority.P1_CRITICAL))
        speech.currentlySpeaking = false
        nowMs = 5_800L
        assertFalse(router.route("Описание сцены", AudioPriority.P3_ON_DEMAND))
    }

    @Test
    fun route_p1Critical_alwaysPreemptsOngoingP2AndResetClearsProtection() {
        assertTrue(router.route("Идите прямо 100 метров", AudioPriority.P2_NAVIGATION))
        speech.currentlySpeaking = true

        // P1 interrupts ongoing P2 immediately via urgent = true
        assertTrue(router.routeSonarDistance(25))
        assertEquals("Стоп, препятствие 25 см" to true, speech.calls.last())

        // Reset clears P1 protection immediately
        speech.currentlySpeaking = false
        router.reset()
        assertTrue(router.route("Маршрут продолжен", AudioPriority.P2_NAVIGATION))
    }

    @Test
    fun defaultCooldownGate_inheritsRouterClockWithoutExplicitGateParameter() {
        var customClockMs = 10_000L
        val defaultGateRouter = AudioPriorityRouter(
            speechOutput = speech,
            hapticFeedbackService = haptics,
            clock = { customClockMs }
        )

        assertTrue(defaultGateRouter.routeSonarDistance(40))
        customClockMs = 11_499L
        assertFalse(defaultGateRouter.routeSonarDistance(38))

        customClockMs = 11_500L
        assertTrue(defaultGateRouter.routeSonarDistance(36))
        assertEquals(2, haptics.count)
    }

    @Test
    fun routeSonarDistance_exactThresholds49_50_59_60cm_withPauseAbove1500ms() {
        assertFalse(router.routeSonarDistance(60))
        assertTrue(speech.calls.isEmpty())
        assertEquals(0, haptics.count)

        assertTrue(router.routeSonarDistance(59))
        assertEquals("Стоп, препятствие 59 см" to true, speech.calls.last())
        assertEquals(1, haptics.count)

        nowMs += 1_600L
        assertTrue(router.routeSonarDistance(50))
        assertEquals("Стоп, препятствие 50 см" to true, speech.calls.last())
        assertEquals(2, haptics.count)

        nowMs += 1_600L
        assertTrue(router.routeSonarDistance(49))
        assertEquals("Стоп, препятствие 49 см" to true, speech.calls.last())
        assertEquals(3, haptics.count)

        nowMs += 1_600L
        assertFalse(router.routeSonarDistance(60))
        assertEquals(3, speech.calls.size)
        assertEquals(3, haptics.count)
    }

    @Test
    fun routeSonarDistance_49cm_preemptsOngoingP2AndP3WithUrgentHaptic() {
        assertTrue(router.route("Поверните направо через 40 метров", AudioPriority.P2_NAVIGATION))
        speech.currentlySpeaking = true

        assertTrue(router.routeSonarDistance(49))
        assertEquals("Стоп, препятствие 49 см" to true, speech.calls.last())
        assertEquals(1, haptics.count)

        nowMs += 1_600L
        speech.currentlySpeaking = false
        assertTrue(router.route("Прямо рядом стул", AudioPriority.P3_ON_DEMAND))
        speech.currentlySpeaking = true

        assertTrue(router.routeSonarDistance(49))
        assertEquals("Стоп, препятствие 49 см" to true, speech.calls.last())
        assertEquals(2, haptics.count)
    }

    @Test fun voiceSampleCanRepeatWhenIdleButNeverInterruptsRouteOrAlert() {
        assertTrue(router.previewVoice("sample"))
        speech.currentlySpeaking = false
        assertTrue(router.previewVoice("sample"))
        assertFalse(router.previewVoice("sample"))
        speech.currentlySpeaking = false
        assertTrue(router.route("turn", AudioPriority.P2_NAVIGATION))
        assertFalse(router.previewVoice("sample"))
        assertTrue(router.routeSonarDistance(45))
        speech.currentlySpeaking = false
        assertFalse(router.previewVoice("sample"))
        nowMs += 1600
        assertTrue(router.previewVoice("sample"))
    }

    @Test fun resumeOnlyNewestTurnAfterClearanceAndFinishedWarning() {
        router.navigation("first")
        assertTrue(router.routeSonarDistance(55))
        assertFalse(router.navigation("second"))
        assertFalse(router.navigation("third"))
        router.routeSonarDistance(70)
        assertTrue(router.resumePendingTurn())
        nowMs += 1600
        assertTrue(router.resumePendingTurn())
        speech.currentlySpeaking = false
        assertFalse(router.resumePendingTurn())
        assertEquals(listOf("first", "Стоп, препятствие 55 см", "third"), speech.calls.map { it.first })
        assertFalse(router.resumePendingTurn())
        assertEquals(3, speech.calls.size)
    }

    @Test fun stopAndExpiryDiscardTurnsWithoutCuttingOffP1() {
        router.navigation("old")
        router.routeSonarDistance(45)
        router.cancel(AudioPriority.P2_NAVIGATION)
        assertTrue(speech.isSpeaking())
        router.routeSonarDistance(70)
        speech.currentlySpeaking = false
        nowMs += 1600
        assertFalse(router.resumePendingTurn())
        assertEquals(2, speech.calls.size)
        router.navigation("new")
        router.routeSonarDistance(55)
        nowMs += 11000
        speech.currentlySpeaking = false
        router.routeSonarDistance(70)
        assertFalse(router.resumePendingTurn())
        assertEquals(4, speech.calls.size)
    }

    @Test fun firstRealHazardIsNotSuppressedBySimulationCooldown() {
        assertFalse(router.routeSonarDistance(70))
        assertTrue(router.routeSonarDistance(55))
        assertFalse(router.routeSonarDistance(45))
        router.reset()
        assertTrue(router.routeSonarDistance(45))
        assertEquals(2, haptics.count)
    }
}
