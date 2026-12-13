package com.retrodraw.core.layers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.model.CelModel
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.LayerType
import java.util.UUID

object LayerManager {

    fun createLayer(
        name: String,
        type: LayerType = LayerType.RASTER,
        isStaticAcrossFrames: Boolean = false
    ): LayerModel = LayerModel(
        id = UUID.randomUUID().toString(),
        name = name,
        type = type,
        isStaticAcrossFrames = isStaticAcrossFrames
    )

    fun duplicateLayer(layer: LayerModel): LayerModel = layer.copy(
        id = UUID.randomUUID().toString(),
        name = "${layer.name} Copy"
    )

    fun reorderLayers(layers: List<LayerModel>, fromIndex: Int, toIndex: Int): List<LayerModel> {
        if (fromIndex !in layers.indices || toIndex !in layers.indices || fromIndex == toIndex) {
            return layers
        }
        val mutable = layers.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }

    /**
     * Merges [topLayer] down into [bottomLayer] for a single cel bitmap.
     */
    fun mergeCelBitmaps(
        width: Int,
        height: Int,
        bottomLayer: LayerModel,
        bottomCel: CelModel?,
        topLayer: LayerModel,
        topCel: CelModel?,
        bitmapStore: CowBitmapStore
    ): String? {
        val bottomBmp = bitmapStore.get(bottomCel?.bitmapKey)
        val topBmp = bitmapStore.get(topCel?.bitmapKey)
        if (bottomBmp == null && topBmp == null) return null

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (bottomBmp != null && bottomLayer.isVisible) {
            paint.alpha = (bottomLayer.opacity * 255).toInt().coerceIn(0, 255)
            paint.xfermode = null
            if (bottomCel != null && !bottomCel.transform.isIdentity) {
                canvas.drawBitmap(
                    bottomBmp,
                    LayerCompositor.buildTransformMatrix(bottomCel.transform, width, height),
                    paint
                )
            } else {
                canvas.drawBitmap(bottomBmp, 0f, 0f, paint)
            }
        }

        if (topBmp != null && topLayer.isVisible) {
            paint.alpha = (topLayer.opacity * 255).toInt().coerceIn(0, 255)
            paint.xfermode = PorterDuffXfermode(LayerCompositor.blendModeToPorterDuff(topLayer.blendMode))
            if (topCel != null && !topCel.transform.isIdentity) {
                canvas.drawBitmap(
                    topBmp,
                    LayerCompositor.buildTransformMatrix(topCel.transform, width, height),
                    paint
                )
            } else {
                canvas.drawBitmap(topBmp, 0f, 0f, paint)
            }
        }

        return bitmapStore.putNew(result)
    }
}
