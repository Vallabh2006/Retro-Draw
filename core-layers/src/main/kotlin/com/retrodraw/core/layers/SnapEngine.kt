package com.retrodraw.core.layers

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import com.retrodraw.core.model.CelTransform
import kotlin.math.abs

data class ContentBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
}

data class SnapGuide(
    val isVertical: Boolean,
    val position: Float
)

data class SnapResult(
    val translationX: Float,
    val translationY: Float,
    val guides: List<SnapGuide>
)

object SnapEngine {

    /**
     * Fast stride-4 scan to find the tight non-transparent bounding box of [bitmap],
     * mapped through [transform]. Returns null if the bitmap is completely transparent.
     */
    fun computeContentBounds(
        bitmap: Bitmap,
        transform: CelTransform,
        canvasWidth: Int,
        canvasHeight: Int
    ): ContentBounds? {
        val w = bitmap.width
        val h = bitmap.height
        val stride = 4
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        val row = IntArray(w)
        var y = 0
        while (y < h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            var x = 0
            while (x < w) {
                if (Color.alpha(row[x]) > 8) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += stride
            }
            y += stride
        }
        if (maxX < minX || maxY < minY) return null

        val rect = RectF(minX.toFloat(), minY.toFloat(), (maxX + stride).coerceAtMost(w).toFloat(), (maxY + stride).coerceAtMost(h).toFloat())
        if (!transform.isIdentity) {
            LayerCompositor.buildTransformMatrix(transform, canvasWidth, canvasHeight).mapRect(rect)
        }
        return ContentBounds(rect.left, rect.top, rect.right, rect.bottom)
    }

    /**
     * Snaps [activeBounds] (left, center, right / top, center, bottom) to canvas edges,
     * canvas middle, and [otherBounds] (other visible layers/elements).
     */
    fun snapTranslation(
        activeBounds: ContentBounds,
        rawTx: Float,
        rawTy: Float,
        otherBounds: List<ContentBounds>,
        canvasWidth: Int,
        canvasHeight: Int,
        thresholdPx: Float = 14f
    ): SnapResult {
        val xTargets = buildList {
            add(0f)
            add(canvasWidth * 0.5f)
            add(canvasWidth.toFloat())
            otherBounds.forEach { b ->
                add(b.left)
                add(b.centerX)
                add(b.right)
            }
        }
        val yTargets = buildList {
            add(0f)
            add(canvasHeight * 0.5f)
            add(canvasHeight.toFloat())
            otherBounds.forEach { b ->
                add(b.top)
                add(b.centerY)
                add(b.bottom)
            }
        }

        val guides = mutableListOf<SnapGuide>()

        var bestDx = 0f
        var bestXDist = thresholdPx
        var snappedXLine: Float? = null
        val xAnchors = listOf(activeBounds.left, activeBounds.centerX, activeBounds.right)
        for (anchor in xAnchors) {
            for (target in xTargets) {
                val dist = abs(target - anchor)
                if (dist < bestXDist) {
                    bestXDist = dist
                    bestDx = target - anchor
                    snappedXLine = target
                }
            }
        }
        if (snappedXLine != null) {
            guides += SnapGuide(isVertical = true, position = snappedXLine)
        }

        var bestDy = 0f
        var bestYDist = thresholdPx
        var snappedYLine: Float? = null
        val yAnchors = listOf(activeBounds.top, activeBounds.centerY, activeBounds.bottom)
        for (anchor in yAnchors) {
            for (target in yTargets) {
                val dist = abs(target - anchor)
                if (dist < bestYDist) {
                    bestYDist = dist
                    bestDy = target - anchor
                    snappedYLine = target
                }
            }
        }
        if (snappedYLine != null) {
            guides += SnapGuide(isVertical = false, position = snappedYLine)
        }

        return SnapResult(
            translationX = rawTx + bestDx,
            translationY = rawTy + bestDy,
            guides = guides
        )
    }
}
