package io.github.huang404yan.platypus.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * 新闻配图缓存的检查。
 *
 * 与 [IconBitmapsTest] 同一个路子：用字符串当 [androidx.compose.ui.graphics.ImageBitmap] 的替身，
 * 免得单测去初始化 skiko。这里要钉住的是三件事 —— 同一个地址只取一次、「没试过」和
 * 「试过但没有图」要分得开、满了先挤最久没用的。
 */
class NewsImageCacheTest {

    @Test
    fun `没试过的地址，has 是假`() {
        val cache = ByteImageCache<String>()
        assertFalse(cache.has("https://a/1.png"))
        assertNull(cache.peek("https://a/1.png"))
    }

    @Test
    fun `取失败也记下来，has 变成真`() {
        val cache = ByteImageCache<String>()
        cache.put("https://a/broken.png", null)
        // 关键：试过了。否则每次重组都会把同一个坏地址重下一遍。
        assertTrue(cache.has("https://a/broken.png"))
        assertNull(cache.peek("https://a/broken.png"))
    }

    @Test
    fun `同一个地址取回来的是同一份`() {
        val cache = ByteImageCache<String>()
        val value = "bitmap"
        cache.put("https://a/ok.png", value)
        assertSame(value, cache.peek("https://a/ok.png"))
    }

    @Test
    fun `超过上限时挤掉最久没用的`() {
        val cache = ByteImageCache<String>(maxEntries = 2)
        cache.put("a", "A")
        cache.put("b", "B")
        // 碰一下 a，让它成为最近用过的；之后进来的 c 应该挤掉 b。
        cache.peek("a")
        cache.put("c", "C")
        assertEquals(2, cache.size)
        assertTrue(cache.has("a"), "a 刚碰过，应还在")
        assertFalse(cache.has("b"), "b 应已被挤掉")
        assertTrue(cache.has("c"))
    }

    @Test
    fun `上限按条数算，装失败记录也算一条`() {
        val cache = ByteImageCache<String>(maxEntries = 2)
        cache.put("bad1", null)
        cache.put("bad2", null)
        cache.put("ok", "X")
        // 失败记录也占位：否则一屏全是死链时缓存会无限长。
        assertEquals(2, cache.size)
        assertFalse(cache.has("bad1"))
        assertTrue(cache.has("ok"))
    }

    @Test
    fun `空地址不占位也不取`() {
        val cache = ByteImageCache<String>()
        assertNull(cache.peek(""))
        assertFalse(cache.has(""))
    }
}
