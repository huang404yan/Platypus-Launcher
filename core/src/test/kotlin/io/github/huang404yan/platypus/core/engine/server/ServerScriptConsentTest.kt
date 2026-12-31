package io.github.huang404yan.platypus.core.engine.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 「外来开服脚本首启确认」的判定测试。
 *
 * 测的是公开 seam [ServerScriptConsent] 的三个行为：没确认过要弹、确认过放行、
 * 同一个目录换写法之后还是同一个键（这是「确认一次之后不再打扰」的前提）。
 * 持久化不在这里测——那只是 LauncherSettings 上的一个列表字段，读写由
 * SettingsRepositoryTest 的既有口径覆盖。
 */
class ServerScriptConsentTest {

    @Test
    fun `没确认过的目录需要确认`() {
        assertTrue(ServerScriptConsent.needsConfirm("C:/servers/paper", emptyList()))
        assertTrue(ServerScriptConsent.needsConfirm("C:/servers/paper", listOf("C:/servers/other")))
    }

    @Test
    fun `确认过的目录放行`() {
        val confirmed = ServerScriptConsent.confirmedKeys("C:/servers/paper", emptyList())
        assertFalse(ServerScriptConsent.needsConfirm("C:/servers/paper", confirmed))
    }

    @Test
    fun `同一目录换写法落同一个键`() {
        val key = ServerScriptConsent.keyOf("C:\\servers\\paper")
        assertEquals(ServerScriptConsent.keyOf("C:/servers/paper"), key)
        assertEquals(ServerScriptConsent.keyOf("C:/servers/paper/"), key)
        assertEquals(ServerScriptConsent.keyOf("  \"C:\\servers\\paper\" "), key)
        // 反斜杠写法确认过之后，正斜杠写法不再弹。
        assertFalse(ServerScriptConsent.needsConfirm("C:/servers/paper", listOf(key)))
    }

    @Test
    fun `确认集合去重保序`() {
        val keys = ServerScriptConsent.confirmedKeys("C:/a", listOf("C:/a", "C:/b"))
        assertEquals(listOf("C:/a", "C:/b"), keys)
        assertEquals(listOf("C:/b", "C:/a"), ServerScriptConsent.confirmedKeys("C:/a", listOf("C:/b")))
    }
}
