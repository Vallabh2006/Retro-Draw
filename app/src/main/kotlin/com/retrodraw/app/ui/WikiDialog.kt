package com.retrodraw.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class WikiTopic(val title: String, val body: String)

private val wikiTopics = listOf(
    WikiTopic(
        title = "Drawing",
        body = """
            • Brush & Pencil: Pressure-aware strokes with adjustable size, opacity, hardness, and stabilizer (0-100%).
            • Eraser: Clears pixels on the active layer only.
            • Shapes: Line, Rectangle, and Ellipse preview while dragging and commit on release.
            • Fill Bucket: Scanline flood fill with tolerance control and optional Fill All Layers boundary sampling.
            • Eyedropper: Tap or long-press the canvas to sample any visible colour.
            • Transform & Move: Drag to reposition, nudge in 5px steps, rotate with 15-degree snap, flip horizontally, and apply or cancel non-destructively.
        """.trimIndent()
    ),
    WikiTopic(
        title = "Paper Scan",
        body = """
            • Scan Empty Frames: Tap Scan Paper in the top bar, on an empty canvas, or on the camera icon inside any empty timeline cell.
            • Alignment Ghost: Enable Prev Ghost to overlay the previous frame inside the viewfinder for peg-bar alignment.
            • Clean-Up Modes: Choose Clean Ink, Soft Pencil, Colour, or Raw Photo. Adjust threshold, denoise, thickness, shadow removal, and invert.
            • Sequence Mode: Enable Seq to auto-advance to the next empty frame after each placement. Turn on Quick Accept to reuse your last settings without pausing.
        """.trimIndent()
    ),
    WikiTopic(
        title = "Timeline",
        body = """
            • Frame Actions: Add Blank Frame, Duplicate & Advance (copy-on-write), Add 6 Empty Frames for batch scanning, or Delete Frame.
            • Hold Frames: Tap a frame badge to cycle hold duration (1x to 4x) for animating on 1s, 2s, 3s, or 4s.
            • FPS & Playback: Tap the FPS badge to change between 1 and 120 FPS (Keep Frames or Keep Duration). Cycle Loop, Ping-Pong, Once, and Reverse playback modes, plus 0.25x-2x speed.
            • Onion Skin: Toggle previous (tinted) and next frame ghosts.
        """.trimIndent()
    ),
    WikiTopic(
        title = "Export & Keys",
        body = """
            • Export Formats: PNG, JPEG, WebP, Animated GIF89a, H.264 MP4 video, and editable .rdraw project bundles.
            • Autosave: Saves a crash-recovery snapshot every 15 seconds using atomic file writes.
            • Gestures: Two-finger drag/pinch/twist to pan, zoom, and rotate view. Two-finger tap = Undo (100 steps). Three-finger tap = Redo. Long-press = Eyedropper.
        """.trimIndent()
    )
)

@Composable
fun WikiDialog(onDismiss: () -> Unit) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    val topic = wikiTopics[selectedIdx]

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SharpCorner,
        title = {
            Text(
                text = "Retro Draw Guide",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    wikiTopics.forEachIndexed { idx, item ->
                        SegmentButton(
                            label = item.title,
                            selected = idx == selectedIdx,
                            onClick = { selectedIdx = idx },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Column(
                    modifier = Modifier
                        .height(220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = topic.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shape = SharpCorner) {
                Text("Close Wiki")
            }
        }
    )
}
