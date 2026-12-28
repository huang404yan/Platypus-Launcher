package io.github.huang404yan.platypus.core.platform.http

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.http.HttpStreamResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [JvmHttp] 的行为测试：起一个本机桩服务器，不联网。
 *
 * 这里测的是「这一层往下」的事：状态码怎么回、非 2xx 算不算失败、超时怎么处理、
 * 空地址给什么话。至于「Modrinth 的响应怎么解析」在各自的解析测试里，不在这儿。
 */
class JvmHttpTest {

    private lateinit var server: HttpServer
    private val bodies = ConcurrentHashMap<String, String>()
    private val requestMethods = ConcurrentHashMap<String, String>()
    private val requestBodies = ConcurrentHashMap<String, String>()
    private val requestUserAgents = ConcurrentHashMap<String, String>()
    private val requestRanges = ConcurrentHashMap<String, String>()

    private val http = JvmHttp();

    @BeforeTest
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange -> handle(exchange) }
        server.start()
    }

    @AfterTest
    fun tearDown() {
        server.stop(0)
    }

    private fun handle(exchange: HttpExchange) {
        val path = exchange.requestURI.path
        requestMethods[path] = exchange.requestMethod
        requestBodies[path] = exchange.requestBody.use { it.readBytes().toString(Charsets.UTF_8) }
        requestUserAgents[path] = exchange.requestHeaders.getFirst("User-Agent").orEmpty()
        requestRanges[path] = exchange.requestHeaders.getFirst("Range").orEmpty()
        when {
            path == "/slow" -> {
                Thread.sleep(1_500)
                respond(exchange, 200, "late")
            }
            path == "/missing" -> respond(exchange, 404, "nope")
            path == "/no-entity" -> respond(exchange, 204, "")
            path == "/length" -> {
                exchange.responseHeaders.add("Content-Length", "5")
                respond(exchange, 200, "hello")
            }
            path == "/big" -> respondSlowly(exchange)
            else -> respond(exchange, 200, bodies[path].orEmpty())
        }
    }

    /**
     * 一条「读够就不该继续等」的响应：先给一大段，然后**故意卡住**。
     *
     * 卡住的这 800 毫秒就是判据：[Http.probe] 在读够 maxBytes 之后必须断开，
     * 于是它在几十毫秒内就返回；要是实现偷偷把整份读完再截断，就会撞上 300 毫秒的读超时，
     * 得到 Failed 而不是 Ok —— 这条断言因此能真正区分两种实现，不是走过场。
     */
    private fun respondSlowly(exchange: HttpExchange) {
        val total = 4L * 1024L * 1024L
        exchange.sendResponseHeaders(200, total)
        exchange.responseBody.use { body ->
            val chunk = ByteArray(64 * 1024)
            body.write(chunk)
            body.flush()
            Thread.sleep(800)
            // 客户端读够就断开了，剩下这些写出去会撞 broken pipe —— 那是预期，不是失败。
            runCatching {
                var written = chunk.size.toLong()
                while (written < total) {
                    val size = minOf(chunk.size.toLong(), total - written).toInt()
                    body.write(chunk, 0, size)
                    written += size
                }
                body.flush()
            }
        }
    }

    private fun respond(exchange: HttpExchange, code: Int, body: String) {
        val bytes = body.toByteArray()
        exchange.sendResponseHeaders(code, if (bytes.isEmpty()) -1L else bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun url(path: String): String =
        "http://127.0.0.1:" + server.address.port + path

    private fun body(outcome: Outcome<io.github.huang404yan.platypus.core.contract.http.HttpResponse>): String {
        val response = (outcome as? Outcome.Ok)?.value
        assertNotNull(response, "本来该拿到响应，实际是 " + outcome)
        return response.text
    }

    @Test
    fun `GET 拿得到响应体`() = runBlocking {
        server.createContext("/hello") { exchange -> respond(exchange, 200, "world") }
        val text = body(http.execute(HttpRequest(url("/hello"))))
        assertEquals("world", text)
    }

    @Test
    fun `POST 把请求体原样发出去`() = runBlocking {
        val sent = http.execute(
            HttpRequest(
                url = url("/post"),
                method = HttpMethod.POST,
                body = "{\"k\":1}",
                headers = mapOf("Content-Type" to "application/json"),
            ),
        )
        assertTrue(sent is Outcome.Ok, "POST 该成功，实际 " + sent)
        assertEquals("POST", requestMethods["/post"])
        assertEquals("{\"k\":1}", requestBodies["/post"])
    }

    @Test
    fun `404 是正常结果不是失败`() = runBlocking {
        val outcome = http.execute(HttpRequest(url("/missing")))
        val response = (outcome as? Outcome.Ok)?.value
        assertNotNull(response, "非 2xx 也要能拿到状态码，实际是 " + outcome)
        assertEquals(404, response.status)
        assertEquals("nope", response.text)
        assertTrue(!response.ok, "404 不该算 ok")
    }

    @Test
    fun `204 没有响应体也不炸`() = runBlocking {
        val response = (http.execute(HttpRequest(url("/no-entity"))) as? Outcome.Ok)?.value
        assertNotNull(response)
        assertEquals(204, response.status)
        assertEquals("", response.text)
    }

    @Test
    fun `HEAD 只取头不读体`() = runBlocking {
        val response = (http.execute(HttpRequest(url("/length"), method = HttpMethod.HEAD)) as? Outcome.Ok)?.value
        assertNotNull(response)
        assertEquals(200, response.status)
        assertEquals("", response.text, "HEAD 不该有响应体")
        assertEquals("5", response.header("Content-Length"))
    }

    @Test
    fun `自定义请求头会被带上`() = runBlocking {
        http.execute(HttpRequest(url("/hdr"), headers = mapOf("Range" to "bytes=0-0")))
        assertEquals("bytes=0-0", requestRanges["/hdr"])
    }

    @Test
    fun `默认带上 UA`() = runBlocking {
        http.execute(HttpRequest(url("/ua")))
        assertEquals(JvmHttp.DEFAULT_USER_AGENT, requestUserAgents["/ua"])
    }

    @Test
    fun `空地址给一句能指路的话，不发请求`() = runBlocking {
        val outcome = http.execute(HttpRequest(url = "   "))
        val failed = outcome as? Outcome.Failed
        assertNotNull(failed, "空地址该是失败，实际 " + outcome)
        assertEquals(ZhCnHttpText.stageRequest, failed.reason.stage)
        assertTrue(failed.reason.hint.orEmpty().isNotEmpty(), "要告诉用户去哪填地址")
    }

    @Test
    fun `连不上的地址是失败，理由里带地址`() = runBlocking {
        // 端口 1 上不会有服务；连接会被立刻拒绝。
        val outcome = http.execute(HttpRequest(url = "http://127.0.0.1:1/x"))
        val failed = outcome as? Outcome.Failed
        assertNotNull(failed, "连不上该是失败，实际 " + outcome)
        assertTrue(failed.reason.hint.orEmpty().contains("127.0.0.1:1"), "理由里要带地址，实际 " + failed.reason.hint)
    }

    @Test
    fun `读超时是失败，不是永远挂着`() = runBlocking {
        val outcome = http.execute(
            HttpRequest(url = url("/slow"), readTimeoutMillis = 200),
        )
        assertTrue(outcome is Outcome.Failed, "该超时失败，实际 " + outcome)
    }

    @Test
    fun `取不到的响应头返回 null`() = runBlocking {
        val response = (http.execute(HttpRequest(url("/nohdr"))) as? Outcome.Ok)?.value
        assertNotNull(response)
        assertNull(response.header("X-Not-Here"))
    }

    @Test
    fun `probe 读够就断开，不等整份`() = runBlocking {
        val outcome = http.probe(
            HttpRequest(url = url("/big"), readTimeoutMillis = 300),
            maxBytes = 64L * 1024L,
        )
        val reading = (outcome as? Outcome.Ok)?.value
        assertNotNull(reading, "读够就该断开，实际 " + outcome)
        assertEquals(200, reading.status)
        assertEquals(64L * 1024L, reading.bytes, "只要这么多，多一个字节都不该读")
        assertTrue(reading.millis < 800L, "桩要在 800 毫秒后才继续写，读完了就会超时；实际 " + reading.millis)
    }

    @Test
    fun `probe 遇到 404 只给状态码，不读错误页`() = runBlocking {
        val outcome = http.probe(HttpRequest(url("/missing")), maxBytes = 64L * 1024L)
        val reading = (outcome as? Outcome.Ok)?.value
        assertNotNull(reading, "非 2xx 也是一次正常读数，实际 " + outcome)
        assertEquals(404, reading.status)
        assertEquals(0L, reading.bytes)
        assertTrue(!reading.ok, "404 不该算 ok")
    }

    @Test
    fun `probe 空地址也给一句能指路的话`() = runBlocking {
        val outcome = http.probe(HttpRequest(url = ""), maxBytes = 1024L)
        val failed = outcome as? Outcome.Failed
        assertNotNull(failed, "空地址该是失败，实际 " + outcome)
        assertEquals(ZhCnHttpText.stageRequest, failed.reason.stage)
    }
    // ---- 下面四条走的是 stream：回调怎么被调、停手怎么停、异常怎么穿。

    @Test
    fun `stream 把响应体一块一块交出去`() = runBlocking<Unit> {
        server.createContext("/chunks") { exchange -> respond(exchange, 200, "hello") }
        val collected = StringBuilder()
        val outcome = http.stream(
            request = HttpRequest(url("/chunks")),
            onChunk = { chunk, length ->
                collected.append(String(chunk, 0, length, Charsets.UTF_8))
                true
            },
        )
        val result: HttpStreamResult = (outcome as? Outcome.Ok)?.value ?: error("该拿到 200，实际 " + outcome)
        assertEquals(200, result.status)
        assertEquals("hello", collected.toString())
        assertEquals(5L, result.bytes, "交出多少字节要如实报")
        assertTrue(!result.stoppedEarly, "没人喊停就不算提前停")
    }

    @Test
    fun `stream 听见够了就断开，不等整份`() = runBlocking<Unit> {
        var calls = 0
        val outcome = http.stream(
            request = HttpRequest(url = url("/big"), readTimeoutMillis = 300),
            onChunk = { _, _ ->
                calls++
                false
            },
        )
        val result: HttpStreamResult = (outcome as? Outcome.Ok)?.value ?: error("第一次就该停，实际 " + outcome)
        assertEquals(1, calls, "说停就停，不该再调第二次")
        assertTrue(result.stoppedEarly, "提前停要如实说")
        assertTrue(result.bytes > 0L, "停之前是收到了东西的")
    }

    @Test
    fun `stream 遇到非 2xx 只报状态，不交内容`() = runBlocking<Unit> {
        var starts = 0
        var chunks = 0
        val outcome = http.stream(
            request = HttpRequest(url("/missing")),
            onStart = { _, _ ->
                starts++
                true
            },
            onChunk = { _, _ ->
                chunks++
                true
            },
        )
        val result: HttpStreamResult = (outcome as? Outcome.Ok)?.value ?: error("非 2xx 也是一次正常读数，实际 " + outcome)
        assertEquals(404, result.status)
        assertEquals(0L, result.bytes)
        assertEquals(1, starts, "状态码得先让调用方看见")
        assertEquals(0, chunks, "错误页的内容对下载器没用，不该读")
    }

    @Test
    fun `stream 回调里的异常原样穿出来`() = runBlocking<Unit> {
        val mine = IllegalStateException("磁盘满了")
        val thrown = runCatching {
            http.stream(
                request = HttpRequest(url("/length")),
                onChunk = { _, _ -> throw mine },
            )
        }.exceptionOrNull()
        // 比类型与消息，不比实例：withContext 跨线程恢复栈时会把异常复制一份再抛，
        // 换的是实例，语义没变。这条要证的是「它是抛出来的，不是 Outcome.Failed」——
        // 写盘失败若被包成 Failed，上层会当成网络问题去换个镜像重试一个永远失败的操作。
        assertTrue(
            thrown is IllegalStateException,
            "回调的异常该原样穿出来，实际 " + thrown,
        )
        assertEquals("磁盘满了", thrown.message)
    }

    @Test
    fun `stream 在回调里取消后，下一块就不继续读`() = runBlocking<Unit> {
        val blockSize = 1024
        val totalBlocks = 64
        server.createContext("/trickle") { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { body ->
                val block = ByteArray(blockSize) { 'x'.code.toByte() }
                runCatching {
                    repeat(totalBlocks) {
                        body.write(block)
                        body.flush()
                        Thread.sleep(50)
                    }
                }
            }
        }
        var received = 0L
        var cancelled: CancellationException? = null
        var outcome: Outcome<HttpStreamResult>? = null
        val worker = launch {
            try {
                outcome = http.stream(
                    request = HttpRequest(url("/trickle"), readTimeoutMillis = 5_000),
                    onChunk = { _, length ->
                        received += length
                        currentCoroutineContext()[Job]?.cancel()
                        true
                    },
                )
            } catch (e: CancellationException) {
                cancelled = e
            }
        }
        worker.join()
        assertNotNull(cancelled, "取消该从读循环里抛出来；实际 outcome=" + outcome + " received=" + received)
        assertNull(outcome, "取消后不该再返回 Outcome")
        assertTrue(received <= 3L * blockSize, "取消后该很快停下，实际读了 " + received + " / " + (blockSize * totalBlocks))
    }

    @Test
    fun `stream 取消会断开阻塞中的读，不等服务端再发一块`() = runBlocking<Unit> {
        val release = CountDownLatch(1)
        server.createContext("/hang") { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { body ->
                body.write('x'.code)
                body.flush()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        var cancelled: CancellationException? = null
        var outcome: Outcome<HttpStreamResult>? = null
        var received = 0L
        val startedAt = System.nanoTime()
        val worker = launch {
            try {
                outcome = http.stream(
                    request = HttpRequest(url("/hang"), readTimeoutMillis = 10_000),
                    onChunk = { _, length ->
                        received += length
                        currentCoroutineContext()[Job]?.cancel()
                        true
                    },
                )
            } catch (e: CancellationException) {
                cancelled = e
            }
        }
        worker.join()
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
        release.countDown()
        assertNotNull(cancelled, "取消该从阻塞读里抛出来；实际 outcome=" + outcome + " 等了 " + elapsedMs + " ms")
        assertNull(outcome, "取消后不该再返回 Outcome")
        assertTrue(elapsedMs < 2_000L, "取消该立即断开阻塞读，实际等了 " + elapsedMs + " ms")
    }

    /**
     * 让桩服务发 1 字节后挂住 5 秒；客户端在阻塞读期间取消，必须立刻抛取消而不是等到服务端放手。
     */
    private suspend fun assertCancelWhileBlocked(path: String, call: suspend () -> Any?) = coroutineScope {
        val release = CountDownLatch(1)
        val sent = CountDownLatch(1)
        server.createContext(path) { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { body ->
                body.write('x'.code)
                body.flush()
                sent.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        var cancelled: CancellationException? = null
        val worker = launch(Dispatchers.IO) {
            try {
                call()
            } catch (e: CancellationException) {
                cancelled = e
            }
        }
        try {
            assertTrue(sent.await(5, TimeUnit.SECONDS), "桩要先把首字节发出去")
            // 等客户端真的走进下一次阻塞读，避免它抢在取消前读完首块就自己返回。
            kotlinx.coroutines.delay(150)
            val startedAt = System.nanoTime()
            worker.cancel()
            worker.join()
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            assertNotNull(cancelled, "取消该从阻塞读里抛出来，实际等了 " + elapsedMs + " ms")
            assertTrue(elapsedMs < 2_500L, "取消后该立刻断开阻塞读，实际等了 " + elapsedMs + " ms")
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `execute 取消会立即返回，不等阻塞读醒来`() = runBlocking<Unit> {
        assertCancelWhileBlocked("/hang-execute") {
            http.execute(HttpRequest(url = url("/hang-execute"), readTimeoutMillis = 10_000))
        }
    }

    @Test
    fun `download 取消会立即返回，不等阻塞读醒来`() = runBlocking<Unit> {
        assertCancelWhileBlocked("/hang-download") {
            http.download(
                request = HttpRequest(url = url("/hang-download"), readTimeoutMillis = 10_000),
                maxBytes = 1024L * 1024L,
            )
        }
    }

    @Test
    fun `probe 取消会立即返回，不等阻塞读醒来`() = runBlocking<Unit> {
        assertCancelWhileBlocked("/hang-probe") {
            http.probe(
                request = HttpRequest(url = url("/hang-probe"), readTimeoutMillis = 10_000),
                maxBytes = 1024L * 1024L,
            )
        }
    }
}
