package io.github.huang404yan.platypus.ui

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertEquals
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class SettingsLoadOrNullTest {
    @Test
    fun 启动设置读取成功返回值() = runBlocking {
        var ran = false
        val value = settingsLoadOrNull {
            ran = true
            "ok"
        }
        assertEquals("ok", value)
        kotlin.test.assertTrue(ran)
    }

    @Test
    fun 启动设置读取普通失败返回空() = runBlocking {
        val value = settingsLoadOrNull<String> { throw IOException("settings-load-broken") }
        assertNull(value)
    }

    @Test
    fun 启动设置读取取消原样重抛() = runBlocking {
        val cancellation = CancellationException("settings-load-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            settingsLoadOrNull<String> { throw cancellation }
        }
        assertSame(cancellation, thrown)
        assertEquals("settings-load-cancelled", thrown.message)
    }
}
