package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.launch.CrashReport
import io.github.huang404yan.platypus.core.engine.launch.LaunchRecord
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class DiagnosticPageSnapshotTest {
    private val crash = CrashReport(file = parsePath("D:/mc/crash.txt"), modifiedAt = 1L, bytes = 2L)
    private val account = StoredAccount(uuid = "u1", name = "玩家", refreshToken = "r")

    @Test
    fun 诊断快照读取成功返回四项() = runBlocking {
        val snapshot = loadDiagnosticSnapshot(
            readCrash = { crash },
            readSettingsRoot = { "D:/mc" },
            countInstances = { 3 },
            listAccounts = { listOf(account) },
        )
        assertEquals(crash, snapshot.crash)
        assertEquals("D:/mc", snapshot.settingsPath)
        assertEquals(3, snapshot.instanceCount)
        assertEquals(listOf(account), snapshot.accounts)
    }

    @Test
    fun 崩溃报告失败降级为空但其余仍读取() = runBlocking {
        val snapshot = loadDiagnosticSnapshot(
            readCrash = { throw IOException("crash broken") },
            readSettingsRoot = { "D:/mc" },
            countInstances = { 2 },
            listAccounts = { listOf(account) },
        )
        assertNull(snapshot.crash)
        assertEquals("D:/mc", snapshot.settingsPath)
        assertEquals(2, snapshot.instanceCount)
        assertEquals(listOf(account), snapshot.accounts)
    }

    @Test
    fun 设置根失败降级为空串但其余仍读取() = runBlocking {
        val snapshot = loadDiagnosticSnapshot(
            readCrash = { crash },
            readSettingsRoot = { throw IOException("settings broken") },
            countInstances = { 2 },
            listAccounts = { listOf(account) },
        )
        assertEquals(crash, snapshot.crash)
        assertEquals("", snapshot.settingsPath)
        assertEquals(2, snapshot.instanceCount)
        assertEquals(listOf(account), snapshot.accounts)
    }

    @Test
    fun 实例计数失败降级为零但其余仍读取() = runBlocking {
        val snapshot = loadDiagnosticSnapshot(
            readCrash = { crash },
            readSettingsRoot = { "D:/mc" },
            countInstances = { throw IOException("instances broken") },
            listAccounts = { listOf(account) },
        )
        assertEquals(crash, snapshot.crash)
        assertEquals("D:/mc", snapshot.settingsPath)
        assertEquals(0, snapshot.instanceCount)
        assertEquals(listOf(account), snapshot.accounts)
    }

    @Test
    fun 账号列表失败降级为空表但其余仍读取() = runBlocking {
        val snapshot = loadDiagnosticSnapshot(
            readCrash = { crash },
            readSettingsRoot = { "D:/mc" },
            countInstances = { 2 },
            listAccounts = { throw IOException("accounts broken") },
        )
        assertEquals(crash, snapshot.crash)
        assertEquals("D:/mc", snapshot.settingsPath)
        assertEquals(2, snapshot.instanceCount)
        assertTrue(snapshot.accounts.isEmpty())
    }

    @Test
    fun 崩溃报告读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadDiagnosticSnapshot(
                readCrash = { throw CancellationException("diagnostic-crash-cancelled") },
                readSettingsRoot = { "D:/mc" },
                countInstances = { 2 },
                listAccounts = { emptyList() },
            )
        }
        assertEquals("diagnostic-crash-cancelled", thrown.message)
    }

    @Test
    fun 设置根读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadDiagnosticSnapshot(
                readCrash = { crash },
                readSettingsRoot = { throw CancellationException("diagnostic-settings-cancelled") },
                countInstances = { 2 },
                listAccounts = { emptyList() },
            )
        }
        assertEquals("diagnostic-settings-cancelled", thrown.message)
    }

    @Test
    fun 实例计数读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadDiagnosticSnapshot(
                readCrash = { crash },
                readSettingsRoot = { "D:/mc" },
                countInstances = { throw CancellationException("diagnostic-instances-cancelled") },
                listAccounts = { emptyList() },
            )
        }
        assertEquals("diagnostic-instances-cancelled", thrown.message)
    }

    @Test
    fun 账号列表读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadDiagnosticSnapshot(
                readCrash = { crash },
                readSettingsRoot = { "D:/mc" },
                countInstances = { 2 },
                listAccounts = { throw CancellationException("diagnostic-accounts-cancelled") },
            )
        }
        assertEquals("diagnostic-accounts-cancelled", thrown.message)
    }

    @Test
    fun 快照带最近失败且读取失败降级为空但其余仍读取() = runBlocking {
        val failure = TaskFailure(kind = TaskKind.ONE_CLICK, title = "装 1.21", stage = "下载", message = "连不上", atMillis = 1L)
        val ok = loadDiagnosticSnapshot(
            readCrash = { crash },
            readSettingsRoot = { "D:/mc" },
            countInstances = { 2 },
            listAccounts = { emptyList() },
            readFailures = { listOf(failure) },
        )
        assertEquals(listOf(failure), ok.failures)
        val broken = loadDiagnosticSnapshot(
            readCrash = { crash },
            readSettingsRoot = { "D:/mc" },
            countInstances = { 2 },
            listAccounts = { emptyList() },
            readFailures = { throw IOException("failures broken") },
        )
        assertTrue(broken.failures.isEmpty())
        assertEquals(2, broken.instanceCount)
    }

    @Test
    fun 诊断文本带最近失败行且中英句式正确() {
        val failure = TaskFailure(
            kind = TaskKind.ONE_CLICK,
            title = "装 1.21",
            stage = "下载",
            message = "连不上",
            cause = "java.net.SocketTimeoutException: Read timed out",
            hint = "换个镜像试试",
            atMillis = 0L,
        )
        val zh = diagnosticLines("D:/mc", emptyList(), emptyList(), 0, null, "", failures = listOf(failure))
        assertTrue(
            zh.any { it == "最近任务失败：一键安装 · 装 1.21 · 下载：连不上 · java.net.SocketTimeoutException: Read timed out · 换个镜像试试" },
            zh.joinToString("\n"),
        )
        assertTrue(zh.none { it == "最近任务失败：无" }, "有失败时不该再说没有")
        val none = diagnosticLines("D:/mc", emptyList(), emptyList(), 0, null, "")
        assertTrue(none.any { it == "最近任务失败：无" }, none.joinToString("\n"))
        val en = diagnosticLines("D:/mc", emptyList(), emptyList(), 0, null, "", strings = UiStringsEnUs, failures = listOf(failure))
        assertTrue(
            en.any { it == "Recent task failure: One-click install · 装 1.21 · 下载: 连不上 · java.net.SocketTimeoutException: Read timed out · 换个镜像试试" },
            en.joinToString("\n"),
        )
        val enNone = diagnosticLines("D:/mc", emptyList(), emptyList(), 0, null, "", strings = UiStringsEnUs)
        assertTrue(enNone.any { it == "Recent task failures: none" }, enNone.joinToString("\n"))
    }

    @Test
    fun 诊断文本带最近启动记录且中英句式正确() {
        val record = LaunchRecord(
            instanceKey = "demo",
            instanceName = "Demo",
            gameVersion = "1.20.1",
            loader = "FABRIC",
            loaderVersion = "0.16.0",
            javaMajor = 17,
            memoryMb = 4096,
            modCount = 12,
            startedAtMillis = 0L,
            prepareMs = 500L,
            menuMs = 12_300L,
            totalMs = 45_600L,
            reachedMenu = true,
            exitCode = 0,
        )
        val zh = diagnosticLines("D:/mc", emptyList(), emptyList(), 0, null, "", launchRecords = listOf(record))
        assertTrue(
            zh.any {
                it.startsWith("最近启动：") && it.contains("Demo") && it.contains("1.20.1") &&
                    it.contains("FABRIC 0.16.0") && it.contains("Java 17") && it.contains("4096 MB") &&
                    it.contains("mods 12") && it.contains("menu 12.3s") && it.contains("total 45.6s") && it.contains("exit 0")
            },
            zh.joinToString("\n"),
        )
        val en = diagnosticLines("D:/mc", emptyList(), emptyList(), 0, null, "", strings = UiStringsEnUs, launchRecords = listOf(record))
        assertTrue(
            en.any { it.startsWith("Recent launch: ") && it.contains("Demo") && it.contains("menu 12.3s") && it.contains("total 45.6s") },
            en.joinToString("\n"),
        )
        val noMenu = diagnosticLines(
            "D:/mc", emptyList(), emptyList(), 0, null, "",
            launchRecords = listOf(record.copy(reachedMenu = false, menuMs = null, exitCode = null)),
        )
        assertTrue(noMenu.any { it.contains("no menu") && it.contains("exit -") }, noMenu.joinToString("\n"))
    }
}
