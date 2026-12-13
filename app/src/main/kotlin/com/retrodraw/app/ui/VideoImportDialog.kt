package com.retrodraw.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.retrodraw.core.export.VideoAspectRatio
import com.retrodraw.core.export.VideoImportSettings
import com.retrodraw.core.export.VideoImporter
import com.retrodraw.core.export.VideoMetadata
import com.retrodraw.core.export.VideoSizePreset
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoImportDialog(
    metadata: VideoMetadata,
    projectWidth: Int,
    projectHeight: Int,
    importProgress: Float?,
    onDismiss: () -> Unit,
    onConfirmImport: (VideoImportSettings) -> Unit
) {
    var settings by remember { mutableStateOf(VideoImportSettings()) }
    val (targetW, targetH) = remember(metadata, settings, projectWidth, projectHeight) {
        VideoImporter.computeTargetDimensions(metadata, settings, projectWidth, projectHeight)
    }
    val previewBmp = remember(metadata.previewFrame, targetW, targetH) {
        metadata.previewFrame?.let {
            VideoImporter.formatFrameToAspectAndSize(it, targetW.coerceAtMost(480), targetH.coerceAtMost(480))
        }
    }
    val estFrames = remember(metadata.durationMs, settings) {
        val stepMs = (1000L / settings.fps.coerceIn(1, 30)).coerceAtLeast(33L)
        min(((metadata.durationMs / stepMs).toInt() + 1).coerceAtLeast(1), settings.maxFrames)
    }

    AlertDialog(
        onDismissRequest = { if (importProgress == null) onDismiss() },
        shape = SharpCorner,
        title = {
            Text(
                text = "Import Video Settings",
                modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Video Frame Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text("No preview available", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text(
                    text = "Output: ${targetW}×${targetH} • ~$estFrames frames (${metadata.durationMs / 1000f}s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("FPS: ${settings.fps}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = settings.fps.toFloat(),
                    onValueChange = { settings = settings.copy(fps = it.roundToInt().coerceIn(1, 30)) },
                    valueRange = 1f..30f
                )

                Text("Aspect Ratio", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    VideoAspectRatio.entries.forEach { ar ->
                        SegmentButton(
                            label = ar.label,
                            selected = settings.aspectRatio == ar,
                            onClick = { settings = settings.copy(aspectRatio = ar) }
                        )
                    }
                }

                Text("Size", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    VideoSizePreset.entries.forEach { sz ->
                        SegmentButton(
                            label = sz.label,
                            selected = settings.sizePreset == sz,
                            onClick = { settings = settings.copy(sizePreset = sz) }
                        )
                    }
                }

                Text("Max Frames: ${settings.maxFrames}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = settings.maxFrames.toFloat(),
                    onValueChange = { settings = settings.copy(maxFrames = it.roundToInt().coerceIn(1, 120)) },
                    valueRange = 1f..120f
                )

                if (importProgress != null) {
                    LinearProgressIndicator(progress = { importProgress }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmImport(settings) },
                enabled = importProgress == null,
                shape = SharpCorner
            ) {
                Text(if (importProgress == null) "Import $estFrames Frames" else "Importing...")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = importProgress == null,
                shape = SharpCorner
            ) {
                Text("Cancel")
            }
        }
    )
}
