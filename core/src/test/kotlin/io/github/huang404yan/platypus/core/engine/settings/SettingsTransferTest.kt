package io.github.huang404yan.platypus.core.engine.settings

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.instance.Instance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

class SettingsTransferTest {

    private fun ok(done: Outcome<SettingsImport>): SettingsImport = when (done) {
        is Outcome.Ok -> done.value
        is Outcome.Failed -> fail("本该成功：" + done.reason.message)
        Outcome.Cancelled -> fail("不该被取消")
    }

    private fun failed(done: Outcome<SettingsImport>): FailureReason =
        when (done) {
            is Outcome.Failed -> done.reason
            is Outcome.Ok -> fail("本该失败")
            Outcome.Cancelled -> fail("不该被取消")
        }

    private val tuned = LauncherSettings(
        offlineUsername = "Steve",
        offlineUuid = "1234567890abcdef1234567890abcdef",
        defaultMemoryMb = 8192,
        defaultMemoryAuto = false,
        defaultIsolation = false,
        gameLanguage = "en_us",
        theme = "dark",
        launcherLanguage = "en_us",
        reduceMotion = true,
        trayEnabled = true,
        uiScalePercent = 130,
        downloadSource = "official",
        downloadConnections = 8,
        parallelTasks = 2,
        autoBackupEnabled = false,
        autoBackupHours = 12,
        autoBackupKeep = 5,
    )

    @Test
    fun exportKeepsCredentialsOut() {
        val text = SettingsTransfer.export(tuned.copy(curseForgeApiKey = "secret-key", microsoftClientId = "app-id"), now = 1000L)
        assertFalse(text.contains("secret-key"), "导出文件里不该出现 CurseForge Key")
        assertFalse(text.contains("app-id"), "导出文件里不该出现应用 ID")
        assertFalse(text.contains("curseForgeApiKey"), "连字段名都不该写出去")
        assertFalse(text.contains("microsoftClientId"), "连字段名都不该写出去")
    }

    @Test
    fun exportKeepsMachineStateOut() {
        val text = SettingsTransfer.export(
            tuned.copy(defaultGameRoot = "D:/mc", lastInstanceKey = "1.20.1", firstRunAt = 123L),
            now = 1000L,
        )
        assertFalse(text.contains("D:/mc"), "游戏目录是本机路径，不该导出去")
        assertFalse(text.contains("lastInstanceKey"), "上次启动的实例是本机状态")
        assertFalse(text.contains("firstRunAt"), "首次启动时间是本机状态")
    }

    @Test
    fun exportWritesFormatVersionAndTime() {
        val text = SettingsTransfer.export(tuned, now = 1234L)
        assertTrue(text.contains("platypus-settings"), "要带格式标记，导入方才认得出来")
        assertTrue(text.contains("\"version\": 1") || text.contains("\"version\":1"), "要带格式版本")
        assertTrue(text.contains("1234"), "要带导出时刻")
    }

    @Test
    fun roundTripKeepsEveryPortableField() {
        val text = SettingsTransfer.export(tuned, now = 1L)
        val imported = ok(SettingsTransfer.import(text, LauncherSettings()))
        val merged = imported.settings
        assertEquals("Steve", merged.offlineUsername)
        assertEquals("1234567890abcdef1234567890abcdef", merged.offlineUuid)
        assertEquals(8192, merged.defaultMemoryMb)
        assertFalse(merged.defaultMemoryAuto)
        assertFalse(merged.defaultIsolation)
        assertEquals("en_us", merged.gameLanguage)
        assertEquals("dark", merged.theme)
        assertEquals("en_us", merged.launcherLanguage)
        assertTrue(merged.reduceMotion)
        assertTrue(merged.trayEnabled)
        assertEquals("official", merged.downloadSource)
        assertEquals(8, merged.downloadConnections)
        assertEquals(2, merged.parallelTasks)
        assertFalse(merged.autoBackupEnabled)
        assertEquals(12, merged.autoBackupHours)
        assertEquals(5, merged.autoBackupKeep)
        assertEquals(1L, imported.exportedAt)
        assertFalse(imported.empty)
    }

    @Test
    fun importLeavesFieldsMissingFromFileAlone() {
        // 手写一份只改了内存的文件：其余设置必须保持 base 的样子，
        // 不能因为文件里没写就回到出厂值。
        val text = "{\"format\": \"platypus-settings\", \"version\": 1, \"defaultMemoryMb\": 4096}"
        val base = LauncherSettings(
            offlineUsername = "Alex",
            theme = "light",
            parallelTasks = 4,
            curseForgeApiKey = "keep-me",
        )
        val merged = ok(SettingsTransfer.import(text, base)).settings
        assertEquals(4096, merged.defaultMemoryMb)
        assertEquals("Alex", merged.offlineUsername)
        assertEquals("light", merged.theme)
        assertEquals(4, merged.parallelTasks)
        assertEquals("keep-me", merged.curseForgeApiKey, "文件里没有凭据，盘上那份不能被冲掉")
    }

    @Test
    fun importIgnoresLegacyUiModeField() {
        // 旧版导出文件里可能还带 uiMode 字段：不认识就当没有，不能让整份设置读失败。
        val text = "{\"format\": \"platypus-settings\", \"version\": 1, \"uiMode\": \"simple\", \"theme\": \"dark\"}"
        val imported = ok(SettingsTransfer.import(text, LauncherSettings()))
        assertEquals("dark", imported.settings.theme)
        assertEquals(1, imported.appliedCount)
    }

    @Test
    fun importClampsMemoryOutOfRange() {
        val text = "{\"format\": \"platypus-settings\", \"version\": 1, \"defaultMemoryMb\": 999999}"
        val merged = ok(SettingsTransfer.import(text, LauncherSettings())).settings
        assertEquals(Instance.MAX_MEMORY_MB, merged.defaultMemoryMb)
    }

    @Test
    fun importRejectsEmptyText() {
        val reason = failed(SettingsTransfer.import("   ", LauncherSettings()))
        assertEquals(stageImportSettings(), reason.stage)
        assertTrue(reason.message.contains("空"))
        assertNotNull(reason.hint)
    }

    @Test
    fun importRejectsBrokenJson() {
        val reason = failed(SettingsTransfer.import("{这不是 json", LauncherSettings()))
        assertEquals(stageImportSettings(), reason.stage)
        assertTrue(reason.message.contains("JSON"))
        assertNotNull(reason.hint)
    }

    @Test
    fun importRejectsForeignJson() {
        val reason = failed(SettingsTransfer.import("{\"format\": \"other-tool\"}", LauncherSettings()))
        assertEquals(stageImportSettings(), reason.stage)
        assertTrue(reason.message.contains("other-tool"), "要说清读到的是哪个 format")
    }

    @Test
    fun importRejectsNonObjectTopLevel() {
        val reason = failed(SettingsTransfer.import("[1, 2, 3]", LauncherSettings()))
        assertEquals(stageImportSettings(), reason.stage)
        assertTrue(reason.message.contains("对象"))
    }

    @Test
    fun importCountsWhatCameAndWhatDidNot() {
        // 一份「用户以为全带走了」的文件：把本机那几格也写进去，
        // 导入方要如实说「这几项没跟过来」。
        val text = """
            {
              "format": "platypus-settings",
              "version": 1,
              "defaultMemoryMb": 4096,
              "theme": "light",
              "defaultGameRoot": "D:/old-mc",
              "curseForgeApiKey": "abc",
              "lastInstanceKey": "1.20.1"
            }
        """.trimIndent()
        val imported = ok(SettingsTransfer.import(text, LauncherSettings()))
        assertEquals(2, imported.appliedCount)
        assertTrue(imported.applied.contains("默认内存"))
        assertTrue(imported.applied.contains("配色"))
        assertEquals(3, imported.skipped.size)
        assertTrue(imported.skipped.any { it.contains("游戏目录") })
        assertTrue(imported.skipped.any { it.contains("凭据") })
        assertTrue(imported.skipped.any { it.contains("上次启动") })
    }

    @Test
    fun importOfOnlyExcludedFieldsIsEmpty() {
        val text = "{\"format\": \"platypus-settings\", \"version\": 1, \"lastInstanceKey\": \"x\"}"
        val imported = ok(SettingsTransfer.import(text, LauncherSettings()))
        assertTrue(imported.empty, "只有本机状态时，一项都没导进去")
        assertEquals(1, imported.skipped.size)
    }

    @Test
    fun exportThenImportOnAnotherMachineKeepsItsOwnGameRoot() {
        // 换机迁移的完整一幕：A 机导出，B 机导入。
        // B 机自己的游戏目录与上次启动的实例必须留着 —— 那是 B 机的，不是 A 机的。
        val textA = SettingsTransfer.export(tuned.copy(defaultGameRoot = "D:/mc-a", lastInstanceKey = "a"), now = 9L)
        val machineB = LauncherSettings(defaultGameRoot = "C:/mc-b", lastInstanceKey = "b")
        val merged = ok(SettingsTransfer.import(textA, machineB)).settings
        assertEquals("C:/mc-b", merged.defaultGameRoot)
        assertEquals("b", merged.lastInstanceKey)
        assertEquals("Steve", merged.offlineUsername, "可带走的项要跟过来")
        assertEquals(8192, merged.defaultMemoryMb)
    }

    @Test
    fun theInterfaceScaleTravelsWithTheFile() {
        // 换机之后屏幕大小很可能不一样，但「我在这台机器上把界面调大过」这件事
        // 是用户的偏好，不是机器状态 —— 跟着文件走，导进来还能再改。
        val text = SettingsTransfer.export(tuned, now = 5L)
        assertTrue(text.contains("uiScalePercent"), "导出文件里要有这一项")
        val merged = ok(SettingsTransfer.import(text, LauncherSettings())).settings
        assertEquals(130, merged.uiScalePercent)
    }

    @Test
    fun aHandEditedScaleIsClampedOnImport() {
        // 手改 JSON 写成 400 或者 -5 都别照单全收：那会让整棵树缩到看不见。
        val text = "{\"format\": \"platypus-settings\", \"version\": 1, \"uiScalePercent\": 400}"
        assertEquals(UiScale.MAX_PERCENT, ok(SettingsTransfer.import(text, LauncherSettings())).settings.uiScalePercent)
        val zero = "{\"format\": \"platypus-settings\", \"version\": 1, \"uiScalePercent\": -5}"
        assertEquals(UiScale.DEFAULT_PERCENT, ok(SettingsTransfer.import(zero, LauncherSettings())).settings.uiScalePercent)
    }
}
