package com.project.argus.ui.eyesfree

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.project.argus.ui.theme.ArgusSheet
import com.project.argus.ui.theme.OptionGroup
import com.project.argus.ui.theme.tactileClick
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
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
    var showActions by rememberSaveable { mutableStateOf(false) }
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
        val actionHeight = when {
            layout.mode == EyesFreeLayoutMode.TABLET_WIDE -> layout.actionMinHeightDp.dp
            progress.isActive || uiState.isMockCaneActive -> 124.dp
            else -> layout.actionMinHeightDp.coerceAtMost(176).dp
        }
        val spacious = !progress.isActive && !uiState.isMockCaneActive &&
            layout.mode == EyesFreeLayoutMode.STANDARD_PORTRAIT && fontScale <= 1.15f
        val heroSize = if (spacious) (maxHeight * 0.17f).coerceIn(72.dp, 152.dp) else 56.dp

        @Composable
        fun Status() {
            EyesFreeHeader(speechLanguageControl)
            CaneTelemetryPanel(uiState, heroSize)
            if (uiState.isMockCaneActive) {
                SimulationPresets(uiState.caneDistanceCm, onMockDistanceChanged)
            }
        }

        @Composable
        fun ActiveRoute() {
            if (progress.isActive) {
                RouteControls(layout.stackSecondaryControls, onStopRouteClick, onRepeatInstruction)
            }
        }

        @Composable
        fun MoreActions() {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (uiState.isMockCaneActive) {
                    TextButton(onClick = tactileClick(action = onRestartDemo), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.demo_reset), textAlign = TextAlign.Center)
                    }
                }
                TextButton(onClick = tactileClick { showActions = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.all_actions), textAlign = TextAlign.Center)
                }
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
                container = colors.surface,
                foreground = colors.onSurface,
                iconTint = colors.secondary,
                outline = colors.outlineVariant,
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
                        Status()
                        ActiveRoute()
                        MoreActions()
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
                    Status()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        VoiceRouteAction(actionModifier = Modifier.weight(1f).fillMaxHeight())
                        DescribeSceneAction(actionModifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    ActiveRoute()
                    MoreActions()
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
                    Status()
                    if (spacious) Box(Modifier.height((this@BoxWithConstraints.maxHeight * 0.02f).coerceAtMost(18.dp)))
                    VoiceRouteAction()
                    ActiveRoute()
                    DescribeSceneAction()
                    MoreActions()
                }
            }
        }
    }

    if (showActions) {
        ArgusSheet(stringResource(R.string.all_actions), onClose = { showActions = false }) {
            @Composable
            fun Action(label: String, run: () -> Unit) {
                TextButton(
                    onClick = tactileClick { showActions = false; run() },
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
                ) {
                    Text(label, Modifier.weight(1f), color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium)
                    Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(20.dp))
                }
            }
            if (!progress.isActive) {
                OptionGroup(stringResource(R.string.ef_route)) {
                    Action(stringResource(R.string.ef_manual_address)) { showTypedAddress = true }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                    Action(stringResource(R.string.ef_preview_route)) { showPreview = true }
                }
            }
            OptionGroup(stringResource(R.string.cane_source)) {
                Action(stringResource(R.string.demo_live), onLive)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                Action(stringResource(R.string.ef_virtual_cane)) { showMockSheet = true }
            }
            OptionGroup(stringResource(R.string.ef_demo)) {
                if (!uiState.isMockCaneActive) {
                    Action(stringResource(R.string.demo_start), onRestartDemo)
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                }
                Action(indoorDemoAction, onIndoorDemoClick)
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
                        modifier = Modifier.size(32.dp)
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
private fun RouteControls(stacked: Boolean, onStop: () -> Unit, onRepeat: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ActionPair(stacked) { first, second ->
        Button(
            onClick = tactileClick(action = onStop),
            modifier = first,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.errorContainer,
                contentColor = colors.onErrorContainer
            )
        ) { Text(stringResource(R.string.ef_stop_route), textAlign = TextAlign.Center) }
        FilledTonalButton(onClick = tactileClick(action = onRepeat), modifier = second, shape = MaterialTheme.shapes.medium) {
            Text(stringResource(R.string.ef_repeat_step), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ActionPair(
    stacked: Boolean,
    content: @Composable (Modifier, Modifier) -> Unit
) {
    val touchTarget = Modifier.heightIn(min = 64.dp)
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
                    onClick = tactileClick(selection = true) { onSet(cm) },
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
    heroSize: Dp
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
    val ink = if (critical) colors.onErrorContainer else colors.onBackground
    val accent = if (critical) colors.onErrorContainer else colors.primary
    val icon = if (critical) R.drawable.ic_eyes_free_warning else R.drawable.ic_eyes_free_sonar
    Column(
        Modifier.fillMaxWidth().semantics { isTraversalGroup = true }
            .background(if (critical) colors.errorContainer else Color.Transparent, MaterialTheme.shapes.large)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            Modifier.clearAndSetSemantics { contentDescription = "$sonarLabel. $spokenReading" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (heroSize > 56.dp && !critical) {
                Box(Modifier.size(heroSize), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val radius = size.minDimension / 2
                        drawCircle(accent.copy(alpha = 0.07f), radius * 0.47f)
                        for (ring in 1..3) {
                            drawCircle(accent.copy(alpha = 0.32f - ring * 0.08f),
                                radius * (0.25f + ring * 0.24f), style = Stroke(1.dp.toPx()))
                        }
                    }
                    Icon(painterResource(icon), null, Modifier.size(heroSize * 0.24f), tint = accent)
                }
            } else {
                Row(
                    modifier = if (heroSize > 56.dp) Modifier.heightIn(min = heroSize) else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(painterResource(icon), null, Modifier.size(22.dp), tint = accent)
                    Text(sonarLabel, style = type.titleMedium, color = ink)
                }
            }
            Text(reading, color = ink, textAlign = TextAlign.Center,
                style = if (sonar.distanceCm != null) TelemetryReading else type.headlineMedium)
        }
        Text(connection, color = if (critical) ink else colors.onSurfaceVariant,
            textAlign = TextAlign.Center, style = type.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (sonar.state != SonarState.NO_DATA) {
            Text(stringResource(R.string.ef_tilt_value, direction), color = ink, style = type.labelMedium)
        }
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
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.975f else 1f, label = "press")
    Surface(
        interactionSource = interactions,
        onClick = tactileClick(action = onClick),
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = minHeight)
            .graphicsLayer { scaleX = scale; scaleY = scale }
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
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status != null) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(status, style = type.labelLarge)
                    Text(detail, style = type.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(painterResource(icon), null, Modifier.size(18.dp), tint = iconTint)
                        Text(title, style = type.labelLarge)
                    }
                }
            } else {
                Icon(painterResource(icon), null, Modifier.size(32.dp), tint = iconTint)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = if (LocalDensity.current.fontScale >= 1.35f) type.titleLarge else type.headlineSmall)
                    Text(detail, style = type.bodyMedium)
                }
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
