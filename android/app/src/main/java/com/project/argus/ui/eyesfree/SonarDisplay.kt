package com.project.argus.ui.eyesfree

import com.project.argus.domain.audio.AudioPriorityRouter
import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.ui.main.MainUiState

internal enum class SonarState {
    NO_DATA,
    NO_ECHO,
    CRITICAL,
    MEASURED
}

internal data class SonarDisplay(val state: SonarState, val distanceCm: Int? = null)

internal fun MainUiState.sonarDisplay(): SonarDisplay {
    val sourceAvailable = isMockCaneActive ||
        bluetoothStatus == BluetoothConnectionStatus.CONNECTED ||
        bluetoothStatus == BluetoothConnectionStatus.DEMO_MODE
    val distance = caneDistanceCm
    return when {
        !sourceAvailable || distance == null -> SonarDisplay(SonarState.NO_DATA)
        distance == -1 -> SonarDisplay(SonarState.NO_ECHO)
        distance <= 0 -> SonarDisplay(SonarState.NO_DATA)
        distance < AudioPriorityRouter.CRITICAL_SONAR_THRESHOLD_CM -> SonarDisplay(SonarState.CRITICAL, distance)
        else -> SonarDisplay(SonarState.MEASURED, distance)
    }
}
