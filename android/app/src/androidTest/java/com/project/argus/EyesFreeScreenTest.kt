package com.project.argus

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.project.argus.domain.bluetooth.BluetoothConnectionStatus
import com.project.argus.domain.navigation.RouteProgress
import com.project.argus.ui.eyesfree.EyesFreeScreen
import com.project.argus.ui.eyesfree.ScenePanel
import com.project.argus.ui.main.VoiceOptions
import com.project.argus.data.tts.VoiceState
import com.project.argus.ui.main.MainUiState
import com.project.argus.ui.theme.ArgusTheme
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class EyesFreeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun kyrgyzLabelsAndCriticalAnnouncementFollowTheSelectedLocale() {
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                setLocale(Locale.forLanguageTag("ky-KG"))
            }
            val context = LocalContext.current.createConfigurationContext(configuration)
            CompositionLocalProvider(LocalConfiguration provides configuration, LocalContext provides context) {
                TestScreen(
                    MainUiState(
                        bluetoothStatus = BluetoothConnectionStatus.CONNECTED,
                        caneDistanceCm = 45
                    )
                )
            }
        }

        compose.onNodeWithContentDescription("Токтоңуз, тоскоолдук бар. 45 сантиметр").assertExists()
        compose.onNodeWithText("Даректи үн менен айтуу").assertExists()
        compose.onNodeWithText("Алдымда эмне бар?").assertExists()
    }

    @Test
    fun sceneResultOffersReplayRescanAndCloseAtLargeScale() {
        var replay = 0
        var scan = 0
        var close = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                ArgusTheme {
                    ScenePanel(MainUiState(lastSceneDescription = "Темно. Добавьте света и повторите"),
                        {}, {}, { scan++ }, { replay++ }, { close++ })
                }
            }
        }
        compose.onNodeWithText("Повторить описание").performScrollTo().assertHeightIsAtLeast(64.dp).performClick()
        compose.onNodeWithText("Снять еще раз").assertIsDisplayed().assertHeightIsAtLeast(76.dp).performClick()
        compose.onNodeWithText("Закрыть").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf(1, 1, 1), listOf(replay, scan, close)) }
    }

    @Test
    fun voiceChoiceAndRateChangeOnlyWhenSelected() {
        var chosen = ""
        var speed = 0f
        compose.setContent {
            ArgusTheme {
                com.project.argus.ui.theme.ArgusSheet("Язык и голос", {}) {
                    VoiceOptions(VoiceState(kyrgyz = true, kyrgyzReady = true, checking = false),
                        {}, { chosen = it }, { speed = it }, {}, { true })
                }
            }
        }
        compose.onNodeWithText("Азамат").performScrollTo().performClick()
        compose.onNodeWithText("Тез").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("Azamat", chosen)
            assertEquals(1.2f, speed, 0.001f)
        }
    }

    @Test
    fun demoStartsFromActionsWithoutOpeningTheCanePanel() {
        var started = false
        compose.setContent { TestScreen(MainUiState(), onRestartDemo = { started = true }) }
        compose.onNodeWithText("Запустить демо без трости").assertDoesNotExist()
        compose.onNodeWithText("Все действия").performScrollTo().performClick()
        compose.onNodeWithText("Запустить демо без трости").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, started) }
    }

    @Test
    fun previewCanOpenAndCloseWithoutLocationOrCamera() {
        compose.setContent { TestScreen(MainUiState()) }
        compose.onNodeWithText("Обзор маршрута").assertDoesNotExist()
        compose.onNodeWithText("Все действия").performScrollTo().performClick()
        compose.onNodeWithText("Обзор маршрута").performScrollTo().performClick()
        compose.onNodeWithText("Откуда").assertExists()
        compose.onNodeWithText("Куда").assertExists()
        compose.onNodeWithText("Построить").assertIsNotEnabled()
        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithText("Маршрут голосом").assertExists()
    }

    @Test
    fun typedDestinationAndVoiceSettingsAreDirectlyReachable() {
        var openedVoiceSettings = false
        compose.setContent {
            TestScreen(MainUiState(), speechLanguageControl = {
                TextButton(onClick = { openedVoiceSettings = true }) { Text("Голос") }
            })
        }

        compose.onNodeWithText("Голос").performClick()
        compose.onNodeWithText("Ввести адрес").assertDoesNotExist()
        compose.onNodeWithText("Все действия").performScrollTo().performClick()
        compose.onNodeWithText("Ввести адрес").performScrollTo().performClick()
        compose.onNodeWithText("Адрес").assertExists()
        compose.onNodeWithText("Построить маршрут").assertIsNotEnabled()
        compose.onNodeWithText("Отмена").performClick()

        compose.runOnIdle { assertEquals(true, openedVoiceSettings) }
    }

    @Test
    fun criticalReadingAndBothActionsAreReachableWithLargeText() {
        var voiceClicks = 0
        var sceneClicks = 0
        var stopClicks = 0
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                Box(Modifier.width(320.dp)) {
                    TestScreen(
                        MainUiState(
                            hasCameraPermission = true,
                            isMockCaneActive = true,
                            isIndoorDemoActive = true,
                            caneDistanceCm = 59,
                            routeProgress = RouteProgress(
                                isActive = true,
                                totalSteps = 4,
                                currentInstruction = "Поверните направо на аллею Дубового парка, 80 метров"
                            )
                        ),
                        onVoice = { voiceClicks++ },
                        onScene = { sceneClicks++ },
                        onStop = { stopClicks++ }
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("Стоп, препятствие. 59 сантиметров").assertIsDisplayed()
        compose.onNodeWithText("Демо · шаг 1 из 4").assertExists()
        compose.onNode(hasText("Маршрут голосом") and hasClickAction())
            .performScrollTo().assertHeightIsAtLeast(112.dp).performClick()
        compose.onNode(hasText("Что передо мной?") and hasClickAction())
            .performScrollTo().assertHeightIsAtLeast(112.dp).performClick()
        compose.onNodeWithText("Остановить маршрут").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

        compose.runOnIdle {
            assertEquals(1, voiceClicks)
            assertEquals(1, sceneClicks)
            assertEquals(1, stopClicks)
        }
    }

    @Test
    fun listeningCameraPermissionAndLinkLossKeepTheirOwnLabels() {
        val state = mutableStateOf(
            MainUiState(
                bluetoothStatus = BluetoothConnectionStatus.CONNECTED,
                caneDistanceCm = -1,
                isListeningVoice = true
            )
        )
        compose.setContent { TestScreen(state.value) }

        compose.onNodeWithContentDescription("Сонар. Нет эха").assertExists()
        compose.onNodeWithText("Слушаю. Назовите адрес в Бишкеке.").assertExists()
        compose.onNode(hasText("Отменить ввод") and hasClickAction()).assertExists()
        compose.onNodeWithText("Нажмите, чтобы разрешить доступ к камере").assertExists()

        compose.runOnIdle {
            state.value = state.value.copy(
                bluetoothStatus = BluetoothConnectionStatus.DISCONNECTED,
                isListeningVoice = false
            )
        }
        compose.onNodeWithContentDescription("Сонар. Нет данных").assertExists()
        compose.onNodeWithText("Bluetooth отключен").assertExists()
    }

    @Test
    fun landscapeTwoPaneShowsTelemetryAndBothPrimaryActions() {
        var voiceClicks = 0
        var sceneClicks = 0
        var stopClicks = 0
        compose.setContent {
            Box(Modifier.size(width = 800.dp, height = 360.dp)) {
                TestScreen(
                    MainUiState(
                        hasCameraPermission = true,
                        isMockCaneActive = true,
                        isIndoorDemoActive = true,
                        caneDistanceCm = 49,
                        routeProgress = RouteProgress(
                            isActive = true,
                            totalSteps = 4,
                            currentInstruction = "Идите прямо 120 метров"
                        )
                    ),
                    onVoice = { voiceClicks++ },
                    onScene = { sceneClicks++ },
                    onStop = { stopClicks++ }
                )
            }
        }

        compose.onNodeWithContentDescription("Стоп, препятствие. 49 сантиметров").assertIsDisplayed()
        compose.onNode(hasText("Маршрут голосом") and hasClickAction())
            .assertIsDisplayed().assertHeightIsAtLeast(112.dp).performClick()
        compose.onNode(hasText("Что передо мной?") and hasClickAction())
            .assertIsDisplayed().assertHeightIsAtLeast(112.dp).performClick()
        compose.onNodeWithText("Остановить маршрут").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

        compose.runOnIdle {
            assertEquals(1, voiceClicks)
            assertEquals(1, sceneClicks)
            assertEquals(1, stopClicks)
        }
    }
}

@Composable
private fun TestScreen(
    state: MainUiState,
    onVoice: () -> Unit = {},
    onScene: () -> Unit = {},
    onStop: () -> Unit = {},
    onRestartDemo: () -> Unit = {},
    speechLanguageControl: @Composable () -> Unit = {}
) {
    ArgusTheme {
        EyesFreeScreen(
            uiState = state,
            onVoiceRouteClick = onVoice,
            onManualDestinationSubmit = {},
            onStopRouteClick = onStop,
            onRestartDemo = onRestartDemo,
            onDescribeAheadClick = onScene,
            onIndoorDemoClick = {},
            onToggleMockCane = {},
            onMockDistanceChanged = {},
            onMockDirectionChanged = {},
            speechLanguageControl = speechLanguageControl
        )
    }
}
