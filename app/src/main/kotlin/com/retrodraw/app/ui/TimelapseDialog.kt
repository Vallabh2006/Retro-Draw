package com.retrodraw.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun TimelapseDialog(
    steps: List<ByteArray>,
    onDismiss: () -> Unit
) {
    var currentStep by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(steps.isNotEmpty()) }
    var speed by remember { mutableIntStateOf(2) }

    LaunchedEffect(isPlaying, steps.size, speed) {
        if (!isPlaying || steps.isEmpty()) return@LaunchedEffect
        while (isPlaying) {
            delay((240L / speed.coerceAtLeast(1)).coerceAtLeast(35L))
            if (currentStep + 1 < steps.size) {
                currentStep++
            } else {
                isPlaying = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SharpCorner,
        title = {
            Text(
                text = "Drawing Timelapse",
                modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (steps.isEmpty()) {
                        Text(
                            text = "Draw on the canvas to record your timelapse.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val safeIdx = currentStep.coerceIn(0, steps.lastIndex)
                        val bmp = remember(safeIdx, steps) {
                            val bytes = steps[safeIdx]
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Timelapse Step ${safeIdx + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (steps.isNotEmpty()) {
                    Slider(
                        value = currentStep.toFloat(),
                        onValueChange = {
                            isPlaying = false
                            currentStep = it.roundToInt().coerceIn(0, steps.lastIndex)
                        },
                        valueRange = 0f..steps.lastIndex.coerceAtLeast(1).toFloat()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (currentStep >= steps.lastIndex) currentStep = 0
                                    isPlaying = !isPlaying
                                },
                                modifier = Modifier.size(36.dp).alwaysVisibleFocusRing()
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play"
                                )
                            }
                            IconButton(
                                onClick = {
                                    currentStep = 0
                                    isPlaying = true
                                },
                                modifier = Modifier.size(36.dp).alwaysVisibleFocusRing()
                            ) {
                                Icon(Icons.Default.Replay, contentDescription = "Restart Timelapse")
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Step ${currentStep + 1} / ${steps.size}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1, 2, 4).forEach { s ->
                                SegmentButton(
                                    label = "${s}x",
                                    selected = speed == s,
                                    onClick = { speed = s }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shape = SharpCorner) {
                Text("Close")
            }
        }
    )
}
