package com.retrodraw.core.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlin.math.min
import kotlin.math.roundToInt

enum class VideoAspectRatio(val label: String) {
    PROJECT("Project"),
    ORIGINAL("Original"),
    RATIO_16_9("16:9"),
    RATIO_1_1("1:1"),
    RATIO_9_16("9:16")
}

enum class VideoSizePreset(val label: String, val maxDim: Int) {
    FULL("Project Size", 0),
    P720("720p", 720),
    P480("480p", 480),
    P320("320p", 320)
}

data class VideoImportSettings(
    val fps: Int = 12,
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.PROJECT,
    val sizePreset: VideoSizePreset = VideoSizePreset.P480,
    val maxFrames: Int = 48
)

data class VideoMetadata(
    val uri: Uri,
    val durationMs: Long,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val previewFrame: Bitmap?
)

object VideoImporter {

    fun readMetadata(context: Context, uri: Uri): VideoMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 640
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 360
            val previewTimeUs = (durationMs.coerceAtLeast(100L) * 1000L) / 4L
            val frame = retriever.getFrameAtTime(previewTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            VideoMetadata(uri, durationMs, w, h, frame)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun computeTargetDimensions(
        meta: VideoMetadata,
        settings: VideoImportSettings,
        projectWidth: Int,
        projectHeight: Int
    ): Pair<Int, Int> {
        val ratio = when (settings.aspectRatio) {
            VideoAspectRatio.PROJECT -> projectWidth.toFloat() / projectHeight.coerceAtLeast(1).toFloat()
            VideoAspectRatio.ORIGINAL -> meta.sourceWidth.toFloat() / meta.sourceHeight.coerceAtLeast(1).toFloat()
            VideoAspectRatio.RATIO_16_9 -> 16f / 9f
            VideoAspectRatio.RATIO_1_1 -> 1f
            VideoAspectRatio.RATIO_9_16 -> 9f / 16f
        }
        val baseMax = if (settings.sizePreset == VideoSizePreset.FULL) {
            maxOf(projectWidth, projectHeight)
        } else {
            settings.sizePreset.maxDim
        }
        return if (ratio >= 1f) {
            baseMax to (baseMax / ratio).roundToInt().coerceAtLeast(16)
        } else {
            (baseMax * ratio).roundToInt().coerceAtLeast(16) to baseMax
        }
    }

    fun formatFrameToAspectAndSize(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val out = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scaleX = targetWidth.toFloat() / source.width.toFloat()
        val scaleY = targetHeight.toFloat() / source.height.toFloat()
        val scale = maxOf(scaleX, scaleY)
        val dx = (targetWidth - source.width * scale) * 0.5f
        val dy = (targetHeight - source.height * scale) * 0.5f
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(dx, dy)
        }
        canvas.drawBitmap(source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    fun extractFrames(
        context: Context,
        meta: VideoMetadata,
        settings: VideoImportSettings,
        projectWidth: Int,
        projectHeight: Int,
        onProgress: (Float) -> Unit
    ): List<Bitmap> {
        val (targetW, targetH) = computeTargetDimensions(meta, settings, projectWidth, projectHeight)
        val safeFps = settings.fps.coerceIn(1, 30)
        val stepMs = (1000L / safeFps).coerceAtLeast(33L)
        val totalPossible = ((meta.durationMs / stepMs).toInt() + 1).coerceAtLeast(1)
        val count = min(totalPossible, settings.maxFrames.coerceIn(1, 120))

        val retriever = MediaMetadataRetriever()
        val frames = ArrayList<Bitmap>(count)
        try {
            retriever.setDataSource(context, meta.uri)
            for (i in 0 until count) {
                val timeUs = (i * stepMs) * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val formatted = formatFrameToAspectAndSize(raw, targetW, targetH)
                    if (formatted !== raw) raw.recycle()
                    frames += formatted
                }
                onProgress((i + 1).toFloat() / count)
            }
        } finally {
            runCatching { retriever.release() }
        }
        return frames
    }
}
