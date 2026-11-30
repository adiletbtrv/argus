package com.project.argus.domain.navigation

import com.project.argus.domain.audio.AudioPriorityRouter
import com.project.argus.domain.haptic.HapticCooldownGate
import com.project.argus.domain.haptic.HapticFeedbackService
import com.project.argus.domain.tts.SpeechOutput
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IndoorDemoControllerTest {

    private class RecordingSpeech : SpeechOutput {
        val utterances = mutableListOf<Pair<String, Boolean>>()
        var speaking = false

        override fun speak(text: String, urgent: Boolean) {
            utterances.add(text to urgent)
            speaking = true
        }

        override fun isSpeaking(): Boolean = speaking

        override fun stop() {
            speaking = false
        }
    }

    private class CountingHaptics : HapticFeedbackService {
        var count = 0
        override fun vibrateUrgent() {
            count++
        }
    }

    private var nowMs = 1_000L
    private lateinit var speech: RecordingSpeech
    private lateinit var haptics: CountingHaptics
    private lateinit var audioRouter: AudioPriorityRouter
    private lateinit var routeEngine: RouteEngine
    private lateinit var demoController: IndoorDemoController

    @Before
    fun setUp() {
        nowMs = 1_000L
        speech = RecordingSpeech()
        haptics = CountingHaptics()
        audioRouter = AudioPriorityRouter(
            speechOutput = speech,
            criticalCooldownGate = HapticCooldownGate(cooldownMs = 1500L, clock = { nowMs }),
            hapticFeedbackService = haptics,
            clock = { nowMs }
        )
        routeEngine = RouteEngine(audioRouter = audioRouter)
        demoController = IndoorDemoController(routeEngine = routeEngine)
    }

    @Test
    fun startDemoAndNextStep_walksThrough5BishkekStepsUntilArrival() {
        demoController.startDemo()

        assertTrue(demoController.isDemoRunning.value)
        assertEquals(5, routeEngine.progress.value.totalSteps)
        assertEquals(0, routeEngine.progress.value.currentStepIndex)

        // Advance through steps 1, 2, 3, 4 (indices 1..4)
        repeat(4) { idx ->
            speech.speaking = false
            demoController.nextStep()
            assertEquals(idx + 1, routeEngine.progress.value.currentStepIndex)
            assertTrue(demoController.isDemoRunning.value)
        }

        // Final nextStep completes the route and stops demo
        speech.speaking = false
        demoController.nextStep()
        assertTrue(routeEngine.progress.value.hasArrived)
        assertFalse(routeEngine.progress.value.isActive)
        assertFalse(demoController.isDemoRunning.value)
    }

    @Test
    fun startAutoAdvance_advancesStepsOnVirtualClockAndStopsAutomaticallyAtDestination() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val childScope = kotlinx.coroutines.CoroutineScope(dispatcher)

        demoController.startDemo()
        demoController.startAutoAdvance(scope = childScope, intervalMs = 5_000L)
        runCurrent()
        assertEquals(0, routeEngine.progress.value.currentStepIndex)

        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1, routeEngine.progress.value.currentStepIndex)

        advanceTimeBy(20_000L)
        runCurrent()
        assertTrue(routeEngine.progress.value.hasArrived)
        assertFalse(demoController.isDemoRunning.value)
    }

    @Test
    fun liveCriticalSonarP1_immediatelyPreemptsOngoingDemoRouteStepP2() {
        demoController.startDemo()
        // P2 navigation prompt is currently speaking
        assertTrue(speech.speaking)
        assertFalse(speech.utterances.last().second)

        // Live ultrasonic cane obstacle (< 60 cm) arrives during indoor demo -> P1 preempts immediately
        nowMs = 1_200L
        assertTrue(audioRouter.routeSonarDistance(32))
        assertEquals("Стоп, препятствие 32 см" to true, speech.utterances.last())
        assertEquals(1, haptics.count)

        // Immediate P2 demo step inside P1 protection window does not overwrite P1 speech
        nowMs = 1_500L
        demoController.nextStep()
        assertEquals("Стоп, препятствие 32 см" to true, speech.utterances.last())

        stopCleanup()
    }

    @Test
    fun stopDemo_cancelsAutoAdvanceJobAndPreventsFurtherStepTransitions() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val childScope = kotlinx.coroutines.CoroutineScope(dispatcher)

        demoController.startAutoAdvance(scope = childScope, intervalMs = 5_000L)
        runCurrent()
        assertTrue(demoController.isDemoRunning.value)
        assertEquals(0, routeEngine.progress.value.currentStepIndex)

        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1, routeEngine.progress.value.currentStepIndex)

        val spokenCountBeforeStop = speech.utterances.size
        demoController.stopDemo()
        assertFalse(demoController.isDemoRunning.value)
        assertFalse(routeEngine.progress.value.isActive)

        advanceTimeBy(25_000L)
        runCurrent()
        assertFalse(demoController.isDemoRunning.value)
        assertFalse(routeEngine.progress.value.isActive)
        assertEquals(0, routeEngine.progress.value.currentStepIndex)
        assertEquals(spokenCountBeforeStop, speech.utterances.size)
    }

    private fun stopCleanup() {
        demoController.stopDemo()
        assertFalse(demoController.isDemoRunning.value)
        assertFalse(routeEngine.progress.value.isActive)
    }
}
