package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class ThemeSettingsGuardTest {
    @Test
    fun 设置安全读取成功返回原设置() = runBlocking {
        val settings = LauncherSettings()
        assertEquals(settings, readSettingsSafely { settings })
    }

    @Test
    fun 设置安全读取普通异常返回null() = runBlocking {
        assertNull(readSettingsSafely { throw IOException("settings broken") })
    }

    @Test
    fun 设置安全读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            readSettingsSafely { throw CancellationException("settings-cancelled") }
        }
        assertEquals("settings-cancelled", thrown.message)
    }

    @Test
    fun 引导判断成功返回true() = runBlocking {
        assertTrue(guideNeededOrFalse { true })
    }

    @Test
    fun 引导判断成功返回false() = runBlocking {
        assertEquals(false, guideNeededOrFalse { false })
    }

    @Test
    fun 引导判断普通异常降级为false() = runBlocking {
        assertEquals(false, guideNeededOrFalse { throw IOException("guide broken") })
    }

    @Test
    fun 引导判断取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            guideNeededOrFalse { throw CancellationException("guide-cancelled") }
        }
        assertEquals("guide-cancelled", thrown.message)
    }
}
