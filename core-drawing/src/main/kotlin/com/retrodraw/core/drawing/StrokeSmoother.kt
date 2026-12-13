package com.retrodraw.core.drawing

import kotlin.math.hypot

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Real-time stroke smoother using weighted exponential filtering and velocity-aware stabilization.
 */
class StrokeSmoother(private val smoothing: Float) {
    private var lastFiltered: StrokePoint? = null

    fun reset() {
        lastFiltered = null
    }

    fun filter(raw: StrokePoint): StrokePoint {
        val prev = lastFiltered
        if (prev == null || smoothing <= 0.01f) {
            lastFiltered = raw
            return raw
        }
        // Higher smoothing = stronger lag/filtering (alpha closer to 0.12)
        val alpha = (1f - smoothing.coerceIn(0f, 0.95f) * 0.88f).coerceIn(0.10f, 1f)
        val fx = prev.x + alpha * (raw.x - prev.x)
        val fy = prev.y + alpha * (raw.y - prev.y)
        val fp = prev.pressure + alpha * (raw.pressure - prev.pressure)
        val dt = (raw.timestampMs - prev.timestampMs).coerceAtLeast(1L)
        val dist = hypot(fx - prev.x, fy - prev.y)
        val velocity = dist / dt
        // Slight pressure modulation for natural ink feel if stylus pressure is constant
        val result = StrokePoint(fx, fy, fp, raw.timestampMs)
        lastFiltered = result
        return result.copy(pressure = if (raw.pressure == 1f && velocity > 0f) fp else result.pressure)
    }
}
