package io.github.huang404yan.platypus.ui

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class NewsImageLoadTest {
    @Test
    fun 新闻配图读取成功返回原值() = runBlocking {
        assertEquals("decoded", loadNewsOrNull<String> { "decoded" })
    }

    @Test
    fun 新闻配图读取普通失败返回空值() = runBlocking {
        assertNull(loadNewsOrNull<String> { throw IOException("image download broken") })
    }

    @Test
    fun 新闻配图读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadNewsOrNull<String> { throw CancellationException("news-image-cancelled") }
        }
        assertEquals("news-image-cancelled", thrown.message)
    }
}
