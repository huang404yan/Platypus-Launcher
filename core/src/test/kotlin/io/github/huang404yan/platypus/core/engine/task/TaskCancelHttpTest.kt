package io.github.huang404yan.platypus.core.engine.task

import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.map
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.contract.task.TaskPhase
import io.github.huang404yan.platypus.core.contract.task.TaskSpec
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 任务级取消的端到端用例：任务跑在本机桩服务上，取消必须让任务立刻收尾、槽位还回来。
 * 桩发 1 字节后挂 5 秒，客户端读会卡住；取消若还要等这次读醒来，isBusy 会一直占着。
 */
class TaskCancelHttpTest {

    private fun startHangServer(path: String, release: CountDownLatch, sent: CountDownLatch): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext(path) { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { body ->
                body.write('x'.code)
                body.flush()
                sent.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        server.start()
        return server
    }

    private suspend fun waitUntilIdle(runner: DefaultTaskRunner, key: String, timeoutMs: Long): Pair<Boolean, Long> {
        val startedAt = System.nanoTime()
        while (runner.isBusy(key) && (System.nanoTime() - startedAt) / 1_000_000L < timeoutMs) delay(10)
        return Pair(!runner.isBusy(key), (System.nanoTime() - startedAt) / 1_000_000L)
    }

    @Test
    fun `start 的任务取消后立刻收尾并还回槽位，不等阻塞的 HTTP 读`() = runBlocking {
        val release = CountDownLatch(1)
        val sent = CountDownLatch(1)
        val server = startHangServer("/hang-task", release, sent)
        val http = JvmHttp()
        val runner = DefaultTaskRunner(initialParallelLimit = 1)
        try {
            val id = assertNotNull(
                runner.start(
                    TaskSpec(
                        key = "hang-task",
                        kind = TaskKind.ONE_CLICK,
                        title = "卡住的下载",
                    ) { _ ->
                        http.stream(
                            request = HttpRequest(
                                url = "http://127.0.0.1:" + server.address.port + "/hang-task",
                                readTimeoutMillis = 10_000,
                            ),
                            onChunk = { _, _ -> true },
                        ).map { }
                    },
                ),
            )
            assertTrue(sent.await(5, TimeUnit.SECONDS), "桩要先把首字节发出去")
            delay(150)
            runner.cancel(id)
            assertEquals(
                TaskPhase.Cancelled,
                runner.tasks.value.first { it.id == id }.phase,
                "取消后快照要马上是 Cancelled",
            )
            val (idle, elapsedMs) = waitUntilIdle(runner, "hang-task", 2_000)
            assertTrue(idle, "任务取消后该立刻收尾并还槽位，2 秒后还占着")
            assertTrue(elapsedMs < 2_000L, "任务取消后该立刻收尾并还槽位，实际等了 " + elapsedMs + " ms")
            assertNotNull(
                runner.start(TaskSpec(key = "after-cancel", kind = TaskKind.OTHER, title = "下一件事") { Outcome.Ok(Unit) }),
                "取消并收尾后槽位要还回来（limit=1）",
            )
            val (nextIdle, nextMs) = waitUntilIdle(runner, "after-cancel", 2_000)
            assertTrue(nextIdle, "下一件事要能跑完，实际等了 " + nextMs + " ms")
            assertTrue(runner.recentFailures.value.isEmpty(), "取消不算失败，不该进最近失败")
        } finally {
            release.countDown()
            runner.cancelAll()
            server.stop(0)
        }
    }

    @Test
    fun `backstage 里的阻塞 HTTP 调用取消后能立刻 join`() = runBlocking {
        // Android 侧任务都走 backstage；取消语义必须同样快。
        val release = CountDownLatch(1)
        val sent = CountDownLatch(1)
        val server = startHangServer("/hang-backstage", release, sent)
        val http = JvmHttp()
        val runner = DefaultTaskRunner(initialParallelLimit = 1)
        try {
            val job = runner.backstage {
                http.stream(
                    request = HttpRequest(
                        url = "http://127.0.0.1:" + server.address.port + "/hang-backstage",
                        readTimeoutMillis = 10_000,
                    ),
                    onChunk = { _, _ -> true },
                )
                Unit
            }
            assertTrue(sent.await(5, TimeUnit.SECONDS), "桩要先把首字节发出去")
            delay(150)
            val startedAt = System.nanoTime()
            job.cancel()
            val joined = withTimeoutOrNull(2_000) { job.join(); true }
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            assertNotNull(joined, "backstage 取消后该立刻 join 回来，实际等了 " + elapsedMs + " ms")
            assertTrue(elapsedMs < 2_000L, "backstage 取消后该立刻 join 回来，实际等了 " + elapsedMs + " ms")
        } finally {
            release.countDown()
            runner.cancelAll()
            server.stop(0)
        }
    }
}
