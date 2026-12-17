package com.project.argus.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.project.argus.R
import com.project.argus.ui.theme.ArgusSheet
import com.project.argus.ui.theme.OptionGroup
import com.project.argus.ui.theme.tactileClick
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
    val ky = state.kyrgyz
    val en = state.english
    val ready = if (en) state.englishVoice != null else if (ky) state.kyrgyzReady else state.russianReady
    val language = if (en) "English" else if (ky) "Кыргызча" else "Русский"
    val unavailable = if (en) "Voice unavailable" else if (ky) "Үн жеткиликсиз" else "Нет голоса"
    TextButton(
        onClick = tactileClick { open = true; if (!ready && !state.checking) service.refresh() },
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
    ArgusSheet(if (en) "Language and voice" else if (ky) "Тил жана үн" else "Язык и голос",
        onClose = { open = false }) {
        VoiceOptions(
            state, selectLanguage = { tag ->
                service.select(tag == "ky", english = tag == "en")
                recreate()
            },
            selectVoice = service::setVoice,
            selectRate = service::setSpeed,
            refresh = service::refresh,
            preview = {
                app.audioPriorityRouter.previewVoice(
                    "Голосовые подсказки включены. Площадь Ала-Тоо, проспект Чуй."
                )
            }
        )
    }
}

@Composable
internal fun VoiceOptions(
    state: VoiceState,
    selectLanguage: (String) -> Unit,
    selectVoice: (String) -> Unit,
    selectRate: (Float) -> Unit,
    refresh: () -> Unit,
    preview: () -> Boolean
) {
    val en = state.english
    val ky = state.kyrgyz
    fun label(ru: String, kg: String, us: String) = if (en) us else if (ky) kg else ru
    var waiting by remember(state) { mutableStateOf(false) }
    OptionGroup(stringResource(R.string.voice_language)) {
        Column(Modifier.selectableGroup()) {
            VoiceOption("Русский", !en && !ky) { selectLanguage("ru") }
            VoiceOption("Кыргызча", ky) { selectLanguage("ky") }
            VoiceOption("English", en) { selectLanguage("en") }
        }
    }
    val ready = if (en) state.englishVoice != null else if (ky) state.kyrgyzReady else state.russianReady
    if (ready) {
        OptionGroup(label("Офлайн-голос", "Телефондогу үн", "Offline voice")) {
            val voices = when {
                en -> listOfNotNull(state.englishVoice)
                ky -> listOf("Nazgul", "Azamat")
                else -> state.russianVoices
            }
            Column(Modifier.selectableGroup()) {
                voices.forEach { name ->
                    val title = when {
                        en -> name
                        ky -> if (name == "Nazgul") "Назгүл" else "Азамат"
                        name == VoiceState.ANNA -> "Анна · встроенный голос"
                        else -> "Android · голос " + (state.androidVoices.indexOf(name) + 1)
                    }
                    VoiceOption(title, en || name == (if (ky) state.profile else state.russianVoice)) {
                        selectVoice(name)
                    }
                }
            }
        }
        OptionGroup(label("Темп речи", "Сүйлөө ылдамдыгы", "Speech rate")) {
            val rates = listOf(0.85f to label("Медленно", "Жай", "Slow"),
                1f to label("Обычно", "Кадимки", "Normal"), 1.2f to label("Быстро", "Тез", "Fast"))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 320.dp || LocalDensity.current.fontScale > 1.1f) {
                    Column(Modifier.selectableGroup()) {
                        rates.forEach { (rate, title) ->
                            VoiceOption(title, state.speed == rate) { selectRate(rate) }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().selectableGroup().padding(4.dp)) {
                        rates.forEach { (rate, title) ->
                            val selected = state.speed == rate
                            Surface(selected = selected, onClick = tactileClick(true) { selectRate(rate) },
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                                    .semantics { role = Role.RadioButton },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(title, style = if (selected) MaterialTheme.typography.titleSmall
                                        else MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
        Button(onClick = tactileClick { waiting = !preview() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp), shape = MaterialTheme.shapes.medium) {
            Text(label("Прослушать", "Угуп көрүү", "Listen"), style = MaterialTheme.typography.titleMedium)
        }
        if (waiting) Text(label("Дождитесь окончания подсказки", "Үн бүтмөйүнчө күтүңүз",
            "Wait for the current prompt to finish"), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    } else if (state.checking) {
        Text(label("Подготовка голоса", "Үн даярдалууда", "Preparing voice"))
    } else {
        Text(label("Не удалось запустить голос. Проверьте свободное место и повторите попытку.",
            "Кыргызча үн иштеген жок. Телефондун эс тутумун текшериңиз.",
            "No offline English voice. Guidance falls back to Russian when available."))
        TextButton(onClick = tactileClick(action = refresh)) {
            Text(label("Проверить снова", "Кайра текшерүү", "Retry"))
        }
    }
}

@Composable
private fun VoiceOption(label: String, selected: Boolean, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp)
        .selectable(selected, role = Role.RadioButton,
            onClick = tactileClick(true) { if (!selected) choose() })
        .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = if (selected) MaterialTheme.typography.titleMedium
            else MaterialTheme.typography.bodyLarge)
        RadioButton(selected, onClick = null)
    }
}
