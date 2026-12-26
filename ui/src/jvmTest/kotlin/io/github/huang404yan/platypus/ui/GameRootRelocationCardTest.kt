package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.GameRootRelocation
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * 换盘卡与搬迁之后改路径的那几处纯逻辑。
 *
 * 卡片本身是 Compose，测不了点击；但「哪一行文字说什么」「哪些路径该改」是纯函数，
 * 而这两件恰好是最容易写错的地方 —— 一句提示说反了，用户就会以为旧的已经删了。
 */
class GameRootRelocationCardTest {

    @Test
    fun megabytesTextStaysReadable() {
        assertEquals("0 MB", GameRootRelocation.mbText(0))
        assertTrue(GameRootRelocation.mbText(600L * 1024 * 1024).endsWith("MB"))
        assertTrue(GameRootRelocation.mbText(5L * 1024 * 1024 * 1024).endsWith("GB"))
    }

    @Test
    fun pathRewriteLeavesUnrelatedPathsAlone() {
        // 服务端目录通常不在游戏目录里；改的时候不能顺手把它也改了。
        assertEquals(null, GameRootRelocation.relocatePathText("D:/mc", "E:/mc", "D:/server"))
        assertEquals("E:/mc/versions/a", GameRootRelocation.relocatePathText("D:/mc", "E:/mc", "D:/mc/versions/a"))
    }

    @Test
    fun instanceRewriteKeepsOrder() {
        val list = listOf(
            io.github.huang404yan.platypus.core.engine.instance.Instance(
                id = "a", name = "甲", gameVersion = "1.20.1", directory = "D:/mc/versions/a",
            ),
            io.github.huang404yan.platypus.core.engine.instance.Instance(
                id = "b", name = "乙", gameVersion = "1.20.1", directory = "E:/other/versions/b",
            ),
        )
        val moved = GameRootRelocation.relocateInstances("D:/mc", "E:/mc", list)
        assertEquals(2, moved.size)
        assertEquals("E:/mc/versions/a", moved[0].directory)
        assertEquals("E:/other/versions/b", moved[1].directory)
        // 名字与 id 一个字都不能动。
        assertEquals("甲", moved[0].name)
        assertEquals("b", moved[1].id)
    }

    @Test
    fun rewriteMovesSettingsInstancesAndServers() = runBlocking {
        val settings = FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc"))
        val instances = FakeInstanceRepository(
            listOf(
                Instance(id = "a", name = "甲", gameVersion = "1.20.1", directory = "D:/mc/versions/a"),
                Instance(id = "b", name = "乙", gameVersion = "1.20.1", directory = "E:/other/versions/b"),
            ),
        )
        val servers = FakeServerRepository(
            listOf(ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")),
        )
        val done = rewriteAfterRelocation(settings, instances, servers, "D:/mc", "E:/mc", UiStringsZhCn)
        assertTrue(done is Outcome.Ok)
        assertEquals("E:/mc", settings.value.defaultGameRoot)
        assertEquals(listOf("a"), instances.saved.map { it.id })
        assertEquals("E:/mc/versions/a", instances.saved.single().directory)
        assertEquals(listOf("s1"), servers.saved.map { it.id })
        assertEquals("E:/mc/server", servers.saved.single().directory)
    }

    @Test
    fun settingsCancellationIsRethrownAndStopsTheRewrite() = runBlocking {
        val settings = FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc"))
        settings.editFailure = CancellationException("settings-cancelled")
        val instances = FakeInstanceRepository(emptyList())
        val servers = FakeServerRepository(emptyList())
        val thrown = assertFailsWith<CancellationException> {
            rewriteAfterRelocation(settings, instances, servers, "D:/mc", "E:/mc")
        }
        assertEquals("settings-cancelled", thrown.message)
        assertEquals(0, instances.listCalls)
        assertEquals(0, servers.listCalls)
    }

    @Test
    fun instanceListCancellationIsRethrownBeforeServersAreTouched() = runBlocking {
        val instances = FakeInstanceRepository(emptyList())
        instances.listFailure = CancellationException("instances-list-cancelled")
        val servers = FakeServerRepository(emptyList())
        val thrown = assertFailsWith<CancellationException> {
            rewriteAfterRelocation(FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc")), instances, servers, "D:/mc", "E:/mc")
        }
        assertEquals("instances-list-cancelled", thrown.message)
        assertEquals(0, servers.listCalls)
    }

    @Test
    fun instanceSaveCancellationIsRethrownBeforeServersAreTouched() = runBlocking {
        val instances = FakeInstanceRepository(
            listOf(Instance(id = "a", name = "甲", gameVersion = "1.20.1", directory = "D:/mc/versions/a")),
        )
        instances.saveFailure = CancellationException("instance-save-cancelled")
        val servers = FakeServerRepository(emptyList())
        val thrown = assertFailsWith<CancellationException> {
            rewriteAfterRelocation(FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc")), instances, servers, "D:/mc", "E:/mc")
        }
        assertEquals("instance-save-cancelled", thrown.message)
        assertEquals(0, servers.listCalls)
        assertTrue(instances.saved.isEmpty())
    }

    @Test
    fun serverListCancellationIsRethrown() = runBlocking {
        val servers = FakeServerRepository(emptyList())
        servers.listFailure = CancellationException("servers-list-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            rewriteAfterRelocation(FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc")), FakeInstanceRepository(emptyList()), servers, "D:/mc", "E:/mc")
        }
        assertEquals("servers-list-cancelled", thrown.message)
    }

    @Test
    fun serverSaveCancellationIsRethrown() = runBlocking {
        val servers = FakeServerRepository(
            listOf(ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")),
        )
        servers.saveFailure = CancellationException("server-save-cancelled")
        val thrown = assertFailsWith<CancellationException> {
            rewriteAfterRelocation(FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc")), FakeInstanceRepository(emptyList()), servers, "D:/mc", "E:/mc")
        }
        assertEquals("server-save-cancelled", thrown.message)
    }

    @Test
    fun serverSaveFailedOutcomeIsNotReportedAsSuccess() = runBlocking {
        val servers = FakeServerRepository(
            listOf(ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")),
        )
        servers.saveResult = Outcome.Failed(FailureReason(stage = "保存", message = "disk full", hint = "free space"))
        val done = rewriteAfterRelocation(FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc")), FakeInstanceRepository(emptyList()), servers, "D:/mc", "E:/mc")
        val failed = done as? Outcome.Failed ?: error("expected Failed, got $done")
        assertTrue(failed.reason.message.contains("disk full"))
        assertEquals("free space", failed.reason.hint)
    }

    @Test
    fun serverSaveCancelledOutcomeIsReturnedAsCancelled() = runBlocking {
        val servers = FakeServerRepository(
            listOf(ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")),
        )
        servers.saveResult = Outcome.Cancelled
        val done = rewriteAfterRelocation(FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc")), FakeInstanceRepository(emptyList()), servers, "D:/mc", "E:/mc")
        assertEquals(Outcome.Cancelled, done)
    }

    @Test
    fun ordinaryInstanceListFailureStillContinuesWithServers() = runBlocking {
        val instances = FakeInstanceRepository(emptyList())
        instances.listFailure = IOException("instances.xml unreadable")
        val servers = FakeServerRepository(
            listOf(ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")),
        )
        val done = rewriteAfterRelocation(FakeSettingsRepository(LauncherSettings(defaultGameRoot = "D:/mc")), instances, servers, "D:/mc", "E:/mc")
        assertTrue(done is Outcome.Ok)
        assertEquals("E:/mc/server", servers.saved.single().directory)
    }
}

private class FakeSettingsRepository(var value: LauncherSettings) : SettingsRepository {
    var editFailure: Throwable? = null

    override suspend fun load(): LauncherSettings = value

    override suspend fun save(settings: LauncherSettings): LauncherSettings {
        value = settings
        return settings
    }

    override suspend fun edit(
        keepUserFilled: Boolean,
        block: (LauncherSettings) -> LauncherSettings,
    ): LauncherSettings {
        editFailure?.let { throw it }
        value = block(value)
        return value
    }
}

private class FakeInstanceRepository(private val items: List<Instance>) : InstanceRepository {
    var listCalls = 0
    var listFailure: Throwable? = null
    var saveFailure: Throwable? = null
    val saved = mutableListOf<Instance>()

    override suspend fun list(): List<Instance> {
        listCalls += 1
        listFailure?.let { throw it }
        return items
    }

    override suspend fun find(id: String): Instance? = items.firstOrNull { it.id == id }

    override suspend fun save(instance: Instance) {
        saveFailure?.let { throw it }
        saved += instance
    }

    override suspend fun remove(id: String) = Unit
}

private class FakeServerRepository(private val items: List<ServerEntry>) : ServerRepository {
    var listCalls = 0
    var listFailure: Throwable? = null
    var saveFailure: Throwable? = null
    var saveResult: Outcome<Unit>? = null
    val saved = mutableListOf<ServerEntry>()

    override suspend fun list(): List<ServerEntry> {
        listCalls += 1
        listFailure?.let { throw it }
        return items
    }

    override suspend fun save(entry: ServerEntry): Outcome<Unit> {
        saveFailure?.let { throw it }
        saved += entry
        return saveResult ?: Outcome.Ok(Unit)
    }

    override suspend fun remove(id: String): Outcome<Unit> = Outcome.Ok(Unit)
}
