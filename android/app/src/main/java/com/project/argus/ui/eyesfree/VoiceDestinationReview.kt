package com.project.argus.ui.eyesfree

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.project.argus.R

@Composable
internal fun VoiceDestinationReview(
    candidates: List<String>,
    error: VoiceRouteError?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var destination by rememberSaveable(candidates, error) {
        mutableStateOf(candidates.firstOrNull().orEmpty())
    }
    val description = when (error) {
        null -> R.string.voice_route_review_hint
        VoiceRouteError.NO_MATCH -> R.string.voice_route_error_no_match
        VoiceRouteError.LANGUAGE_UNAVAILABLE -> R.string.voice_route_error_language
        VoiceRouteError.MICROPHONE_PERMISSION -> R.string.voice_route_error_permission
        VoiceRouteError.NETWORK -> R.string.voice_route_error_network
        VoiceRouteError.SERVICE_UNAVAILABLE -> R.string.voice_route_error_service
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (error == null) R.string.voice_route_review_title
                    else R.string.voice_route_review_type_title
                ),
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(description))
                if (candidates.size > 1) {
                    candidates.forEach { candidate ->
                        TextButton(
                            onClick = { destination = candidate },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.voice_route_review_candidate, candidate))
                        }
                    }
                }
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.voice_route_review_address)) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(destination.trim()) },
                enabled = destination.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.voice_route_review_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.voice_route_review_cancel))
            }
        }
    )
}
