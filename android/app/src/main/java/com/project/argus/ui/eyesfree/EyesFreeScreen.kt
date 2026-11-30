package com.project.argus.ui.eyesfree

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.navigation.RouteProgress
import com.project.argus.ui.main.MainUiState
import com.project.argus.ui.theme.ArgusTheme

private val OledBackground = Color(0xFF0A0E14)
private val StripSurface = Color(0xFF111827)
private val StripBorder = Color(0xFF334155)

private val RouteIndigoSurface = Color(0xFF101E42)
private val RouteIndigoBorder = Color(0xFF60A5FA)
private val RouteListeningSurface = Color(0xFF78350F)
private val RouteListeningBorder = Color(0xFFFBBF24)

private val VisionTealSurface = Color(0xFF0D3B3E)
private val VisionTealBorder = Color(0xFF2DD4BF)

// High-contrast WCAG AAA eyes-free primary interface inspired by WeWALK Smart Cane 2.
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
    modifier: Modifier = Modifier
) {
    var showMockSheet by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBackground)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top ~12%: Projector-grade Cane Telemetry & Demo Controls
        TelemetryProjectorBar(
            uiState = uiState,
            onIndoorDemoClick = onIndoorDemoClick,
            onOpenMockSheet = { showMockSheet = true }
        )

        // Middle ~44%: Giant Voice Navigation Action Surface
        VoiceNavigationSurface(
            uiState = uiState,
            onVoiceRouteClick = onVoiceRouteClick,
            onStopRouteClick = onStopRouteClick,
            modifier = Modifier.weight(1f)
        )

        // Bottom ~44%: Giant Single-Frame Scene Description Surface
        DescribeSceneSurface(
            uiState = uiState,
            onDescribeAheadClick = onDescribeAheadClick,
            modifier = Modifier.weight(1f)
        )
    }

    if (showMockSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMockSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF0F172A),
            contentColor = Color(0xFFF8FAFC)
        ) {
            MockCaneDebugPanel(
                isMockCaneActive = uiState.isMockCaneActive,
                mockDistanceCm = uiState.mockDistanceCm,
                mockDirection = uiState.mockDirection,
                onToggleMockCane = onToggleMockCane,
                onDistanceChanged = onMockDistanceChanged,
                onDirectionChanged = onMockDirectionChanged,
                onNextDemoStepClicked = onIndoorDemoClick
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
            onDismiss = onDismissManualAddressDialog
        )
    }
}

@Composable
private fun TelemetryProjectorBar(
    uiState: MainUiState,
    onIndoorDemoClick: () -> Unit,
    onOpenMockSheet: () -> Unit
) {
    val dist = uiState.caneDistanceCm
    val (distText, distBg, distSpeech) = when {
        dist == null -> Triple("--", Color(0xFF1E293B), "Дистанция трости: нет данных")
        dist <= 0 -> Triple("> 200 СМ", Color(0xFF14532D), "Дистанция трости: более 200 сантиметров")
        dist in 1 until 60 -> Triple("$dist СМ", Color(0xFFB91C1C), "Критическая дистанция: $dist сантиметров")
        else -> Triple("$dist СМ", Color(0xFF166534), "Дистанция трости: $dist сантиметров")
    }

    val dirText = when (uiState.caneDirection) {
        CaneDirection.LEFT -> "ЛЕВО"
        CaneDirection.CENTER -> "ПРЯМО"
        CaneDirection.RIGHT -> "ПРАВО"
    }

    val (btLabel, btColor) = when {
        uiState.isMockCaneActive -> "MOCK" to Color(0xFF0F766E)
        uiState.bluetoothStatus == BluetoothConnectionStatus.CONNECTED -> "BT OK" to Color(0xFF166534)
        uiState.bluetoothStatus == BluetoothConnectionStatus.DEMO_MODE -> "DEMO" to Color(0xFF1D4ED8)
        else -> "BT OFF" to Color(0xFF334155)
    }

    Surface(
        color = StripSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, StripBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(distBg)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .semantics { contentDescription = distSpeech }
            ) {
                Text(
                    text = distText,
                    color = Color(0xFFFFFFFF),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .semantics { contentDescription = "Направление трости: $dirText" }
            ) {
                Text(
                    text = dirText,
                    color = Color(0xFFF8FAFC),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(btColor)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "Статус связи трости: $btLabel"
                    }
            ) {
                Text(
                    text = btLabel,
                    color = Color(0xFFFFFFFF),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = onIndoorDemoClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isIndoorDemoActive) Color(0xFF2563EB) else Color(0xFF1E293B),
                    contentColor = Color(0xFFF8FAFC)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = if (uiState.isIndoorDemoActive) {
                            "Демо-маршрут активен: перейти к следующему шагу"
                        } else {
                            "Запустить демо-маршрут по Бишкеку"
                        }
                    }
            ) {
                Text(
                    text = "Демо",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = onOpenMockSheet,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isMockCaneActive) Color(0xFF0F766E) else Color(0xFF1E293B),
                    contentColor = Color(0xFFF8FAFC)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = "Открыть панель виртуальной трости"
                    }
            ) {
                Text(
                    text = "Mock",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun VoiceNavigationSurface(
    uiState: MainUiState,
    onVoiceRouteClick: () -> Unit,
    onStopRouteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (uiState.isListeningVoice) RouteListeningSurface else RouteIndigoSurface,
        label = "voiceBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (uiState.isListeningVoice) RouteListeningBorder else RouteIndigoBorder,
        label = "voiceBorder"
    )

    val headingText = if (uiState.isListeningVoice) "Слушаю..." else "Маршрут голосом"
    val progress = uiState.routeProgress

    val detailText = when {
        uiState.isListeningVoice -> "Произнесите пункт назначения в Бишкеке"
        progress.isActive -> "Шаг ${progress.currentStepIndex + 1}/${progress.totalSteps}: ${progress.currentInstruction}"
        progress.hasArrived -> progress.currentInstruction
        uiState.statusBanner.isNotBlank() -> uiState.statusBanner
        else -> "Нажмите в любую область и назовите адрес"
    }

    val talkBackDesc = if (progress.isActive) {
        "$headingText. $detailText. Нажмите для нового голосового ввода маршрута"
    } else {
        "$headingText. $detailText"
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                role = Role.Button,
                onClick = onVoiceRouteClick
            )
            .semantics {
                role = Role.Button
                contentDescription = talkBackDesc
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = headingText,
                    color = if (uiState.isListeningVoice) Color(0xFFFEF3C7) else Color(0xFFF8FAFC),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = detailText,
                    color = if (uiState.isListeningVoice) Color(0xFFFDE68A) else Color(0xFFE0E7FF),
                    fontSize = if (progress.isActive || progress.hasArrived) 20.sp else 17.sp,
                    fontWeight = if (progress.isActive) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 26.sp,
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    }
                )
            }

            if (progress.isActive) {
                Button(
                    onClick = onStopRouteClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF991B1B),
                        contentColor = Color(0xFFFFFFFF)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Остановить текущий маршрут"
                        }
                ) {
                    Text(
                        text = "Стоп маршрут",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DescribeSceneSurface(
    uiState: MainUiState,
    onDescribeAheadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val detailText = when {
        uiState.isVisionSnapshotPending -> "Анализирую кадр..."
        uiState.lastSceneDescription.isNotBlank() -> uiState.lastSceneDescription
        else -> "Нажмите для описания препятствий по одному кадру"
    }

    Surface(
        color = VisionTealSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.dp, VisionTealBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                role = Role.Button,
                onClick = onDescribeAheadClick
            )
            .semantics {
                role = Role.Button
                contentDescription = "Что передо мной? $detailText"
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Что передо мной?",
                color = Color(0xFFF0FDFA),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = detailText,
                color = Color(0xFFCCFBF1),
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                lineHeight = 26.sp,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                }
            )
        }
    }
}

@Composable
private fun ManualDestinationFallbackDialog(
    onSubmit: (String) -> Unit,
    onStartBishkekDemo: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color(0xFFF8FAFC),
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Text(
                text = "Пункт назначения",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Сервис голосового ввода недоступен на этом устройстве. Введите адрес или запустите демо-маршрут по Бишкеку."
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Адрес в Бишкеке") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (query.isNotBlank()) {
                        onSubmit(query)
                    } else {
                        onStartBishkekDemo()
                    }
                }
            ) {
                Text(if (query.isNotBlank()) "Построить маршрут" else "Демо по Бишкеку")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = Color(0xFFCBD5E1))
            }
        }
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun EyesFreeScreenIdlePreview() {
    ArgusTheme {
        EyesFreeScreen(
            uiState = MainUiState(
                hasCameraPermission = true,
                caneDistanceCm = 120,
                caneDirection = CaneDirection.CENTER,
                bluetoothStatus = BluetoothConnectionStatus.CONNECTED
            ),
            onVoiceRouteClick = {},
            onManualDestinationSubmit = {},
            onStopRouteClick = {},
            onDescribeAheadClick = {},
            onIndoorDemoClick = {},
            onToggleMockCane = {},
            onMockDistanceChanged = {},
            onMockDirectionChanged = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun EyesFreeScreenCriticalAndRoutePreview() {
    ArgusTheme {
        EyesFreeScreen(
            uiState = MainUiState(
                hasCameraPermission = true,
                caneDistanceCm = 38,
                caneDirection = CaneDirection.LEFT,
                isMockCaneActive = true,
                mockDistanceCm = 38,
                mockDirection = CaneDirection.LEFT,
                isIndoorDemoActive = true,
                routeProgress = RouteProgress(
                    isActive = true,
                    destinationName = "Дубовый парк",
                    currentStepIndex = 1,
                    totalSteps = 5,
                    currentInstruction = "Поверните направо на аллею Дубового парка, 80 метров",
                    distanceToNextMeters = 80.0
                ),
                lastSceneDescription = "Впереди дверной проем, прямо рядом стул"
            ),
            onVoiceRouteClick = {},
            onManualDestinationSubmit = {},
            onStopRouteClick = {},
            onDescribeAheadClick = {},
            onIndoorDemoClick = {},
            onToggleMockCane = {},
            onMockDistanceChanged = {},
            onMockDirectionChanged = {}
        )
    }
}
