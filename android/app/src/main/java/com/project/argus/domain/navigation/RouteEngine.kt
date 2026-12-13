package com.project.argus.domain.navigation

import com.project.argus.domain.audio.AudioPriority
import com.project.argus.domain.audio.AudioPriorityRouter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Manages active turn-by-turn walking route progression and announces instructions at P2 priority.
class RouteEngine(
    private val audioRouter: AudioPriorityRouter,
    private val stepArrivalRadiusMeters: Double = DEFAULT_STEP_ARRIVAL_RADIUS_METERS,
    private val preferKyrgyz: () -> Boolean = { false }
) {
    private val lock = Any()
    private var activeRoute: NavigationRoute? = null

    private val _progress = MutableStateFlow(RouteProgress())
    val progress: StateFlow<RouteProgress> = _progress.asStateFlow()

    fun spokenStep(step: RouteStep): String =
        if (preferKyrgyz()) step.kyrgyzInstruction ?: step.instruction else step.instruction

    fun startRoute(route: NavigationRoute) {
        val prompt: String
        synchronized(lock) {
            if (route.steps.isEmpty()) {
                activeRoute = null
                prompt = "Вы прибыли: ${route.destinationName}"
                _progress.value = RouteProgress(
                    isActive = false,
                    destinationName = route.destinationName,
                    currentInstruction = prompt,
                    kyrgyzInstruction = null,
                    hasArrived = true
                )
            } else {
                val firstStep = route.steps.first()
                activeRoute = route
                prompt = "Маршрут до ${route.destinationName}. ${spokenStep(firstStep)}"
                _progress.value = RouteProgress(
                    isActive = true,
                    destinationName = route.destinationName,
                    currentStepIndex = 0,
                    totalSteps = route.steps.size,
                    currentInstruction = firstStep.instruction,
                    kyrgyzInstruction = firstStep.kyrgyzInstruction,
                    distanceToNextMeters = firstStep.distanceMeters,
                    hasArrived = false
                )
            }
        }
        audioRouter.route(prompt, AudioPriority.P2_NAVIGATION)
    }

    fun updateLocation(currentLocation: GeoPoint): RouteProgress {
        var promptToSpeak: String? = null
        val updatedState: RouteProgress

        synchronized(lock) {
            val route = activeRoute
            val current = _progress.value
            if (!current.isActive || route == null || current.currentStepIndex !in route.steps.indices) {
                return current
            }

            val currentStep = route.steps[current.currentStepIndex]
            val dist = Haversine.distanceMeters(currentLocation, currentStep.targetPoint)

            if (dist < stepArrivalRadiusMeters) {
                val nextIndex = current.currentStepIndex + 1
                if (nextIndex < route.steps.size) {
                    val nextStep = route.steps[nextIndex]
                    val nextDist = Haversine.distanceMeters(currentLocation, nextStep.targetPoint)
                    updatedState = current.copy(
                        currentStepIndex = nextIndex,
                        currentInstruction = nextStep.instruction,
                        kyrgyzInstruction = nextStep.kyrgyzInstruction,
                        distanceToNextMeters = nextDist,
                        hasArrived = false
                    )
                    promptToSpeak = spokenStep(nextStep)
                } else {
                    val arrivedPrompt = "Вы прибыли: ${route.destinationName}"
                    activeRoute = null
                    updatedState = current.copy(
                        isActive = false,
                        currentInstruction = arrivedPrompt,
                        kyrgyzInstruction = null,
                        distanceToNextMeters = 0.0,
                        hasArrived = true
                    )
                    promptToSpeak = arrivedPrompt
                }
            } else {
                updatedState = current.copy(distanceToNextMeters = dist)
            }

            _progress.value = updatedState
        }

        if (promptToSpeak != null) {
            audioRouter.route(promptToSpeak!!, AudioPriority.P2_NAVIGATION)
        }
        return updatedState
    }

    fun advanceStepManually(): RouteProgress {
        var promptToSpeak: String? = null
        val updatedState: RouteProgress

        synchronized(lock) {
            val route = activeRoute
            val current = _progress.value
            if (!current.isActive || route == null || current.currentStepIndex !in route.steps.indices) {
                return current
            }

            val nextIndex = current.currentStepIndex + 1
            if (nextIndex < route.steps.size) {
                val nextStep = route.steps[nextIndex]
                updatedState = current.copy(
                    currentStepIndex = nextIndex,
                    currentInstruction = nextStep.instruction,
                    kyrgyzInstruction = nextStep.kyrgyzInstruction,
                    distanceToNextMeters = nextStep.distanceMeters,
                    hasArrived = false
                )
                promptToSpeak = spokenStep(nextStep)
            } else {
                val arrivedPrompt = "Вы прибыли: ${route.destinationName}"
                activeRoute = null
                updatedState = current.copy(
                    isActive = false,
                    currentInstruction = arrivedPrompt,
                    kyrgyzInstruction = null,
                    distanceToNextMeters = 0.0,
                    hasArrived = true
                )
                promptToSpeak = arrivedPrompt
            }

            _progress.value = updatedState
        }

        if (promptToSpeak != null) {
            audioRouter.route(promptToSpeak!!, AudioPriority.P2_NAVIGATION)
        }
        return updatedState
    }

    fun repeatCurrentInstruction(): Boolean {
        val instruction = synchronized(lock) {
            val current = _progress.value
            if ((!current.isActive && !current.hasArrived) || current.currentInstruction.isBlank()) {
                null
            } else {
                activeRoute?.steps?.getOrNull(current.currentStepIndex)?.let(::spokenStep)
                    ?: current.currentInstruction
            }
        } ?: return false

        return audioRouter.route(instruction, AudioPriority.P2_NAVIGATION)
    }

    fun stopRoute() {
        synchronized(lock) {
            activeRoute = null
            _progress.value = RouteProgress()
        }
    }

    companion object {
        const val DEFAULT_STEP_ARRIVAL_RADIUS_METERS = 15.0
    }
}
