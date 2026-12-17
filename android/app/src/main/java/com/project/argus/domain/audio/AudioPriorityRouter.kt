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

    fun routeSonarDistance(distanceCm: Int): Boolean = synchronized(lock) {
        if (distanceCm !in 1 until CRITICAL_SONAR_THRESHOLD_CM) {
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
