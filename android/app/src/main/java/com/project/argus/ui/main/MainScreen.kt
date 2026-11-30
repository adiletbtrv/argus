package com.project.argus.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.model.VisionFrameResult
import com.project.argus.ui.eyesfree.EyesFreeScreen
import com.project.argus.ui.eyesfree.OnDemandVisionCapture
import com.project.argus.ui.eyesfree.rememberVoiceRouteController

// Screen-level host requesting runtime permissions non-blockingly and presenting EyesFreeScreen.
@Composable
fun MainScreen(
    uiState: MainUiState,
    onPermissionResult: (Boolean) -> Unit,
    onBluetoothPermissionResult: (Boolean) -> Unit,
    onInitialCheck: (Boolean) -> Unit,
    onVoiceListeningChanged: (Boolean) -> Unit = {},
    onVoiceDestinationRecognized: (String) -> Unit = {},
    onStopRouteClicked: () -> Unit = {},
    onDescribeAheadRequested: () -> Unit = {},
    onOneShotFrameAnalyzed: (VisionFrameResult) -> Unit = {},
    onOneShotCaptureFailed: (String) -> Unit = {},
    onIndoorDemoClicked: () -> Unit = {},
    onToggleMockCane: (Boolean) -> Unit = {},
    onMockDistanceChanged: (Int) -> Unit = {},
    onMockDirectionChanged: (CaneDirection) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showManualAddressDialog by rememberSaveable { mutableStateOf(false) }

    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isGranted(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            true
        }
    }

    val startupPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }.toTypedArray()
    }

    val voiceController = rememberVoiceRouteController(
        onListeningChanged = onVoiceListeningChanged,
        onDestinationRecognized = onVoiceDestinationRecognized,
        onUnavailable = { showManualAddressDialog = true }
    )

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening()
        } else {
            showManualAddressDialog = true
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPermissionResult(granted)
        if (granted) {
            onDescribeAheadRequested()
        }
    }

    val multiplePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] ?: isGranted(Manifest.permission.CAMERA)
        val bluetoothGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions[Manifest.permission.BLUETOOTH_CONNECT] ?: hasBluetoothPermission()
        } else {
            true
        }
        onPermissionResult(cameraGranted)
        onBluetoothPermissionResult(bluetoothGranted)
    }

    LaunchedEffect(Unit) {
        val cameraGranted = isGranted(Manifest.permission.CAMERA)
        val bluetoothGranted = hasBluetoothPermission()

        onInitialCheck(cameraGranted)
        onBluetoothPermissionResult(bluetoothGranted)

        val anyMissing = startupPermissions.any { !isGranted(it) }
        if (anyMissing) {
            multiplePermissionLauncher.launch(startupPermissions)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        EyesFreeScreen(
            uiState = uiState,
            onVoiceRouteClick = {
                if (isGranted(Manifest.permission.RECORD_AUDIO)) {
                    voiceController.startListening()
                } else {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onManualDestinationSubmit = onVoiceDestinationRecognized,
            onStopRouteClick = onStopRouteClicked,
            onDescribeAheadClick = {
                if (isGranted(Manifest.permission.CAMERA)) {
                    if (!uiState.hasCameraPermission) {
                        onInitialCheck(true)
                    }
                    onDescribeAheadRequested()
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onIndoorDemoClick = onIndoorDemoClicked,
            onToggleMockCane = onToggleMockCane,
            onMockDistanceChanged = onMockDistanceChanged,
            onMockDirectionChanged = onMockDirectionChanged,
            showManualAddressDialog = showManualAddressDialog,
            onDismissManualAddressDialog = { showManualAddressDialog = false }
        )

        OnDemandVisionCapture(
            enabled = uiState.hasCameraPermission && uiState.isVisionSnapshotPending,
            onOneShotFrameAnalyzed = onOneShotFrameAnalyzed,
            onCaptureError = onOneShotCaptureFailed
        )
    }
}
