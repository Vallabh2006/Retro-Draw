package com.retrodraw.core.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.model.CelModel
import com.retrodraw.core.model.NormalizedPoint
import com.retrodraw.core.model.ScanOutputMode
import com.retrodraw.core.model.ScanSettings
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ScanResult(
    val cel: CelModel,
    val processedBitmap: Bitmap,
    val referenceBitmapKey: String? = null
)

interface PaperScanner {
    fun processPreview(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        settings: ScanSettings
    ): Bitmap

    fun scan(
        source: Bitmap,
        targetFrame: Int,
        targetLayerId: String,
        targetWidth: Int,
        targetHeight: Int,
        settings: ScanSettings,
        bitmapStore: CowBitmapStore
    ): ScanResult
}

/**
 * On-device Paper Scan pipeline:
 * 1. Perspective correction using 4-corner homography (Matrix.setPolyToPoly)
 * 2. Illumination normalization (downsampled background estimation + division)
 * 3. Line extraction (Ink, Soft Pencil, Colour, or Raw Photo)
 * 4. Morphological line thickness & speckle denoise
 * 5. Optional invert & recolour
 */
class OnDevicePaperScanner : PaperScanner {

    override fun processPreview(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        settings: ScanSettings
    ): Bitmap {
        // Process at reduced resolution (<= 640px) for <150ms live slider preview
        val scale = min(1f, 640f / max(targetWidth, targetHeight).toFloat())
        val pw = (targetWidth * scale).roundToInt().coerceAtLeast(64)
        val ph = (targetHeight * scale).roundToInt().coerceAtLeast(64)
        return runPipeline(source, pw, ph, settings)
    }

    override fun scan(
        source: Bitmap,
        targetFrame: Int,
        targetLayerId: String,
        targetWidth: Int,
        targetHeight: Int,
        settings: ScanSettings,
        bitmapStore: CowBitmapStore
    ): ScanResult {
        val processed = runPipeline(source, targetWidth, targetHeight, settings)
        val bitmapKey = bitmapStore.putNew(processed)
        val refKey = if (settings.retainReferenceLayer) {
            val warpedRef = warpPerspective(source, targetWidth, targetHeight, settings.corners)
            bitmapStore.putNew(warpedRef)
        } else {
            null
        }
        val cel = CelModel(
            id = UUID.randomUUID().toString(),
            layerId = targetLayerId,
            frameIndex = targetFrame,
            bitmapKey = bitmapKey
        )
        return ScanResult(cel = cel, processedBitmap = processed, referenceBitmapKey = refKey)
    }

    private fun runPipeline(
        source: Bitmap,
        outWidth: Int,
        outHeight: Int,
        settings: ScanSettings
    ): Bitmap {
        val safeW = outWidth.coerceAtLeast(1)
        val safeH = outHeight.coerceAtLeast(1)
        val boundedSource = if (max(source.width, source.height) > 2400) {
            val factor = 2400f / max(source.width, source.height).toFloat()
            Bitmap.createScaledBitmap(
                source,
                (source.width * factor).roundToInt().coerceAtLeast(1),
                (source.height * factor).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }
        val warped = warpPerspective(boundedSource, safeW, safeH, settings.corners)
        if (boundedSource !== source) boundedSource.recycle()
        if (settings.outputMode == ScanOutputMode.RAW_PHOTO) {
            return warped
        }

        val count = safeW * safeH
        val pixels = IntArray(count)
        warped.getPixels(pixels, 0, safeW, 0, 0, safeW, safeH)

        val lum = FloatArray(count)
        for (i in 0 until count) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            var l = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            if (settings.invert) l = 1f - l
            lum[i] = l
        }

        val normalizedLum = if (settings.removeShadows) {
            val bg = estimateBackground(lum, safeW, safeH)
            FloatArray(count) { i ->
                val denom = bg[i].coerceAtLeast(0.15f)
                (lum[i] / denom).coerceIn(0f, 1f)
            }
        } else {
            lum
        }

        val outPixels = IntArray(count)
        val threshold = settings.threshold.coerceIn(0.05f, 0.95f)
        val recolor = settings.recolorArgb

        when (settings.outputMode) {
            ScanOutputMode.INK_LINES -> {
                val mask = BooleanArray(count)
                for (i in 0 until count) {
                    mask[i] = normalizedLum[i] < threshold
                }
                val denoised = if (settings.denoise > 0.05f) {
                    removeIsolatedSpeckles(mask, safeW, safeH, settings.denoise)
                } else {
                    mask
                }
                val thickened = applyThickness(denoised, safeW, safeH, settings.lineThickness)
                for (i in 0 until count) {
                    if (thickened[i]) {
                        val baseColor = recolor ?: if (settings.invert) Color.WHITE else Color.BLACK
                        outPixels[i] = Color.argb(
                            255,
                            Color.red(baseColor),
                            Color.green(baseColor),
                            Color.blue(baseColor)
                        )
                    } else {
                        outPixels[i] = Color.TRANSPARENT
                    }
                }
            }
            ScanOutputMode.SOFT_PENCIL -> {
                val cutoff = (threshold + 0.25f).coerceAtMost(0.98f)
                for (i in 0 until count) {
                    val v = normalizedLum[i]
                    if (v >= cutoff) {
                        outPixels[i] = Color.TRANSPARENT
                    } else {
                        val alpha = (((cutoff - v) / cutoff) * 255f).roundToInt().coerceIn(0, 255)
                        val baseColor = recolor ?: if (settings.invert) Color.WHITE else Color.rgb(25, 25, 28)
                        outPixels[i] = Color.argb(
                            alpha,
                            Color.red(baseColor),
                            Color.green(baseColor),
                            Color.blue(baseColor)
                        )
                    }
                }
            }
            ScanOutputMode.COLOUR -> {
                for (i in 0 until count) {
                    val c = pixels[i]
                    val r = Color.red(c)
                    val g = Color.green(c)
                    val b = Color.blue(c)
                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val saturation = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
                    val isPaper = normalizedLum[i] >= threshold && saturation < 0.22f
                    if (isPaper) {
                        outPixels[i] = Color.TRANSPARENT
                    } else {
                        outPixels[i] = if (recolor != null) {
                            Color.argb(255, Color.red(recolor), Color.green(recolor), Color.blue(recolor))
                        } else {
                            Color.argb(255, r, g, b)
                        }
                    }
                }
            }
            ScanOutputMode.RAW_PHOTO -> Unit
        }

        return Bitmap.createBitmap(outPixels, safeW, safeH, Bitmap.Config.ARGB_8888)
    }

    private fun warpPerspective(
        source: Bitmap,
        outWidth: Int,
        outHeight: Int,
        corners: List<NormalizedPoint>
    ): Bitmap {
        val pts = if (corners.size == 4) corners else listOf(
            NormalizedPoint(0f, 0f),
            NormalizedPoint(1f, 0f),
            NormalizedPoint(1f, 1f),
            NormalizedPoint(0f, 1f)
        )
        val sw = source.width.toFloat()
        val sh = source.height.toFloat()
        val srcPts = floatArrayOf(
            pts[0].x * sw, pts[0].y * sh,
            pts[1].x * sw, pts[1].y * sh,
            pts[2].x * sw, pts[2].y * sh,
            pts[3].x * sw, pts[3].y * sh
        )
        val dstPts = floatArrayOf(
            0f, 0f,
            outWidth.toFloat(), 0f,
            outWidth.toFloat(), outHeight.toFloat(),
            0f, outHeight.toFloat()
        )
        val matrix = Matrix().apply {
            setPolyToPoly(srcPts, 0, dstPts, 0, 4)
        }
        val out = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return out
    }

    private fun estimateBackground(lum: FloatArray, w: Int, h: Int): FloatArray {
        val gridSize = 16
        val gw = (w + gridSize - 1) / gridSize
        val gh = (h + gridSize - 1) / gridSize
        val grid = FloatArray(gw * gh)
        for (gy in 0 until gh) {
            for (gx in 0 until gw) {
                var maxVal = 0f
                val y0 = gy * gridSize
                val y1 = min(h, y0 + gridSize)
                val x0 = gx * gridSize
                val x1 = min(w, x0 + gridSize)
                for (y in y0 until y1) {
                    val row = y * w
                    for (x in x0 until x1) {
                        val v = lum[row + x]
                        if (v > maxVal) maxVal = v
                    }
                }
                grid[gy * gw + gx] = maxVal
            }
        }
        val smoothed = FloatArray(gw * gh)
        for (gy in 0 until gh) {
            for (gx in 0 until gw) {
                var sum = 0f
                var cnt = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val ny = gy + dy
                        val nx = gx + dx
                        if (nx in 0 until gw && ny in 0 until gh) {
                            sum += grid[ny * gw + nx]
                            cnt++
                        }
                    }
                }
                smoothed[gy * gw + gx] = sum / cnt
            }
        }
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = (y.toFloat() / gridSize).coerceIn(0f, (gh - 1).toFloat())
            val gy0 = fy.toInt().coerceIn(0, gh - 1)
            val gy1 = min(gh - 1, gy0 + 1)
            val ty = fy - gy0
            val row = y * w
            for (x in 0 until w) {
                val fx = (x.toFloat() / gridSize).coerceIn(0f, (gw - 1).toFloat())
                val gx0 = fx.toInt().coerceIn(0, gw - 1)
                val gx1 = min(gw - 1, gx0 + 1)
                val tx = fx - gx0
                val v00 = smoothed[gy0 * gw + gx0]
                val v10 = smoothed[gy0 * gw + gx1]
                val v01 = smoothed[gy1 * gw + gx0]
                val v11 = smoothed[gy1 * gw + gx1]
                val top = v00 + (v10 - v00) * tx
                val bot = v01 + (v11 - v01) * tx
                out[row + x] = top + (bot - top) * ty
            }
        }
        return out
    }

    private fun removeIsolatedSpeckles(
        mask: BooleanArray,
        w: Int,
        h: Int,
        denoise: Float
    ): BooleanArray {
        val minNeighbors = if (denoise > 0.6f) 3 else if (denoise > 0.3f) 2 else 1
        val out = mask.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                if (!mask[row + x]) continue
                var neighbors = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        if (mask[(y + dy) * w + (x + dx)]) neighbors++
                    }
                }
                if (neighbors < minNeighbors) {
                    out[row + x] = false
                }
            }
        }
        return out
    }

    private fun applyThickness(
        mask: BooleanArray,
        w: Int,
        h: Int,
        thickness: Int
    ): BooleanArray {
        if (thickness == 0) return mask
        var current = mask
        val steps = kotlin.math.abs(thickness).coerceAtMost(2)
        val dilate = thickness > 0
        repeat(steps) {
            val next = current.copyOf()
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    if (dilate) {
                        if (current[row + x] || current[row + x - 1] || current[row + x + 1] ||
                            current[(y - 1) * w + x] || current[(y + 1) * w + x]
                        ) {
                            next[row + x] = true
                        }
                    } else {
                        if (!(current[row + x] && current[row + x - 1] && current[row + x + 1] &&
                                current[(y - 1) * w + x] && current[(y + 1) * w + x])
                        ) {
                            next[row + x] = false
                        }
                    }
                }
            }
            current = next
        }
        return current
    }
}
