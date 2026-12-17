package com.project.argus

import android.app.Application
import android.os.SystemClock
import com.project.argus.data.bluetooth.BluetoothCaneClient
import com.project.argus.data.haptic.AndroidHapticFeedbackService
import com.project.argus.data.navigation.OpenRouteServiceClient
import com.project.argus.data.tts.AndroidVoiceAlertService
import com.project.argus.domain.audio.AudioPriorityRouter
import com.project.argus.domain.bluetooth.CaneBluetoothClient
import com.project.argus.domain.bluetooth.MockCaneSource
import com.project.argus.domain.haptic.HapticFeedbackService
import com.project.argus.domain.navigation.IndoorDemoController
import com.project.argus.domain.navigation.RouteEngine
import com.project.argus.domain.navigation.RouteProvider
import com.project.argus.domain.usecase.DescribeSceneUseCase
import com.project.argus.domain.usecase.EvaluateHazardsUseCase
import com.project.argus.domain.usecase.EvaluateSensorFusionUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class ArgusApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var voiceAlertService: AndroidVoiceAlertService
        private set

    lateinit var evaluateHazardsUseCase: EvaluateHazardsUseCase
        private set

    lateinit var evaluateSensorFusionUseCase: EvaluateSensorFusionUseCase
        private set

    lateinit var describeSceneUseCase: DescribeSceneUseCase
        private set

    lateinit var caneBluetoothClient: CaneBluetoothClient
        private set

    lateinit var mockCaneSource: MockCaneSource
        private set

    lateinit var hapticFeedbackService: HapticFeedbackService
        private set

    lateinit var audioPriorityRouter: AudioPriorityRouter
        private set

    lateinit var routeProvider: RouteProvider
        private set

    lateinit var routeEngine: RouteEngine
        private set

    lateinit var indoorDemoController: IndoorDemoController
        private set

    override fun onCreate() {
        super.onCreate()
        voiceAlertService = AndroidVoiceAlertService(this)
        hapticFeedbackService = AndroidHapticFeedbackService(this)
        evaluateHazardsUseCase = EvaluateHazardsUseCase()
        evaluateSensorFusionUseCase = EvaluateSensorFusionUseCase()
        describeSceneUseCase = DescribeSceneUseCase()
        caneBluetoothClient = BluetoothCaneClient(this, applicationScope)
        mockCaneSource = MockCaneSource()
        audioPriorityRouter = AudioPriorityRouter(
            speechOutput = voiceAlertService,
            hapticFeedbackService = hapticFeedbackService,
            clock = SystemClock::elapsedRealtime
        )
        voiceAlertService.onAudioInterrupted = audioPriorityRouter::discardPendingTurn
        routeProvider = OpenRouteServiceClient(apiKey = BuildConfig.ORS_API_KEY)
        routeEngine = RouteEngine(audioRouter = audioPriorityRouter) { voiceAlertService.state.value.kyrgyz }
        indoorDemoController = IndoorDemoController(routeEngine = routeEngine)
    }

    override fun onTerminate() {
        super.onTerminate()
        indoorDemoController.stopDemo()
        mockCaneSource.disconnect()
        caneBluetoothClient.disconnect()
        voiceAlertService.shutdown()
        applicationScope.cancel()
    }
}
