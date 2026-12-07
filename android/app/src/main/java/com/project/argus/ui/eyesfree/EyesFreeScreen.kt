package com.project.argus.ui.eyesfree

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
    modifier: Modifier = Modifier
) {
    var showMockSheet by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val progress = uiState.routeProgress
    val listening = uiState.isListeningVoice
    val indoorDemoAction = if (uiState.isIndoorDemoActive) "Следующий шаг демо" else "Демо-маршрут"

    BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        val actionHeight = ((maxHeight - 330.dp) / 2).coerceIn(112.dp, 210.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Argus",
                color = colors.onBackground,
                style = type.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
            CaneTelemetryPanel(uiState)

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
                onClick = onVoiceRouteClick
            )

            val visionDetail = when {
                !uiState.hasCameraPermission && cameraNeedsSettings -> "Откройте настройки и разрешите доступ к камере"
                !uiState.hasCameraPermission -> "Нажмите, чтобы разрешить доступ к камере"
                uiState.isVisionSnapshotPending -> "Анализирую кадр..."
                uiState.lastSceneDescription.isNotBlank() -> uiState.lastSceneDescription
                else -> "Описать обстановку по кадру с камеры"
            }
            EyesFreeAction(
                title = "Что передо мной?",
                detail = visionDetail,
                icon = R.drawable.ic_eyes_free_camera,
                minHeight = actionHeight,
                container = colors.secondaryContainer,
                foreground = colors.onSecondaryContainer,
                outline = colors.secondary,
                enabled = !uiState.isVisionSnapshotPending,
                onClick = onDescribeAheadClick
            )

            if (progress.isActive) {
                OutlinedButton(
                    onClick = onStopRouteClick,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Остановить маршрут")
                }
            }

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
                    onClick = { showMockSheet = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                        stateDescription = if (uiState.isMockCaneActive) "Включена" else "Выключена"
                    },
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text("Виртуальная трость")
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
private fun CaneTelemetryPanel(uiState: MainUiState) {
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
    announceChanges: Boolean = false
) {
    val type = MaterialTheme.typography
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = minHeight).semantics {
            role = Role.Button
            if (announceChanges) liveRegion = LiveRegionMode.Polite
        },
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = foreground,
        border = BorderStroke(2.dp, outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = type.titleLarge)
                if (status != null) Text(status, style = type.titleMedium)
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
