package io.github.huang404yan.platypus.ui

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class SettingsEditIgnoreTest {
    @Test
    fun 顶栏设置保存成功不抛异常() = runBlocking {
        var ran = false
        settingsEditOrIgnore {
            ran = true
            "ok"
        }
        kotlin.test.assertTrue(ran)
    }

    @Test
    fun 顶栏设置保存普通失败静默忽略() = runBlocking {
        settingsEditOrIgnore<String> { throw IOException("settings-edit-broken") }
    }

    @Test
    fun 顶栏设置保存取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            settingsEditOrIgnore<String> { throw CancellationException("settings-edit-cancelled") }
        }
        kotlin.test.assertEquals("settings-edit-cancelled", thrown.message)
    }
}
