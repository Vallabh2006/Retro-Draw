package com.retrodraw.core.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeSmootherTest {

    @Test
    fun smootherDampensJitterWhenEnabled() {
        val smoother = StrokeSmoother(smoothing = 0.8f)
        val p0 = smoother.filter(StrokePoint(0f, 0f, 1f, 10L))
        val p1 = smoother.filter(StrokePoint(100f, 0f, 1f, 20L))
        assertEquals(0f, p0.x, 0.01f)
        assertTrue("Expected smoothed x < 100f, got ${p1.x}", p1.x < 50f)
    }

    @Test
    fun smootherPassesThroughWhenZero() {
        val smoother = StrokeSmoother(smoothing = 0f)
        smoother.filter(StrokePoint(0f, 0f, 1f, 10L))
        val p1 = smoother.filter(StrokePoint(100f, 50f, 0.5f, 20L))
        assertEquals(100f, p1.x, 0.01f)
        assertEquals(50f, p1.y, 0.01f)
    }
}
