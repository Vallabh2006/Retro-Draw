package com.retrodraw.core.drawing

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import com.retrodraw.core.model.BrushSettings
import com.retrodraw.core.model.BrushType
import com.retrodraw.core.model.DrawingTool
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

object DrawingEngine {

    fun drawDab(
        canvas: Canvas,
        point: StrokePoint,
        colorArgb: Int,
        tool: DrawingTool,
        settings: BrushSettings,
        alphaLocked: Boolean
    ) {
        val radius = computeRadius(point.pressure, settings, tool)
        val paint = createPaint(colorArgb, tool, settings, alphaLocked, radius)
        drawStamp(canvas, point.x, point.y, radius, paint, tool, settings.brushType)
    }

    fun drawSegment(
        canvas: Canvas,
        from: StrokePoint,
        to: StrokePoint,
        colorArgb: Int,
        tool: DrawingTool,
        settings: BrushSettings,
        alphaLocked: Boolean
    ) {
        val dist = hypot(to.x - from.x, to.y - from.y)
        val avgPressure = (from.pressure + to.pressure) * 0.5f
        val baseRadius = computeRadius(avgPressure, settings, tool)
        val step = max(1f, baseRadius * 0.25f)
        val steps = max(1, (dist / step).toInt())

        val paint = createPaint(colorArgb, tool, settings, alphaLocked, baseRadius)

        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = from.x + (to.x - from.x) * t
            val y = from.y + (to.y - from.y) * t
            val p = from.pressure + (to.pressure - from.pressure) * t
            val r = computeRadius(p, settings, tool)
            drawStamp(canvas, x, y, r, paint, tool, settings.brushType)
        }
    }

    private fun drawStamp(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        paint: Paint,
        tool: DrawingTool,
        brushType: BrushType
    ) {
        if (tool == DrawingTool.ERASER || tool == DrawingTool.PENCIL) {
            if (tool == DrawingTool.PENCIL) paint.isAntiAlias = false
            canvas.drawCircle(x, y, radius, paint)
            return
        }
        when (brushType) {
            BrushType.ROUND, BrushType.AIRBRUSH -> canvas.drawCircle(x, y, radius, paint)
            BrushType.HARD_PIXEL -> {
                paint.isAntiAlias = false
                canvas.drawRect(x - radius, y - radius, x + radius, y + radius, paint)
            }
            BrushType.CHISEL -> {
                canvas.save()
                canvas.rotate(-35f, x, y)
                canvas.drawRect(x - radius * 1.1f, y - radius * 0.35f, x + radius * 1.1f, y + radius * 0.35f, paint)
                canvas.restore()
            }
            BrushType.CHARCOAL -> {
                val grainCount = 6
                val rGrain = (radius * 0.35f).coerceAtLeast(1f)
                for (g in 0 until grainCount) {
                    val ox = (Random.nextFloat() - 0.5f) * radius * 1.4f
                    val oy = (Random.nextFloat() - 0.5f) * radius * 1.4f
                    canvas.drawCircle(x + ox, y + oy, rGrain, paint)
                }
            }
        }
    }

    fun drawShape(
        canvas: Canvas,
        tool: DrawingTool,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        colorArgb: Int,
        settings: BrushSettings,
        alphaLocked: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = (settings.opacity * 255).toInt().coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeWidth = settings.size.coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (alphaLocked) {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            }
        }
        when (tool) {
            DrawingTool.LINE -> canvas.drawLine(startX, startY, endX, endY, paint)
            DrawingTool.DOTTED_LINE -> {
                val step = (settings.size * 2.2f).coerceAtLeast(8f)
                paint.pathEffect = DashPathEffect(floatArrayOf(settings.size.coerceAtLeast(2f), step), 0f)
                canvas.drawLine(startX, startY, endX, endY, paint)
            }
            DrawingTool.RECTANGLE -> {
                val rect = RectF(min(startX, endX), min(startY, endY), max(startX, endX), max(startY, endY))
                canvas.drawRect(rect, paint)
            }
            DrawingTool.CIRCLE -> {
                val r = hypot(endX - startX, endY - startY).coerceAtLeast(1f)
                canvas.drawCircle(startX, startY, r, paint)
            }
            DrawingTool.ELLIPSE -> {
                val rect = RectF(min(startX, endX), min(startY, endY), max(startX, endX), max(startY, endY))
                canvas.drawOval(rect, paint)
            }
            DrawingTool.TWO_FOCUS_ELLIPSE -> {
                // Foci at (startX, startY) and (endX, endY); semi-major a = focalDist * 0.72, semi-minor b = sqrt(a^2 - c^2)
                val cx = (startX + endX) * 0.5f
                val cy = (startY + endY) * 0.5f
                val focalDist = hypot(endX - startX, endY - startY).coerceAtLeast(4f)
                val c = focalDist * 0.5f
                val a = focalDist * 0.75f
                val b = kotlin.math.sqrt((a * a - c * c).coerceAtLeast(4f))
                val angleDeg = Math.toDegrees(kotlin.math.atan2((endY - startY).toDouble(), (endX - startX).toDouble())).toFloat()
                canvas.save()
                canvas.rotate(angleDeg, cx, cy)
                canvas.drawOval(RectF(cx - a, cy - b, cx + a, cy + b), paint)
                canvas.restore()
            }
            DrawingTool.TRIANGLE -> {
                val minX = min(startX, endX)
                val maxX = max(startX, endX)
                val minY = min(startY, endY)
                val maxY = max(startY, endY)
                val path = Path().apply {
                    moveTo((minX + maxX) * 0.5f, minY)
                    lineTo(maxX, maxY)
                    lineTo(minX, maxY)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            DrawingTool.DIAMOND -> {
                val minX = min(startX, endX)
                val maxX = max(startX, endX)
                val minY = min(startY, endY)
                val maxY = max(startY, endY)
                val cx = (minX + maxX) * 0.5f
                val cy = (minY + maxY) * 0.5f
                val path = Path().apply {
                    moveTo(cx, minY)
                    lineTo(maxX, cy)
                    lineTo(cx, maxY)
                    lineTo(minX, cy)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            DrawingTool.PENTAGON, DrawingTool.HEXAGON -> {
                val sides = if (tool == DrawingTool.PENTAGON) 5 else 6
                val r = hypot(endX - startX, endY - startY).coerceAtLeast(4f)
                val path = Path()
                for (i in 0 until sides) {
                    val angle = Math.toRadians(-90.0 + i * (360.0 / sides))
                    val px = startX + (r * cos(angle)).toFloat()
                    val py = startY + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            DrawingTool.ARROW -> {
                canvas.drawLine(startX, startY, endX, endY, paint)
                val angle = kotlin.math.atan2((endY - startY).toDouble(), (endX - startX).toDouble())
                val headLen = (settings.size * 2.8f).coerceIn(14f, 60f)
                val x1 = endX - headLen * cos(angle - Math.PI / 6).toFloat()
                val y1 = endY - headLen * sin(angle - Math.PI / 6).toFloat()
                val x2 = endX - headLen * cos(angle + Math.PI / 6).toFloat()
                val y2 = endY - headLen * sin(angle + Math.PI / 6).toFloat()
                canvas.drawLine(endX, endY, x1, y1, paint)
                canvas.drawLine(endX, endY, x2, y2, paint)
            }
            DrawingTool.STAR -> {
                val rOuter = hypot(endX - startX, endY - startY).coerceAtLeast(4f)
                val rInner = rOuter * 0.42f
                val path = Path()
                for (i in 0 until 10) {
                    val angle = Math.toRadians((-90.0 + i * 36.0))
                    val r = if (i % 2 == 0) rOuter else rInner
                    val px = startX + (r * cos(angle)).toFloat()
                    val py = startY + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            else -> Unit
        }
    }

    /**
     * Scanline flood fill with colour tolerance [0..255].
     * If [sampleBitmap] is provided (e.g. merged all-layers composite), boundaries are sampled
     * from [sampleBitmap] while pixels are written to [targetBitmap].
     */
    fun floodFill(
        targetBitmap: Bitmap,
        sampleBitmap: Bitmap?,
        startX: Int,
        startY: Int,
        fillColorArgb: Int,
        tolerance: Int,
        alphaLocked: Boolean
    ): Boolean {
        val w = targetBitmap.width
        val h = targetBitmap.height
        if (startX !in 0 until w || startY !in 0 until h) return false

        val source = sampleBitmap ?: targetBitmap
        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val dstPixels = if (source === targetBitmap) {
            srcPixels
        } else {
            IntArray(w * h).also { targetBitmap.getPixels(it, 0, w, 0, 0, w, h) }
        }

        val targetColor = srcPixels[startY * w + startX]
        if (source === targetBitmap && colorsMatch(targetColor, fillColorArgb, 0)) {
            return false
        }

        val visited = BooleanArray(w * h)
        val stack = IntArray(w * h)
        var sp = 0
        stack[sp++] = startY * w + startX
        visited[startY * w + startX] = true

        while (sp > 0) {
            val idx = stack[--sp]
            val y = idx / w
            val x = idx % w

            if (alphaLocked) {
                val dstAlpha = Color.alpha(dstPixels[idx])
                if (dstAlpha > 0) {
                    dstPixels[idx] = Color.argb(
                        dstAlpha,
                        Color.red(fillColorArgb),
                        Color.green(fillColorArgb),
                        Color.blue(fillColorArgb)
                    )
                }
            } else {
                dstPixels[idx] = fillColorArgb
            }

            if (x > 0) {
                val n = idx - 1
                if (!visited[n] && colorsMatch(srcPixels[n], targetColor, tolerance)) {
                    visited[n] = true
                    stack[sp++] = n
                }
            }
            if (x < w - 1) {
                val n = idx + 1
                if (!visited[n] && colorsMatch(srcPixels[n], targetColor, tolerance)) {
                    visited[n] = true
                    stack[sp++] = n
                }
            }
            if (y > 0) {
                val n = idx - w
                if (!visited[n] && colorsMatch(srcPixels[n], targetColor, tolerance)) {
                    visited[n] = true
                    stack[sp++] = n
                }
            }
            if (y < h - 1) {
                val n = idx + w
                if (!visited[n] && colorsMatch(srcPixels[n], targetColor, tolerance)) {
                    visited[n] = true
                    stack[sp++] = n
                }
            }
        }

        targetBitmap.setPixels(dstPixels, 0, w, 0, 0, w, h)
        return true
    }

    fun pickColor(bitmap: Bitmap, x: Int, y: Int): Int? {
        if (x !in 0 until bitmap.width || y !in 0 until bitmap.height) return null
        return bitmap.getPixel(x, y)
    }

    private fun computeRadius(pressure: Float, settings: BrushSettings, tool: DrawingTool): Float {
        val p = if (settings.pressureSensitivity) pressure.coerceIn(0.15f, 1.5f) else 1f
        val base = when (tool) {
            DrawingTool.PENCIL -> settings.size * 0.35f
            else -> settings.size * 0.5f
        }
        return (base * p).coerceAtLeast(0.5f)
    }

    private fun createPaint(
        colorArgb: Int,
        tool: DrawingTool,
        settings: BrushSettings,
        alphaLocked: Boolean,
        radius: Float
    ): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            if (tool == DrawingTool.ERASER) {
                color = Color.TRANSPARENT
                alpha = (settings.opacity * 255).toInt().coerceIn(0, 255)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            } else {
                color = colorArgb
                val baseAlpha = (Color.alpha(colorArgb) * settings.opacity).toInt().coerceIn(0, 255)
                alpha = when {
                    tool == DrawingTool.PENCIL -> (baseAlpha * 0.85f).toInt()
                    settings.brushType == BrushType.AIRBRUSH -> (baseAlpha * 0.22f).toInt().coerceAtLeast(4)
                    settings.brushType == BrushType.CHARCOAL -> (baseAlpha * 0.55f).toInt().coerceAtLeast(8)
                    else -> baseAlpha
                }
                if (alphaLocked) {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                }
            }
            val effectiveHardness = if (settings.brushType == BrushType.AIRBRUSH) 0.1f else settings.hardness
            if (effectiveHardness < 0.85f && radius > 2f && tool != DrawingTool.PENCIL && settings.brushType != BrushType.HARD_PIXEL) {
                val blurRadius = ((1f - effectiveHardness) * radius * 0.8f).coerceAtLeast(0.5f)
                maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
            }
        }
    }

    private fun colorsMatch(a: Int, b: Int, tolerance: Int): Boolean {
        val da = abs(Color.alpha(a) - Color.alpha(b))
        val dr = abs(Color.red(a) - Color.red(b))
        val dg = abs(Color.green(a) - Color.green(b))
        val db = abs(Color.blue(a) - Color.blue(b))
        return da <= tolerance && dr <= tolerance && dg <= tolerance && db <= tolerance
    }
}
