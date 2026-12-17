package com.project.argus.ui.main

import com.project.argus.domain.audio.AudioPriorityRouter
import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.domain.bluetooth.CaneBluetoothClient
import com.project.argus.domain.bluetooth.MockCaneSource
import com.project.argus.domain.haptic.HapticFeedbackService
import com.project.argus.domain.model.BoundingBox2D
import com.project.argus.domain.model.CaneDirection
import com.project.argus.domain.model.CaneTelemetry
import com.project.argus.domain.model.DetectedObstacle
import com.project.argus.domain.model.DistanceCategory
import com.project.argus.domain.model.HorizontalZone
import com.project.argus.domain.model.SpatialHazard
import com.project.argus.domain.model.VisionFrameResult
import com.project.argus.domain.navigation.GeoPoint
import com.project.argus.domain.navigation.IndoorDemoController
import com.project.argus.domain.navigation.NavigationRoute
import com.project.argus.domain.navigation.RouteEngine
import com.project.argus.domain.navigation.RouteProvider
import com.project.argus.domain.navigation.RouteStep
import com.project.argus.domain.tts.SpeechOutput
import com.project.argus.domain.usecase.EvaluateHazardsUseCase
import com.project.argus.domain.usecase.EvaluateSensorFusionUseCase
import com.project.argus.ui.eyesfree.SonarDisplay
import com.project.argus.ui.eyesfree.SonarState
import com.project.argus.ui.eyesfree.sonarDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeSpeechOutput : SpeechOutput {
    val spokenMessages = mutableListOf<Pair<String, Boolean>>()
    var isStopped = false
    var currentlySpeaking = false

    override fun speak(text: String, urgent: Boolean) {
        spokenMessages.add(text to urgent)
    }

    override fun isSpeaking(): Boolean = currentlySpeaking

    override fun stop() {
        isStopped = true
        currentlySpeaking = false
    }
}

class FakeHapticFeedbackService : HapticFeedbackService {
    var urgentVibrationCount = 0

    override fun vibrateUrgent() {
        urgentVibrationCount++
    }
}

class FakeCaneBluetoothClient : CaneBluetoothClient {
    val _telemetryFlow = MutableStateFlow<CaneTelemetry?>(null)
    override val telemetryFlow: StateFlow<CaneTelemetry?> = _telemetryFlow.asStateFlow()

    val _connectionStatus = MutableStateFlow(BluetoothConnectionStatus.DISCONNECTED)
    override val connectionStatus: StateFlow<BluetoothConnectionStatus> = _connectionStatus.asStateFlow()

    var connectCalled = false
    var disconnectCalled = false
    var demoCalled = false

    override fun connect(targetAddress: String?) {
        connectCalled = true
        _connectionStatus.value = BluetoothConnectionStatus.CONNECTED
    }

    override fun disconnect() {
        disconnectCalled = true
        _connectionStatus.value = BluetoothConnectionStatus.DISCONNECTED
    }

    override fun triggerDemoOrReconnect() {
        demoCalled = true
        _telemetryFlow.value = CaneTelemetry(distanceCm = 28, direction = CaneDirection.LEFT)
    }
}

/**
 * Unit tests for [MainViewModel] verifying UI state management,
 * permission flows, vision frame handling, Bluetooth telemetry, Sensor Fusion, and Russian speech.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var fakeSpeechOutput: FakeSpeechOutput
    private lateinit var fakeHapticFeedbackService: FakeHapticFeedbackService
    private lateinit var fakeBluetoothClient: FakeCaneBluetoothClient
    private lateinit var evaluateHazardsUseCase: EvaluateHazardsUseCase
    private lateinit var evaluateSensorFusionUseCase: EvaluateSensorFusionUseCase
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeSpeechOutput = FakeSpeechOutput()
        fakeHapticFeedbackService = FakeHapticFeedbackService()
        fakeBluetoothClient = FakeCaneBluetoothClient()
        evaluateHazardsUseCase = EvaluateHazardsUseCase()
        evaluateSensorFusionUseCase = EvaluateSensorFusionUseCase()
        viewModel = MainViewModel(
            evaluateHazardsUseCase = evaluateHazardsUseCase,
            evaluateSensorFusionUseCase = evaluateSensorFusionUseCase,
            bluetoothClient = fakeBluetoothClient,
            speechOutput = fakeSpeechOutput,
            hapticFeedbackService = fakeHapticFeedbackService,
            defaultDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial uiState has no camera permission and is not scanning`() {
        val state = viewModel.uiState.value
        assertFalse(state.hasCameraPermission)
        assertFalse(state.isScanning)
        assertNull(state.latestFrameResult)
        assertTrue(state.validatedHazards.isEmpty())
        assertTrue(fakeBluetoothClient.connectCalled)
    }

    @Test
    fun `camera permission granted enables scanning and speaks activation prompt`() {
        viewModel.onCameraPermissionResult(granted = true)

        val state = viewModel.uiState.value
        assertTrue(state.hasCameraPermission)
        assertTrue(state.isScanning)

        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertEquals("Камера доступна для описания по запросу.", fakeSpeechOutput.spokenMessages[0].first)
        assertFalse(fakeSpeechOutput.spokenMessages[0].second)
    }

    @Test
    fun `camera permission denied disables scanning and speaks warning prompt`() {
        viewModel.onCameraPermissionResult(granted = false)

        val state = viewModel.uiState.value
        assertFalse(state.hasCameraPermission)
        assertFalse(state.isScanning)

        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertEquals("Без доступа к камере описание недоступно. Маршруты работают.", fakeSpeechOutput.spokenMessages[0].first)
    }

    @Test
    fun `initial permission check when granted speaks ready only once`() {
        viewModel.onInitialPermissionCheck(granted = true)
        viewModel.onInitialPermissionCheck(granted = true)

        val state = viewModel.uiState.value
        assertTrue(state.hasCameraPermission)
        assertTrue(state.isScanning)

        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertEquals("Система Argus готова к работе.", fakeSpeechOutput.spokenMessages[0].first)
    }

    @Test
    fun `onFrameAnalyzed dispatches speech and updates uiState with latest frame and validated hazards`() = runTest {
        val frame = VisionFrameResult(
            spatialHazards = listOf(SpatialHazard.WallProximity(0.85f)),
            obstacles = emptyList(),
            frameWidth = 1000,
            frameHeight = 1000
        )

        viewModel.onFrameAnalyzed(frame)

        val state = viewModel.uiState.value
        assertEquals(frame, state.latestFrameResult)
        assertEquals(1, state.validatedHazards.size)
        assertTrue(state.validatedHazards[0] is SpatialHazard.WallProximity)

        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertEquals("Внимание, стена прямо по курсу!", fakeSpeechOutput.spokenMessages[0].first)
        assertTrue("Wall warning should be urgent", fakeSpeechOutput.spokenMessages[0].second)
    }

    @Test
    fun `critical cane distance triggers immediate urgent speech alert`() = runTest {
        val criticalTelemetry = CaneTelemetry(distanceCm = 24, direction = CaneDirection.CENTER)
        fakeBluetoothClient._telemetryFlow.value = criticalTelemetry

        val state = viewModel.uiState.value
        assertEquals(24, state.caneDistanceCm)
        assertEquals(CaneDirection.CENTER, state.caneDirection)

        assertTrue(fakeSpeechOutput.spokenMessages.any {
            it.first.contains("24 см") && it.second
        })
    }

    @Test
    fun `side conflict between cane direction and camera obstacle triggers sensor fusion speech`() = runTest {
        val telemetry = CaneTelemetry(distanceCm = 60, direction = CaneDirection.LEFT)
        fakeBluetoothClient._telemetryFlow.value = telemetry

        val frame = VisionFrameResult(
            obstacles = listOf(
                DetectedObstacle(
                    id = 1,
                    label = "chair",
                    confidence = 0.9f,
                    boundingBox = BoundingBox2D(0f, 0f, 200f, 200f),
                    zone = HorizontalZone.LEFT,
                    estimatedDistanceCategory = DistanceCategory.MEDIUM
                )
            ),
            frameWidth = 1000,
            frameHeight = 1000
        )

        viewModel.onFrameAnalyzed(frame)

        assertTrue(fakeSpeechOutput.spokenMessages.any {
            it.first == "Осторожно, слева преграда!" && it.second
        })
    }

    @Test
    fun `onTestCalibrationClicked triggers demo or reconnect on bluetooth client`() {
        viewModel.onTestCalibrationClicked()
        assertTrue(fakeBluetoothClient.demoCalled)
    }

    @Test
    fun `onBluetoothPermissionResult updates permission status and triggers reconnect when granted`() {
        fakeBluetoothClient.connectCalled = false
        fakeBluetoothClient._connectionStatus.value = BluetoothConnectionStatus.PERMISSION_REQUIRED

        viewModel.onBluetoothPermissionResult(granted = false)
        assertEquals(BluetoothConnectionStatus.PERMISSION_REQUIRED, viewModel.uiState.value.bluetoothStatus)
        assertFalse(fakeBluetoothClient.connectCalled)

        viewModel.onBluetoothPermissionResult(granted = true)
        assertTrue(fakeBluetoothClient.connectCalled)
    }

    @Test
    fun `unified priority picks side fusion over wall proximity`() = runTest {
        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 60, direction = CaneDirection.RIGHT)
        val frame = VisionFrameResult(
            spatialHazards = listOf(SpatialHazard.WallProximity(0.9f)),
            obstacles = listOf(
                DetectedObstacle(
                    id = 1,
                    label = "chair",
                    confidence = 0.9f,
                    boundingBox = BoundingBox2D(700f, 200f, 950f, 700f),
                    zone = HorizontalZone.RIGHT,
                    estimatedDistanceCategory = DistanceCategory.MEDIUM
                )
            ),
            frameWidth = 1000,
            frameHeight = 1000
        )

        viewModel.onFrameAnalyzed(frame)

        assertTrue(fakeSpeechOutput.spokenMessages.any {
            it.first == "Осторожно, справа преграда!" && it.second
        })
    }

    @Test
    fun `unified priority picks doorway over medium center obstacle`() = runTest {
        val frame = VisionFrameResult(
            spatialHazards = listOf(SpatialHazard.DoorAhead(0.8f)),
            obstacles = listOf(
                DetectedObstacle(
                    id = 1,
                    label = "chair",
                    confidence = 0.9f,
                    boundingBox = BoundingBox2D(350f, 250f, 650f, 750f),
                    zone = HorizontalZone.CENTER,
                    estimatedDistanceCategory = DistanceCategory.MEDIUM
                )
            ),
            frameWidth = 1000,
            frameHeight = 1000
        )

        viewModel.onFrameAnalyzed(frame)

        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertEquals("Впереди дверной проем", fakeSpeechOutput.spokenMessages[0].first)
        assertFalse(fakeSpeechOutput.spokenMessages[0].second)
    }

    @Test
    fun `unified priority picks critical sonar over wall proximity`() = runTest {
        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 25, direction = CaneDirection.CENTER)
        fakeSpeechOutput.spokenMessages.clear()

        val frame = VisionFrameResult(
            spatialHazards = listOf(SpatialHazard.WallProximity(0.9f)),
            frameWidth = 1000,
            frameHeight = 1000
        )

        viewModel.onFrameAnalyzed(frame)

        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertEquals("Внимание, близко препятствие: 25 см!", fakeSpeechOutput.spokenMessages[0].first)
        assertTrue(fakeSpeechOutput.spokenMessages[0].second)
    }

    @Test
    fun `urgent alerts trigger haptic feedback across sonar wall and side fusion`() = runTest {
        // 1. Critical sonar via telemetry stream
        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 22, direction = CaneDirection.CENTER)
        assertEquals(1, fakeHapticFeedbackService.urgentVibrationCount)

        // 2. Wall proximity via camera frame (when sonar is safe)
        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 90, direction = CaneDirection.CENTER)
        viewModel.onFrameAnalyzed(
            VisionFrameResult(
                spatialHazards = listOf(SpatialHazard.WallProximity(0.88f)),
                frameWidth = 1000,
                frameHeight = 1000
            )
        )
        assertEquals(2, fakeHapticFeedbackService.urgentVibrationCount)

        // 3. Side Sensor Fusion conflict via camera frame + cane tilt
        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 80, direction = CaneDirection.LEFT)
        viewModel.onFrameAnalyzed(
            VisionFrameResult(
                obstacles = listOf(
                    DetectedObstacle(
                        id = 2,
                        label = "chair",
                        confidence = 0.9f,
                        boundingBox = BoundingBox2D(40f, 200f, 260f, 700f),
                        zone = HorizontalZone.LEFT,
                        estimatedDistanceCategory = DistanceCategory.MEDIUM
                    )
                ),
                frameWidth = 1000,
                frameHeight = 1000
            )
        )
        assertEquals(3, fakeHapticFeedbackService.urgentVibrationCount)
    }

    @Test
    fun `non urgent alerts speak without triggering haptic feedback`() = runTest {
        // 1. Doorway ahead (non-urgent)
        viewModel.onFrameAnalyzed(
            VisionFrameResult(
                spatialHazards = listOf(SpatialHazard.DoorAhead(0.82f)),
                frameWidth = 1000,
                frameHeight = 1000
            )
        )
        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertFalse(fakeSpeechOutput.spokenMessages.last().second)
        assertEquals(0, fakeHapticFeedbackService.urgentVibrationCount)

        // 2. Medium center obstacle (non-urgent corridor guidance)
        viewModel.onFrameAnalyzed(
            VisionFrameResult(
                obstacles = listOf(
                    DetectedObstacle(
                        id = 3,
                        label = "chair",
                        confidence = 0.9f,
                        boundingBox = BoundingBox2D(360f, 250f, 640f, 750f),
                        zone = HorizontalZone.CENTER,
                        estimatedDistanceCategory = DistanceCategory.MEDIUM
                    )
                ),
                frameWidth = 1000,
                frameHeight = 1000
            )
        )
        assertEquals(2, fakeSpeechOutput.spokenMessages.size)
        assertFalse(fakeSpeechOutput.spokenMessages.last().second)
        assertEquals(0, fakeHapticFeedbackService.urgentVibrationCount)
    }

    @Test
    fun `near center low risk obstacle speaks non urgently without triggering haptic feedback`() = runTest {
        viewModel.onFrameAnalyzed(
            VisionFrameResult(
                obstacles = listOf(
                    DetectedObstacle(
                        id = 0,
                        label = "sports ball",
                        confidence = 0.88f,
                        boundingBox = BoundingBox2D(300f, 250f, 700f, 650f),
                        zone = HorizontalZone.CENTER,
                        estimatedDistanceCategory = DistanceCategory.NEAR
                    )
                ),
                frameWidth = 1000,
                frameHeight = 1000
            )
        )

        assertEquals(1, fakeSpeechOutput.spokenMessages.size)
        assertEquals("Прямо мяч, обойдите слева", fakeSpeechOutput.spokenMessages[0].first)
        assertFalse(fakeSpeechOutput.spokenMessages[0].second)
        assertEquals(0, fakeHapticFeedbackService.urgentVibrationCount)
    }

    @Test
    fun `only explicit simulation replaces real telemetry and reopening clears the old warning`() = runTest {
        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 87, direction = CaneDirection.LEFT)
        advanceUntilIdle()
        viewModel.onMockDistanceChanged(45)
        viewModel.onMockDirectionChanged(CaneDirection.RIGHT)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isMockCaneActive)
        assertEquals(87, viewModel.uiState.value.caneDistanceCm)
        assertEquals(CaneDirection.LEFT, viewModel.uiState.value.caneDirection)

        viewModel.toggleMockCane(true)
        advanceUntilIdle()
        assertEquals(70, viewModel.uiState.value.caneDistanceCm)
        viewModel.onIndoorDemoButtonClicked()
        viewModel.onMockDistanceChanged(45)
        advanceUntilIdle()
        assertEquals("Стоп, препятствие 45 см" to true, fakeSpeechOutput.spokenMessages.last())
        viewModel.toggleMockCane(false)
        advanceUntilIdle()
        assertEquals(87, viewModel.uiState.value.caneDistanceCm)
        viewModel.toggleMockCane(true)
        advanceUntilIdle()
        assertEquals(70, viewModel.uiState.value.caneDistanceCm)
        viewModel.onMockDistanceChanged(-1)
        advanceUntilIdle()
        assertEquals(SonarDisplay(SonarState.NO_ECHO), viewModel.uiState.value.sonarDisplay())
    }

    @Test
    fun `mockCaneSource below 60cm routes P1 urgent alert and updates uiState`() = runTest {
        viewModel.toggleMockCane(enabled = true)
        assertTrue(viewModel.uiState.value.isMockCaneActive)
        assertEquals(BluetoothConnectionStatus.DEMO_MODE, viewModel.uiState.value.bluetoothStatus)

        viewModel.onMockDirectionChanged(CaneDirection.RIGHT)
        assertEquals(CaneDirection.RIGHT, viewModel.uiState.value.caneDirection)

        viewModel.onMockDistanceChanged(42)
        advanceUntilIdle()
        assertEquals(42, viewModel.uiState.value.caneDistanceCm)
        assertEquals(42, viewModel.uiState.value.mockDistanceCm)
        assertEquals("Стоп, препятствие 42 см" to true, fakeSpeechOutput.spokenMessages.last())
        assertEquals(1, fakeHapticFeedbackService.urgentVibrationCount)
    }

    @Test
    fun `onIndoorDemoButtonClicked starts demo then advances steps and onStopRouteClicked stops it`() = runTest {
        viewModel.onIndoorDemoButtonClicked()
        assertTrue(viewModel.uiState.value.isIndoorDemoActive)
        assertTrue(viewModel.uiState.value.routeProgress.isActive)
        assertEquals(0, viewModel.uiState.value.routeProgress.currentStepIndex)

        viewModel.onIndoorDemoButtonClicked()
        assertEquals(1, viewModel.uiState.value.routeProgress.currentStepIndex)

        viewModel.onStopRouteClicked()
        assertFalse(viewModel.uiState.value.isIndoorDemoActive)
        assertFalse(viewModel.uiState.value.routeProgress.isActive)
        assertEquals("Маршрут остановлен" to false, fakeSpeechOutput.spokenMessages.last())
    }

    @Test
    fun `onVoiceDestinationRecognized starts online route when RouteProvider succeeds`() = runTest {
        val fakeRouteProvider = object : RouteProvider {
            override suspend fun geocodeDestination(query: String, focus: GeoPoint): Result<GeoPoint> {
                return Result.success(GeoPoint(42.8762, 74.6146))
            }

            override suspend fun fetchWalkingRoute(
                start: GeoPoint,
                destination: GeoPoint,
                destinationName: String
            ): Result<NavigationRoute> {
                return Result.success(
                    NavigationRoute(
                        destinationName = destinationName,
                        steps = listOf(
                            RouteStep("Идите прямо 200 метров до ЦУМа", 200.0, destination)
                        ),
                        totalDistanceMeters = 200.0
                    )
                )
            }
        }

        val navVm = MainViewModel(
            evaluateHazardsUseCase = evaluateHazardsUseCase,
            evaluateSensorFusionUseCase = evaluateSensorFusionUseCase,
            bluetoothClient = fakeBluetoothClient,
            speechOutput = fakeSpeechOutput,
            hapticFeedbackService = fakeHapticFeedbackService,
            routeProvider = fakeRouteProvider,
            defaultDispatcher = testDispatcher
        )

        navVm.onVoiceListeningChanged(true)
        assertTrue(navVm.uiState.value.isListeningVoice)

        navVm.onVoiceDestinationRecognized("ЦУМ")
        assertFalse(navVm.uiState.value.routeProgress.isActive)
        assertFalse(navVm.uiState.value.isIndoorDemoActive)
        assertTrue(navVm.uiState.value.statusBanner.startsWith("Геопозиция недоступна"))

        navVm.onLocationUpdated(GeoPoint(42.8812, 74.6123))
        navVm.onVoiceDestinationRecognized("ЦУМ")
        assertFalse(navVm.uiState.value.isListeningVoice)
        assertTrue(navVm.uiState.value.routeProgress.isActive)
        assertEquals("ЦУМ", navVm.uiState.value.routeProgress.destinationName)
        assertTrue(fakeSpeechOutput.spokenMessages.any { it.first.contains("Маршрут до ЦУМ") && !it.second })
    }

    @Test
    fun `onVoiceDestinationRecognized reports lookup failure and leaves offline demo available on request`() = runTest {
        val failingProvider = object : RouteProvider {
            override suspend fun geocodeDestination(query: String, focus: GeoPoint): Result<GeoPoint> {
                return Result.failure(IllegalStateException("ORS API key is not configured"))
            }

            override suspend fun fetchWalkingRoute(
                start: GeoPoint,
                destination: GeoPoint,
                destinationName: String
            ): Result<NavigationRoute> {
                return Result.failure(IllegalStateException("Offline"))
            }
        }

        val offlineVm = MainViewModel(
            evaluateHazardsUseCase = evaluateHazardsUseCase,
            evaluateSensorFusionUseCase = evaluateSensorFusionUseCase,
            bluetoothClient = fakeBluetoothClient,
            speechOutput = fakeSpeechOutput,
            hapticFeedbackService = fakeHapticFeedbackService,
            routeProvider = failingProvider,
            defaultDispatcher = testDispatcher
        )

        offlineVm.onLocationUpdated(GeoPoint(42.8812, 74.6123))
        offlineVm.onVoiceDestinationRecognized("Филармония")

        assertFalse(offlineVm.uiState.value.isIndoorDemoActive)
        assertFalse(offlineVm.uiState.value.routeProgress.isActive)
        assertEquals(
            "Не удалось найти адрес. Можно включить демо-маршрут",
            offlineVm.uiState.value.statusBanner
        )
        assertEquals(offlineVm.uiState.value.statusBanner to false, fakeSpeechOutput.spokenMessages.last())

        offlineVm.onIndoorDemoButtonClicked()
        assertTrue(offlineVm.uiState.value.isIndoorDemoActive)
        assertTrue(offlineVm.uiState.value.routeProgress.isActive)
        assertEquals("Дубовый парк", offlineVm.uiState.value.routeProgress.destinationName)
    }

    @Test
    fun `onDescribeAheadRequested without camera permission speaks camera prompt`() = runTest {
        viewModel.onDescribeAheadRequested()

        assertFalse(viewModel.uiState.value.isVisionSnapshotPending)
        assertEquals("Нужен доступ к камере" to false, fakeSpeechOutput.spokenMessages.last())
    }

    @Test
    fun `onDescribeAheadRequested queues one shot snapshot and speaks P3 scene description`() = runTest {
        viewModel.onInitialPermissionCheck(granted = true)
        fakeSpeechOutput.spokenMessages.clear()

        viewModel.onDescribeAheadRequested()
        assertTrue(viewModel.uiState.value.isVisionSnapshotPending)

        viewModel.onOneShotFrameAnalyzed(
            VisionFrameResult(
                spatialHazards = listOf(SpatialHazard.DoorAhead(0.82f)),
                obstacles = listOf(
                    DetectedObstacle(
                        id = 0,
                        label = "chair",
                        confidence = 0.88f,
                        boundingBox = BoundingBox2D(220f, 180f, 420f, 420f),
                        zone = HorizontalZone.CENTER,
                        estimatedDistanceCategory = DistanceCategory.MEDIUM
                    )
                ),
                frameWidth = 640,
                frameHeight = 480,
                timestamp = 1_000L
            )
        )

        assertFalse(viewModel.uiState.value.isVisionSnapshotPending)
        assertEquals("Впереди дверной проем, прямо рядом стул", viewModel.uiState.value.lastSceneDescription)
        assertEquals("Впереди дверной проем, прямо рядом стул" to false, fakeSpeechOutput.spokenMessages.last())
    }

    @Test
    fun `onOneShotFrameAnalyzed P3 never interrupts active P1 critical sonar alert`() = runTest {
        viewModel.onInitialPermissionCheck(granted = true)
        fakeSpeechOutput.spokenMessages.clear()

        // Trigger P1 critical sonar alert via MockCaneSource
        viewModel.toggleMockCane(enabled = true)
        viewModel.onMockDistanceChanged(30)
        fakeSpeechOutput.currentlySpeaking = true
        assertEquals("Стоп, препятствие 30 см" to true, fakeSpeechOutput.spokenMessages.last())

        viewModel.onDescribeAheadRequested()
        // On-demand P3 frame arrives while P1 is protected/speaking -> updates text in UI, does NOT interrupt P1
        viewModel.onOneShotFrameAnalyzed(
            VisionFrameResult(
                obstacles = listOf(
                    DetectedObstacle(
                        id = 0,
                        label = "person",
                        confidence = 0.90f,
                        boundingBox = BoundingBox2D(200f, 100f, 440f, 450f),
                        zone = HorizontalZone.CENTER,
                        estimatedDistanceCategory = DistanceCategory.MEDIUM
                    )
                ),
                frameWidth = 640,
                frameHeight = 480
            )
        )

        assertEquals("Прямо рядом человек", viewModel.uiState.value.lastSceneDescription)
        assertEquals("Стоп, препятствие 30 см" to true, fakeSpeechOutput.spokenMessages.last())
    }

    @Test
    fun `onOneShotCaptureFailed resets pending snapshot updates description and speaks P3 error`() = runTest {
        viewModel.onInitialPermissionCheck(granted = true)
        fakeSpeechOutput.spokenMessages.clear()

        viewModel.onDescribeAheadRequested()
        assertTrue(viewModel.uiState.value.isVisionSnapshotPending)

        viewModel.onOneShotCaptureFailed()

        assertFalse(viewModel.uiState.value.isVisionSnapshotPending)
        assertEquals("Камера недоступна", viewModel.uiState.value.lastSceneDescription)
        assertEquals("Камера недоступна" to false, fakeSpeechOutput.spokenMessages.last())
    }

    @Test
    fun `onOneShotCaptureFailed P3 error does not interrupt active P1 critical sonar alert`() = runTest {
        viewModel.onInitialPermissionCheck(granted = true)
        fakeSpeechOutput.spokenMessages.clear()

        viewModel.toggleMockCane(enabled = true)
        viewModel.onMockDistanceChanged(28)
        advanceUntilIdle()
        fakeSpeechOutput.currentlySpeaking = true
        assertEquals("Стоп, препятствие 28 см" to true, fakeSpeechOutput.spokenMessages.last())

        viewModel.onDescribeAheadRequested()
        assertTrue(viewModel.uiState.value.isVisionSnapshotPending)

        viewModel.onOneShotCaptureFailed("Камера недоступна")

        assertFalse(viewModel.uiState.value.isVisionSnapshotPending)
        assertEquals("Камера недоступна", viewModel.uiState.value.lastSceneDescription)
        assertEquals("Стоп, препятствие 28 см" to true, fakeSpeechOutput.spokenMessages.last())
    }

    @Test
    fun `onVoiceListeningChanged false clears listening banner while preserving active route banner`() = runTest {
        viewModel.onVoiceListeningChanged(true)
        assertTrue(viewModel.uiState.value.isListeningVoice)
        assertEquals("Слушаю адрес назначения...", viewModel.uiState.value.statusBanner)

        viewModel.onVoiceListeningChanged(false)
        assertFalse(viewModel.uiState.value.isListeningVoice)
        assertEquals("", viewModel.uiState.value.statusBanner)

        viewModel.onIndoorDemoButtonClicked()
        assertEquals("Демо-маршрут по Бишкеку", viewModel.uiState.value.statusBanner)

        viewModel.onVoiceListeningChanged(false)
        assertEquals("Демо-маршрут по Бишкеку", viewModel.uiState.value.statusBanner)
    }

    @Test
    fun `p1 sonar at 49cm preempts active P2 route prompt and P3 scene description with phone haptic`() = runTest {
        var nowMs = 1_000L
        val router = AudioPriorityRouter(
            speechOutput = fakeSpeechOutput,
            hapticFeedbackService = fakeHapticFeedbackService,
            clock = { nowMs }
        )
        val routeEngine = RouteEngine(router)
        val demoController = IndoorDemoController(routeEngine)
        val timedVm = MainViewModel(
            evaluateHazardsUseCase = evaluateHazardsUseCase,
            evaluateSensorFusionUseCase = evaluateSensorFusionUseCase,
            bluetoothClient = fakeBluetoothClient,
            speechOutput = fakeSpeechOutput,
            hapticFeedbackService = fakeHapticFeedbackService,
            defaultDispatcher = testDispatcher,
            audioPriorityRouter = router,
            routeEngine = routeEngine,
            indoorDemoController = demoController
        )

        timedVm.onInitialPermissionCheck(granted = true)
        fakeSpeechOutput.spokenMessages.clear()

        // Active P2 navigation speaking -> 49 cm P1 preempts with urgent speech + vibration
        timedVm.onIndoorDemoButtonClicked()
        fakeSpeechOutput.currentlySpeaking = true
        timedVm.toggleMockCane(enabled = true)
        timedVm.onMockDistanceChanged(49)
        advanceUntilIdle()

        assertEquals("Стоп, препятствие 49 см" to true, fakeSpeechOutput.spokenMessages.last())
        assertEquals(1, fakeHapticFeedbackService.urgentVibrationCount)

        // Move back to safe distance, wait > 1500 ms, speak P3 scene description -> 49 cm P1 preempts again
        timedVm.onMockDistanceChanged(70)
        advanceUntilIdle()
        nowMs += 1_600L
        fakeSpeechOutput.currentlySpeaking = false

        timedVm.onInitialPermissionCheck(true)
        timedVm.onDescribeAheadRequested()
        timedVm.onOneShotFrameAnalyzed(
            VisionFrameResult(
                obstacles = listOf(
                    DetectedObstacle(
                        id = 0,
                        label = "person",
                        confidence = 0.91f,
                        boundingBox = BoundingBox2D(200f, 100f, 440f, 450f),
                        zone = HorizontalZone.CENTER,
                        estimatedDistanceCategory = DistanceCategory.MEDIUM
                    )
                ),
                frameWidth = 640,
                frameHeight = 480
            )
        )
        advanceUntilIdle()
        assertEquals("Прямо рядом человек" to false, fakeSpeechOutput.spokenMessages.last())
        fakeSpeechOutput.currentlySpeaking = true

        timedVm.onMockDistanceChanged(49)
        advanceUntilIdle()
        assertEquals("Стоп, препятствие 49 см" to true, fakeSpeechOutput.spokenMessages.last())
        assertEquals(2, fakeHapticFeedbackService.urgentVibrationCount)
    }

    @Test
    fun `bluetooth lifecycle transitions noPacket to noEcho to disconnect hides stale reading and reconnect restores`() = runTest {
        assertEquals(BluetoothConnectionStatus.CONNECTED, viewModel.uiState.value.bluetoothStatus)
        assertEquals(SonarDisplay(SonarState.NO_DATA), viewModel.uiState.value.sonarDisplay())

        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = -1, direction = CaneDirection.CENTER)
        advanceUntilIdle()
        assertEquals(SonarDisplay(SonarState.NO_ECHO), viewModel.uiState.value.sonarDisplay())

        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 49, direction = CaneDirection.LEFT)
        advanceUntilIdle()
        assertEquals(SonarDisplay(SonarState.CRITICAL, 49), viewModel.uiState.value.sonarDisplay())

        fakeBluetoothClient.disconnect()
        advanceUntilIdle()
        assertEquals(BluetoothConnectionStatus.DISCONNECTED, viewModel.uiState.value.bluetoothStatus)
        assertEquals(SonarDisplay(SonarState.NO_DATA), viewModel.uiState.value.sonarDisplay())

        fakeBluetoothClient.connect()
        fakeBluetoothClient._telemetryFlow.value = CaneTelemetry(distanceCm = 60, direction = CaneDirection.RIGHT)
        advanceUntilIdle()
        assertEquals(BluetoothConnectionStatus.CONNECTED, viewModel.uiState.value.bluetoothStatus)
        assertEquals(SonarDisplay(SonarState.MEASURED, 60), viewModel.uiState.value.sonarDisplay())
    }

    @Test
    fun `manual route entry demo step stop route and camera permission deny then retry grant`() = runTest {
        val manualProvider = object : RouteProvider {
            override suspend fun geocodeDestination(query: String, focus: GeoPoint): Result<GeoPoint> {
                return Result.success(GeoPoint(42.8780, 74.6065))
            }

            override suspend fun fetchWalkingRoute(
                start: GeoPoint,
                destination: GeoPoint,
                destinationName: String
            ): Result<NavigationRoute> {
                return Result.success(
                    NavigationRoute(
                        destinationName = destinationName,
                        steps = listOf(RouteStep("Идите прямо 150 метров до Дубового парка", 150.0, destination)),
                        totalDistanceMeters = 150.0
                    )
                )
            }
        }
        val flowVm = MainViewModel(
            evaluateHazardsUseCase = evaluateHazardsUseCase,
            evaluateSensorFusionUseCase = evaluateSensorFusionUseCase,
            bluetoothClient = fakeBluetoothClient,
            speechOutput = fakeSpeechOutput,
            hapticFeedbackService = fakeHapticFeedbackService,
            routeProvider = manualProvider,
            defaultDispatcher = testDispatcher
        )

        // Blank manual destination -> P3 warning, no route started
        flowVm.onVoiceDestinationRecognized("   ")
        assertFalse(flowVm.uiState.value.routeProgress.isActive)
        assertEquals("Пункт назначения не распознан" to false, fakeSpeechOutput.spokenMessages.last())

        // Valid manual destination -> trims query, activates route, stop clears banner and route
        flowVm.onLocationUpdated(GeoPoint(42.8812, 74.6123))
        flowVm.onVoiceDestinationRecognized("  Дубовый парк  ")
        advanceUntilIdle()
        assertTrue(flowVm.uiState.value.routeProgress.isActive)
        assertEquals("Дубовый парк", flowVm.uiState.value.routeProgress.destinationName)
        assertEquals("Маршрут: Дубовый парк", flowVm.uiState.value.statusBanner)

        flowVm.onStopRouteClicked()
        assertFalse(flowVm.uiState.value.routeProgress.isActive)
        assertEquals("", flowVm.uiState.value.statusBanner)

        // Indoor demo step progression and stop
        flowVm.onIndoorDemoButtonClicked()
        assertEquals(0, flowVm.uiState.value.routeProgress.currentStepIndex)
        flowVm.onIndoorDemoButtonClicked()
        assertEquals(1, flowVm.uiState.value.routeProgress.currentStepIndex)
        flowVm.onStopRouteClicked()
        assertFalse(flowVm.uiState.value.isIndoorDemoActive)
        assertEquals("", flowVm.uiState.value.statusBanner)

        // Camera permission denied -> describe blocked -> retry granted -> snapshot queued and analyzed
        flowVm.onCameraPermissionResult(granted = false)
        assertFalse(flowVm.uiState.value.hasCameraPermission)
        flowVm.onDescribeAheadRequested()
        assertFalse(flowVm.uiState.value.isVisionSnapshotPending)
        assertEquals("Нужен доступ к камере" to false, fakeSpeechOutput.spokenMessages.last())

        flowVm.onCameraPermissionResult(granted = true)
        assertTrue(flowVm.uiState.value.hasCameraPermission)
        flowVm.onDescribeAheadRequested()
        assertTrue(flowVm.uiState.value.isVisionSnapshotPending)

        flowVm.onOneShotFrameAnalyzed(VisionFrameResult(frameWidth = 640, frameHeight = 480))
        advanceUntilIdle()
        assertFalse(flowVm.uiState.value.isVisionSnapshotPending)
        assertEquals("Не удалось распознать объекты впереди", flowVm.uiState.value.lastSceneDescription)
    }

    @Test
    fun `onLocationUpdated uses live GPS origin for route building and disables active indoor demo`() = runTest {
        var capturedFocus: GeoPoint? = null
        var capturedStart: GeoPoint? = null
        val livePoint = GeoPoint(latitude = 42.8812, longitude = 74.6123)
        val destinationPoint = GeoPoint(latitude = 42.8762, longitude = 74.6146)

        val capturingProvider = object : RouteProvider {
            override suspend fun geocodeDestination(query: String, focus: GeoPoint): Result<GeoPoint> {
                capturedFocus = focus
                return Result.success(destinationPoint)
            }

            override suspend fun fetchWalkingRoute(
                start: GeoPoint,
                destination: GeoPoint,
                destinationName: String
            ): Result<NavigationRoute> {
                capturedStart = start
                return Result.success(
                    NavigationRoute(
                        destinationName = destinationName,
                        steps = listOf(RouteStep("Идите прямо 180 метров до ЦУМа", 180.0, destination)),
                        totalDistanceMeters = 180.0
                    )
                )
            }
        }

        val gpsVm = MainViewModel(
            evaluateHazardsUseCase = evaluateHazardsUseCase,
            evaluateSensorFusionUseCase = evaluateSensorFusionUseCase,
            bluetoothClient = fakeBluetoothClient,
            speechOutput = fakeSpeechOutput,
            hapticFeedbackService = fakeHapticFeedbackService,
            routeProvider = capturingProvider,
            defaultDispatcher = testDispatcher
        )

        gpsVm.onIndoorDemoButtonClicked()
        assertTrue(gpsVm.uiState.value.isIndoorDemoActive)

        gpsVm.onLocationUpdated(livePoint)
        gpsVm.onVoiceDestinationRecognized("ЦУМ")
        advanceUntilIdle()

        assertEquals(livePoint, capturedFocus)
        assertEquals(livePoint, capturedStart)
        assertTrue(gpsVm.uiState.value.routeProgress.isActive)
        assertEquals("ЦУМ", gpsVm.uiState.value.routeProgress.destinationName)
        assertFalse("Active indoor demo must stop when live online route starts", gpsVm.uiState.value.isIndoorDemoActive)
    }

    @Test
    fun `each scene request needs a fresh frame and ignores late callbacks`() = runTest {
        viewModel.onInitialPermissionCheck(true)
        viewModel.onDescribeAheadRequested()
        val frame = VisionFrameResult(frameWidth = 640, frameHeight = 480)
        viewModel.onOneShotFrameAnalyzed(frame)
        viewModel.onOneShotCaptureFailed("late")
        assertFalse(viewModel.uiState.value.lastSceneDescription == "late")
        viewModel.onDescribeAheadRequested()
        assertTrue(viewModel.uiState.value.isVisionSnapshotPending)
        viewModel.onCameraPermissionResult(false)
        assertFalse(viewModel.uiState.value.isVisionSnapshotPending)
        viewModel.onOneShotFrameAnalyzed(frame.copy(frameWidth = 800))
        assertNull(viewModel.uiState.value.latestFrameResult)
    }

    @Test fun restartResetsMockTelemetryRouteAndOutstandingCapture() = runTest {
        viewModel.restartDemo()
        viewModel.onIndoorDemoButtonClicked()
        viewModel.onMockDistanceChanged(45)
        viewModel.onMockDirectionChanged(CaneDirection.RIGHT)
        viewModel.onInitialPermissionCheck(true)
        viewModel.onDescribeAheadRequested()
        viewModel.restartDemo()
        viewModel.onOneShotFrameAnalyzed(VisionFrameResult())
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state.isIndoorDemoActive && state.isMockCaneActive)
        assertEquals(70, state.caneDistanceCm)
        assertEquals(CaneDirection.CENTER, state.caneDirection)
        assertEquals(0, state.routeProgress.currentStepIndex)
        assertFalse(state.isSceneOpen)
        assertTrue(state.lastSceneDescription.isEmpty())
    }

    @Test fun darkFrameAndClosedSceneDoNotReusePreviousResults() = runTest {
        viewModel.onInitialPermissionCheck(true)
        viewModel.onDescribeAheadRequested()
        viewModel.onOneShotFrameAnalyzed(VisionFrameResult(lowLight = true))
        assertEquals("Темно. Добавьте света и повторите", viewModel.uiState.value.lastSceneDescription)
        viewModel.onDescribeAheadRequested()
        viewModel.closeScene()
        viewModel.onOneShotCaptureFailed("late")
        assertFalse(viewModel.uiState.value.isSceneOpen)
        assertTrue(viewModel.uiState.value.lastSceneDescription.isEmpty())
    }
}
