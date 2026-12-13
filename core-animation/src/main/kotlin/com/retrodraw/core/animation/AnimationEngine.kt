package com.retrodraw.core.animation

import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.model.CelModel
import com.retrodraw.core.model.FpsChangeStrategy
import com.retrodraw.core.model.FrameModel
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.OnionSkinSettings
import com.retrodraw.core.model.PlaybackMode
import com.retrodraw.core.model.TimelineTimeFormat
import java.util.UUID
import kotlin.math.roundToInt

data class OnionSkinEntry(
    val frameIndex: Int,
    val tintArgb: Int,
    val alpha: Float
)

data class TimelineState(
    val frames: List<FrameModel>,
    val cels: Map<Pair<String, Int>, CelModel>
)

object AnimationEngine {

    fun addBlankFrame(
        state: TimelineState,
        afterIndex: Int
    ): Pair<TimelineState, Int> {
        val insertAt = (afterIndex + 1).coerceIn(0, state.frames.size)
        val shiftedCels = shiftCelsForInsert(state.cels, insertAt, count = 1)
        val updatedFrames = state.frames.toMutableList().apply {
            add(insertAt, FrameModel(index = insertAt))
        }.mapIndexed { idx, frame -> frame.copy(index = idx) }
        return TimelineState(updatedFrames, shiftedCels) to insertAt
    }

    fun insertEmptyFrames(
        state: TimelineState,
        afterIndex: Int,
        count: Int
    ): TimelineState {
        if (count <= 0) return state
        val insertAt = (afterIndex + 1).coerceIn(0, state.frames.size)
        val shiftedCels = shiftCelsForInsert(state.cels, insertAt, count = count)
        val updatedFrames = state.frames.toMutableList()
        repeat(count) { offset ->
            updatedFrames.add(insertAt + offset, FrameModel(index = insertAt + offset))
        }
        return TimelineState(
            frames = updatedFrames.mapIndexed { idx, frame -> frame.copy(index = idx) },
            cels = shiftedCels
        )
    }

    /**
     * Duplicates [frameIndex] right after itself using copy-on-write bitmap retention.
     */
    fun duplicateFrame(
        state: TimelineState,
        layers: List<LayerModel>,
        frameIndex: Int,
        bitmapStore: CowBitmapStore
    ): Pair<TimelineState, Int> {
        if (frameIndex !in state.frames.indices) return state to frameIndex
        val insertAt = frameIndex + 1
        val shiftedCels = shiftCelsForInsert(state.cels, insertAt, count = 1).toMutableMap()

        val sourceFrame = state.frames[frameIndex]
        val updatedFrames = state.frames.toMutableList().apply {
            add(insertAt, sourceFrame.copy(index = insertAt))
        }.mapIndexed { idx, f -> f.copy(index = idx) }

        for (layer in layers) {
            val sourceCel = state.cels[layer.id to frameIndex]
            if (sourceCel != null && sourceCel.bitmapKey != null) {
                val retainedKey = bitmapStore.retain(sourceCel.bitmapKey)
                shiftedCels[layer.id to insertAt] = CelModel(
                    id = UUID.randomUUID().toString(),
                    layerId = layer.id,
                    frameIndex = insertAt,
                    bitmapKey = retainedKey,
                    transform = sourceCel.transform
                )
            }
        }
        return TimelineState(updatedFrames, shiftedCels) to insertAt
    }

    fun deleteFrame(
        state: TimelineState,
        frameIndex: Int,
        bitmapStore: CowBitmapStore
    ): Pair<TimelineState, Int> {
        if (state.frames.size <= 1 || frameIndex !in state.frames.indices) {
            return state to frameIndex.coerceIn(0, (state.frames.size - 1).coerceAtLeast(0))
        }
        val newCels = mutableMapOf<Pair<String, Int>, CelModel>()
        for ((key, cel) in state.cels) {
            val (layerId, fIdx) = key
            when {
                fIdx == frameIndex -> bitmapStore.release(cel.bitmapKey)
                fIdx > frameIndex -> newCels[layerId to (fIdx - 1)] = cel.copy(frameIndex = fIdx - 1)
                else -> newCels[key] = cel
            }
        }
        val updatedFrames = state.frames.toMutableList().apply { removeAt(frameIndex) }
            .mapIndexed { idx, f -> f.copy(index = idx) }
        val nextSelected = frameIndex.coerceAtMost(updatedFrames.lastIndex)
        return TimelineState(updatedFrames, newCels) to nextSelected
    }

    fun setFrameDuration(state: TimelineState, frameIndex: Int, duration: Int): TimelineState {
        if (frameIndex !in state.frames.indices) return state
        val clamped = duration.coerceIn(1, 120)
        val updated = state.frames.mapIndexed { idx, frame ->
            if (idx == frameIndex) frame.copy(durationFrames = clamped) else frame
        }
        return state.copy(frames = updated)
    }

    /**
     * Moves a group of [selectedIndices] together to [targetIndex], preserving their
     * relative order and all associated cels across layers.
     */
    fun reorderFrameGroup(
        state: TimelineState,
        selectedIndices: Set<Int>,
        targetIndex: Int
    ): Pair<TimelineState, Set<Int>> {
        val valid = selectedIndices.filter { it in state.frames.indices }.sorted()
        if (valid.isEmpty() || state.frames.size <= 1) return state to selectedIndices

        val selectedSet = valid.toSet()
        val unselected = state.frames.indices.filter { it !in selectedSet }
        val clampedTarget = targetIndex.coerceIn(0, state.frames.lastIndex)

        // Determine insertion slot in the unselected list
        val movingForward = clampedTarget > valid.first()
        val beforeTargetUnselectedCount = if (movingForward) {
            (0..clampedTarget).count { it !in selectedSet }
        } else {
            (0 until clampedTarget).count { it !in selectedSet }
        }
        val insertPos = beforeTargetUnselectedCount.coerceIn(0, unselected.size)

        val newOrder = unselected.toMutableList().apply {
            addAll(insertPos, valid)
        }

        val oldToNew = HashMap<Int, Int>(newOrder.size)
        newOrder.forEachIndexed { newIdx, oldIdx -> oldToNew[oldIdx] = newIdx }

        val updatedFrames = newOrder.mapIndexed { newIdx, oldIdx ->
            state.frames[oldIdx].copy(index = newIdx)
        }
        val updatedCels = HashMap<Pair<String, Int>, CelModel>()
        for ((key, cel) in state.cels) {
            val mappedIdx = oldToNew[key.second] ?: key.second
            updatedCels[key.first to mappedIdx] = cel.copy(frameIndex = mappedIdx)
        }
        val newSelection = valid.mapNotNull { oldToNew[it] }.toSet()
        return TimelineState(updatedFrames, updatedCels) to newSelection
    }

    fun reverseFrames(state: TimelineState, startIndex: Int, endIndex: Int): TimelineState {
        val s = startIndex.coerceIn(0, state.frames.lastIndex)
        val e = endIndex.coerceIn(s, state.frames.lastIndex)
        if (s >= e) return state

        val updatedFrames = state.frames.toMutableList()
        val reversedSlice = updatedFrames.subList(s, e + 1).reversed()
        for (i in s..e) {
            updatedFrames[i] = reversedSlice[i - s].copy(index = i)
        }

        val updatedCels = state.cels.toMutableMap()
        val remap = (s..e).associateWith { i -> e - (i - s) }
        val movedEntries = state.cels.entries.filter { it.key.second in s..e }
        movedEntries.forEach { updatedCels.remove(it.key) }
        movedEntries.forEach { (key, cel) ->
            val newIdx = remap.getValue(key.second)
            updatedCels[key.first to newIdx] = cel.copy(frameIndex = newIdx)
        }
        return TimelineState(updatedFrames, updatedCels)
    }

    fun changeFps(
        state: TimelineState,
        oldFps: Int,
        newFps: Int,
        strategy: FpsChangeStrategy
    ): TimelineState {
        if (strategy == FpsChangeStrategy.KEEP_FRAME_COUNT || oldFps == newFps) {
            return state
        }
        val ratio = newFps.toFloat() / oldFps.toFloat()
        val resampledFrames = state.frames.map { frame ->
            val scaledDuration = (frame.durationFrames * ratio).roundToInt().coerceAtLeast(1)
            frame.copy(durationFrames = scaledDuration)
        }
        return state.copy(frames = resampledFrames)
    }

    fun resolveOnionSkinFrames(
        currentFrameIndex: Int,
        totalFrames: Int,
        settings: OnionSkinSettings
    ): List<OnionSkinEntry> {
        if (!settings.enabled || totalFrames <= 1) return emptyList()
        val result = mutableListOf<OnionSkinEntry>()

        val pastFrameTints = listOf(
            0xFFE53935.toInt(), // -1: Red
            0xFFFB8C00.toInt(), // -2: Orange
            0xFF1E88E5.toInt(), // -3: Blue
            0xFF00897B.toInt(), // -4: Teal
            0xFF6D4C41.toInt()  // -5: Brown
        )
        if (settings.showPrevious) {
            for (offset in 1..settings.previousCount.coerceIn(1, 5)) {
                val idx = currentFrameIndex - offset
                if (idx in 0 until totalFrames) {
                    val falloff = 1f - ((offset - 1).toFloat() / settings.previousCount.coerceAtLeast(1)) * 0.65f
                    result += OnionSkinEntry(
                        frameIndex = idx,
                        tintArgb = pastFrameTints.getOrElse(offset - 1) { settings.previousTintArgb },
                        alpha = (settings.baseOpacity * falloff).coerceIn(0.08f, 0.8f)
                    )
                }
            }
        }
        if (settings.showNext) {
            for (offset in 1..settings.nextCount.coerceIn(1, 5)) {
                val idx = currentFrameIndex + offset
                if (idx in 0 until totalFrames) {
                    val falloff = 1f - ((offset - 1).toFloat() / settings.nextCount.coerceAtLeast(1)) * 0.65f
                    result += OnionSkinEntry(
                        frameIndex = idx,
                        tintArgb = settings.nextTintArgb,
                        alpha = (settings.baseOpacity * falloff).coerceIn(0.05f, 0.8f)
                    )
                }
            }
        }
        return result
    }

    /**
     * Computes next (frameIndex, direction) for playback. Returns null when ONCE playback finishes.
     */
    fun nextPlaybackStep(
        currentIndex: Int,
        totalFrames: Int,
        mode: PlaybackMode,
        direction: Int
    ): Pair<Int, Int>? {
        if (totalFrames <= 1) return 0 to 1
        return when (mode) {
            PlaybackMode.LOOP -> ((currentIndex + 1) % totalFrames) to 1
            PlaybackMode.REVERSE -> {
                val next = if (currentIndex - 1 < 0) totalFrames - 1 else currentIndex - 1
                next to -1
            }
            PlaybackMode.ONCE -> {
                if (currentIndex + 1 >= totalFrames) null else (currentIndex + 1) to 1
            }
            PlaybackMode.PING_PONG -> {
                val candidate = currentIndex + direction
                when {
                    candidate >= totalFrames -> (totalFrames - 2).coerceAtLeast(0) to -1
                    candidate < 0 -> 1.coerceAtMost(totalFrames - 1) to 1
                    else -> candidate to direction
                }
            }
        }
    }

    fun findNextEmptyFrame(
        state: TimelineState,
        layerId: String,
        startAfter: Int
    ): Int? {
        for (idx in (startAfter + 1) until state.frames.size) {
            val cel = state.cels[layerId to idx]
            if (cel == null || cel.isEmpty) return idx
        }
        return null
    }

    fun formatTimelineTime(
        frameIndex: Int,
        fps: Int,
        format: TimelineTimeFormat
    ): String {
        val safeFps = fps.coerceAtLeast(1)
        return when (format) {
            TimelineTimeFormat.FRAMES -> "F${frameIndex + 1}"
            TimelineTimeFormat.SECONDS_FRAMES -> {
                val sec = frameIndex / safeFps
                val rem = frameIndex % safeFps
                "${sec}s+${rem}f"
            }
            TimelineTimeFormat.TIMECODE -> {
                val totalSeconds = frameIndex / safeFps
                val mins = totalSeconds / 60
                val secs = totalSeconds % 60
                val frames = frameIndex % safeFps
                "%02d:%02d:%02d".format(mins, secs, frames)
            }
        }
    }

    private fun shiftCelsForInsert(
        cels: Map<Pair<String, Int>, CelModel>,
        insertAt: Int,
        count: Int
    ): Map<Pair<String, Int>, CelModel> {
        val shifted = mutableMapOf<Pair<String, Int>, CelModel>()
        for ((key, cel) in cels) {
            val (layerId, fIdx) = key
            if (fIdx >= insertAt) {
                shifted[layerId to (fIdx + count)] = cel.copy(frameIndex = fIdx + count)
            } else {
                shifted[key] = cel
            }
        }
        return shifted
    }
}
