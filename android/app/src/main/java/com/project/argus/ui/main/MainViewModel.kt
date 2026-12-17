package com.project.argus.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.project.argus.ArgusApplication
import com.project.argus.domain.audio.AudioPriority
import com.project.argus.domain.audio.AudioPriorityRouter
import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.domain.bluetooth.CaneBluetoothClient
import com.project.argus.domain.bluetooth.MockCaneSource
import com.project.argus.domain.haptic.HapticFeedbackService
import com.project.argus.domain.haptic.NoOpHapticFeedbackService
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.model.VisionFrameResult
import com.project.argus.domain.navigation.GeoPoint
import com.project.argus.domain.navigation.IndoorDemoController
import com.project.argus.domain.navigation.RouteEngine
import com.project.argus.domain.navigation.PreviewWalkingRoute
import com.project.argus.domain.navigation.RouteProvider
import com.project.argus.domain.tts.SpeechOutput
import com.project.argus.domain.usecase.DescribeSceneUseCase
import com.project.argus.domain.usecase.EvaluateHazardsUseCase
import com.project.argus.domain.usecase.EvaluateSensorFusionUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Coordinates cane telemetry, P1/P2/P3 audio routing, ORS navigation, indoor demo, and vision.
class MainViewModel(
    private val evaluateHazardsUseCase: EvaluateHazardsUseCase,
    private val evaluateSensorFusionUseCase: EvaluateSensorFusionUseCase,
    private val bluetoothClient: CaneBluetoothClient,
    private val speechOutput: SpeechOutput,
    private val hapticFeedbackService: HapticFeedbackService = NoOpHapticFeedbackService,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val audioPriorityRouter: AudioPriorityRouter = AudioPriorityRouter(
        speechOutput = speechOutput,
        hapticFeedbackService = hapticFeedbackService
    ),
    private val routeEngine: RouteEngine = RouteEngine(audioPriorityRouter),
    private val indoorDemoController: IndoorDemoController = IndoorDemoController(routeEngine),
    private val routeProvider: RouteProvider? = null,
    private val mockCaneSource: MockCaneSource = MockCaneSource(),
    private val describeSceneUseCase: DescribeSceneUseCase = DescribeSceneUseCase()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var initialReadySpoken = false
    private var voiceRouteJob: Job? = null
    private var resumeJob: Job? = null

    private fun handleDistance(distance: Int) {
        if (distance <= 0) {
            resumeJob?.cancel()
            audioPriorityRouter.discardPendingTurn()
        }
        audioPriorityRouter.routeSonarDistance(distance)
        if (distance in 1 until AudioPriorityRouter.CRITICAL_SONAR_THRESHOLD_CM) {
            resumeJob?.cancel()
        } else if (resumeJob?.isActive != true && audioPriorityRouter.resumePendingTurn()) {
            resumeJob = viewModelScope.launch {
                repeat(40) {
                    delay(100)
                    if (!audioPriorityRouter.resumePendingTurn()) return@launch
                }
                audioPriorityRouter.discardPendingTurn()
            }
        }
    }

    private var latestLocation: GeoPoint? = null

    init {
        // Real Bluetooth cane telemetry stream
        viewModelScope.launch {
            bluetoothClient.telemetryFlow.collect { telemetry ->
                if (_uiState.value.isMockCaneActive) return@collect
                _uiState.update { current ->
                    current.copy(
                        caneDistanceCm = telemetry?.distanceCm,
                        caneDirection = telemetry?.direction ?: CaneDirection.CENTER
                    )
                }
                if (telemetry != null) {
                    handleDistance(telemetry.distanceCm)
                } else {
                    audioPriorityRouter.discardPendingTurn()
                    audioPriorityRouter.routeSonarDistance(0)
                }
            }
        }

        // Real Bluetooth connection status
        viewModelScope.launch {
            bluetoothClient.connectionStatus.collect { status ->
                if (_uiState.value.isMockCaneActive) return@collect
                _uiState.update { current ->
                    current.copy(bluetoothStatus = status)
                }
            }
        }

        // Mock cane telemetry stream for emulator / live demo
        viewModelScope.launch {
            mockCaneSource.telemetryFlow.collect { telemetry ->
                if (!_uiState.value.isMockCaneActive || telemetry == null) return@collect
                _uiState.update { current ->
                    current.copy(
                        caneDistanceCm = telemetry.distanceCm,
                        caneDirection = telemetry.direction,
                        mockDistanceCm = telemetry.distanceCm,
                        mockDirection = telemetry.direction
                    )
                }
                handleDistance(telemetry.distanceCm)
            }
        }

        // Mock cane connection status
        viewModelScope.launch {
            mockCaneSource.connectionStatus.collect { status ->
                if (!_uiState.value.isMockCaneActive) return@collect
                _uiState.update { current ->
                    current.copy(bluetoothStatus = status)
                }
            }
        }

        // Turn-by-turn route progress
        viewModelScope.launch(defaultDispatcher) {
            routeEngine.progress.collect { progress ->
                _uiState.update { current ->
                    current.copy(routeProgress = progress)
                }
            }
        }

        // Indoor demo running flag
        viewModelScope.launch(defaultDispatcher) {
            indoorDemoController.isDemoRunning.collect { running ->
                _uiState.update { current ->
                    current.copy(isIndoorDemoActive = running)
                }
            }
        }

        bluetoothClient.connect()
    }

    private fun updateCameraPermission(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasCameraPermission = granted,
                isScanning = granted,
                isSceneOpen = granted && it.isSceneOpen,
                isVisionSnapshotPending = granted && it.isVisionSnapshotPending
            )
        }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        updateCameraPermission(granted)
        if (granted) {
            audioPriorityRouter.route("Камера доступна для описания по запросу.", AudioPriority.P3_ON_DEMAND)
        } else {
            audioPriorityRouter.route("Без доступа к камере описание недоступно. Маршруты работают.", AudioPriority.P3_ON_DEMAND)
        }
    }

    fun onInitialPermissionCheck(granted: Boolean) {
        updateCameraPermission(granted)
        if (granted && !initialReadySpoken) {
            initialReadySpoken = true
            audioPriorityRouter.route("Система Argus готова к работе.", AudioPriority.P3_ON_DEMAND)
        }
    }

    fun onBluetoothPermissionResult(granted: Boolean) {
        if (_uiState.value.isMockCaneActive) return
        if (granted) {
            val status = bluetoothClient.connectionStatus.value
            if (status != BluetoothConnectionStatus.CONNECTED &&
                status != BluetoothConnectionStatus.CONNECTING
            ) {
                bluetoothClient.connect()
            }
        } else {
            _uiState.update { it.copy(bluetoothStatus = BluetoothConnectionStatus.PERMISSION_REQUIRED) }
        }
    }

    fun toggleMockCane(enabled: Boolean) {
        if (enabled == _uiState.value.isMockCaneActive) return
        resumeJob?.cancel()
        audioPriorityRouter.reset()
        speechOutput.stop()
        if (enabled) {
            mockCaneSource.updateTelemetry(70, CaneDirection.CENTER)
            _uiState.update { it.copy(isMockCaneActive = true) }
            mockCaneSource.connect()
            val mockTel = mockCaneSource.telemetryFlow.value
            _uiState.update { current ->
                current.copy(
                    isMockCaneActive = true,
                    bluetoothStatus = mockCaneSource.connectionStatus.value,
                    caneDistanceCm = mockTel?.distanceCm ?: current.mockDistanceCm,
                    caneDirection = mockTel?.direction ?: current.mockDirection,
                    mockDistanceCm = mockTel?.distanceCm ?: current.mockDistanceCm,
                    mockDirection = mockTel?.direction ?: current.mockDirection
                )
            }
        } else {
            mockCaneSource.disconnect()
            val realTel = bluetoothClient.telemetryFlow.value.takeIf {
                bluetoothClient.connectionStatus.value == BluetoothConnectionStatus.CONNECTED
            }
            realTel?.let { handleDistance(it.distanceCm) }
            _uiState.update { current ->
                current.copy(
                    isMockCaneActive = false,
                    bluetoothStatus = bluetoothClient.connectionStatus.value,
                    caneDistanceCm = realTel?.distanceCm,
                    caneDirection = realTel?.direction ?: CaneDirection.CENTER
                )
            }
        }
    }

    fun onMockDistanceChanged(distanceCm: Int) {
        if (!_uiState.value.isMockCaneActive) return
        mockCaneSource.setDistanceCm(distanceCm)
        val latest = mockCaneSource.telemetryFlow.value
        if (latest != null) {
            _uiState.update { current ->
                current.copy(
                    caneDistanceCm = latest.distanceCm,
                    mockDistanceCm = latest.distanceCm
                )
            }
        }
    }

    fun onMockDirectionChanged(direction: CaneDirection) {
        if (!_uiState.value.isMockCaneActive) return
        mockCaneSource.setDirection(direction)
        val latest = mockCaneSource.telemetryFlow.value
        if (latest != null) {
            _uiState.update { current ->
                current.copy(
                    caneDirection = latest.direction,
                    mockDirection = latest.direction
                )
            }
        }
    }

    fun restartDemo() {
        voiceRouteJob?.cancel()
        indoorDemoController.stopDemo()
        closeScene()
        if (!_uiState.value.isMockCaneActive) {
            toggleMockCane(true)
        } else {
            resumeJob?.cancel()
            audioPriorityRouter.reset()
            speechOutput.stop()
            mockCaneSource.updateTelemetry(70, CaneDirection.CENTER)
        }
        onIndoorDemoButtonClicked()
    }

    fun onIndoorDemoButtonClicked() {
        if (!indoorDemoController.isDemoRunning.value) {
            voiceRouteJob?.cancel()
            _uiState.update { it.copy(statusBanner = "Демо-маршрут по Бишкеку") }
            indoorDemoController.startDemo()
        } else {
            indoorDemoController.nextStep()
        }
    }

    val previewRoute = PreviewWalkingRoute(routeProvider)

    fun repeatInstruction() {
        routeEngine.repeatCurrentInstruction()
    }

    fun readPreview(step: com.project.argus.domain.navigation.RouteStep) {
        if (!_uiState.value.routeProgress.isActive) {
            audioPriorityRouter.route("Обзор. ${routeEngine.spokenStep(step)}", AudioPriority.P2_NAVIGATION)
        }
    }

    fun onStopRouteClicked() {
        voiceRouteJob?.cancel()
        voiceRouteJob = null
        indoorDemoController.stopDemo()
        _uiState.update { it.copy(statusBanner = "") }
        audioPriorityRouter.route("Маршрут остановлен", AudioPriority.P3_ON_DEMAND)
    }

    fun onVoiceListeningChanged(listening: Boolean) {
        _uiState.update { current ->
            val updatedBanner = when {
                listening -> LISTENING_VOICE_BANNER
                current.statusBanner == LISTENING_VOICE_BANNER -> ""
                else -> current.statusBanner
            }
            current.copy(
                isListeningVoice = listening,
                statusBanner = updatedBanner
            )
        }
    }

    fun onLocationUpdated(point: GeoPoint) {
        latestLocation = point
        if (!indoorDemoController.isDemoRunning.value) {
            routeEngine.updateLocation(point)
        }
    }

    fun onVoiceDestinationRecognized(
        query: String,
        currentLocation: GeoPoint? = null
    ) {
        _uiState.update { current ->
            current.copy(
                isListeningVoice = false,
                statusBanner = if (current.statusBanner == LISTENING_VOICE_BANNER) "" else current.statusBanner
            )
        }
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            audioPriorityRouter.route("Пункт назначения не распознан", AudioPriority.P3_ON_DEMAND)
            return
        }

        voiceRouteJob?.cancel()
        val origin = currentLocation ?: latestLocation
        val provider = routeProvider
        if (origin == null) {
            reportRouteUnavailable("Геопозиция недоступна. Можно включить демо-маршрут")
            return
        }
        if (provider == null) {
            reportRouteUnavailable("Навигация недоступна. Можно включить демо-маршрут")
            return
        }

        voiceRouteJob = viewModelScope.launch(defaultDispatcher) {
            _uiState.update { it.copy(statusBanner = "Поиск маршрута: $cleanQuery") }
            val destination = provider.geocodeDestination(cleanQuery, focus = origin).getOrNull()
            ensureActive()
            if (destination == null) {
                reportRouteUnavailable("Не удалось найти адрес. Можно включить демо-маршрут")
                return@launch
            }

            val route = provider.fetchWalkingRoute(
                start = origin,
                destination = destination,
                destinationName = cleanQuery
            ).getOrNull()

            ensureActive()
            if (route == null) {
                reportRouteUnavailable("Не удалось построить маршрут. Можно включить демо-маршрут")
                return@launch
            }

            indoorDemoController.stopDemo()
            _uiState.update { it.copy(statusBanner = "Маршрут: ${route.destinationName}") }
            routeEngine.startRoute(route)
        }
    }

    private fun reportRouteUnavailable(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
        audioPriorityRouter.route(message, AudioPriority.P2_NAVIGATION)
    }

    fun closeScene() {
        if (!_uiState.value.isSceneOpen) return
        audioPriorityRouter.cancel(AudioPriority.P3_ON_DEMAND)
        _uiState.update { it.copy(isSceneOpen = false, isVisionSnapshotPending = false,
            latestFrameResult = null, lastSceneDescription = "", validatedHazards = emptyList()) }
    }

    fun repeatScene() {
        val state = _uiState.value
        if (state.isSceneOpen && !state.isVisionSnapshotPending && state.lastSceneDescription.isNotEmpty()) {
            audioPriorityRouter.route(state.lastSceneDescription, AudioPriority.P3_ON_DEMAND)
        }
    }

    fun onDescribeAheadRequested() {
        val current = _uiState.value
        if (!current.hasCameraPermission) {
            val msg = "Нужен доступ к камере"
            _uiState.update { it.copy(statusBanner = msg) }
            audioPriorityRouter.route(msg, AudioPriority.P3_ON_DEMAND)
            return
        }

        if (current.isVisionSnapshotPending) return
        audioPriorityRouter.cancel(AudioPriority.P3_ON_DEMAND)
        _uiState.update { it.copy(isSceneOpen = true, isVisionSnapshotPending = true,
            latestFrameResult = null, lastSceneDescription = "", validatedHazards = emptyList()) }
    }

    fun onOneShotFrameAnalyzed(result: VisionFrameResult) {
        if (!_uiState.value.isVisionSnapshotPending) return
        val hazards = evaluateHazardsUseCase(result)
        val description = when {
            result.lowLight -> "Темно. Добавьте света и повторите"
            result.spatialHazards.isEmpty() && result.obstacles.isNotEmpty() &&
                result.obstacles.all { it.confidence < 0.55f } -> "Не уверен. Повторите съемку"
            else -> describeSceneUseCase(result)
        }
        _uiState.update {
            it.copy(
                isVisionSnapshotPending = false,
                latestFrameResult = result,
                validatedHazards = hazards.validatedHazards,
                lastSceneDescription = description
            )
        }
        audioPriorityRouter.route(description, AudioPriority.P3_ON_DEMAND)
    }

    fun onOneShotCaptureFailed(reason: String = DEFAULT_CAPTURE_ERROR_MESSAGE) {
        if (!_uiState.value.isVisionSnapshotPending) return
        _uiState.update { current ->
            current.copy(
                isVisionSnapshotPending = false,
                lastSceneDescription = reason
            )
        }
        audioPriorityRouter.route(reason, AudioPriority.P3_ON_DEMAND)
    }

    fun onFrameAnalyzed(result: VisionFrameResult) {
        viewModelScope.launch(defaultDispatcher) {
            val hazardsDecision = evaluateHazardsUseCase(result)
            val activeTelemetry = if (_uiState.value.isMockCaneActive) {
                mockCaneSource.telemetryFlow.value
            } else {
                bluetoothClient.telemetryFlow.value
            }
            val fusionDecision = evaluateSensorFusionUseCase(result, activeTelemetry)

            val useFusion = fusionDecision.spokenText != null &&
                (hazardsDecision.spokenText == null || fusionDecision.priority < hazardsDecision.priority)

            val textToSpeak: String?
            val isUrgent: Boolean

            if (useFusion) {
                textToSpeak = fusionDecision.spokenText
                isUrgent = fusionDecision.isUrgent
            } else {
                textToSpeak = hazardsDecision.spokenText
                isUrgent = hazardsDecision.isUrgent
            }

            if (textToSpeak != null) {
                speechOutput.speak(textToSpeak, isUrgent)
                if (isUrgent) {
                    hapticFeedbackService.vibrateUrgent()
                }
            }

            _uiState.update { current ->
                current.copy(
                    latestFrameResult = result,
                    validatedHazards = hazardsDecision.validatedHazards
                )
            }
        }
    }

    fun onTestCalibrationClicked() {
        bluetoothClient.triggerDemoOrReconnect()
    }

    override fun onCleared() {
        super.onCleared()
        voiceRouteJob?.cancel()
        indoorDemoController.stopDemo()
        routeEngine.stopRoute()
        audioPriorityRouter.reset()
        evaluateHazardsUseCase.reset()
        speechOutput.stop()
        mockCaneSource.disconnect()
        bluetoothClient.disconnect()
    }

    companion object {
        private const val LISTENING_VOICE_BANNER = "Слушаю адрес назначения..."
        private const val DEFAULT_CAPTURE_ERROR_MESSAGE = "Камера недоступна"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ArgusApplication
                MainViewModel(
                    evaluateHazardsUseCase = app.evaluateHazardsUseCase,
                    evaluateSensorFusionUseCase = app.evaluateSensorFusionUseCase,
                    bluetoothClient = app.caneBluetoothClient,
                    speechOutput = app.voiceAlertService,
                    hapticFeedbackService = app.hapticFeedbackService,
                    audioPriorityRouter = app.audioPriorityRouter,
                    routeEngine = app.routeEngine,
                    indoorDemoController = app.indoorDemoController,
                    routeProvider = app.routeProvider.takeIf { com.project.argus.BuildConfig.ORS_API_KEY.isNotBlank() },
                    mockCaneSource = app.mockCaneSource,
                    describeSceneUseCase = app.describeSceneUseCase
                )
            }
        }
    }
}
