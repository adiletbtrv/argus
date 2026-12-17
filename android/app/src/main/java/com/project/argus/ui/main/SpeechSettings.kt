package com.project.argus.ui.main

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
import com.project.argus.data.tts.VoiceState

@Composable
internal fun SpeechSettings(app: ArgusApplication, recreate: () -> Unit) {
    val service = app.voiceAlertService
    val state by service.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }
    val ky = state.kyrgyz
    val en = state.english
    val ready = if (en) state.englishVoice != null else if (ky) state.kyrgyzReady else state.russianReady
    val language = if (en) "English" else if (ky) "Кыргызча" else "Русский"
    val unavailable = if (en) "Voice unavailable" else if (ky) "Үн жеткиликсиз" else "Нет голоса"
    FilledTonalButton(
        onClick = { open = true; waiting = false; if (!ready && !state.checking) service.refresh() },
        modifier = Modifier.heightIn(min = 48.dp).semantics { stateDescription = language }
    ) {
        Text(when {
            !ready && !state.checking -> unavailable
            !ready -> if (en) "Preparing..." else if (ky) "Даярдалууда..." else "Подготовка..."
            en -> "Voice · EN"
            ky -> "Үн · KY"
            else -> "Голос · RU"
        })
    }
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(if (en) "Language and voice" else if (ky) "Тил жана үн" else "Язык и голос") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (en) "Select a language and tap Listen." else if (ky) "Тил экранга, даректи айтууга жана үн менен багыт берүүгө колдонулат."
                     else "Выберите язык и нажмите \"Прослушать\". Громкость регулируется кнопками телефона.")
                Column(Modifier.selectableGroup()) {
                    VoiceOption("English", en) {
                        if (!en) {
                            service.select(false, english = true)
                            recreate()
                        }
                    }
                    for (choice in listOf(false, true)) {
                        VoiceOption(if (choice) "Кыргызча" else "Русский", !en && choice == ky) {
                            if (en || choice != ky) {
                                service.select(choice)
                                recreate()
                            }
                        }
                    }
                }
                if (ready) {
                    Text(if (en) "Offline Android voice" else if (ky) "Телефондогу үн" else "Офлайн-голос", style = MaterialTheme.typography.titleMedium)
                    val voices = if (en) listOfNotNull(state.englishVoice) else if (ky) listOf("Nazgul", "Azamat") else state.russianVoices
                    Column(Modifier.selectableGroup()) {
                        voices.forEach { name ->
                            val label = when {
                                en -> name
                                ky -> if (name == "Nazgul") "Назгүл" else "Азамат"
                                name == VoiceState.ANNA -> "Анна · встроенный голос"
                                else -> "Android · голос ${state.androidVoices.indexOf(name) + 1}"
                            }
                            VoiceOption(label, en || name == (if (ky) state.profile else state.russianVoice)) {
                                if (!en) service.setVoice(name)
                                waiting = false
                            }
                        }
                    }
                    Text(if (en) "Speech rate" else if (ky) "Сүйлөө ылдамдыгы" else "Темп речи", style = MaterialTheme.typography.titleMedium)
                    Column(Modifier.selectableGroup()) {
                        val labels = if (en) listOf("Slow", "Normal", "Fast") else if (ky) listOf("Жай", "Кадимки", "Тез")
                            else listOf("Медленно", "Обычно", "Быстро")
                        listOf(0.85f, 1f, 1.2f).forEachIndexed { i, speed ->
                            VoiceOption(labels[i], state.speed == speed) { service.setSpeed(speed) }
                        }
                    }
                } else if (state.checking) {
                    Text(if (en) "Preparing voice" else if (ky) "Үн даярдалууда" else "Подготовка голоса")
                } else {
                    Text(if (en) "English" else if (en) "No offline English voice. Guidance falls back to Russian when available." else if (ky) "Кыргызча үн иштеген жок. Телефондун эс тутумун текшериңиз."
                        else "Не удалось запустить голос. Проверьте свободное место и повторите попытку.")
                    TextButton(onClick = service::refresh) { Text(if (en) "Retry" else if (ky) "Кайра текшерүү" else "Проверить снова") }
                }
                if (waiting) Text(if (en) "Wait for the current prompt to finish" else if (ky) "Үн бүтмөйүнчө күтүңүз" else "Дождитесь окончания подсказки",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(if (en) "Done" else if (ky) "Даяр" else "Готово") } },
        dismissButton = {
            TextButton(enabled = ready, onClick = {
                waiting = !app.audioPriorityRouter.previewVoice(
                    "Голосовые подсказки включены. Площадь Ала-Тоо, проспект Чуй."
                )
            }) { Text(if (en) "Listen" else if (ky) "Угуп көрүү" else "Прослушать") }
        }
    )
}

@Composable
private fun VoiceOption(label: String, selected: Boolean, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .selectable(selected, role = Role.RadioButton, onClick = choose),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RadioButton(selected, onClick = null)
        Text(label)
    }
}
