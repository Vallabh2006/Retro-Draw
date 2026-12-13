package com.retrodraw.app.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.retrodraw.core.model.FpsChangeStrategy
import com.retrodraw.core.model.OnionSkinSettings
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TimelineBar(
    state: StudioUiState,
    renderThumbnail: (Int) -> Bitmap,
    onSelectFrame: (Int) -> Unit,
    onToggleFrameSelection: (Int) -> Unit,
    onClearFrameSelection: () -> Unit,
    onReorderFrameGroup: (Int) -> Unit,
    onDuplicateFramesCount: (Set<Int>, Int) -> Unit,
    onDeleteFrames: (Set<Int>) -> Unit,
    onTogglePlayback: () -> Unit,
    onStopPlayback: () -> Unit,
    onAddBlankFrame: () -> Unit,
    onDuplicateFrame: (Boolean) -> Unit,
    onDeleteFrame: () -> Unit,
    onChangeFps: (Int, FpsChangeStrategy) -> Unit,
    onUpdateOnionSkin: ((OnionSkinSettings) -> OnionSkinSettings) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onCycleSpeed: () -> Unit,
    vertical: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showFpsDialog by remember { mutableStateOf(false) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var heldIndex by remember { mutableIntStateOf(-1) }
    var menuTargetIndex by remember { mutableIntStateOf(-1) }
    var duplicateCountTarget by remember { mutableStateOf<Set<Int>?>(null) }

    Surface(
        modifier = if (vertical) modifier.fillMaxHeight() else modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        if (vertical) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onTogglePlayback, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (state.isPlaying) {
                        Surface(
                            shape = CrispCorner,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .height(24.dp)
                                .alwaysVisibleFocusRing()
                                .clickable { showFpsDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text("${state.config.fps} FPS", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                            }
                        }
                    } else {
                        IconButton(onClick = onAddBlankFrame, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, "Add Frame", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onDuplicateFrame(true) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ContentCopy, "Duplicate Frame", modifier = Modifier.size(15.dp))
                    }
                    IconButton(
                        onClick = { onUpdateOnionSkin { it.copy(enabled = !it.enabled) } },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Layers,
                            "Onion Skin",
                            tint = if (state.onionSkin.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(onClick = onDeleteFrame, enabled = state.frames.size > 1, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Delete, "Delete Frame", modifier = Modifier.size(15.dp))
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    itemsIndexed(state.frames) { index, _ ->
                        val isPartOfGroupDrag = draggingIndex >= 0 &&
                            ((draggingIndex in state.selectedFrameIndices && index in state.selectedFrameIndices) || draggingIndex == index)
                        val isPartOfHoldBounce = heldIndex >= 0 &&
                            ((heldIndex in state.selectedFrameIndices && index in state.selectedFrameIndices) || heldIndex == index)
                        FrameCellItem(
                            index = index,
                            isSelected = index == state.currentFrameIndex,
                            isGrouped = index in state.selectedFrameIndices,
                            isBouncing = isPartOfHoldBounce,
                            isDragging = isPartOfGroupDrag,
                            dragOffsetPx = if (isPartOfGroupDrag) dragOffsetPx else 0f,
                            thumb = remember(state.canvasVersion, index, state.layers.size) { renderThumbnail(index) },
                            vertical = true,
                            totalFrames = state.frames.size,
                            onTap = {
                                if (state.selectedFrameIndices.isNotEmpty()) {
                                    onToggleFrameSelection(index)
                                } else {
                                    onSelectFrame(index)
                                }
                            },
                            onHoldStart = { heldIndex = index },
                            onHoldReleaseNoDrag = {
                                heldIndex = -1
                                menuTargetIndex = index
                            },
                            onDragDelta = { delta ->
                                draggingIndex = index
                                dragOffsetPx += delta
                            },
                            onDragFinish = { deltaPx ->
                                val slots = (deltaPx / 60f).roundToInt()
                                if (slots != 0) {
                                    if (index !in state.selectedFrameIndices && state.selectedFrameIndices.isNotEmpty()) {
                                        onClearFrameSelection()
                                    }
                                    onSelectFrame(index)
                                    onReorderFrameGroup((index + slots).coerceIn(0, state.frames.lastIndex))
                                }
                                heldIndex = -1
                                draggingIndex = -1
                                dragOffsetPx = 0f
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )
                    }
                }
            }
        } else {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSelectFrame((state.currentFrameIndex - 1).coerceAtLeast(0)) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.SkipPrevious, "Previous Frame", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onTogglePlayback, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onStopPlayback, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Stop, "Stop", modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { onSelectFrame((state.currentFrameIndex + 1).coerceAtMost(state.frames.lastIndex)) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.SkipNext, "Next Frame", modifier = Modifier.size(20.dp))
                        }

                        if (state.isPlaying) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = CrispCorner,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .height(28.dp)
                                    .alwaysVisibleFocusRing()
                                    .clickable { showFpsDialog = true }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                    Text(
                                        text = "${state.config.fps} FPS",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                shape = CrispCorner,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .height(28.dp)
                                    .alwaysVisibleFocusRing()
                                    .clickable { onCycleSpeed() }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text("${state.speedMultiplier}x", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                }
                            }
                            IconButton(onClick = onCyclePlaybackMode, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Repeat, state.playbackMode.label, modifier = Modifier.size(18.dp))
                            }
                        }

                        IconButton(
                            onClick = { onUpdateOnionSkin { it.copy(enabled = !it.enabled) } },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Layers,
                                contentDescription = "Onion Skin",
                                tint = if (state.onionSkin.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onAddBlankFrame, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Add, "Add Blank Frame", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onDuplicateFrame(true) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ContentCopy, "Duplicate Frame", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDeleteFrame, enabled = state.frames.size > 1, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, "Delete Frame", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    itemsIndexed(state.frames) { index, _ ->
                        val isPartOfGroupDrag = draggingIndex >= 0 &&
                            ((draggingIndex in state.selectedFrameIndices && index in state.selectedFrameIndices) || draggingIndex == index)
                        val isPartOfHoldBounce = heldIndex >= 0 &&
                            ((heldIndex in state.selectedFrameIndices && index in state.selectedFrameIndices) || heldIndex == index)
                        FrameCellItem(
                            index = index,
                            isSelected = index == state.currentFrameIndex,
                            isGrouped = index in state.selectedFrameIndices,
                            isBouncing = isPartOfHoldBounce,
                            isDragging = isPartOfGroupDrag,
                            dragOffsetPx = if (isPartOfGroupDrag) dragOffsetPx else 0f,
                            thumb = remember(state.canvasVersion, index, state.layers.size) { renderThumbnail(index) },
                            vertical = false,
                            totalFrames = state.frames.size,
                            onTap = {
                                if (state.selectedFrameIndices.isNotEmpty()) {
                                    onToggleFrameSelection(index)
                                } else {
                                    onSelectFrame(index)
                                }
                            },
                            onHoldStart = { heldIndex = index },
                            onHoldReleaseNoDrag = {
                                heldIndex = -1
                                menuTargetIndex = index
                            },
                            onDragDelta = { delta ->
                                draggingIndex = index
                                dragOffsetPx += delta
                            },
                            onDragFinish = { deltaPx ->
                                val slots = (deltaPx / 70f).roundToInt()
                                if (slots != 0) {
                                    if (index !in state.selectedFrameIndices && state.selectedFrameIndices.isNotEmpty()) {
                                        onClearFrameSelection()
                                    }
                                    onSelectFrame(index)
                                    onReorderFrameGroup((index + slots).coerceIn(0, state.frames.lastIndex))
                                }
                                heldIndex = -1
                                draggingIndex = -1
                                dragOffsetPx = 0f
                            },
                            modifier = Modifier.width(66.dp).height(54.dp)
                        )
                    }
                }
            }
        }
    }

    if (menuTargetIndex >= 0) {
        val targetSet = if (menuTargetIndex in state.selectedFrameIndices && state.selectedFrameIndices.isNotEmpty()) {
            state.selectedFrameIndices
        } else {
            setOf(menuTargetIndex)
        }
        val isMulti = targetSet.size > 1
        AlertDialog(
            onDismissRequest = { menuTargetIndex = -1 },
            shape = SharpCorner,
            title = {
                Text(if (isMulti) "${targetSet.size} Selected Frames" else "Frame ${menuTargetIndex + 1}")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onToggleFrameSelection(menuTargetIndex)
                            menuTargetIndex = -1
                        },
                        shape = SharpCorner,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (menuTargetIndex in state.selectedFrameIndices) "Deselect Frame" else "Select Frame (Multi)")
                    }
                    Button(
                        onClick = {
                            duplicateCountTarget = targetSet
                            menuTargetIndex = -1
                        },
                        shape = SharpCorner,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Duplicate...")
                    }
                    OutlinedButton(
                        onClick = {
                            onDeleteFrames(targetSet)
                            menuTargetIndex = -1
                        },
                        enabled = state.frames.size > 1,
                        shape = SharpCorner,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isMulti) "Delete Selected" else "Delete Frame")
                    }
                    if (state.selectedFrameIndices.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                onClearFrameSelection()
                                menuTargetIndex = -1
                            },
                            shape = SharpCorner,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Clear Selection")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { menuTargetIndex = -1 }, shape = SharpCorner) { Text("Close") }
            }
        )
    }

    duplicateCountTarget?.let { targets ->
        var copies by remember { mutableIntStateOf(1) }
        AlertDialog(
            onDismissRequest = { duplicateCountTarget = null },
            shape = SharpCorner,
            title = { Text("Duplicate ${targets.size} Frame(s)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("How many copies? ($copies)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = copies.toFloat(),
                        onValueChange = { copies = it.roundToInt().coerceIn(1, 20) },
                        valueRange = 1f..20f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 5).forEach { n ->
                            SegmentButton(
                                label = "×$n",
                                selected = copies == n,
                                onClick = { copies = n },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDuplicateFramesCount(targets, copies)
                        duplicateCountTarget = null
                    },
                    shape = SharpCorner
                ) { Text("Duplicate") }
            },
            dismissButton = {
                TextButton(onClick = { duplicateCountTarget = null }, shape = SharpCorner) { Text("Cancel") }
            }
        )
    }

    if (showFpsDialog) {
        FpsControlDialog(
            currentFps = state.config.fps,
            onDismiss = { showFpsDialog = false },
            onApply = { fps, strategy ->
                onChangeFps(fps, strategy)
                showFpsDialog = false
            }
        )
    }
}

@Composable
private fun FrameCellItem(
    index: Int,
    isSelected: Boolean,
    isGrouped: Boolean,
    isBouncing: Boolean,
    isDragging: Boolean,
    dragOffsetPx: Float,
    thumb: Bitmap,
    vertical: Boolean,
    totalFrames: Int,
    onTap: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldReleaseNoDrag: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragFinish: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val bounceScale by animateFloatAsState(
        targetValue = if (isBouncing || isDragging) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "FrameBounce"
    )

    Box(
        modifier = modifier
            .offset {
                if (!isDragging) IntOffset.Zero
                else if (vertical) IntOffset(0, dragOffsetPx.roundToInt())
                else IntOffset(dragOffsetPx.roundToInt(), 0)
            }
            .scale(bounceScale)
            .clip(CrispCorner)
            .border(
                BorderStroke(
                    width = if (isDragging || isGrouped || isSelected) 2.dp else 1.dp,
                    color = when {
                        isDragging || isGrouped -> MaterialTheme.colorScheme.onSurface
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outline
                    }
                ),
                shape = CrispCorner
            )
            .background(
                if (isGrouped || isDragging) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .pointerInput(index, totalFrames, vertical) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startTime = System.currentTimeMillis()
                    var holdTriggered = false
                    var movedBeforeHold = false
                    var totalDrag = 0f
                    var lastPos = down.position

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (holdTriggered) {
                                if (abs(totalDrag) > 14f) {
                                    onDragFinish(totalDrag)
                                } else {
                                    onHoldReleaseNoDrag()
                                }
                            } else if (!movedBeforeHold) {
                                onTap()
                            }
                            break
                        }

                        val delta = if (vertical) change.position.y - lastPos.y else change.position.x - lastPos.x
                        lastPos = change.position
                        val distFromStart = (change.position - down.position).getDistance()

                        if (!holdTriggered) {
                            if (distFromStart > 16f) {
                                movedBeforeHold = true
                                break
                            }
                            if (System.currentTimeMillis() - startTime >= 600L) {
                                holdTriggered = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onHoldStart()
                            }
                        } else {
                            change.consume()
                            totalDrag += delta
                            onDragDelta(delta)
                        }
                    }
                }
            }
    ) {
        Image(
            bitmap = thumb.asImageBitmap(),
            contentDescription = "Frame ${index + 1}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(3.dp),
            shape = CrispCorner,
            color = Color.Black.copy(alpha = 0.65f)
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun FpsControlDialog(
    currentFps: Int,
    onDismiss: () -> Unit,
    onApply: (Int, FpsChangeStrategy) -> Unit
) {
    var selectedFps by remember { mutableIntStateOf(currentFps) }
    var strategy by remember { mutableStateOf(FpsChangeStrategy.KEEP_FRAME_COUNT) }
    val presets = listOf(6, 8, 12, 15, 24, 25, 30, 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SharpCorner,
        title = {
            Text(
                "Project FPS ($selectedFps)",
                modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Slider(
                    value = selectedFps.toFloat(),
                    onValueChange = { selectedFps = it.roundToInt().coerceIn(1, 120) },
                    valueRange = 1f..120f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.take(4).forEach { p ->
                        SegmentButton(
                            label = "$p",
                            selected = selectedFps == p,
                            onClick = { selectedFps = p },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.drop(4).forEach { p ->
                        SegmentButton(
                            label = "$p",
                            selected = selectedFps == p,
                            onClick = { selectedFps = p },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text("When changing FPS:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentButton(
                        label = "Keep Frames",
                        selected = strategy == FpsChangeStrategy.KEEP_FRAME_COUNT,
                        onClick = { strategy = FpsChangeStrategy.KEEP_FRAME_COUNT },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentButton(
                        label = "Keep Duration",
                        selected = strategy == FpsChangeStrategy.KEEP_DURATION,
                        onClick = { strategy = FpsChangeStrategy.KEEP_DURATION },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(selectedFps, strategy) }, shape = SharpCorner) {
                Text("Apply FPS")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = SharpCorner) {
                Text("Cancel")
            }
        }
    )
}
