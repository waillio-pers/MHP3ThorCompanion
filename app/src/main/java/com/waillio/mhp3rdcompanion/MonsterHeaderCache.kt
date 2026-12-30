package com.waillio.mhp3rdcompanion

import android.graphics.Bitmap
import android.util.LruCache

/** Small, process-local cache; packaged assets remain the source of truth. */
internal object MonsterHeaderCache {
    private const val MAX_BYTES = 12 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun get(monsterId: String): Bitmap? = cache.get(monsterId)
    fun put(monsterId: String, bitmap: Bitmap) { cache.put(monsterId, bitmap) }
    fun clear() = cache.evictAll()
}
