package com.project.argus.ui.main

import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.model.SpatialHazard
import com.project.argus.domain.model.VisionFrameResult
import com.project.argus.domain.navigation.RouteProgress

// Immutable UI state model for the Main and EyesFree screens following Unidirectional Data Flow.
data class MainUiState(
    val hasCameraPermission: Boolean = false,
    val latestFrameResult: VisionFrameResult? = null,
    val validatedHazards: List<SpatialHazard> = emptyList(),
    val isScanning: Boolean = false,
    val caneDistanceCm: Int? = null,
    val caneDirection: CaneDirection = CaneDirection.CENTER,
    val bluetoothStatus: BluetoothConnectionStatus = BluetoothConnectionStatus.DISCONNECTED,
    val routeProgress: RouteProgress = RouteProgress(),
    val isIndoorDemoActive: Boolean = false,
    val isMockCaneActive: Boolean = false,
    val mockDistanceCm: Int = 120,
    val mockDirection: CaneDirection = CaneDirection.CENTER,
    val isListeningVoice: Boolean = false,
    val isSceneOpen: Boolean = false,
    val isVisionSnapshotPending: Boolean = false,
    val lastSceneDescription: String = "",
    val statusBanner: String = ""
)
