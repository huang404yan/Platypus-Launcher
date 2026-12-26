package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.launch.CrashReport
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
}
