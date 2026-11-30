package com.project.argus.domain.bluetooth

import com.project.argus.domain.model.CaneDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class MockCaneSourceTest {

    private var fakeClockMs = 5_000L
    private lateinit var mockSource: MockCaneSource

    @Before
    fun setUp() {
        fakeClockMs = 5_000L
        mockSource = MockCaneSource(clock = { fakeClockMs })
    }

    @Test
    fun connect_switchesStatusToDemoModeAndPublishesTelemetry() {
        assertEquals(BluetoothConnectionStatus.DISCONNECTED, mockSource.connectionStatus.value)

        mockSource.connect()

        assertEquals(BluetoothConnectionStatus.DEMO_MODE, mockSource.connectionStatus.value)
        val telemetry = mockSource.telemetryFlow.value
        assertNotNull(telemetry)
        assertEquals(CaneDirection.CENTER, telemetry!!.direction)
        assertEquals(5_000L, telemetry.timestamp)
    }

    @Test
    fun setDistanceCm_clampsTo5Through200AndAllowsMinusOneFreePath() {
        mockSource.connect()

        mockSource.setDistanceCm(2)
        assertEquals(5, mockSource.telemetryFlow.value!!.distanceCm)

        mockSource.setDistanceCm(350)
        assertEquals(200, mockSource.telemetryFlow.value!!.distanceCm)

        mockSource.setDistanceCm(48)
        assertEquals(48, mockSource.telemetryFlow.value!!.distanceCm)

        mockSource.setDistanceCm(-1)
        assertEquals(-1, mockSource.telemetryFlow.value!!.distanceCm)
    }

    @Test
    fun setDirectionAndUpdateTelemetry_emitUpdatedDirectionAndTimestamp() {
        mockSource.connect()

        fakeClockMs = 6_200L
        mockSource.setDirection(CaneDirection.LEFT)
        assertEquals(CaneDirection.LEFT, mockSource.telemetryFlow.value!!.direction)
        assertEquals(6_200L, mockSource.telemetryFlow.value!!.timestamp)

        fakeClockMs = 7_500L
        mockSource.updateTelemetry(distanceCm = 35, direction = CaneDirection.RIGHT)
        val latest = mockSource.telemetryFlow.value!!
        assertEquals(35, latest.distanceCm)
        assertEquals(CaneDirection.RIGHT, latest.direction)
        assertEquals(7_500L, latest.timestamp)
    }

    @Test
    fun disconnectAndTriggerDemoOrReconnect_transitionStatusCleanly() {
        mockSource.connect()
        assertEquals(BluetoothConnectionStatus.DEMO_MODE, mockSource.connectionStatus.value)

        mockSource.disconnect()
        assertEquals(BluetoothConnectionStatus.DISCONNECTED, mockSource.connectionStatus.value)

        fakeClockMs = 9_000L
        mockSource.triggerDemoOrReconnect()
        assertEquals(BluetoothConnectionStatus.DEMO_MODE, mockSource.connectionStatus.value)
        assertEquals(9_000L, mockSource.telemetryFlow.value!!.timestamp)
    }
}
