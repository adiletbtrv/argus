package com.project.argus.ui.main

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.project.argus.ArgusApplication
import com.project.argus.data.tts.AndroidVoiceAlertService
import com.project.argus.domain.audio.AudioPriority

@Composable
internal fun SpeechSettings(app: ArgusApplication) {
    val service = app.voiceAlertService
    val state by service.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val voiceName = when {
        state.kyrgyz -> "Кыргызча"
        state.russianReady -> "Русский"
        state.checking -> "Проверка"
        else -> "Нет голоса"
    }
    TextButton(
        onClick = { open = true; notice = ""; service.refresh() },
        modifier = Modifier.heightIn(min = 48.dp).semantics { stateDescription = voiceName }
    ) { Text(if (state.kyrgyz) "Үн" else if (!state.checking && !state.russianReady) "Нет голоса" else "Голос") }
    if (!open) return
    val setup = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        service.refresh()
    }

    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Голос подсказок") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Язык предупреждений, маршрута и описания камеры. Настройки TalkBack сохраняются.")
                Column(Modifier.selectableGroup()) {
                    for (ky in listOf(false, true)) {
                        val ready = if (ky) state.kyrgyzReady else state.russianReady
                        val selected = ready && state.kyrgyz == ky
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(
                                selected = selected, enabled = ready, role = Role.RadioButton,
                                onClick = { service.select(ky); notice = "" }
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(selected, onClick = null, enabled = ready)
                            Text(if (ky) "Кыргызча" else "Русский")
                        }
                    }
                }
                if (state.checking) {
                    Text("Проверяю голоса...")
                } else if (!state.kyrgyzReady || !state.russianReady) {
                    if (!state.kyrgyzReady) Text("Для кыргызской речи загрузите голос Азамат в RHVoice.")
                    if (!state.russianReady) Text("Установите русский голос в системном синтезаторе речи.")
                    OutlinedButton(onClick = {
                        val pkg = AndroidVoiceAlertService.RHVOICE
                        val intent = app.packageManager.getLaunchIntentForPackage(pkg)
                            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                        runCatching { setup.launch(intent) }.onFailure {
                            notice = "Откройте RHVoice через магазин приложений"
                        }
                    }) { Text("Открыть RHVoice") }
                    TextButton(onClick = { service.refresh() }) { Text("Проверить снова") }
                }
                if (notice.isNotEmpty()) {
                    Text(notice, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Готово") } },
        dismissButton = {
            TextButton(
                enabled = state.russianReady || state.kyrgyzReady,
                onClick = {
                    val accepted = app.audioPriorityRouter.route(
                        "Голосовые подсказки включены. Площадь Ала-Тоо, проспект Чуй.",
                        AudioPriority.P3_ON_DEMAND
                    )
                    notice = if (accepted) "" else "Дождитесь окончания подсказки"
                }
            ) { Text(if (state.kyrgyz) "Угуп көрүү" else "Прослушать") }
        }
    )
}
