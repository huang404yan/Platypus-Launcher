package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.SettingsImport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// 「换机迁移」那两句提示的文案测试。
//
// 为什么值得单测：这两句话是用户判断「搬没搬成功」的唯一依据。
// 导出那句如果不说「没带凭据」，用户到新机器上发现要重新登录会以为自己导错了；
// 导入那句如果只说「导入成功」，那几项明明在文件里却没导的（本机路径、账号、Key）
// 就成了暗坑 —— 用户下次才发现自己的 CurseForge Key 没跟过来。
class SettingsTransferActionsTest {

    private fun result(applied: List<String> = emptyList(), skipped: List<String> = emptyList()): SettingsImport =
        SettingsImport(
            settings = LauncherSettings(),
            applied = applied,
            skipped = skipped,
            exportedAt = 1_700_000_000_000L,
        )

    @Test
    fun 导出提示带上目标路径() {
        val text = settingsExportText(parsePath("/tmp/settings.json"))
        assertTrue(text.contains("/tmp/settings.json"), text)
    }

    @Test
    fun 导出提示明说没带凭据() {
        val text = settingsExportText(parsePath("/tmp/settings.json"))
        assertTrue(text.contains("没有账号"), text)
        assertTrue(text.contains("CurseForge"), text)
    }

    @Test
    fun 导入提示报出导进来几项与名字() {
        val text = settingsImportText(result(applied = listOf("默认内存", "配色")))
        assertTrue(text.contains("2 项"), text)
        assertTrue(text.contains("默认内存"), text)
        assertTrue(text.contains("配色"), text)
    }

    @Test
    fun 导入提示报出没导的项() {
        val text = settingsImportText(result(applied = listOf("配色"), skipped = listOf("本机游戏目录")))
        assertTrue(text.contains("没导的有 1 项"), text)
        assertTrue(text.contains("本机游戏目录"), text)
    }

    @Test
    fun 一项都没导时不冒充成功() {
        val text = settingsImportText(result())
        assertTrue(text.contains("没有能搬过来的设置"), text)
        assertFalse(text.contains("导进来了 0 项"), text)
    }

    @Test
    fun 只有没导的项时不报导进来了() {
        val text = settingsImportText(result(skipped = listOf("本机游戏目录", "账号")))
        assertTrue(text.contains("没有能搬过来的设置"), text)
        assertTrue(text.contains("没导的有 2 项"), text)
    }

    @Test
    fun 什么都没导也没跳过时也不留空壳() {
        val text = settingsImportText(result())
        assertEquals("这个文件里只有本机状态那几格，没有能搬过来的设置。", text)
    }
}