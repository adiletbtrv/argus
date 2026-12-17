package com.project.argus.domain.audio

import com.project.argus.domain.haptic.HapticCooldownGate
import com.project.argus.domain.haptic.HapticFeedbackService
import com.project.argus.domain.haptic.NoOpHapticFeedbackService
import com.project.argus.domain.tts.SpeechOutput

enum class AudioPriority(val level: Int) {
    P1_CRITICAL(1),
    P2_NAVIGATION(2),
    P3_ON_DEMAND(3)
}

// Thread-safe domain router arbitrating P1 critical alerts, P2 navigation, and P3 on-demand speech.
class AudioPriorityRouter(
    private val speechOutput: SpeechOutput,
    criticalCooldownGate: HapticCooldownGate? = null,
    private val hapticFeedbackService: HapticFeedbackService = NoOpHapticFeedbackService,
    private val p1ProtectionWindowMs: Long = CRITICAL_COOLDOWN_MS,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val criticalCooldownGate: HapticCooldownGate =
        criticalCooldownGate ?: HapticCooldownGate(cooldownMs = CRITICAL_COOLDOWN_MS, clock = clock)

    private val lock = Any()

    private var activePriority: AudioPriority? = null
    private var hasP1Triggered = false
    private var lastP1TimestampMs = 0L

    // Only the latest active turn can resume. Never replay camera frames or route previews.
    private var currentTurn: String? = null
    private var interruptedTurn: String? = null
    private var interruptedAt = 0L
    private var obstruction = false

    fun navigation(text: String): Boolean = synchronized(lock) {
        if (text.isBlank()) return false
        if (obstruction || isP1ProtectedLocked(clock())) {
            interruptedTurn = text
            interruptedAt = clock()
            return false
        }
        interruptedTurn = null
        currentTurn = text
        routeLocked(text, AudioPriority.P2_NAVIGATION)
    }

    // Called after a clear reading. True means a short P1 protection window is still open.
    fun resumePendingTurn(): Boolean = synchronized(lock) {
        val text = interruptedTurn ?: return false
        if (clock() - interruptedAt !in 0L..10_000L) {
            interruptedTurn = null
            return false
        }
        if (obstruction) return false
        if (isP1ProtectedLocked(clock())) return true
        navigation(text)
        false
    }

    fun discardPendingTurn() = synchronized(lock) {
        interruptedTurn = null
        currentTurn = null
    }

    fun cancel(priority: AudioPriority) = synchronized(lock) {
        if (priority == AudioPriority.P2_NAVIGATION) {
            interruptedTurn = null
            currentTurn = null
        }
        if (activePriority == priority) {
            speechOutput.stop()
            activePriority = null
        }
    }

    fun routeSonarDistance(distanceCm: Int): Boolean = synchronized(lock) {
        obstruction = distanceCm in 1 until CRITICAL_SONAR_THRESHOLD_CM
        if (!obstruction) {
            return false
        }
        if (!this.criticalCooldownGate.shouldTrigger()) {
            return false
        }
        val spoken = routeLocked("Стоп, препятствие $distanceCm см", AudioPriority.P1_CRITICAL)
        if (spoken) {
            hapticFeedbackService.vibrateUrgent()
        }
        return spoken
    }

    fun route(text: String, priority: AudioPriority): Boolean = synchronized(lock) {
        routeLocked(text, priority)
    }

    // An explicit replay may repeat the same sample. Never clear an active alert or route.
    fun previewVoice(text: String): Boolean = synchronized(lock) {
        if (text.isBlank() || isP1ProtectedLocked(clock()) || speechOutput.isSpeaking()) return false
        speechOutput.stop() // Reset the idle output's duplicate-phrase cooldown.
        routeLocked(text, AudioPriority.P3_ON_DEMAND)
    }

    fun reset() = synchronized(lock) {
        criticalCooldownGate.reset()
        currentTurn = null
        interruptedTurn = null
        obstruction = false
        activePriority = null
        hasP1Triggered = false
        lastP1TimestampMs = 0L
    }

    private fun routeLocked(text: String, priority: AudioPriority): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false

        val now = clock()
        if (hasP1Triggered && now < lastP1TimestampMs) {
            lastP1TimestampMs = now
        }

        return when (priority) {
            AudioPriority.P1_CRITICAL -> {
                if (activePriority == AudioPriority.P2_NAVIGATION && speechOutput.isSpeaking()) {
                    interruptedTurn = currentTurn
                    interruptedAt = now
                }
                currentTurn = null
                speechOutput.speak(trimmed, urgent = true)
                activePriority = AudioPriority.P1_CRITICAL
                hasP1Triggered = true
                lastP1TimestampMs = now
                true
            }
            AudioPriority.P2_NAVIGATION -> {
                if (isP1ProtectedLocked(now)) {
                    false
                } else {
                    // A new turn supersedes queued speech, including a previous step.
                    speechOutput.stop()
                    speechOutput.speak(trimmed, urgent = false)
                    activePriority = AudioPriority.P2_NAVIGATION
                    true
                }
            }
            AudioPriority.P3_ON_DEMAND -> {
                if (isP1ProtectedLocked(now)) {
                    false
                } else if (speechOutput.isSpeaking() && activePriority != AudioPriority.P3_ON_DEMAND) {
                    false
                } else {
                    speechOutput.stop()
                    speechOutput.speak(trimmed, urgent = false)
                    activePriority = AudioPriority.P3_ON_DEMAND
                    true
                }
            }
        }
    }

    private fun isP1ProtectedLocked(now: Long): Boolean {
        val withinWindow = hasP1Triggered && (now - lastP1TimestampMs < p1ProtectionWindowMs)
        val speakingP1 = speechOutput.isSpeaking() && activePriority == AudioPriority.P1_CRITICAL
        return withinWindow || speakingP1
    }

    companion object {
        const val CRITICAL_SONAR_THRESHOLD_CM = 60
        const val CRITICAL_COOLDOWN_MS = 1500L
    }
}
