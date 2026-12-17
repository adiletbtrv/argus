package com.project.argus.ui.eyesfree

import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.ui.main.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class SonarDisplayTest {
    private val connected = MainUiState(bluetoothStatus = BluetoothConnectionStatus.CONNECTED)

    @Test
    fun missingPacketAndNoEchoHaveDifferentStates() {
        assertEquals(SonarState.NO_DATA, connected.sonarDisplay().state)
        assertEquals(SonarState.NO_DATA, connected.copy(caneDistanceCm = 0).sonarDisplay().state)
        assertEquals(SonarState.NO_DATA, connected.copy(caneDistanceCm = -2).sonarDisplay().state)
        assertEquals(SonarState.NO_ECHO, connected.copy(caneDistanceCm = -1).sonarDisplay().state)
    }

    @Test
    fun visualP1MatchesAudioP1Bounds() {
        for (distance in listOf(1, 35, 59)) {
            assertEquals(
                SonarDisplay(SonarState.CRITICAL, distance),
                connected.copy(caneDistanceCm = distance).sonarDisplay()
            )
        }
        assertEquals(SonarDisplay(SonarState.MEASURED, 60), connected.copy(caneDistanceCm = 60).sonarDisplay())
    }

    @Test
    fun lossOfBluetoothHidesOldReadingIndependentlyOfIndoorDemo() {
        for (status in listOf(
            BluetoothConnectionStatus.DISCONNECTED,
            BluetoothConnectionStatus.CONNECTING,
            BluetoothConnectionStatus.PERMISSION_REQUIRED,
            BluetoothConnectionStatus.ERROR
        )) {
            val state = MainUiState(caneDistanceCm = 30, bluetoothStatus = status, isIndoorDemoActive = true)
            assertEquals(SonarDisplay(SonarState.NO_DATA), state.sonarDisplay())
            assertEquals(SonarDisplay(SonarState.CRITICAL, 30), state.copy(isMockCaneActive = true).sonarDisplay())
        }
    }

    @Test
    fun exactChecklistThresholds_49_50_59_areCritical_and_60_isMeasured() {
        assertEquals(SonarDisplay(SonarState.CRITICAL, 49), connected.copy(caneDistanceCm = 49).sonarDisplay())
        assertEquals(SonarDisplay(SonarState.CRITICAL, 50), connected.copy(caneDistanceCm = 50).sonarDisplay())
        assertEquals(SonarDisplay(SonarState.CRITICAL, 59), connected.copy(caneDistanceCm = 59).sonarDisplay())
        assertEquals(SonarDisplay(SonarState.MEASURED, 60), connected.copy(caneDistanceCm = 60).sonarDisplay())
    }

    @Test
    fun bluetoothLifecycleTransitions_noData_noEcho_disconnectHidesOldValue_reconnectRestoresReading() {
        val noPacket = MainUiState(bluetoothStatus = BluetoothConnectionStatus.CONNECTED, caneDistanceCm = null)
        assertEquals(SonarDisplay(SonarState.NO_DATA), noPacket.sonarDisplay())

        val noEcho = noPacket.copy(caneDistanceCm = -1)
        assertEquals(SonarDisplay(SonarState.NO_ECHO), noEcho.sonarDisplay())

        val criticalReading = noEcho.copy(caneDistanceCm = 49)
        assertEquals(SonarDisplay(SonarState.CRITICAL, 49), criticalReading.sonarDisplay())

        val disconnectedStale = criticalReading.copy(bluetoothStatus = BluetoothConnectionStatus.DISCONNECTED)
        assertEquals(SonarDisplay(SonarState.NO_DATA), disconnectedStale.sonarDisplay())

        val reconnected = disconnectedStale.copy(
            bluetoothStatus = BluetoothConnectionStatus.CONNECTED,
            caneDistanceCm = 60
        )
        assertEquals(SonarDisplay(SonarState.MEASURED, 60), reconnected.sonarDisplay())
    }
}
