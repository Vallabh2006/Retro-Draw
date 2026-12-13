package com.retrodraw.core.export

import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File

/**
 * Encodes a sequence of [Bitmap] frames into an H.264 MP4 file using Android's MediaCodec + MediaMuxer.
 */
object Mp4Exporter {

    fun exportMp4(
        outputFile: File,
        width: Int,
        height: Int,
        fps: Int,
        bitRate: Int = 4_000_000,
        frameCount: Int,
        frameProvider: (index: Int) -> Bitmap,
        onProgress: (Float) -> Unit
    ) {
        require(frameCount > 0) { "At least one frame is required for MP4 export" }
        // H.264 requires even dimensions >= 2
        val encW = (if (width % 2 == 0) width else width - 1).coerceAtLeast(2)
        val encH = (if (height % 2 == 0) height else height - 1).coerceAtLeast(2)

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encW, encH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps.coerceIn(1, 60))
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()
        val frameDurationUs = 1_000_000L / fps.coerceIn(1, 60)

        try {
            for (i in 0 until frameCount) {
                val bmp = frameProvider(i)
                val scaled = if (bmp.width == encW && bmp.height == encH) bmp else Bitmap.createScaledBitmap(bmp, encW, encH, true)
                val yuv = bitmapToNv12(scaled, encW, encH)
                if (scaled !== bmp) scaled.recycle()

                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)!!
                    inBuf.clear()
                    inBuf.put(yuv)
                    codec.queueInputBuffer(inIdx, 0, yuv.size, i * frameDurationUs, 0)
                }

                drainEncoder(codec, muxer, bufferInfo, false) { idx ->
                    trackIndex = idx
                    muxerStarted = true
                }.let { /* drained */ }
                onProgress((i + 1).toFloat() / frameCount.coerceAtLeast(1))
            }

            // Signal EOS
            val eosIdx = codec.dequeueInputBuffer(10_000)
            if (eosIdx >= 0) {
                codec.queueInputBuffer(eosIdx, 0, 0, frameCount * frameDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainEncoder(codec, muxer, bufferInfo, true) { idx ->
                trackIndex = idx
                muxerStarted = true
            }
        } finally {
            codec.stop()
            codec.release()
            if (muxerStarted && trackIndex >= 0) {
                muxer.stop()
            }
            muxer.release()
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onTrackAdded: (Int) -> Unit
    ) {
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000 else 0)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    onTrackAdded(track)
                }
                outIdx >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIdx) ?: break
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                        bufferInfo.size = 0
                    }
                    if (bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(0, outBuf, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        break
                    }
                }
            }
        }
    }

    private fun bitmapToNv12(bitmap: Bitmap, width: Int, height: Int): ByteArray {
        val argb = IntArray(width * height)
        bitmap.getPixels(argb, 0, width, 0, 0, width, height)
        val yuv = ByteArray(width * height * 3 / 2)
        val frameSize = width * height
        var yIdx = 0
        var uvIdx = frameSize

        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIdx++] = y.coerceIn(0, 255).toByte()
                if (j % 2 == 0 && i % 2 == 0 && uvIdx + 1 < yuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uvIdx++] = u.coerceIn(0, 255).toByte()
                    yuv[uvIdx++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return yuv
    }
}
