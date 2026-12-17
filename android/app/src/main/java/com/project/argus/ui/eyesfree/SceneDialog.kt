package com.project.argus.ui.eyesfree

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.project.argus.R
import com.project.argus.domain.model.VisionFrameResult
import com.project.argus.ui.main.MainUiState

@Composable
internal fun SceneDialog(
    state: MainUiState,
    onFrame: (VisionFrameResult) -> Unit,
    onFailure: (String) -> Unit,
    onScan: () -> Unit,
    onRepeat: () -> Unit,
    onClose: () -> Unit
) {
    val pending = state.isVisionSnapshotPending
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(if (pending) R.string.scan_stop else R.string.ef_close))
                }
                val sonar = state.sonarDisplay()
                if (sonar.state == SonarState.CRITICAL) {
                    Text(stringResource(R.string.ef_obstacle) + " · " +
                        stringResource(R.string.ef_centimeters, sonar.distanceCm!!),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(if (pending) R.string.scan_live else R.string.scan_result),
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    val area = Modifier.fillMaxWidth().height(280.dp).background(Color.Black)
                    if (pending) {
                        OnDemandVisionCapture(area, { photo = it }, onFrame, onFailure)
                    } else photo?.let { frame ->
                        Box(area) {
                            Image(frame.asImageBitmap(), null, Modifier.fillMaxSize())
                            // Fit the exact upright analyzed bitmap, never overlay stale boxes on live video.
                            Canvas(Modifier.fillMaxSize()) {
                                val scale = minOf(size.width / frame.width, size.height / frame.height)
                                val dx = (size.width - frame.width * scale) / 2
                                val dy = (size.height - frame.height * scale) / 2
                                state.latestFrameResult?.obstacles?.forEach {
                                    val b = it.boundingBox
                                    val origin = Offset(dx + scale * b.left, dy + scale * b.top)
                                    val extent = Size(scale * b.width(), scale * b.height())
                                    drawRect(Color.Black, origin, extent, style = Stroke(4.dp.toPx()))
                                    drawRect(Color.White, origin, extent, style = Stroke(2.dp.toPx()))
                                }
                            }
                        }
                    }
                    Text(if (pending) stringResource(R.string.ef_camera_pending)
                        else localizedEyesFreeMessage(state.lastSceneDescription),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.titleMedium)
                    if (!pending) {
                        Button(onClick = { photo = null; onScan() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.scan_again))
                        }
                        OutlinedButton(onClick = onRepeat, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.scan_repeat))
                        }
                    }
                }
            }
        }
    }
}
