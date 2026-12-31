package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpBinary
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.http.HttpResponse
import io.github.huang404yan.platypus.core.contract.http.HttpStreamResult
import io.github.huang404yan.platypus.core.contract.http.ProbeReading
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class MetadataFetcherTest {

    private val mirror = "https://bmclapi2.bangbang93.com/version/1.20.1/json"
    private val official = "https://piston-meta.mojang.com/v1/packages/abc/1.20.1.json"

    @Test
    fun `镜像失败时同一轮换官方地址`() = runBlocking {
        val http = FakeHttp { req ->
            if (req.url == mirror) Outcome.Failed(FailureReason("超时", "connect timed out"))
            else Outcome.Ok(HttpResponse(status = 200, text = "official"))
        }
        val pauses = mutableListOf<Long>()
        val text = MetadataFetcher(http, pause = { pauses += it })
            .fetchText(listOf(official, mirror), UiStringsZhCn, DownloadSource.MIRROR)
        assertEquals("official", text)
        assertEquals(listOf(mirror, official), http.requests.map { it.url })
        assertTrue(pauses.isEmpty())
    }

    @Test
    fun `单地址瞬断一次后第二轮成功`() = runBlocking {
        var calls = 0
        val http = FakeHttp { _ ->
            calls++
            if (calls == 1) Outcome.Failed(FailureReason("超时", "read timed out"))
            else Outcome.Ok(HttpResponse(status = 200, text = "ok"))
        }
        val pauses = mutableListOf<Long>()
        val text = MetadataFetcher(http, pause = { pauses += it })
            .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
        assertEquals("ok", text)
        assertEquals(2, http.requests.size)
        assertEquals(listOf(MetadataFetcher.RETRY_PAUSE_MS), pauses)
    }

    @Test
    fun `两地址都 503 每轮各试一次并报两个地址`() = runBlocking {
        val http = FakeHttp { _ -> Outcome.Ok(HttpResponse(status = 503, text = "busy")) }
        val pauses = mutableListOf<Long>()
        val error = assertFailsWith<IOException> {
            MetadataFetcher(http, pause = { pauses += it })
                .fetchText(listOf(mirror, official), UiStringsZhCn, DownloadSource.MIRROR)
        }
        assertEquals(listOf(mirror, official, mirror, official), http.requests.map { it.url })
        assertEquals(listOf(MetadataFetcher.RETRY_PAUSE_MS), pauses)
        assertEquals(UiStringsZhCn.fetchAllFailed(2, listOf(mirror, official).joinToString(UiStringsZhCn.listSeparator())), error.message)
    }

    @Test
    fun `404 不再重试`() = runBlocking {
        val http = FakeHttp { _ -> Outcome.Ok(HttpResponse(status = 404, text = "not found")) }
        val pauses = mutableListOf<Long>()
        val error = assertFailsWith<IOException> {
            MetadataFetcher(http, pause = { pauses += it })
                .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
        }
        assertEquals(1, http.requests.size)
        assertTrue(pauses.isEmpty())
        assertEquals(
            UiStringsZhCn.fetchAllFailed(1, official) + " " + UiStringsZhCn.fetchLastHttpStatus(404),
            error.message,
        )
    }

    @Test
    fun `镜像 404 后只重试官方地址`() = runBlocking {
        var officialCalls = 0
        val http = FakeHttp { req ->
            when {
                req.url == mirror -> Outcome.Ok(HttpResponse(status = 404, text = "not found"))
                else -> {
                    officialCalls++
                    if (officialCalls == 1) Outcome.Failed(FailureReason("重置", "connection reset"))
                    else Outcome.Ok(HttpResponse(status = 200, text = "official"))
                }
            }
        }
        val text = MetadataFetcher(http, pause = { })
            .fetchText(listOf(mirror, official), UiStringsZhCn, DownloadSource.MIRROR)
        assertEquals("official", text)
        assertEquals(listOf(mirror, official, official), http.requests.map { it.url })
    }

    @Test
    fun `取消原样抛出且不重试`() = runBlocking {
        val http = FakeHttp { _ -> Outcome.Cancelled }
        val pauses = mutableListOf<Long>()
        val thrown = assertFailsWith<CancellationException> {
            MetadataFetcher(http, pause = { pauses += it })
                .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
        }
        assertEquals(UiStringsZhCn.metadataFetchCancelled, thrown.message)
        assertEquals(1, http.requests.size)
        assertTrue(pauses.isEmpty())
    }

    @Test
    fun `取消文案随传入语言切换`() = runBlocking {
        val http = FakeHttp { _ -> Outcome.Cancelled }
        val thrown = assertFailsWith<CancellationException> {
            MetadataFetcher(http, pause = {})
                .fetchText(listOf(official), UiStringsEnUs, DownloadSource.AUTO)
        }
        assertEquals("Metadata fetch cancelled", thrown.message)
    }

    @Test
    fun `429 和 408 算可重试 403 不算`() = runBlocking {
        for (status in listOf(408, 429, 425, 500)) {
            val http = FakeHttp { _ -> Outcome.Ok(HttpResponse(status = status, text = "")) }
            assertFailsWith<IOException> {
                MetadataFetcher(http, pause = { })
                    .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
            }
            assertEquals(2, http.requests.size, "status=$status 应重试一次")
        }
        val http = FakeHttp { _ -> Outcome.Ok(HttpResponse(status = 403, text = "")) }
        assertFailsWith<IOException> {
            MetadataFetcher(http, pause = { })
                .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
        }
        assertEquals(1, http.requests.size)
    }

    @Test
    fun `空候选直接报已尝试 0 个地址`() = runBlocking {
        val http = FakeHttp { _ -> Outcome.Ok(HttpResponse(status = 200, text = "不该请求")) }
        val error = assertFailsWith<IOException> {
            MetadataFetcher(http, pause = { })
                .fetchText(listOf("  ", ""), UiStringsZhCn, DownloadSource.AUTO)
        }
        assertTrue(http.requests.isEmpty())
        assertEquals(UiStringsZhCn.fetchAllFailed(0, ""), error.message)
    }

    @Test
    fun `请求带专用超时`() = runBlocking {
        val http = FakeHttp { _ -> Outcome.Ok(HttpResponse(status = 200, text = "ok")) }
        MetadataFetcher(http, pause = { })
            .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
        val req = http.requests.single()
        assertEquals(MetadataFetcher.DEFAULT_CONNECT_TIMEOUT_MS, req.connectTimeoutMillis)
        assertEquals(MetadataFetcher.DEFAULT_READ_TIMEOUT_MS, req.readTimeoutMillis)
        assertTrue(req.connectTimeoutMillis < 15_000)
    }

    @Test
    fun `总预算超时兜底折成明确报错`() = runBlocking {
        val http = FakeHttp { _ -> kotlinx.coroutines.delay(10_000); Outcome.Ok(HttpResponse(status = 200, text = "太迟了")) }
        val error = assertFailsWith<IOException> {
            MetadataFetcher(http, totalTimeoutMillis = 200L, pause = { })
                .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
        }
        assertEquals(UiStringsZhCn.metadataFetchTimeout, error.message)
    }

    @Test
    fun `超时文案随传入语言切换`() = runBlocking {
        val http = FakeHttp { _ -> kotlinx.coroutines.delay(10_000); Outcome.Ok(HttpResponse(status = 200, text = "late")) }
        val error = assertFailsWith<IOException> {
            MetadataFetcher(http, totalTimeoutMillis = 200L, pause = { })
                .fetchText(listOf(official), UiStringsEnUs, DownloadSource.AUTO)
        }
        assertEquals(UiStringsEnUs.metadataFetchTimeout, error.message)
    }

    @Test
    fun `可重试失败全败不带状态码`() = runBlocking {
        val http = FakeHttp { _ -> Outcome.Failed(FailureReason("超时", "connect timed out")) }
        val error = assertFailsWith<IOException> {
            MetadataFetcher(http, pause = { })
                .fetchText(listOf(official), UiStringsZhCn, DownloadSource.AUTO)
        }
        assertEquals(UiStringsZhCn.fetchAllFailed(1, official), error.message)
    }

    // answer 用 suspend 函数类型：超时兜底用例里要在应答前 delay；普通非挂起 lambda 也能传进来。
    private class FakeHttp(private val answer: suspend (HttpRequest) -> Outcome<HttpResponse>) : Http {
        val requests = CopyOnWriteArrayList<HttpRequest>()

        override suspend fun execute(request: HttpRequest): Outcome<HttpResponse> {
            requests += request
            return answer(request)
        }

        override suspend fun download(request: HttpRequest, maxBytes: Long): Outcome<HttpBinary> =
            Outcome.Failed(FailureReason("不该走这条", "元数据拉取只该用 execute"))

        override suspend fun probe(request: HttpRequest, maxBytes: Long): Outcome<ProbeReading> =
            Outcome.Failed(FailureReason("不该走这条", "元数据拉取只该用 execute"))

        override suspend fun stream(
            request: HttpRequest,
            onStart: suspend (Int, Map<String, String>) -> Boolean,
            onChunk: suspend (ByteArray, Int) -> Boolean,
        ): Outcome<HttpStreamResult> =
            Outcome.Failed(FailureReason("不该走这条", "元数据拉取只该用 execute"))
    }
}
