package com.project.argus.domain.navigation

import com.project.argus.domain.audio.AudioPriorityRouter
import com.project.argus.domain.tts.SpeechOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RouteEngineTest {

    private class FakeSpeech : SpeechOutput {
        val spoken = mutableListOf<Pair<String, Boolean>>()
        override fun speak(text: String, urgent: Boolean) {
            spoken.add(text to urgent)
        }
        override fun stop() = Unit
    }

    private lateinit var speech: FakeSpeech
    private lateinit var router: AudioPriorityRouter
    private lateinit var engine: RouteEngine

    private val step1Target = GeoPoint(42.8756, 74.6050)
    private val step2Target = GeoPoint(42.8762, 74.6063)
    private val step3Target = GeoPoint(42.8765, 74.6076)

    private val sampleRoute = NavigationRoute(
        destinationName = "Дубовый парк",
        steps = listOf(
            RouteStep("Идите прямо по проспекту Чуй, 110 метров", 110.0, step1Target),
            RouteStep("Поверните налево к улице Пушкина, 65 метров", 65.0, step2Target),
            RouteStep("Пройдите до входа в Дубовый парк, 30 метров", 30.0, step3Target)
        ),
        totalDistanceMeters = 205.0
    )

    @Before
    fun setUp() {
        speech = FakeSpeech()
        router = AudioPriorityRouter(speechOutput = speech, clock = { 10_000L })
        engine = RouteEngine(audioRouter = router, stepArrivalRadiusMeters = 15.0)
    }

    @Test
    fun haversine_computesZeroForIdenticalPointsAndAccurateBishkekDistance() {
        val alaToo = GeoPoint(42.8756, 74.6037)
        val tsum = GeoPoint(42.8762, 74.6146)

        assertEquals(0.0, Haversine.distanceMeters(alaToo, alaToo), 0.001)

        val distMeters = Haversine.distanceMeters(alaToo, tsum)
        // ~890 meters along Chuy Avenue between Ala-Too Square and TSUM
        assertTrue("Expected ~890m between Ala-Too and TSUM, got $distMeters", distMeters in 850.0..930.0)
    }

    @Test
    fun startRoute_activatesFirstStepAndSpeaksDestinationWithFirstInstruction() {
        engine.startRoute(sampleRoute)

        val state = engine.progress.value
        assertTrue(state.isActive)
        assertFalse(state.hasArrived)
        assertEquals("Дубовый парк", state.destinationName)
        assertEquals(0, state.currentStepIndex)
        assertEquals(3, state.totalSteps)
        assertEquals("Идите прямо по проспекту Чуй, 110 метров", state.currentInstruction)
        assertEquals(
            "Маршрут до Дубовый парк. Идите прямо по проспекту Чуй, 110 метров" to false,
            speech.spoken.single()
        )
    }

    @Test
    fun updateLocation_staysOnCurrentStepWhen15MetersOrFarther_andAdvancesBelow15Meters() {
        engine.startRoute(sampleRoute)
        speech.spoken.clear()

        // ~40 meters west of step1Target -> >= 15 m, does NOT advance
        val farPoint = GeoPoint(42.8756, 74.6045)
        val unchanged = engine.updateLocation(farPoint)
        assertEquals(0, unchanged.currentStepIndex)
        assertTrue(unchanged.distanceToNextMeters >= 15.0)
        assertTrue(speech.spoken.isEmpty())

        // ~8 meters from step1Target -> < 15 m, advances to step index 1 and speaks instruction
        val nearStep1 = GeoPoint(42.87565, 74.60505)
        val advanced = engine.updateLocation(nearStep1)
        assertEquals(1, advanced.currentStepIndex)
        assertFalse(advanced.hasArrived)
        assertEquals("Поверните налево к улице Пушкина, 65 метров", advanced.currentInstruction)
        assertEquals(
            "Поверните налево к улице Пушкина, 65 метров" to false,
            speech.spoken.single()
        )
    }

    @Test
    fun updateLocation_reachingFinalStepMarksArrivedAndDeactivatesRoute() {
        engine.startRoute(sampleRoute)
        engine.updateLocation(step1Target) // -> step 1
        engine.updateLocation(step2Target) // -> step 2 (final)
        speech.spoken.clear()

        val arrived = engine.updateLocation(step3Target)
        assertFalse(arrived.isActive)
        assertTrue(arrived.hasArrived)
        assertEquals(0.0, arrived.distanceToNextMeters, 0.001)
        assertEquals("Вы прибыли: Дубовый парк" to false, speech.spoken.single())
    }

    @Test
    fun advanceStepManually_repeatCurrentInstruction_andStopRouteBehaveDeterministically() {
        engine.startRoute(sampleRoute)
        speech.spoken.clear()

        assertTrue(engine.repeatCurrentInstruction())
        assertEquals("Идите прямо по проспекту Чуй, 110 метров" to false, speech.spoken.last())

        val step2 = engine.advanceStepManually()
        assertEquals(1, step2.currentStepIndex)

        val step3 = engine.advanceStepManually()
        assertEquals(2, step3.currentStepIndex)

        val finish = engine.advanceStepManually()
        assertTrue(finish.hasArrived)
        assertFalse(finish.isActive)
        assertEquals("Вы прибыли: Дубовый парк" to false, speech.spoken.last())

        engine.stopRoute()
        assertFalse(engine.progress.value.isActive)
        assertFalse(engine.progress.value.hasArrived)
        assertFalse(engine.repeatCurrentInstruction())
    }

    @Test
    fun languageSwitchAffectsRepeatWithoutMovingTheRoute() {
        var kyrgyz = true
        val localized = RouteEngine(router, preferKyrgyz = { kyrgyz })
        val first = sampleRoute.steps.first().copy(kyrgyzInstruction = "Түз жүрүңүз")
        localized.startRoute(sampleRoute.copy(steps = listOf(first)))
        assertTrue(speech.spoken.last().first.endsWith("Түз жүрүңүз"))
        assertEquals(first.instruction, localized.progress.value.currentInstruction)
        kyrgyz = false
        localized.repeatCurrentInstruction()
        assertEquals(first.instruction, speech.spoken.last().first)
        assertEquals(0, localized.progress.value.currentStepIndex)
    }
}
