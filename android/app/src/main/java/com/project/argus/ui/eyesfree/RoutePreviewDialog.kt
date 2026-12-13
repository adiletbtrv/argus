package com.project.argus.ui.eyesfree

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.argus.domain.navigation.PreviewWalkingRoute
import com.project.argus.domain.navigation.RoutePreview
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun RoutePreviewDialog(
    preview: PreviewWalkingRoute,
    onRead: (com.project.argus.domain.navigation.RouteStep) -> Unit,
    allowSpeech: Boolean,
    onClose: () -> Unit
) {
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var result by remember { mutableStateOf<RoutePreview?>(null) }
    var loading by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val route = (result as? RoutePreview.Ready)?.route
    val announcement = Modifier.semantics { liveRegion = LiveRegionMode.Polite }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Обзор маршрута") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (route == null) {
                    Text("Пеший маршрут без GPS. Адреса отправятся в OpenRouteService. Ведение не запустится.")
                    OutlinedTextField(
                        value = from, onValueChange = { from = it; result = null },
                        label = { Text("Откуда") }, singleLine = true, enabled = !loading
                    )
                    OutlinedTextField(
                        value = to, onValueChange = { to = it; result = null },
                        label = { Text("Куда") }, singleLine = true, enabled = !loading
                    )
                    (result as? RoutePreview.Error)?.let {
                        Text(it.message, announcement, color = MaterialTheme.colorScheme.error)
                    }
                    if (loading) Text("Ищу пеший маршрут...", announcement)
                } else {
                    Text("${from.trim()} → ${route.destinationName}", style = MaterialTheme.typography.titleMedium)
                    Text("${route.totalDistanceMeters.roundToInt()} м пешком. Ведение выключено.")
                    val step = route.steps[index]
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Шаг ${index + 1} из ${route.steps.size}", color = MaterialTheme.colorScheme.primary)
                            Text(step.instruction, announcement, style = MaterialTheme.typography.titleLarge)
                            OutlinedButton(onClick = { onRead(step) }, enabled = allowSpeech) {
                                Text("Прослушать шаг")
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { index-- }, enabled = index > 0) { Text("Назад") }
                        Button(onClick = { index++ }, enabled = index < route.steps.lastIndex) { Text("Далее") }
                    }
                }
            }
        },
        confirmButton = {
            if (route == null) {
                Button(
                    enabled = !loading && from.isNotBlank() && to.isNotBlank(),
                    onClick = {
                        focus.clearFocus()
                        loading = true
                        result = null
                        scope.launch {
                            try {
                                result = preview(from, to)
                            } finally {
                                loading = false
                            }
                        }
                    }
                ) { Text("Построить") }
            } else {
                TextButton(onClick = { index = 0; result = null }) { Text("Изменить адреса") }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Закрыть") } }
    )
}
