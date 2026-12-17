package com.project.argus

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.project.argus.ui.eyesfree.VoiceDestinationReview
import com.project.argus.ui.eyesfree.VoiceRouteError
import com.project.argus.ui.theme.ArgusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class VoiceDestinationReviewTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun choosingAnAlternativeDoesNotStartRoutingBeforeConfirmation() {
        var submitted: String? = null
        compose.setContent {
            ArgusTheme {
                VoiceDestinationReview(
                    candidates = listOf("Манас", "Чүй"),
                    error = null,
                    onConfirm = { submitted = it },
                    onDismiss = {}
                )
            }
        }

        compose.onNodeWithText("Выбрать Чүй").performClick()
        compose.runOnIdle { assertNull(submitted) }
        compose.onNodeWithText("Найти маршрут").performClick()
        compose.runOnIdle { assertEquals("Чүй", submitted) }
    }

    @Test
    fun unavailableSpeechAllowsTypingAnAddress() {
        var submitted: String? = null
        compose.setContent {
            ArgusTheme {
                VoiceDestinationReview(
                    candidates = emptyList(),
                    error = VoiceRouteError.LANGUAGE_UNAVAILABLE,
                    onConfirm = { submitted = it },
                    onDismiss = {}
                )
            }
        }

        compose.onNodeWithText("Введите адрес").assertExists()
        compose.onNodeWithText("Найти маршрут").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("  Өрнөк  ")
        compose.onNodeWithText("Найти маршрут").performClick()
        compose.runOnIdle { assertEquals("Өрнөк", submitted) }
    }
}
