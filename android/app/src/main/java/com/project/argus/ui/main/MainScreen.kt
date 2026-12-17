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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.project.argus.domain.navigation.PreviewWalkingRoute
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.model.VisionFrameResult
import com.project.argus.domain.navigation.GeoPoint
import com.project.argus.ui.eyesfree.EyesFreeScreen
import com.project.argus.ui.eyesfree.LocationTracker
import com.project.argus.ui.eyesfree.SceneDialog
import com.project.argus.ui.eyesfree.VoiceDestinationReview
import com.project.argus.ui.eyesfree.VoiceRouteError
import com.project.argus.ui.eyesfree.rememberVoiceRouteController

// Screen-level host requesting runtime permissions non-blockingly and presenting EyesFreeScreen.
@Composable
fun MainScreen(
    uiState: MainUiState,
    onPermissionResult: (Boolean) -> Unit,
    onBluetoothPermissionResult: (Boolean) -> Unit,
    onCloseScene: () -> Unit,
    onRepeatScene: () -> Unit,
    onRestartDemo: () -> Unit,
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
    onReadPreview: (com.project.argus.domain.navigation.RouteStep) -> Unit = {},
    onRepeatInstruction: () -> Unit = {},
    speechLanguageControl: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var cameraRequestCompleted by rememberSaveable { mutableStateOf(false) }
    val appLanguage = LocalConfiguration.current.locales[0].language
    var voiceCandidates by rememberSaveable(appLanguage) { mutableStateOf<ArrayList<String>?>(null) }
    var voiceError by rememberSaveable(appLanguage) { mutableStateOf<VoiceRouteError?>(null) }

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
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }.toTypedArray()
    }

    val voiceController = rememberVoiceRouteController(
        appLanguage = appLanguage,
        onListeningChanged = onVoiceListeningChanged,
        onDestinationRecognized = { voiceCandidates = ArrayList(it) },
        onError = { voiceError = it }
    )

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        voiceController.destroy()
        onCloseScene()
    }

    fun dismissVoiceReview() {
        voiceCandidates = null
        voiceError = null
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening()
        } else {
            voiceError = VoiceRouteError.MICROPHONE_PERMISSION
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
        val bluetoothGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions[Manifest.permission.BLUETOOTH_CONNECT] ?: hasBluetoothPermission()
        } else {
            true
        }
        hasLocationPermission = (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) ||
            hasAnyLocationPermission()
        onBluetoothPermissionResult(bluetoothGranted)
    }

    LaunchedEffect(Unit) {
        val cameraGranted = isGranted(Manifest.permission.CAMERA)
        val bluetoothGranted = hasBluetoothPermission()
        hasLocationPermission = hasAnyLocationPermission()

        onInitialCheck(cameraGranted)
        onBluetoothPermissionResult(bluetoothGranted)


    }

    val cameraNeedsSettings = !uiState.hasCameraPermission && cameraRequestCompleted &&
        activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)

    Box(modifier = modifier.fillMaxSize()) {
        EyesFreeScreen(
            uiState = uiState,
            onRestartDemo = {
                voiceController.destroy()
                onRestartDemo()
            },
            onLive = {
                onToggleMockCane(false)
                if (!hasBluetoothPermission() || !hasAnyLocationPermission()) {
                    multiplePermissionLauncher.launch(startupPermissions)
                } else onBluetoothPermissionResult(true)
            },
            cameraRefused = cameraRequestCompleted && !uiState.hasCameraPermission,
            onVoiceRouteClick = {
                if (uiState.isListeningVoice) voiceController.destroy()
                else if (isGranted(Manifest.permission.RECORD_AUDIO)) {
                    voiceController.startListening()
                } else {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onManualDestinationSubmit = {
                voiceController.destroy()
                onVoiceDestinationRecognized(it)
            },
            onStopRouteClick = onStopRouteClicked,
            previewRoute = previewRoute,
            speechLanguageControl = speechLanguageControl,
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
            cameraNeedsSettings = cameraNeedsSettings
        )

        if (voiceCandidates != null || voiceError != null) {
            VoiceDestinationReview(
                candidates = voiceCandidates.orEmpty(),
                error = voiceError,
                onConfirm = { destination ->
                    dismissVoiceReview()
                    onVoiceDestinationRecognized(destination)
                },
                onDismiss = ::dismissVoiceReview
            )
        }

        if (uiState.isSceneOpen && uiState.hasCameraPermission) {
            SceneDialog(uiState, onOneShotFrameAnalyzed, onOneShotCaptureFailed,
                onDescribeAheadRequested, onRepeatScene, onCloseScene)
        }

        LocationTracker(
            hasLocationPermission = hasLocationPermission,
            onLocationUpdated = onLocationUpdated
        )
    }
}
