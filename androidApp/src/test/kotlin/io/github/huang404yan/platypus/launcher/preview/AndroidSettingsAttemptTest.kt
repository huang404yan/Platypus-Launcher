package io.github.huang404yan.platypus.launcher.preview

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class AndroidSettingsAttemptTest {
    @Test
    fun 设置写入尝试成功返回成功结果() = runBlocking {
        val result = androidSettingsAttempt { "ok" }
        assertTrue(result.isSuccess)
        assertEquals("ok", result.getOrNull())
    }

    @Test
    fun 设置写入尝试普通失败保留异常() = runBlocking {
        val result = androidSettingsAttempt<String> { throw IOException("settings-write-broken") }
        assertTrue(result.isFailure)
        assertEquals("settings-write-broken", result.exceptionOrNull()?.message)
    }

    @Test
    fun 设置写入尝试取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            androidSettingsAttempt<String> { throw CancellationException("settings-write-cancelled") }
        }
        assertEquals("settings-write-cancelled", thrown.message)
    }
}
