package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class ServerPageRegistryTest {
    private val entry = ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")

    @Test
    fun 安卓服务端登记读取成功返回条目() = runBlocking {
        val repo = FakeAndroidServerRegistryRepository()
        repo.items = listOf(entry)
        val loaded = loadAndroidServerRegistry(repo)
        assertTrue(loaded is Outcome.Ok)
        assertEquals(listOf(entry), loaded.value)
    }

    @Test
    fun 安卓服务端登记读取普通异常返回失败并保留原因() = runBlocking {
        val repo = FakeAndroidServerRegistryRepository()
        repo.listFailure = IOException("disk broken")
        val loaded = loadAndroidServerRegistry(repo)
        val failed = loaded as? Outcome.Failed ?: error("expected Failed, got $loaded")
        assertEquals("disk broken", failed.reason.message)
        assertTrue(failed.reason.stage.isNotBlank())
    }

    @Test
    fun 安卓服务端登记读取取消原样重抛() = runBlocking {
        val repo = FakeAndroidServerRegistryRepository()
        repo.listFailure = CancellationException("registry-list-cancelled")
        val thrown = assertFailsWith<CancellationException> { loadAndroidServerRegistry(repo) }
        assertEquals("registry-list-cancelled", thrown.message)
    }
}

private class FakeAndroidServerRegistryRepository : ServerRepository {
    var items: List<ServerEntry> = emptyList()
    var listFailure: Throwable? = null

    override suspend fun list(): List<ServerEntry> {
        listFailure?.let { throw it }
        return items
    }

    override suspend fun save(entry: ServerEntry): Outcome<Unit> = Outcome.Ok(Unit)

    override suspend fun remove(id: String): Outcome<Unit> = Outcome.Ok(Unit)
}
