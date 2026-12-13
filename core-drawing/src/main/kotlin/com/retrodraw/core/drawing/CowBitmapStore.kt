package com.retrodraw.core.drawing

import android.graphics.Bitmap
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Copy-on-write bitmap store keyed by [bitmapKey].
 * Duplicated frames share the same immutable bitmap until one is mutated,
 * keeping frame duplication instant and memory usage low.
 */
class CowBitmapStore {
    private val bitmaps = ConcurrentHashMap<String, Bitmap>()
    private val refCounts = ConcurrentHashMap<String, Int>()

    fun putNew(bitmap: Bitmap): String {
        val key = UUID.randomUUID().toString()
        bitmaps[key] = bitmap
        refCounts[key] = 1
        return key
    }

    fun putWithKey(key: String, bitmap: Bitmap) {
        bitmaps[key] = bitmap
        refCounts[key] = (refCounts[key] ?: 0).coerceAtLeast(1)
    }

    fun get(key: String?): Bitmap? = if (key == null) null else bitmaps[key]

    fun retain(key: String?): String? {
        if (key == null || !bitmaps.containsKey(key)) return null
        refCounts[key] = (refCounts[key] ?: 0) + 1
        return key
    }

    /**
     * Returns a mutable bitmap for editing. If [key] is shared (refCount > 1),
     * clones the bitmap under a new key and decrements the old refCount.
     */
    fun acquireMutable(key: String?, width: Int, height: Int): Pair<String, Bitmap> {
        if (key == null) {
            val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val newKey = putNew(fresh)
            return newKey to fresh
        }
        val existing = bitmaps[key]
        if (existing == null) {
            val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val newKey = putNew(fresh)
            return newKey to fresh
        }
        val refs = refCounts[key] ?: 1
        if (refs <= 1 && existing.isMutable) {
            return key to existing
        }
        val copy = existing.copy(Bitmap.Config.ARGB_8888, true)
        release(key)
        val newKey = putNew(copy)
        return newKey to copy
    }

    fun snapshot(key: String?): Bitmap? {
        val bmp = get(key) ?: return null
        return bmp.copy(Bitmap.Config.ARGB_8888, true)
    }

    fun release(key: String?) {
        if (key == null) return
        val current = refCounts[key] ?: return
        if (current <= 1) {
            refCounts.remove(key)
            bitmaps.remove(key)
        } else {
            refCounts[key] = current - 1
        }
    }

    fun clear() {
        bitmaps.clear()
        refCounts.clear()
    }

    fun activeBitmapCount(): Int = bitmaps.size

    fun estimatedMemoryBytes(): Long =
        bitmaps.values.sumOf { it.allocationByteCount.toLong() }
}
