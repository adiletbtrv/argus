package com.project.argus.ui.eyesfree

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.argus.R
import com.project.argus.data.tts.KyrgyzSpeechText
import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.domain.navigation.PreviewWalkingRoute
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.navigation.RouteProgress
import com.project.argus.domain.navigation.RouteStep
import com.project.argus.ui.main.MainUiState
import com.project.argus.ui.theme.ArgusTheme
import com.project.argus.ui.theme.RouteActionContainer
import com.project.argus.ui.theme.TelemetryReading

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EyesFreeScreen(
    uiState: MainUiState,
    onVoiceRouteClick: () -> Unit,
    onManualDestinationSubmit: (String) -> Unit,
    onStopRouteClick: () -> Unit,
    onDescribeAheadClick: () -> Unit,
    onIndoorDemoClick: () -> Unit,
    onToggleMockCane: (Boolean) -> Unit,
    onMockDistanceChanged: (Int) -> Unit,
    onMockDirectionChanged: (CaneDirection) -> Unit,
    showManualAddressDialog: Boolean = false,
    onDismissManualAddressDialog: () -> Unit = {},
    cameraNeedsSettings: Boolean = false,
    cameraRefused: Boolean = false,
    onRestartDemo: () -> Unit = {},
    onLive: () -> Unit = {},
    previewRoute: PreviewWalkingRoute = PreviewWalkingRoute(null),
    onReadPreview: (RouteStep) -> Unit = {},
    onRepeatInstruction: () -> Unit = {},
    speechLanguageControl: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMockSheet by rememberSaveable { mutableStateOf(false) }
    var showTypedAddress by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val progress = uiState.routeProgress
    val listening = uiState.isListeningVoice
    var showPreview by rememberSaveable { mutableStateOf(false) }
    if (showPreview) {
        RoutePreviewDialog(previewRoute, onReadPreview, !progress.isActive) { showPreview = false }
    }

    val indoorDemoAction = stringResource(
        if (uiState.isIndoorDemoActive) R.string.ef_demo_next else R.string.ef_demo_route
    )

    val kyrgyz = isKyrgyzUi()
    val instruction = if (kyrgyz) {
        progress.kyrgyzInstruction ?: KyrgyzSpeechText.render(progress.currentInstruction)
    } else {
        localizedEyesFreeMessage(progress.currentInstruction)
    }
    val routeDetail = when {
        listening -> stringResource(R.string.ef_voice_listening)
        progress.isActive || progress.hasArrived -> instruction
        uiState.statusBanner.isNotBlank() -> localizedEyesFreeMessage(uiState.statusBanner)
        else -> stringResource(R.string.ef_voice_prompt)
    }
    val routeStatus = if (progress.isActive && !listening) {
        val source = stringResource(if (uiState.isIndoorDemoActive) R.string.ef_demo else R.string.ef_route)
        stringResource(R.string.ef_route_progress, source, progress.currentStepIndex + 1, progress.totalSteps)
    } else {
        null
    }
    val visionDetail = when {
        !uiState.hasCameraPermission && cameraNeedsSettings -> stringResource(R.string.ef_camera_settings)
        cameraRefused -> stringResource(R.string.scan_refused)
        !uiState.hasCameraPermission -> stringResource(R.string.ef_camera_permission)
        uiState.isVisionSnapshotPending -> stringResource(R.string.ef_camera_pending)
        uiState.lastSceneDescription.isNotBlank() -> localizedEyesFreeMessage(uiState.lastSceneDescription)
        else -> stringResource(R.string.ef_camera_intro)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val fontScale = LocalDensity.current.fontScale
        val layout = resolveEyesFreeLayout(
            maxWidthDp = maxWidth.value.toInt(),
            maxHeightDp = maxHeight.value.toInt(),
            fontScale = fontScale
        )
        val actionHeight = layout.actionMinHeightDp.coerceAtMost(132).dp

        @Composable
        fun ModeControls() {
            ActionPair(layout.stackSecondaryControls) { live, demo ->
                OutlinedButton(onClick = onLive, modifier = live, shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(8.dp)) {
                    Text(stringResource(R.string.demo_live))
                }
                FilledTonalButton(onClick = onRestartDemo, modifier = demo, shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(8.dp)) {
                    Text(stringResource(if (uiState.isMockCaneActive) R.string.demo_reset else R.string.demo_start))
                }
            }
            if (uiState.isMockCaneActive) {
                SimulationPresets(uiState.caneDistanceCm, onMockDistanceChanged)
            }
        }

        @Composable
        fun VoiceRouteAction(actionModifier: Modifier = Modifier) {
            EyesFreeAction(
                title = stringResource(if (listening) R.string.voice_stop else R.string.ef_voice_route),
                detail = routeDetail,
                status = routeStatus,
                icon = R.drawable.ic_eyes_free_mic,
                minHeight = actionHeight,
                container = if (listening) colors.tertiaryContainer else RouteActionContainer,
                foreground = if (listening) colors.onTertiaryContainer else Color.White,
                iconTint = if (listening) colors.onTertiaryContainer else Color.White,
                outline = if (listening) colors.tertiary else RouteActionContainer,
                enabled = true,
                announceChanges = listening,
                onClick = onVoiceRouteClick,
                modifier = actionModifier
            )
        }

        @Composable
        fun DescribeSceneAction(actionModifier: Modifier = Modifier) {
            EyesFreeAction(
                title = stringResource(R.string.ef_describe_scene),
                detail = visionDetail,
                icon = R.drawable.ic_eyes_free_camera,
                minHeight = actionHeight,
                container = colors.surfaceContainerHigh,
                foreground = colors.onSurface,
                iconTint = colors.secondary,
                outline = colors.outline,
                enabled = !uiState.isVisionSnapshotPending,
                busyDescription = if (uiState.isVisionSnapshotPending) stringResource(R.string.ef_camera_busy) else null,
                onClick = onDescribeAheadClick,
                modifier = actionModifier
            )
        }

        when (layout.mode) {
            EyesFreeLayoutMode.LANDSCAPE_TWO_PANE -> {
                Row(
                    modifier = Modifier
                        .widthIn(max = layout.maxContentWidthDp.dp)
                        .fillMaxSize()
                        .padding(horizontal = layout.horizontalPaddingDp.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EyesFreeHeader(speechLanguageControl)
                        CaneTelemetryPanel(uiState = uiState, stackMeta = layout.stackTelemetryMeta)
                        ModeControls()
                        RouteControls(
                            active = progress.isActive,
                            stacked = layout.stackSecondaryControls,
                            onStop = onStopRouteClick,
                            onRepeat = onRepeatInstruction,
                            onShowPreview = { showPreview = true },
                            onTypeAddress = { showTypedAddress = true }
                        )
                        SecondaryControls(
                            stacked = layout.stackSecondaryControls,
                            indoorDemoAction = indoorDemoAction,
                            isMockCaneActive = uiState.isMockCaneActive,
                            onIndoorDemoClick = onIndoorDemoClick,
                            onOpenMockSheet = { showMockSheet = true }
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoiceRouteAction()
                        DescribeSceneAction()
                    }
                }
            }

            EyesFreeLayoutMode.TABLET_WIDE -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = layout.maxContentWidthDp.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = layout.horizontalPaddingDp.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    EyesFreeHeader(speechLanguageControl)
                    CaneTelemetryPanel(uiState = uiState, stackMeta = layout.stackTelemetryMeta)
                    ModeControls()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        VoiceRouteAction(actionModifier = Modifier.weight(1f).fillMaxHeight())
                        DescribeSceneAction(actionModifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    RouteControls(
                        active = progress.isActive,
                        stacked = layout.stackSecondaryControls,
                        onStop = onStopRouteClick,
                        onRepeat = onRepeatInstruction,
                        onShowPreview = { showPreview = true },
                        onTypeAddress = { showTypedAddress = true }
                    )
                    SecondaryControls(
                        stacked = layout.stackSecondaryControls,
                        indoorDemoAction = indoorDemoAction,
                        isMockCaneActive = uiState.isMockCaneActive,
                        onIndoorDemoClick = onIndoorDemoClick,
                        onOpenMockSheet = { showMockSheet = true }
                    )
                }
            }

            EyesFreeLayoutMode.COMPACT_PORTRAIT,
            EyesFreeLayoutMode.STANDARD_PORTRAIT -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = layout.maxContentWidthDp.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = layout.horizontalPaddingDp.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EyesFreeHeader(speechLanguageControl)
                    CaneTelemetryPanel(uiState = uiState, stackMeta = layout.stackTelemetryMeta)
                    ModeControls()
                    VoiceRouteAction()
                    if (!progress.isActive) DescribeSceneAction()
                    RouteControls(
                        active = progress.isActive,
                        stacked = layout.stackSecondaryControls,
                        onStop = onStopRouteClick,
                        onRepeat = onRepeatInstruction,
                        onShowPreview = { showPreview = true },
                        onTypeAddress = { showTypedAddress = true }
                    )
                    if (progress.isActive) DescribeSceneAction()
                    SecondaryControls(
                        stacked = layout.stackSecondaryControls,
                        indoorDemoAction = indoorDemoAction,
                        isMockCaneActive = uiState.isMockCaneActive,
                        onIndoorDemoClick = onIndoorDemoClick,
                        onOpenMockSheet = { showMockSheet = true }
                    )
                }
            }
        }
    }

    if (showMockSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMockSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            MockCaneDebugPanel(
                isMockCaneActive = uiState.isMockCaneActive,
                mockDistanceCm = uiState.mockDistanceCm,
                mockDirection = uiState.mockDirection,
                onToggleMockCane = onToggleMockCane,
                onDistanceChanged = onMockDistanceChanged,
                onDirectionChanged = onMockDirectionChanged,
                onNextDemoStepClicked = onIndoorDemoClick,
                demoActionLabel = indoorDemoAction
            )
        }
    }

    if (showTypedAddress || showManualAddressDialog) {
        val closeAddress = {
            showTypedAddress = false
            onDismissManualAddressDialog()
        }
        ManualDestinationDialog(
            voiceUnavailable = showManualAddressDialog && !showTypedAddress,
            onSubmit = { typed ->
                closeAddress()
                onManualDestinationSubmit(typed)
            },
            onStartBishkekDemo = {
                closeAddress()
                onIndoorDemoClick()
            },
            demoActionLabel = indoorDemoAction,
            onDismiss = closeAddress
        )
    }
}

@Composable
private fun EyesFreeHeader(speechLanguageControl: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val showMark = maxWidth >= 144.dp && LocalDensity.current.fontScale < 1.5f
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showMark) {
                    Image(
                        painter = painterResource(R.drawable.argus_mark),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp)
                            .background(Color(0xFFEFF8FF), MaterialTheme.shapes.small)
                            .padding(6.dp)
                    )
                }
                Text(
                    "Argus",
                    modifier = Modifier.semantics { heading() },
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }
        speechLanguageControl()
    }
}

@Composable
private fun RouteControls(
    active: Boolean,
    stacked: Boolean,
    onStop: () -> Unit,
    onRepeat: () -> Unit,
    onShowPreview: () -> Unit,
    onTypeAddress: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ActionPair(stacked) { first, second ->
        if (active) {
            OutlinedButton(
                onClick = onRepeat,
                modifier = first,
                shape = MaterialTheme.shapes.small
            ) {
                Text(stringResource(R.string.ef_repeat_step))
            }
            Button(
                onClick = onStop,
                modifier = second,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer
                )
            ) {
                Text(stringResource(R.string.ef_stop_route))
            }
        } else {
            OutlinedButton(onClick = onTypeAddress, modifier = first, shape = MaterialTheme.shapes.small) {
                Text(stringResource(R.string.ef_manual_address))
            }
            OutlinedButton(onClick = onShowPreview, modifier = second, shape = MaterialTheme.shapes.small) {
                Text(stringResource(R.string.ef_preview_route))
            }
        }
    }
}

@Composable
private fun ActionPair(
    stacked: Boolean,
    content: @Composable (Modifier, Modifier) -> Unit
) {
    val touchTarget = Modifier.heightIn(min = 48.dp)
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content(touchTarget.fillMaxWidth(), touchTarget.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            content(touchTarget.weight(1f), touchTarget.weight(1f))
        }
    }
}

@Composable
private fun SecondaryControls(
    stacked: Boolean,
    indoorDemoAction: String,
    isMockCaneActive: Boolean,
    onIndoorDemoClick: () -> Unit,
    onOpenMockSheet: () -> Unit
) {
    val mockState = stringResource(if (isMockCaneActive) R.string.ef_enabled else R.string.ef_disabled)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(R.string.ef_demo_and_sim),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 4.dp).semantics { heading() }
        )
        ActionPair(stacked) { first, second ->
            FilledTonalButton(
                onClick = onIndoorDemoClick,
                modifier = first,
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(indoorDemoAction)
            }
            TextButton(
                onClick = onOpenMockSheet,
                modifier = second.semantics {
                    stateDescription = mockState
                },
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(stringResource(R.string.ef_virtual_cane))
            }
        }
    }
}

@Composable
private fun SimulationPresets(distance: Int?, onSet: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.demo_label),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(stringResource(if ((distance ?: 0) in 1..50) R.string.motor_on else R.string.motor_off),
            style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (cm in listOf(70, 55, 45)) {
                val selected = cm == distance
                val label = stringResource(R.string.ef_centimeters_spoken, cm)
                FilledTonalButton(
                    onClick = { onSet(cm) },
                    colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).semantics {
                        contentDescription = label
                        this.selected = selected
                    },
                    contentPadding = PaddingValues(4.dp),
                    shape = MaterialTheme.shapes.medium
                ) { Text(stringResource(R.string.ef_centimeters, cm)) }
            }
        }
    }
}

@Composable
private fun CaneTelemetryPanel(
    uiState: MainUiState,
    stackMeta: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val sonar = uiState.sonarDisplay()
    val critical = sonar.state == SonarState.CRITICAL
    val sonarLabel = stringResource(if (critical) R.string.ef_obstacle else R.string.ef_sonar)
    val reading = when (sonar.state) {
        SonarState.NO_DATA -> stringResource(R.string.ef_no_data)
        SonarState.NO_ECHO -> stringResource(R.string.ef_no_echo)
        SonarState.CRITICAL, SonarState.MEASURED ->
            stringResource(R.string.ef_centimeters, requireNotNull(sonar.distanceCm))
    }
    val spokenReading = sonar.distanceCm?.let { stringResource(R.string.ef_centimeters_spoken, it) } ?: reading
    val connection = when {
        uiState.isMockCaneActive -> stringResource(R.string.ef_virtual_cane)
        else -> when (uiState.bluetoothStatus) {
            BluetoothConnectionStatus.DISCONNECTED -> stringResource(R.string.ef_bluetooth_disconnected)
            BluetoothConnectionStatus.CONNECTING -> stringResource(R.string.ef_bluetooth_connecting)
            BluetoothConnectionStatus.CONNECTED -> stringResource(R.string.ef_bluetooth_connected)
            BluetoothConnectionStatus.DEMO_MODE -> stringResource(R.string.ef_bluetooth_demo)
            BluetoothConnectionStatus.PERMISSION_REQUIRED -> stringResource(R.string.ef_bluetooth_permission)
            BluetoothConnectionStatus.ERROR -> stringResource(R.string.ef_bluetooth_error)
        }
    }
    val direction = when (uiState.caneDirection) {
        CaneDirection.LEFT -> stringResource(R.string.ef_left)
        CaneDirection.CENTER -> stringResource(R.string.ef_straight)
        CaneDirection.RIGHT -> stringResource(R.string.ef_right)
    }
    val tilt = if (sonar.state == SonarState.NO_DATA) stringResource(R.string.ef_no_data) else direction
    val readingColor = if (critical) colors.onErrorContainer else colors.onSurface
    val contextColor = if (critical) colors.onErrorContainer else colors.onSurfaceVariant
    val iconColor = if (critical) colors.onErrorContainer else colors.secondary
    val connectionColor = when {
        critical -> colors.onErrorContainer
        uiState.isMockCaneActive || uiState.bluetoothStatus == BluetoothConnectionStatus.DEMO_MODE -> colors.tertiary
        uiState.bluetoothStatus == BluetoothConnectionStatus.CONNECTED -> colors.secondary
        else -> contextColor
    }
    val readingIcon = if (critical) R.drawable.ic_eyes_free_warning else R.drawable.ic_eyes_free_sonar

    Surface(
        modifier = Modifier.fillMaxWidth().semantics { isTraversalGroup = true },
        color = if (critical) colors.errorContainer else colors.surface,
        contentColor = readingColor,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            if (critical) 2.dp else 1.dp,
            if (critical) colors.error else colors.outlineVariant
        )
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics {
                    contentDescription = "$sonarLabel. $spokenReading"
                },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(readingIcon),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(28.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        sonarLabel,
                        style = type.titleMedium,
                        color = if (critical) readingColor else contextColor
                    )
                    Text(reading, style = if (sonar.distanceCm != null) TelemetryReading else type.titleLarge)
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = if (critical) colors.onErrorContainer.copy(alpha = 0.35f) else colors.outlineVariant
            )
            if (stackMeta) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CaneConnection(connection, contextColor, connectionColor)
                    Text(stringResource(R.string.ef_tilt_value, tilt), style = type.bodyMedium, color = contextColor)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CaneConnection(connection, contextColor, connectionColor, Modifier.weight(1f))
                    Text(
                        stringResource(R.string.ef_tilt_value, tilt),
                        style = type.bodyMedium,
                        color = contextColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CaneConnection(label: String, foreground: Color, dot: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(6.dp).background(dot, CircleShape))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = foreground,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

@Composable
private fun EyesFreeAction(
    title: String,
    detail: String,
    @DrawableRes icon: Int,
    minHeight: Dp,
    container: Color,
    foreground: Color,
    iconTint: Color,
    outline: Color,
    onClick: () -> Unit,
    enabled: Boolean,
    status: String? = null,
    announceChanges: Boolean = false,
    busyDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val type = MaterialTheme.typography
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = minHeight)
            .onFocusChanged { focused = it.isFocused }
            .semantics {
                role = Role.Button
                if (announceChanges) liveRegion = LiveRegionMode.Polite
                if (busyDescription != null) stateDescription = busyDescription
            },
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = foreground,
        border = if (focused) BorderStroke(3.dp, foreground) else BorderStroke(1.dp, outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(50.dp).background(
                    color = iconTint.copy(alpha = 0.15f),
                    shape = MaterialTheme.shapes.medium
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = type.titleLarge)
                if (status != null) Text(status, style = type.labelLarge)
                Text(detail, style = type.bodyLarge)
            }
        }
    }
}

@Composable
private fun ManualDestinationDialog(
    voiceUnavailable: Boolean,
    onSubmit: (String) -> Unit,
    onStartBishkekDemo: () -> Unit,
    demoActionLabel: String,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ef_destination)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (voiceUnavailable) stringResource(R.string.ef_voice_unavailable)
                    else stringResource(R.string.ef_manual_address_help)
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.ef_address)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = onStartBishkekDemo,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(demoActionLabel)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(query.trim()) },
                enabled = query.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.ef_build_route))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ef_cancel))
            }
        }
    )
}

@Preview(name = "Телеметрия", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun EyesFreeScreenIdlePreview() = EyesFreePreview(
    MainUiState(hasCameraPermission = true, caneDistanceCm = 120, bluetoothStatus = BluetoothConnectionStatus.CONNECTED)
)

@Preview(
    name = "P1 и маршрут, крупный шрифт",
    showBackground = true,
    widthDp = 360,
    heightDp = 800,
    fontScale = 1.6f,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun EyesFreeScreenCriticalAndRoutePreview() = EyesFreePreview(
    MainUiState(
        hasCameraPermission = true,
        caneDistanceCm = 38,
        caneDirection = CaneDirection.LEFT,
        isMockCaneActive = true,
        isIndoorDemoActive = true,
        routeProgress = RouteProgress(
            isActive = true,
            currentStepIndex = 1,
            totalSteps = 5,
            currentInstruction = "Поверните направо на аллею Дубового парка, 80 метров"
        )
    )
)

@Preview(name = "Нет связи, голосовой ввод", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun EyesFreeScreenListeningPreview() = EyesFreePreview(MainUiState(isListeningVoice = true))

@Preview(name = "Нет эха, ручной ввод", showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun EyesFreeScreenManualPreview() = EyesFreePreview(
    MainUiState(caneDistanceCm = -1, bluetoothStatus = BluetoothConnectionStatus.CONNECTED),
    showManualAddressDialog = true
)

@Preview(name = "Compact (320x568)", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun EyesFreeScreenCompactPreview() = EyesFreePreview(
    MainUiState(
        hasCameraPermission = true,
        caneDistanceCm = 49,
        caneDirection = CaneDirection.LEFT,
        bluetoothStatus = BluetoothConnectionStatus.CONNECTED
    )
)

@Preview(name = "Landscape (800x360)", showBackground = true, widthDp = 800, heightDp = 360)
@Composable
private fun EyesFreeScreenLandscapePreview() = EyesFreePreview(
    MainUiState(
        hasCameraPermission = true,
        caneDistanceCm = 49,
        caneDirection = CaneDirection.RIGHT,
        isMockCaneActive = true,
        isIndoorDemoActive = true,
        routeProgress = RouteProgress(
            isActive = true,
            currentStepIndex = 0,
            totalSteps = 4,
            currentInstruction = "Идите прямо 120 метров"
        )
    )
)

@Preview(name = "Tablet (840x900)", showBackground = true, widthDp = 840, heightDp = 900)
@Composable
private fun EyesFreeScreenTabletPreview() = EyesFreePreview(
    MainUiState(
        hasCameraPermission = true,
        caneDistanceCm = 95,
        caneDirection = CaneDirection.CENTER,
        bluetoothStatus = BluetoothConnectionStatus.CONNECTED,
        routeProgress = RouteProgress(
            isActive = true,
            currentStepIndex = 1,
            totalSteps = 4,
            currentInstruction = "Поверните направо к Дубовому парку"
        )
    )
)

@Composable
private fun EyesFreePreview(uiState: MainUiState, showManualAddressDialog: Boolean = false) {
    ArgusTheme {
        EyesFreeScreen(
            uiState = uiState,
            onVoiceRouteClick = {},
            onManualDestinationSubmit = {},
            onStopRouteClick = {},
            onDescribeAheadClick = {},
            onIndoorDemoClick = {},
            onToggleMockCane = {},
            onMockDistanceChanged = {},
            onMockDirectionChanged = {},
            showManualAddressDialog = showManualAddressDialog
        )
    }
}
