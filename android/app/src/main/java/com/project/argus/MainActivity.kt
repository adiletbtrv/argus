package com.project.argus

import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import com.project.argus.data.tts.AndroidVoiceAlertService
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.argus.ui.main.MainScreen
import com.project.argus.ui.main.SpeechSettings
import com.project.argus.ui.main.MainViewModel
import com.project.argus.ui.theme.ArgusTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory }

    override fun attachBaseContext(base: Context) {
        val tag = when {
            AndroidVoiceAlertService.prefersEnglish(base) -> "en-US"
            AndroidVoiceAlertService.prefersKyrgyz(base) -> "ky-KG"
            else -> "ru-RU"
        }
        val config = Configuration(base.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(tag))
        }
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ArgusTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                DisposableEffect(Unit) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MainScreen(
                        uiState = uiState,
                        speechLanguageControl = { SpeechSettings(application as ArgusApplication, ::recreate) },
                        onPermissionResult = viewModel::onCameraPermissionResult,
                        onBluetoothPermissionResult = viewModel::onBluetoothPermissionResult,
                        onCloseScene = viewModel::closeScene,
                        onRepeatScene = viewModel::repeatScene,
                        onRestartDemo = viewModel::restartDemo,
                        onInitialCheck = viewModel::onInitialPermissionCheck,
                        onVoiceListeningChanged = viewModel::onVoiceListeningChanged,
                        onVoiceDestinationRecognized = viewModel::onVoiceDestinationRecognized,
                        onLocationUpdated = viewModel::onLocationUpdated,
                        onStopRouteClicked = viewModel::onStopRouteClicked,
                        previewRoute = viewModel.previewRoute,
                        onReadPreview = viewModel::readPreview,
                        onRepeatInstruction = viewModel::repeatInstruction,
                        onDescribeAheadRequested = viewModel::onDescribeAheadRequested,
                        onOneShotFrameAnalyzed = viewModel::onOneShotFrameAnalyzed,
                        onOneShotCaptureFailed = viewModel::onOneShotCaptureFailed,
                        onIndoorDemoClicked = viewModel::onIndoorDemoButtonClicked,
                        onToggleMockCane = viewModel::toggleMockCane,
                        onMockDistanceChanged = viewModel::onMockDistanceChanged,
                        onMockDirectionChanged = viewModel::onMockDirectionChanged,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
