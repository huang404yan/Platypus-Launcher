package io.github.huang404yan.platypus.core.platform.http

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpBinary
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpText
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.http.HttpResponse
import io.github.huang404yan.platypus.core.contract.http.HttpStreamResult
import io.github.huang404yan.platypus.core.contract.http.ProbeReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

/**
 * 用 [HttpURLConnection] 实现的 [Http]。
 *
 * 这是 [Http] 的第一个、也是到目前为止唯一的实现。搬进来的东西一字没改语义：
 * 超时、UA、重定向、错误文案都照原来各文件里的写法，只是从 14 处收成 1 处。
 *
 * 两件刻意保留的行为：
 * - **空地址不发请求**。空壳包没填镜像根时，各处的 url 都是空串，拿它去
 *   `openConnection` 会得到一个看不懂的 `Protocol not found`。这里直接返
 *   [Endpoints.SHELL_HINT]（「去设置里填一个镜像地址」），那是用户真正要做的事。
 * - **不动代理设置**。默认走系统代理，只有 `useProxy = false` 时显式 `Proxy.NO_PROXY`
 *   ——陶瓦的本地端口必须直连，走代理会连到别处去。
 */
class JvmHttp(
    private val userAgent: String = DEFAULT_USER_AGENT,
    private val defaultConnectTimeoutMillis: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val defaultReadTimeoutMillis: Int = DEFAULT_READ_TIMEOUT_MS,
) : Http {

    /** 话术跟着界面语言走，由端上经 [HttpTextProvider] 装。 */
    private val text: HttpText
        get() = HttpTextProvider.text

    override suspend fun execute(request: HttpRequest): Outcome<HttpResponse> {
        val url = request.url.trim()
        if (url.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = text.stageRequest,
                    message = text.emptyUrl,
                    hint = Endpoints.SHELL_HINT,
                ),
            )
        }
        return awaitBlocking { connection -> send(url, request, connection) }
    }

    override suspend fun download(request: HttpRequest, maxBytes: Long): Outcome<HttpBinary> {
        val url = request.url.trim()
        if (url.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = text.stageRequest,
                    message = text.emptyUrl,
                    hint = Endpoints.SHELL_HINT,
                ),
            )
        }
        return awaitBlocking { connection -> receive(url, request, maxBytes, connection) }
    }

    override suspend fun probe(request: HttpRequest, maxBytes: Long): Outcome<ProbeReading> {
        val url = request.url.trim()
        if (url.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = text.stageRequest,
                    message = text.emptyUrl,
                    hint = Endpoints.SHELL_HINT,
                ),
            )
        }
        return awaitBlocking { connection -> readSome(url, request, maxBytes, connection) }
    }

    override suspend fun stream(
        request: HttpRequest,
        onStart: suspend (status: Int, headers: Map<String, String>) -> Boolean,
        onChunk: suspend (chunk: ByteArray, length: Int) -> Boolean,
    ): Outcome<HttpStreamResult> {
        val url = request.url.trim()
        if (url.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = text.stageRequest,
                    message = text.emptyUrl,
                    hint = Endpoints.SHELL_HINT,
                ),
            )
        }
        return awaitBlocking { connection -> pour(url, request, onStart, onChunk, connection) }
    }

    /** 当前连接的可变引用：取消路径在后台拿它断开连接。 */
    private class ConnectionRef {
        @Volatile
        var current: HttpURLConnection? = null

        @Volatile
        var reader: Thread? = null
    }

    /** disconnect 在别的线程里可能一直等读锁，统一丢到独立线程，绝不让取消方陪着等。 */
    private fun disconnectInBackground(connection: ConnectionRef) {
        if (connection.current == null) return
        Thread({ disconnectQuietly(connection.current) }, "platypus-http-disconnect").apply {
            isDaemon = true
        }.start()
    }

    private fun disconnectQuietly(connection: HttpURLConnection?) {
        try {
            connection?.disconnect()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    /**
     * 把整段阻塞 HTTP 调用挪到独立的 IO 协程里；调用方协程被取消时立刻以 CancellationException 返回。
     * HttpURLConnection 的阻塞读不能跨线程可靠打断：disconnect() 会等读锁（实测最多 5s），
     * 所以取消后后台那次请求读到数据、超时或被断开后自己在 finally 里收尾。
     */
    @OptIn(DelicateCoroutinesApi::class)
    private suspend fun <O> awaitBlocking(block: suspend (ConnectionRef) -> O): O {
        val connection = ConnectionRef()
        val deferred = GlobalScope.async(Dispatchers.IO) {
            connection.reader = Thread.currentThread()
            block(connection)
        }
        return try {
            deferred.await()
        } catch (e: CancellationException) {
            deferred.cancel()
            disconnectInBackground(connection)
            throw e
        }
    }

    /**
     * 流式读取里的取消钩子：阻塞在 input.read 上时循环里的 ensureActive 来不及执行。
     * 同一线程（回调里自己取消）直接断开；别的线程（外部取消）丢到后台，不拖住取消方。
     * 用 onCancelling 钩子：普通的 invokeOnCompletion 要等协程进入完成态，阻塞读不结束就等不到。
     */
    @OptIn(InternalCoroutinesApi::class)
    private suspend fun disconnectOnCancel(ref: ConnectionRef): DisposableHandle? =
        currentCoroutineContext()[Job]?.invokeOnCompletion(
            onCancelling = true,
            invokeImmediately = true,
        ) { cause ->
            if (cause is CancellationException) {
                if (Thread.currentThread() == ref.reader) {
                    disconnectQuietly(ref.current)
                } else {
                    disconnectInBackground(ref)
                }
            }
        }

    /**
     * 边读边交出去。
     *
     * 三段结构对应 HTTP 自己的三段：拿到头（[onStart]）→ 有 2xx 才读体（循环）→ 收工。
     * 非 2xx 时只调 [onStart] 就返回，错误页不读 —— 下载器不拿它当数据，只拿它当判断依据。
     *
     * 回调抛出来的异常不能落进下面那几个 `catch`。落进去就会被包成「网络不行」，
     * 上层于是换个镜像重试一个永远失败的操作（磁盘满了、摘要算法不对）。
     * 所以先用 [CallbackFailure] 把它标出来，在最外层原样扔回去。
     */
    private suspend fun pour(
        url: String,
        request: HttpRequest,
        onStart: suspend (status: Int, headers: Map<String, String>) -> Boolean,
        onChunk: suspend (chunk: ByteArray, length: Int) -> Boolean,
        connection: ConnectionRef,
    ): Outcome<HttpStreamResult> {
        val cancelHandle = disconnectOnCancel(connection)
        return try {
            val opened = open(url, request)
            connection.current = opened
            currentCoroutineContext().ensureActive()
            val status = opened.responseCode
            val headers = headersOf(opened)
            if (!through { onStart(status, headers) }) {
                return Outcome.Ok(
                    HttpStreamResult(status = status, bytes = 0L, headers = headers, stoppedEarly = true),
                )
            }
            if (status !in 200..299) {
                return Outcome.Ok(HttpStreamResult(status = status, bytes = 0L, headers = headers))
            }
            var total = 0L
            var stopped = false
            val chunk = ByteArray(STREAM_BUFFER_SIZE)
            opened.inputStream.use { input ->
                while (true) {
                    val read = input.read(chunk)
                    if (read < 0) break
                    if (read == 0) continue
                    // 阻塞读不响应协程取消：每读一块查一次，取消后下一块就到头。
                    currentCoroutineContext().ensureActive()
                    total += read
                    if (!through { onChunk(chunk, read) }) {
                        stopped = true
                        break
                    }
                }
            }
            Outcome.Ok(
                HttpStreamResult(status = status, bytes = total, headers = headers, stoppedEarly = stopped),
            )
        } catch (e: CallbackFailure) {
            throw e.original
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message ?: e::class.simpleName))
        } finally {
            cancelHandle?.dispose()
            connection.current?.disconnect()
        }
    }

    /** 回调抛出的一切都打个标记再往上扔，好让 [pour] 把它和「网线断了」分开。 */
    private suspend fun <R> through(call: suspend () -> R): R = try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        throw CallbackFailure(e)
    }

    /** 只用来在 [pour] 里标记「这个异常是回调扔的」，不会露到接口外面。 */
    private class CallbackFailure(val original: Throwable) : Exception(original)

    /**
     * 读够 [maxBytes] 就停手。
     *
     * 关键在「停手」：这里绝不能先调 `receive()` 再切前 N 个字节 —— 那已经把整份拉下来了，
     * 测出来的速度是带宽，不是响应。所以是边读边数，到了就跳出循环、关流、断开。
     * 字节也不留在内存里，测速只关心「读到了多少」。
     */
    private suspend fun readSome(
        url: String,
        request: HttpRequest,
        maxBytes: Long,
        connection: ConnectionRef,
    ): Outcome<ProbeReading> {
        val startedAt = System.nanoTime()
        fun elapsed(): Long = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
        return try {
            val opened = open(url, request)
            connection.current = opened
            currentCoroutineContext().ensureActive()
            val status = opened.responseCode
            if (status !in 200..299) {
                // 404/403 对测速是「这条路上没有这个文件」，算一次正常读数，不读错误页。
                Outcome.Ok(ProbeReading(status = status, bytes = 0L, millis = elapsed()))
            } else {
                val limit = if (maxBytes > 0L) maxBytes else DEFAULT_MAX_BYTES
                val read = drain(opened.inputStream, limit)
                Outcome.Ok(ProbeReading(status = status, bytes = read, millis = elapsed()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message ?: e::class.simpleName))
        } finally {
            connection.current?.disconnect()
        }
    }

    /** 读到 [limit] 或流结束为止，返回读到的字节数。**不缓存**，测速不看内容。 */
    private suspend fun drain(input: java.io.InputStream, limit: Long): Long {
        var total = 0L
        val chunk = ByteArray(16 * 1024)
        input.use {
            while (total < limit) {
                val want = minOf(chunk.size.toLong(), limit - total).toInt()
                val read = it.read(chunk, 0, want)
                if (read < 0) break
                currentCoroutineContext().ensureActive()
                total += read
            }
        }
        return total
    }

    private suspend fun receive(
        url: String,
        request: HttpRequest,
        maxBytes: Long,
        connection: ConnectionRef,
    ): Outcome<HttpBinary> {
        return try {
            val opened = open(url, request)
            connection.current = opened
            currentCoroutineContext().ensureActive()
            val status = opened.responseCode
            val stream = if (status in 200..299) opened.inputStream else opened.errorStream
            val bytes = stream?.use { readBytes(it, maxBytes, url) } ?: ByteArray(0)
            Outcome.Ok(HttpBinary(status = status, bytes = bytes, headers = headersOf(opened)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message ?: e::class.simpleName))
        } finally {
            connection.current?.disconnect()
        }
    }

    /** 读字节流；超过 [maxBytes] 就抛，别让一张图把内存吃光。 */
    private suspend fun readBytes(input: java.io.InputStream, maxBytes: Long, url: String): ByteArray {
        val limit = if (maxBytes > 0L) maxBytes else DEFAULT_MAX_BYTES
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            currentCoroutineContext().ensureActive()
            total += read
            if (total > limit) throw IOException(text.contentTooLarge(limit, url))
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private suspend fun send(
        url: String,
        request: HttpRequest,
        connection: ConnectionRef,
    ): Outcome<HttpResponse> {
        return try {
            val opened = open(url, request)
            connection.current = opened
            currentCoroutineContext().ensureActive()
            Outcome.Ok(read(opened, request))
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Outcome.Failed(reasonFor(url, e, e.message ?: e::class.simpleName))
        } finally {
            connection.current?.disconnect()
        }
    }

    /** 真正建连接。建不出来多半是地址有问题（DNS、端口、协议头写错），文案要说清是哪个地址。 */
    private fun open(url: String, request: HttpRequest): HttpURLConnection {
        val raw = try {
            @Suppress("DEPRECATION")
            // 无参那个重载才走系统代理；openConnection(Proxy) 不接受 null（JDK 会直接抛）。
            if (request.useProxy) URL(url).openConnection() else URL(url).openConnection(Proxy.NO_PROXY)
        } catch (e: Exception) {
            throw IOException(text.connectFailed(url, e.message ?: e::class.simpleName.orEmpty()), e)
        }
        val connection = raw as? HttpURLConnection
            ?: throw IOException(text.notHttp(url))
        connection.requestMethod = request.method.name
        connection.connectTimeout = request.connectTimeoutMillis.takeIf { it > 0 } ?: defaultConnectTimeoutMillis
        connection.readTimeout = request.readTimeoutMillis.takeIf { it > 0 } ?: defaultReadTimeoutMillis
        connection.instanceFollowRedirects = request.followRedirects
        connection.setRequestProperty("User-Agent", userAgent)
        for ((name, value) in request.headers) connection.setRequestProperty(name, value)
        if (request.method == HttpMethod.POST) {
            connection.doOutput = true
            val body = (request.body ?: "").toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
        }
        return connection
    }

    /** 读响应。**非 2xx 也是正常结果**，不在这里抛：调用方要能自己判 404/204。 */
    private suspend fun read(connection: HttpURLConnection, request: HttpRequest): HttpResponse {
        val status = connection.responseCode
        val text = if (request.method == HttpMethod.HEAD) {
            ""
        } else {
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            if (stream == null) {
                ""
            } else {
                stream.bufferedReader(Charsets.UTF_8).use { reader ->
                    val out = StringBuilder()
                    val buffer = CharArray(8 * 1024)
                    while (true) {
                        val n = reader.read(buffer)
                        if (n < 0) break
                        currentCoroutineContext().ensureActive()
                        out.append(buffer, 0, n)
                    }
                    out.toString()
                }
            }
        }
        return HttpResponse(status = status, text = text, headers = headersOf(connection))
    }

    /** 只取 [WANTED_HEADERS] 里那几个。名字统一小写，取的时候不用管大小写。 */
    private fun headersOf(connection: HttpURLConnection): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        for (name in WANTED_HEADERS) {
            val value = connection.getHeaderField(name) ?: continue
            headers[name.lowercase()] = value
        }
        return headers
    }

    private fun reasonFor(url: String, cause: Throwable, detail: String?): FailureReason {
        val message = detail?.takeIf { it.isNotBlank() } ?: text.requestFailed
        return FailureReason(
            stage = text.stageRequest,
            message = message,
            cause = cause,
            hint = text.retryHint(url),
        )
    }

    companion object {
        const val DEFAULT_CONNECT_TIMEOUT_MS: Int = 15_000
        const val DEFAULT_READ_TIMEOUT_MS: Int = 30_000
        const val DEFAULT_USER_AGENT: String = "PlatypusLauncher/0.1 (https://github.com/huang404yan/Platypus-Launcher)"

        /** 没指定上限时给一个兜底，免得某个调用点忘了传就整份读进内存。 */
        const val DEFAULT_MAX_BYTES: Long = 64L * 1024L * 1024L

        /** 流式读取每次交给回调的块大小。64 KB 是下载器写盘的顺手尺寸，也够大不至于系统调用成灾。 */
        const val STREAM_BUFFER_SIZE: Int = 64 * 1024

        /** 真正会读的响应头就这几个；其余的留给需要的地方自己加。 */
        private val WANTED_HEADERS = listOf("Content-Length", "Content-Range", "Location", "Content-Type")
    }
}
