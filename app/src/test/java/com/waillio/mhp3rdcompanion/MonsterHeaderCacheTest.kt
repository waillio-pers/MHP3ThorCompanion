package com.waillio.mhp3rdcompanion

import android.graphics.Bitmap
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MonsterHeaderCacheTest {
    @Before fun setUp() = MonsterHeaderCache.clear()
    @After fun tearDown() = MonsterHeaderCache.clear()

    @Test fun cacheReusesAndEvictsLeastRecentlyUsedBitmaps() {
        fun bitmap() = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
        val first = bitmap()
        MonsterHeaderCache.put("first", first)
        MonsterHeaderCache.put("second", bitmap())
        MonsterHeaderCache.put("third", bitmap())
        assertSame(first, MonsterHeaderCache.get("first"))
        MonsterHeaderCache.put("fourth", bitmap())
        assertNull(MonsterHeaderCache.get("second"))
        assertSame(first, MonsterHeaderCache.get("first"))
        MonsterHeaderCache.clear()
        assertNull(MonsterHeaderCache.get("first"))
    }
}
