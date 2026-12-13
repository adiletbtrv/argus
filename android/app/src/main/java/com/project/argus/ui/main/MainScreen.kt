package com.project.argus.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.project.argus.domain.navigation.PreviewWalkingRoute
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.model.VisionFrameResult
import com.project.argus.domain.navigation.GeoPoint
import com.project.argus.ui.eyesfree.EyesFreeScreen
import com.project.argus.ui.eyesfree.LocationTracker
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
    onLocationUpdated: (GeoPoint) -> Unit = {},
    onStopRouteClicked: () -> Unit = {},
    onDescribeAheadRequested: () -> Unit = {},
    onOneShotFrameAnalyzed: (VisionFrameResult) -> Unit = {},
    onOneShotCaptureFailed: (String) -> Unit = {},
    onIndoorDemoClicked: () -> Unit = {},
    onToggleMockCane: (Boolean) -> Unit = {},
    onMockDistanceChanged: (Int) -> Unit = {},
    onMockDirectionChanged: (CaneDirection) -> Unit = {},
    previewRoute: PreviewWalkingRoute = PreviewWalkingRoute(null),
    onReadPreview: (String) -> Unit = {},
    onRepeatInstruction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var cameraRequestCompleted by rememberSaveable { mutableStateOf(false) }
    var showManualAddressDialog by rememberSaveable { mutableStateOf(false) }

    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun hasAnyLocationPermission(): Boolean {
        return isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    var hasLocationPermission by remember { mutableStateOf(hasAnyLocationPermission()) }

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

    val cameraSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onPermissionResult(isGranted(Manifest.permission.CAMERA))
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraRequestCompleted = true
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
        hasLocationPermission = (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) ||
            hasAnyLocationPermission()
        if (Manifest.permission.CAMERA in permissions) cameraRequestCompleted = true
        onPermissionResult(cameraGranted)
        onBluetoothPermissionResult(bluetoothGranted)
    }

    LaunchedEffect(Unit) {
        val cameraGranted = isGranted(Manifest.permission.CAMERA)
        val bluetoothGranted = hasBluetoothPermission()
        hasLocationPermission = hasAnyLocationPermission()

        onInitialCheck(cameraGranted)
        onBluetoothPermissionResult(bluetoothGranted)

        val anyMissing = startupPermissions.any { !isGranted(it) }
        if (anyMissing) {
            multiplePermissionLauncher.launch(startupPermissions)
        }
    }

    val cameraNeedsSettings = !uiState.hasCameraPermission && cameraRequestCompleted &&
        activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)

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
            previewRoute = previewRoute,
            onReadPreview = onReadPreview,
            onRepeatInstruction = onRepeatInstruction,
            onDescribeAheadClick = {
                if (isGranted(Manifest.permission.CAMERA)) {
                    if (!uiState.hasCameraPermission) {
                        onInitialCheck(true)
                    }
                    onDescribeAheadRequested()
                } else if (cameraNeedsSettings) {
                    cameraSettingsLauncher.launch(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    )
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onIndoorDemoClick = onIndoorDemoClicked,
            onToggleMockCane = onToggleMockCane,
            onMockDistanceChanged = onMockDistanceChanged,
            onMockDirectionChanged = onMockDirectionChanged,
            cameraNeedsSettings = cameraNeedsSettings,
            showManualAddressDialog = showManualAddressDialog,
            onDismissManualAddressDialog = { showManualAddressDialog = false }
        )

        OnDemandVisionCapture(
            enabled = uiState.hasCameraPermission && uiState.isVisionSnapshotPending,
            onOneShotFrameAnalyzed = onOneShotFrameAnalyzed,
            onCaptureError = onOneShotCaptureFailed
        )

        LocationTracker(
            hasLocationPermission = hasLocationPermission,
            onLocationUpdated = onLocationUpdated
        )
    }
}
