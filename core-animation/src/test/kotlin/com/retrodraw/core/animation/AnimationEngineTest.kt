package com.retrodraw.core.animation

import com.retrodraw.core.model.FpsChangeStrategy
import com.retrodraw.core.model.FrameModel
import com.retrodraw.core.model.OnionSkinSettings
import com.retrodraw.core.model.PlaybackMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnimationEngineTest {

    @Test
    fun addBlankAndInsertEmptyFramesMaintainsIndices() {
        val initial = TimelineState(frames = listOf(FrameModel(0)), cels = emptyMap())
        val (afterBlank, insertedIdx) = AnimationEngine.addBlankFrame(initial, 0)
        assertEquals(1, insertedIdx)
        assertEquals(2, afterBlank.frames.size)

        val afterBulk = AnimationEngine.insertEmptyFrames(afterBlank, 1, 4)
        assertEquals(6, afterBulk.frames.size)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), afterBulk.frames.map { it.index })
    }

    @Test
    fun changeFpsKeepDurationScalesHoldFrames() {
        val state = TimelineState(
            frames = listOf(FrameModel(0, durationFrames = 1), FrameModel(1, durationFrames = 2)),
            cels = emptyMap()
        )
        val resampled = AnimationEngine.changeFps(state, oldFps = 12, newFps = 24, FpsChangeStrategy.KEEP_DURATION)
        assertEquals(2, resampled.frames[0].durationFrames)
        assertEquals(4, resampled.frames[1].durationFrames)
    }

    @Test
    fun onionSkinAndPlaybackModesWork() {
        val entries = AnimationEngine.resolveOnionSkinFrames(
            currentFrameIndex = 2,
            totalFrames = 5,
            settings = OnionSkinSettings(enabled = true, previousCount = 2, nextCount = 1)
        )
        assertEquals(3, entries.size)
        assertEquals(listOf(1, 0, 3), entries.map { it.frameIndex })

        assertEquals(0 to 1, AnimationEngine.nextPlaybackStep(2, 3, PlaybackMode.LOOP, 1))
        assertNull(AnimationEngine.nextPlaybackStep(2, 3, PlaybackMode.ONCE, 1))
        assertEquals(1 to -1, AnimationEngine.nextPlaybackStep(2, 3, PlaybackMode.PING_PONG, 1))
    }

    @Test
    fun reorderFrameGroupMovesSelectedFramesTogether() {
        val state = TimelineState(
            frames = listOf(FrameModel(0, label = "A"), FrameModel(1, label = "B"), FrameModel(2, label = "C"), FrameModel(3, label = "D")),
            cels = emptyMap()
        )
        val (reorderedForward, newSelForward) = AnimationEngine.reorderFrameGroup(state, setOf(0, 1), targetIndex = 3)
        assertEquals(listOf("C", "D", "A", "B"), reorderedForward.frames.map { it.label })
        assertEquals(setOf(2, 3), newSelForward)

        val (reorderedBack, newSelBack) = AnimationEngine.reorderFrameGroup(state, setOf(2, 3), targetIndex = 0)
        assertEquals(listOf("C", "D", "A", "B"), reorderedBack.frames.map { it.label })
        assertEquals(setOf(0, 1), newSelBack)
    }
}
