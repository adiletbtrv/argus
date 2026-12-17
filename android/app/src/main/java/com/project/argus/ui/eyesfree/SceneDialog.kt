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
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import com.project.argus.ui.theme.PanelHeader
import com.project.argus.ui.theme.tactileClick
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
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ScenePanel(state, onFrame, onFailure, onScan, onRepeat, onClose)
    }
}

@Composable
internal fun ScenePanel(
    state: MainUiState,
    onFrame: (VisionFrameResult) -> Unit,
    onFailure: (String) -> Unit,
    onScan: () -> Unit,
    onRepeat: () -> Unit,
    onClose: () -> Unit
) {
    val pending = state.isVisionSnapshotPending
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        BoxWithConstraints(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val previewHeight = (maxHeight * 0.44f).coerceIn(168.dp, 448.dp)
            Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PanelHeader(stringResource(if (pending) R.string.scan_live else R.string.scan_result), onClose)
                val sonar = state.sonarDisplay()
                if (sonar.state == SonarState.CRITICAL) {
                    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                        color = colors.errorContainer, contentColor = colors.onErrorContainer) {
                        Text(stringResource(R.string.ef_obstacle) + " · " +
                            stringResource(R.string.ef_centimeters, sonar.distanceCm!!),
                            Modifier.padding(14.dp), style = MaterialTheme.typography.titleMedium)
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    val area = Modifier.fillMaxWidth().height(previewHeight)
                        .clip(MaterialTheme.shapes.large).background(Color.Black)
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
                    if (!pending && photo == null) {
                        Box(
                            Modifier.fillMaxWidth().height(previewHeight * 0.65f)
                                .background(colors.surfaceContainerHigh, MaterialTheme.shapes.large),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                androidx.compose.ui.res.painterResource(R.drawable.ic_eyes_free_camera),
                                null, Modifier.size(56.dp), tint = colors.primary,
                            )
                        }
                    }
                    if (pending) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(if (pending) stringResource(R.string.ef_camera_pending)
                        else localizedEyesFreeMessage(state.lastSceneDescription),
                        Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.headlineSmall)
                    if (!pending) {
                        FilledTonalButton(onClick = tactileClick(action = onRepeat),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                            shape = MaterialTheme.shapes.medium) {
                            Text(stringResource(R.string.scan_repeat), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                Button(onClick = tactileClick {
                    if (pending) onClose() else {
                        photo = null
                        onScan()
                    }
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp),
                    shape = MaterialTheme.shapes.large) {
                    Text(stringResource(if (pending) R.string.scan_stop else R.string.scan_again),
                        style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
