package com.project.argus.domain.bluetooth

import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.model.CaneTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Pure-Kotlin controllable cane telemetry source for emulator testing and indoor live demos.
class MockCaneSource(
    initialDistanceCm: Int = DEFAULT_DISTANCE_CM,
    initialDirection: CaneDirection = CaneDirection.CENTER,
    private val clock: () -> Long = System::currentTimeMillis
) : CaneBluetoothClient {

    private val lock = Any()
    private var currentDistanceCm: Int = normalizeDistance(initialDistanceCm)
    private var currentDirection: CaneDirection = initialDirection

    private val _telemetryFlow = MutableStateFlow<CaneTelemetry?>(null)
    override val telemetryFlow: StateFlow<CaneTelemetry?> = _telemetryFlow.asStateFlow()

    private val _connectionStatus = MutableStateFlow(BluetoothConnectionStatus.DISCONNECTED)
    override val connectionStatus: StateFlow<BluetoothConnectionStatus> = _connectionStatus.asStateFlow()

    override fun connect(targetAddress: String?) {
        synchronized(lock) {
            _connectionStatus.value = BluetoothConnectionStatus.DEMO_MODE
            publishTelemetryLocked()
        }
    }

    override fun disconnect() {
        synchronized(lock) {
            _connectionStatus.value = BluetoothConnectionStatus.DISCONNECTED
        }
    }

    override fun triggerDemoOrReconnect() {
        connect()
    }

    fun setDistanceCm(distanceCm: Int) {
        synchronized(lock) {
            currentDistanceCm = normalizeDistance(distanceCm)
            publishTelemetryLocked()
        }
    }

    fun setDirection(direction: CaneDirection) {
        synchronized(lock) {
            currentDirection = direction
            publishTelemetryLocked()
        }
    }

    fun updateTelemetry(distanceCm: Int, direction: CaneDirection) {
        synchronized(lock) {
            currentDistanceCm = normalizeDistance(distanceCm)
            currentDirection = direction
            publishTelemetryLocked()
        }
    }

    private fun publishTelemetryLocked() {
        _telemetryFlow.value = CaneTelemetry(
            distanceCm = currentDistanceCm,
            direction = currentDirection,
            timestamp = clock()
        )
    }

    companion object {
        const val MIN_DISTANCE_CM = 5
        const val MAX_DISTANCE_CM = 200
        const val FREE_PATH_SENTINEL_CM = -1
        private const val DEFAULT_DISTANCE_CM = 120

        private fun normalizeDistance(distanceCm: Int): Int {
            if (distanceCm == FREE_PATH_SENTINEL_CM) return FREE_PATH_SENTINEL_CM
            return distanceCm.coerceIn(MIN_DISTANCE_CM, MAX_DISTANCE_CM)
        }
    }
}
