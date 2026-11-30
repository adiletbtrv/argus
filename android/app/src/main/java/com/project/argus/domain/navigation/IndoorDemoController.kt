package com.project.argus.domain.navigation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// Drives a realistic Bishkek walking route indoors via P2 navigation without blocking P1 sonar alerts.
class IndoorDemoController(
    private val routeEngine: RouteEngine,
    private val demoRoute: NavigationRoute = DEFAULT_BISHKEK_ROUTE
) {
    private val lock = Any()
    private var autoAdvanceJob: Job? = null

    private val _isDemoRunning = MutableStateFlow(false)
    val isDemoRunning: StateFlow<Boolean> = _isDemoRunning.asStateFlow()

    fun startDemo() {
        synchronized(lock) {
            autoAdvanceJob?.cancel()
            autoAdvanceJob = null
            _isDemoRunning.value = true
        }
        routeEngine.startRoute(demoRoute)
    }

    fun nextStep() {
        if (!_isDemoRunning.value) return
        val updated = routeEngine.advanceStepManually()
        if (updated.hasArrived || !updated.isActive) {
            synchronized(lock) {
                autoAdvanceJob?.cancel()
                autoAdvanceJob = null
                _isDemoRunning.value = false
            }
        }
    }

    fun startAutoAdvance(scope: CoroutineScope, intervalMs: Long = DEFAULT_AUTO_ADVANCE_MS) {
        if (!_isDemoRunning.value) {
            startDemo()
        }
        val safeIntervalMs = intervalMs.coerceAtLeast(MIN_INTERVAL_MS)
        synchronized(lock) {
            autoAdvanceJob?.cancel()
            autoAdvanceJob = scope.launch {
                while (isActive && _isDemoRunning.value) {
                    delay(safeIntervalMs)
                    if (!_isDemoRunning.value) break
                    nextStep()
                }
            }
        }
    }

    fun stopDemo() {
        synchronized(lock) {
            autoAdvanceJob?.cancel()
            autoAdvanceJob = null
            _isDemoRunning.value = false
        }
        routeEngine.stopRoute()
    }

    companion object {
        const val DEFAULT_AUTO_ADVANCE_MS = 5_000L
        private const val MIN_INTERVAL_MS = 100L

        // Realistic 5-step pedestrian route from Ala-Too Square along Chuy Avenue to Oak Park in Bishkek.
        val DEFAULT_BISHKEK_ROUTE = NavigationRoute(
            destinationName = "Дубовый парк",
            steps = listOf(
                RouteStep(
                    instruction = "Идите прямо на восток вдоль проспекта Чуй от площади Ала-Тоо, 110 метров",
                    distanceMeters = 110.0,
                    targetPoint = GeoPoint(latitude = 42.8756, longitude = 74.6050)
                ),
                RouteStep(
                    instruction = "Продолжайте движение прямо мимо Исторического музея, 95 метров",
                    distanceMeters = 95.0,
                    targetPoint = GeoPoint(latitude = 42.8757, longitude = 74.6062)
                ),
                RouteStep(
                    instruction = "На регулируемом переходе поверните налево к улице Пушкина, 65 метров",
                    distanceMeters = 65.0,
                    targetPoint = GeoPoint(latitude = 42.8762, longitude = 74.6063)
                ),
                RouteStep(
                    instruction = "Поверните направо на аллею Дубового парка, 80 метров",
                    distanceMeters = 80.0,
                    targetPoint = GeoPoint(latitude = 42.8763, longitude = 74.6073)
                ),
                RouteStep(
                    instruction = "Пройдите прямо до главного входа в Дубовый парк, 30 метров",
                    distanceMeters = 30.0,
                    targetPoint = GeoPoint(latitude = 42.8765, longitude = 74.6076)
                )
            ),
            totalDistanceMeters = 380.0
        )
    }
}
