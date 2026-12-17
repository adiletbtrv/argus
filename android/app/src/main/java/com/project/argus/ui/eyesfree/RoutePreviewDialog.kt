package com.project.argus.ui.eyesfree

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.argus.R
import com.project.argus.data.tts.KyrgyzSpeechText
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
    val kyrgyz = isKyrgyzUi()
    val route = (result as? RoutePreview.Ready)?.route
    val announcement = Modifier.semantics { liveRegion = LiveRegionMode.Polite }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ef_preview_route)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (route == null) {
                    Text(stringResource(R.string.ef_preview_info))
                    OutlinedTextField(
                        value = from, onValueChange = { from = it; result = null },
                        label = { Text(stringResource(R.string.ef_preview_from)) }, singleLine = true, enabled = !loading
                    )
                    OutlinedTextField(
                        value = to, onValueChange = { to = it; result = null },
                        label = { Text(stringResource(R.string.ef_preview_to)) }, singleLine = true, enabled = !loading
                    )
                    (result as? RoutePreview.Error)?.let {
                        Text(localizedEyesFreeMessage(it.message), announcement, color = MaterialTheme.colorScheme.error)
                    }
                    if (loading) Text(stringResource(R.string.ef_preview_loading), announcement)
                } else {
                    Text("${from.trim()} → ${route.destinationName}", style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.ef_preview_summary, route.totalDistanceMeters.roundToInt()))
                    val step = route.steps[index]
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.ef_preview_step, index + 1, route.steps.size), color = MaterialTheme.colorScheme.primary)
                            Text(
                                if (kyrgyz) step.kyrgyzInstruction ?: KyrgyzSpeechText.render(step.instruction)
                                else localizedEyesFreeMessage(step.instruction),
                                announcement,
                                style = MaterialTheme.typography.titleLarge
                            )
                            OutlinedButton(onClick = { onRead(step) }, enabled = allowSpeech) {
                                Text(stringResource(R.string.ef_preview_listen))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { index-- }, enabled = index > 0) { Text(stringResource(R.string.ef_back)) }
                        Button(onClick = { index++ }, enabled = index < route.steps.lastIndex) { Text(stringResource(R.string.ef_next)) }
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
                ) { Text(stringResource(R.string.ef_preview_build)) }
            } else {
                TextButton(onClick = { index = 0; result = null }) { Text(stringResource(R.string.ef_preview_edit)) }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.ef_close)) } }
    )
}
