package com.retrodraw.core.layers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.model.BlendMode
import com.retrodraw.core.model.CelModel
import com.retrodraw.core.model.CelTransform
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.ProjectConfig

object LayerCompositor {

    fun buildTransformMatrix(transform: CelTransform, width: Int, height: Int): Matrix {
        val px = width * transform.pivotX
        val py = height * transform.pivotY
        return Matrix().apply {
            postTranslate(-px, -py)
            postSkew(transform.skewX, transform.skewY)
            postScale(transform.scaleX, transform.scaleY)
            postRotate(transform.rotationDegrees)
            postTranslate(px + transform.translationX, py + transform.translationY)
        }
    }

    fun blendModeToPorterDuff(mode: BlendMode): PorterDuff.Mode = when (mode) {
        BlendMode.NORMAL -> PorterDuff.Mode.SRC_OVER
        BlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
        BlendMode.SCREEN -> PorterDuff.Mode.SCREEN
        BlendMode.OVERLAY -> PorterDuff.Mode.OVERLAY
        BlendMode.ADD -> PorterDuff.Mode.ADD
    }

    /**
     * Composites all visible layers for a single frame into a newly allocated [Bitmap].
     */
    fun compositeFrame(
        config: ProjectConfig,
        layers: List<LayerModel>,
        celsForFrame: Map<String, CelModel>,
        bitmapStore: CowBitmapStore,
        includeBackground: Boolean = !config.transparentBackground
    ): Bitmap {
        val out = Bitmap.createBitmap(config.width, config.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (includeBackground) {
            canvas.drawColor(config.backgroundColorArgb)
        } else {
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (layer in layers) {
            if (!layer.isVisible || layer.opacity <= 0f) continue
            val cel = celsForFrame[layer.id] ?: continue
            val bmp = bitmapStore.get(cel.bitmapKey) ?: continue
            paint.alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
            paint.xfermode = PorterDuffXfermode(blendModeToPorterDuff(layer.blendMode))

            if (cel.transform.isIdentity) {
                canvas.drawBitmap(bmp, 0f, 0f, paint)
            } else {
                val matrix = buildTransformMatrix(cel.transform, config.width, config.height)
                canvas.drawBitmap(bmp, matrix, paint)
            }
        }
        return out
    }

    /**
     * Permanently bakes [transform] into a new bitmap (used when committing Transform Tool).
     */
    fun bakeTransform(
        source: Bitmap,
        transform: CelTransform,
        width: Int,
        height: Int,
        bilinear: Boolean = true
    ): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(if (bilinear) Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG else 0)
        val matrix = buildTransformMatrix(transform, width, height)
        canvas.drawBitmap(source, matrix, paint)
        return out
    }
}
