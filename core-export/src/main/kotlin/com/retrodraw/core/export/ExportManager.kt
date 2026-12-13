package com.retrodraw.core.export

import android.graphics.Bitmap
import com.retrodraw.core.drawing.CowBitmapStore
import com.retrodraw.core.layers.LayerCompositor
import com.retrodraw.core.model.CelModel
import com.retrodraw.core.model.ExportFormat
import com.retrodraw.core.model.ExportSettings
import com.retrodraw.core.model.FrameModel
import com.retrodraw.core.model.LayerModel
import com.retrodraw.core.model.ProjectConfig
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

object ExportManager {

    fun exportProject(
        outputFile: File,
        settings: ExportSettings,
        config: ProjectConfig,
        layers: List<LayerModel>,
        frames: List<FrameModel>,
        cels: Map<Pair<String, Int>, CelModel>,
        bitmapStore: CowBitmapStore,
        currentFrameIndex: Int,
        onProgress: (Float) -> Unit = {}
    ) {
        when (settings.format) {
            ExportFormat.PNG, ExportFormat.JPG, ExportFormat.WEBP -> {
                val frameCels = celsForFrame(cels, currentFrameIndex)
                val bmp = LayerCompositor.compositeFrame(
                    config = config,
                    layers = layers,
                    celsForFrame = frameCels,
                    bitmapStore = bitmapStore,
                    includeBackground = !(settings.transparentBackground && settings.format != ExportFormat.JPG)
                )
                val scaled = if (bmp.width == settings.width && bmp.height == settings.height) {
                    bmp
                } else {
                    Bitmap.createScaledBitmap(bmp, settings.width, settings.height, true)
                }
                val compressFormat = when (settings.format) {
                    ExportFormat.PNG -> Bitmap.CompressFormat.PNG
                    ExportFormat.JPG -> Bitmap.CompressFormat.JPEG
                    else -> Bitmap.CompressFormat.WEBP_LOSSY
                }
                FileOutputStream(outputFile).use { fos ->
                    scaled.compress(compressFormat, settings.quality.coerceIn(1, 100), fos)
                }
                onProgress(1f)
            }
            ExportFormat.GIF -> {
                val start = settings.frameStart.coerceIn(0, frames.lastIndex)
                val end = settings.frameEnd.coerceIn(start, frames.lastIndex)
                val encoder = GifEncoder(settings.width, settings.height, settings.gifLoopCount)
                BufferedOutputStream(FileOutputStream(outputFile)).use { out ->
                    encoder.writeHeader(out)
                    val total = (end - start + 1).coerceAtLeast(1)
                    for (idx in start..end) {
                        val frameCels = celsForFrame(cels, idx)
                        val bmp = LayerCompositor.compositeFrame(
                            config = config,
                            layers = layers,
                            celsForFrame = frameCels,
                            bitmapStore = bitmapStore,
                            includeBackground = !settings.transparentBackground
                        )
                        val delayMs = (frames[idx].durationFrames * 1000) / settings.fps.coerceAtLeast(1)
                        encoder.writeFrame(out, bmp, delayMs, settings.transparentBackground)
                        bmp.recycle()
                        onProgress((idx - start + 1).toFloat() / total)
                    }
                    encoder.writeTrailer(out)
                }
            }
            ExportFormat.MP4 -> {
                val start = settings.frameStart.coerceIn(0, frames.lastIndex)
                val end = settings.frameEnd.coerceIn(start, frames.lastIndex)
                val expandedFrames = mutableListOf<Int>()
                for (idx in start..end) {
                    repeat(frames[idx].durationFrames) {
                        expandedFrames.add(idx)
                    }
                }
                Mp4Exporter.exportMp4(
                    outputFile = outputFile,
                    width = settings.width,
                    height = settings.height,
                    fps = settings.fps,
                    frameCount = expandedFrames.size,
                    frameProvider = { seqIdx ->
                        val frameIdx = expandedFrames[seqIdx]
                        LayerCompositor.compositeFrame(
                            config = config,
                            layers = layers,
                            celsForFrame = celsForFrame(cels, frameIdx),
                            bitmapStore = bitmapStore,
                            includeBackground = true
                        )
                    },
                    onProgress = onProgress
                )
            }
            ExportFormat.RDRAW -> {
                ProjectStorage.saveRdraw(
                    targetFile = outputFile,
                    config = config,
                    layers = layers,
                    frames = frames,
                    cels = cels,
                    bitmapStore = bitmapStore
                )
                onProgress(1f)
            }
        }
    }

    private fun celsForFrame(
        cels: Map<Pair<String, Int>, CelModel>,
        frameIndex: Int
    ): Map<String, CelModel> {
        val map = HashMap<String, CelModel>()
        for ((key, cel) in cels) {
            if (key.second == frameIndex) {
                map[key.first] = cel
            }
        }
        return map
    }
}
