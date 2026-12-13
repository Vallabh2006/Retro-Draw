package com.retrodraw.core.export

import android.graphics.Bitmap
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Pure Kotlin GIF89a encoder with a 216-color web-safe + 32 grayscale + 1 transparent palette
 * and standard LZW compression, supporting per-frame delays and loop count.
 */
class GifEncoder(
    private val width: Int,
    private val height: Int,
    private val loopCount: Int = 0
) {
    private val transparentIndex = 255
    private val palette = buildPalette()

    fun writeHeader(out: OutputStream) {
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(out, width)
        writeShort(out, height)
        // Global Color Table Flag=1, Color Res=7, Sort=0, Size=7 (256 colors)
        out.write(0xF7)
        out.write(0) // Background color index
        out.write(0) // Pixel aspect ratio
        out.write(palette)

        // Netscape 2.0 Application Extension for looping
        out.write(0x21)
        out.write(0xFF)
        out.write(11)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(3)
        out.write(1)
        writeShort(out, loopCount.coerceIn(0, 65535))
        out.write(0)
    }

    fun writeFrame(out: OutputStream, bitmap: Bitmap, delayMs: Int, transparent: Boolean) {
        val scaled = if (bitmap.width == width && bitmap.height == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }

        // Graphic Control Extension
        out.write(0x21)
        out.write(0xF9)
        out.write(4)
        val disposal = if (transparent) 2 else 1 // restore to background if transparent
        val packed = (disposal shl 2) or (if (transparent) 1 else 0)
        out.write(packed)
        val delayCs = (delayMs / 10).coerceAtLeast(1)
        writeShort(out, delayCs)
        out.write(if (transparent) transparentIndex else 0)
        out.write(0)

        // Image Descriptor
        out.write(0x2C)
        writeShort(out, 0)
        writeShort(out, 0)
        writeShort(out, width)
        writeShort(out, height)
        out.write(0) // No local color table

        val pixels = IntArray(width * height)
        scaled.getPixels(pixels, 0, width, 0, 0, width, height)
        val indices = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            if (transparent && a < 128) {
                indices[i] = transparentIndex.toByte()
            } else {
                indices[i] = mapColorToIndex(Color.red(c), Color.green(c), Color.blue(c)).toByte()
            }
        }

        writeLzwData(out, indices)
        if (scaled !== bitmap) scaled.recycle()
    }

    fun writeTrailer(out: OutputStream) {
        out.write(0x3B)
    }

    private fun buildPalette(): ByteArray {
        val table = ByteArray(256 * 3)
        var idx = 0
        // 0..215: 6x6x6 RGB cube
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    table[idx++] = (r * 51).toByte()
                    table[idx++] = (g * 51).toByte()
                    table[idx++] = (b * 51).toByte()
                }
            }
        }
        // 216..254: 39 grayscale steps
        for (i in 0 until 39) {
            val v = (i * 255 / 38).toByte()
            table[idx++] = v
            table[idx++] = v
            table[idx++] = v
        }
        // 255: transparent placeholder
        table[idx++] = 0
        table[idx++] = 0
        table[idx] = 0
        return table
    }

    private fun mapColorToIndex(r: Int, g: Int, b: Int): Int {
        if (r == g && g == b) {
            return 216 + (r * 38 / 255).coerceIn(0, 38)
        }
        val rq = (r + 25) / 51
        val gq = (g + 25) / 51
        val bq = (b + 25) / 51
        return (rq.coerceIn(0, 5) * 36) + (gq.coerceIn(0, 5) * 6) + bq.coerceIn(0, 5)
    }

    private fun writeLzwData(out: OutputStream, indices: ByteArray) {
        val minCodeSize = 8
        out.write(minCodeSize)
        if (indices.isEmpty()) {
            out.write(0)
            return
        }
        val clearCode = 1 shl minCodeSize
        val eofCode = clearCode + 1

        var codeSize = minCodeSize + 1
        var nextCode = eofCode + 1
        val dict = HashMap<Int, Int>(4096)

        val blockBuf = ByteArray(255)
        var blockLen = 0
        var bitAcc = 0
        var bitCount = 0

        fun flushBlock() {
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(blockBuf, 0, blockLen)
                blockLen = 0
            }
        }

        fun emitCode(code: Int) {
            bitAcc = bitAcc or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                blockBuf[blockLen++] = (bitAcc and 0xFF).toByte()
                if (blockLen == 255) flushBlock()
                bitAcc = bitAcc ushr 8
                bitCount -= 8
            }
        }

        emitCode(clearCode)
        var prefix = indices[0].toInt() and 0xFF
        for (i in 1 until indices.size) {
            val k = indices[i].toInt() and 0xFF
            val key = (prefix shl 8) or k
            val existing = dict[key]
            if (existing != null) {
                prefix = existing
            } else {
                emitCode(prefix)
                if (nextCode < 4096) {
                    dict[key] = nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) {
                        codeSize++
                    }
                } else {
                    emitCode(clearCode)
                    dict.clear()
                    codeSize = minCodeSize + 1
                    nextCode = eofCode + 1
                }
                prefix = k
            }
        }
        emitCode(prefix)
        emitCode(eofCode)
        if (bitCount > 0) {
            blockBuf[blockLen++] = (bitAcc and 0xFF).toByte()
        }
        flushBlock()
        out.write(0) // Block terminator
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
