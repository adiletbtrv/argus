package com.project.argus.ui.eyesfree

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.core.os.ConfigurationCompat
import com.project.argus.R
import com.project.argus.data.tts.KyrgyzSpeechText

@Composable
internal fun isKyrgyzUi(): Boolean =
    ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language == "ky"

@Composable
internal fun localizedEyesFreeMessage(message: String): String {
    if (!isKyrgyzUi()) return message
    return when (message) {
        "Заполните оба адреса" -> stringResource(R.string.ef_preview_both_addresses)
        "Онлайн-маршруты недоступны. Попробуйте демо-маршрут." -> stringResource(R.string.ef_preview_unavailable)
        "Проверьте адрес отправления и подключение к сети" -> stringResource(R.string.ef_preview_origin_error)
        "Проверьте адрес назначения и подключение к сети" -> stringResource(R.string.ef_preview_destination_error)
        "Нет пешего маршрута. Проверьте сеть или измените адреса." -> stringResource(R.string.ef_preview_no_route)
        "Начало и конец совпадают. Уточните адреса." -> stringResource(R.string.ef_preview_same_address)
        "Демо-маршрут по Бишкеку" -> stringResource(R.string.ef_demo_status)
        else -> when {
            message.startsWith("Поиск маршрута: ") ->
                stringResource(R.string.ef_search_status, message.removePrefix("Поиск маршрута: "))
            message.startsWith("Маршрут: ") ->
                stringResource(R.string.ef_ready_status, message.removePrefix("Маршрут: "))
            else -> KyrgyzSpeechText.render(message)
        }
    }
}
