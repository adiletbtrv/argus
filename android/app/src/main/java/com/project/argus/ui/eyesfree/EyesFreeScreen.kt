package com.project.argus.ui.eyesfree

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.argus.R
import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.domain.navigation.PreviewWalkingRoute
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.navigation.RouteProgress
import com.project.argus.ui.main.MainUiState
import com.project.argus.ui.theme.ArgusTheme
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
    previewRoute: PreviewWalkingRoute = PreviewWalkingRoute(null),
    onReadPreview: (String) -> Unit = {},
    onRepeatInstruction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMockSheet by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val progress = uiState.routeProgress
    val listening = uiState.isListeningVoice
    var showPreview by rememberSaveable { mutableStateOf(false) }
    if (showPreview) {
        RoutePreviewDialog(previewRoute, onReadPreview, !progress.isActive) { showPreview = false }
    }

    @Composable
    fun ScreenHeader() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Argus",
                color = colors.onBackground,
                style = type.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
            if (progress.isActive) {
                TextButton(onClick = onRepeatInstruction) { Text("Повторить шаг") }
            } else {
                TextButton(onClick = { showPreview = true }) { Text("Обзор маршрута") }
            }
        }
    }

    val indoorDemoAction = if (uiState.isIndoorDemoActive) "Следующий шаг демо" else "Демо-маршрут"

    val routeDetail = when {
        listening -> "Слушаю. Назовите адрес в Бишкеке."
        progress.isActive -> progress.currentInstruction
        progress.hasArrived -> progress.currentInstruction
        uiState.statusBanner.isNotBlank() -> uiState.statusBanner
        else -> "Нажмите и назовите адрес в Бишкеке"
    }
    val routeStatus = if (progress.isActive && !listening) {
        val source = if (uiState.isIndoorDemoActive) "Демо" else "Маршрут"
        "$source · шаг ${progress.currentStepIndex + 1} из ${progress.totalSteps}"
    } else {
        null
    }
    val visionDetail = when {
        !uiState.hasCameraPermission && cameraNeedsSettings -> "Откройте настройки и разрешите доступ к камере"
        !uiState.hasCameraPermission -> "Нажмите, чтобы разрешить доступ к камере"
        uiState.isVisionSnapshotPending -> "Анализирую кадр..."
        uiState.lastSceneDescription.isNotBlank() -> uiState.lastSceneDescription
        else -> "Описать обстановку по кадру с камеры"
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
        val actionHeight = layout.actionMinHeightDp.dp

        @Composable
        fun VoiceRouteAction(actionModifier: Modifier = Modifier) {
            EyesFreeAction(
                title = "Маршрут голосом",
                detail = routeDetail,
                status = routeStatus,
                icon = R.drawable.ic_eyes_free_mic,
                minHeight = actionHeight,
                container = if (listening) colors.tertiaryContainer else colors.primaryContainer,
                foreground = if (listening) colors.onTertiaryContainer else colors.onPrimaryContainer,
                outline = if (listening) colors.tertiary else colors.primary,
                enabled = !listening,
                announceChanges = listening,
                onClick = onVoiceRouteClick,
                modifier = actionModifier
            )
        }

        @Composable
        fun DescribeSceneAction(actionModifier: Modifier = Modifier) {
            EyesFreeAction(
                title = "Что передо мной?",
                detail = visionDetail,
                icon = R.drawable.ic_eyes_free_camera,
                minHeight = actionHeight,
                container = colors.secondaryContainer,
                foreground = colors.onSecondaryContainer,
                outline = colors.secondary,
                enabled = !uiState.isVisionSnapshotPending,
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
                        ScreenHeader()
                        CaneTelemetryPanel(uiState = uiState, stackMeta = layout.stackTelemetryMeta)
                        if (progress.isActive) {
                            StopRouteButton(onStopRouteClick = onStopRouteClick)
                        }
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
                    ScreenHeader()
                    CaneTelemetryPanel(uiState = uiState, stackMeta = layout.stackTelemetryMeta)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        VoiceRouteAction(actionModifier = Modifier.weight(1f).fillMaxHeight())
                        DescribeSceneAction(actionModifier = Modifier.weight(1f).fillMaxHeight())
                    }
                    if (progress.isActive) {
                        StopRouteButton(onStopRouteClick = onStopRouteClick)
                    }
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
                    ScreenHeader()
                    CaneTelemetryPanel(uiState = uiState, stackMeta = layout.stackTelemetryMeta)
                    VoiceRouteAction()
                    DescribeSceneAction()
                    if (progress.isActive) {
                        StopRouteButton(onStopRouteClick = onStopRouteClick)
                    }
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

    if (showManualAddressDialog) {
        ManualDestinationFallbackDialog(
            onSubmit = { typed ->
                onDismissManualAddressDialog()
                onManualDestinationSubmit(typed)
            },
            onStartBishkekDemo = {
                onDismissManualAddressDialog()
                onIndoorDemoClick()
            },
            demoActionLabel = indoorDemoAction,
            onDismiss = onDismissManualAddressDialog
        )
    }
}

@Composable
private fun StopRouteButton(onStopRouteClick: () -> Unit) {
    OutlinedButton(
        onClick = onStopRouteClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small
    ) {
        Text("Остановить маршрут")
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
    val mockStateDescription = if (isMockCaneActive) "Включена" else "Выключена"
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onIndoorDemoClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(indoorDemoAction)
            }
            OutlinedButton(
                onClick = onOpenMockSheet,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                    stateDescription = mockStateDescription
                },
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("Виртуальная трость")
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onIndoorDemoClick,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(indoorDemoAction)
            }
            OutlinedButton(
                onClick = onOpenMockSheet,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                    stateDescription = mockStateDescription
                },
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("Виртуальная трость")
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
    val (sonarLabel, reading) = when (sonar.state) {
        SonarState.NO_DATA -> "Сонар" to "Нет данных"
        SonarState.NO_ECHO -> "Сонар" to "Нет эха"
        SonarState.CRITICAL -> "Стоп, препятствие" to "${sonar.distanceCm} см"
        SonarState.MEASURED -> "Сонар" to "${sonar.distanceCm} см"
    }
    val spokenReading = sonar.distanceCm?.let { "$it сантиметров" } ?: reading
    val connection = when {
        uiState.isMockCaneActive -> "Виртуальная трость"
        else -> when (uiState.bluetoothStatus) {
            BluetoothConnectionStatus.DISCONNECTED -> "Bluetooth отключен"
            BluetoothConnectionStatus.CONNECTING -> "Подключение Bluetooth..."
            BluetoothConnectionStatus.CONNECTED -> "Bluetooth подключен"
            BluetoothConnectionStatus.DEMO_MODE -> "Демо-режим Bluetooth"
            BluetoothConnectionStatus.PERMISSION_REQUIRED -> "Нужен доступ к Bluetooth"
            BluetoothConnectionStatus.ERROR -> "Ошибка связи Bluetooth"
        }
    }
    val direction = when (uiState.caneDirection) {
        CaneDirection.LEFT -> "Влево"
        CaneDirection.CENTER -> "Прямо"
        CaneDirection.RIGHT -> "Вправо"
    }
    val tilt = if (sonar.state == SonarState.NO_DATA) "Нет данных" else direction
    val readingColor = if (critical) colors.onErrorContainer else colors.onSurface

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            Surface(
                color = if (critical) colors.errorContainer else colors.surfaceVariant,
                contentColor = readingColor,
                shape = MaterialTheme.shapes.small,
                border = if (critical) BorderStroke(2.dp, colors.error) else null,
                modifier = Modifier
                    .padding(8.dp)
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = "$sonarLabel. $spokenReading" }
            ) {
                Row(
                    Modifier.heightIn(min = 82.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(24.dp)) {
                        val icon = if (critical) R.drawable.ic_eyes_free_warning else R.drawable.ic_eyes_free_sonar
                        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
                    }
                    Column {
                        Text(sonarLabel, style = type.titleMedium)
                        Text(reading, style = if (sonar.distanceCm != null) TelemetryReading else type.titleLarge)
                    }
                }
            }
            if (stackMeta) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        connection,
                        style = type.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Text(
                        "Наклон: $tilt",
                        style = type.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        connection,
                        style = type.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Text(
                        "Наклон: $tilt",
                        style = type.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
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
    outline: Color,
    onClick: () -> Unit,
    enabled: Boolean,
    status: String? = null,
    announceChanges: Boolean = false,
    modifier: Modifier = Modifier
) {
    val type = MaterialTheme.typography
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = minHeight).semantics {
            role = Role.Button
            if (announceChanges) liveRegion = LiveRegionMode.Polite
        },
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = foreground,
        border = BorderStroke(1.dp, outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = foreground.copy(alpha = 0.10f),
                contentColor = foreground
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp).size(28.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (status != null) Text(status, style = type.labelLarge)
                Text(title, style = type.titleLarge)
                Text(detail, style = type.bodyLarge)
            }
        }
    }
}

@Composable
private fun ManualDestinationFallbackDialog(
    onSubmit: (String) -> Unit,
    onStartBishkekDemo: () -> Unit,
    demoActionLabel: String,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Пункт назначения") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Голосовой ввод недоступен. Введите адрес в Бишкеке.")
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Адрес") },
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
                Text("Построить маршрут")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Отмена")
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
