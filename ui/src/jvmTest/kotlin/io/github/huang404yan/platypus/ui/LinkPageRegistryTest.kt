package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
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

class LinkPageRegistryTest {
    @Test
    fun 遗忘登记成功返回成功并传入条目id() = runBlocking {
        val repo = FakeLinkServerRepository()
        val removed = forgetRegisteredServer(repo, "s1")
        assertTrue(removed is Outcome.Ok)
        assertEquals(listOf("s1"), repo.removedIds)
    }

    @Test
    fun 遗忘登记返回失败时保留原因与提示() = runBlocking {
        val repo = FakeLinkServerRepository()
        repo.removeResult = Outcome.Failed(FailureReason(stage = "remove", message = "locked", hint = "try again"))
        val removed = forgetRegisteredServer(repo, "s1")
        val failed = removed as? Outcome.Failed ?: error("expected Failed, got $removed")
        assertEquals("locked", failed.reason.message)
        assertEquals("try again", failed.reason.hint)
    }

    @Test
    fun 遗忘登记返回取消时透传() = runBlocking {
        val repo = FakeLinkServerRepository()
        repo.removeResult = Outcome.Cancelled
        assertEquals(Outcome.Cancelled, forgetRegisteredServer(repo, "s1"))
    }

    @Test
    fun 遗忘登记普通异常返回失败并保留消息() = runBlocking {
        val repo = FakeLinkServerRepository()
        repo.removeFailure = IOException("disk broken")
        val removed = forgetRegisteredServer(repo, "s1")
        val failed = removed as? Outcome.Failed ?: error("expected Failed, got $removed")
        assertEquals("disk broken", failed.reason.message)
        assertTrue(failed.reason.stage.isNotBlank())
    }

    @Test
    fun 遗忘登记取消原样重抛() = runBlocking {
        val repo = FakeLinkServerRepository()
        repo.removeFailure = CancellationException("forget-cancelled")
        val thrown = assertFailsWith<CancellationException> { forgetRegisteredServer(repo, "s1") }
        assertEquals("forget-cancelled", thrown.message)
    }

    @Test
    fun 踢人后刷新成功返回true() = runBlocking {
        assertEquals(true, refreshAfterKick { true })
    }

    @Test
    fun 踢人后刷新返回false保持false() = runBlocking {
        assertEquals(false, refreshAfterKick { false })
    }

    @Test
    fun 踢人后刷新普通异常降级为false() = runBlocking {
        assertEquals(false, refreshAfterKick { throw IOException("roster broken") })
    }

    @Test
    fun 踢人后刷新取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            refreshAfterKick { throw CancellationException("refresh-cancelled") }
        }
        assertEquals("refresh-cancelled", thrown.message)
    }
}

private class FakeLinkServerRepository : ServerRepository {
    var removeResult: Outcome<Unit>? = null
    var removeFailure: Throwable? = null
    val removedIds = mutableListOf<String>()

    override suspend fun list(): List<ServerEntry> = emptyList()

    override suspend fun save(entry: ServerEntry): Outcome<Unit> = Outcome.Ok(Unit)

    override suspend fun remove(id: String): Outcome<Unit> {
        removedIds += id
        removeFailure?.let { throw it }
        return removeResult ?: Outcome.Ok(Unit)
    }
}
