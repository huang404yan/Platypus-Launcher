package io.github.huang404yan.platypus.core.engine.download

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpBinary
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.http.HttpResponse
import io.github.huang404yan.platypus.core.contract.http.HttpStreamResult
import io.github.huang404yan.platypus.core.contract.http.ProbeReading
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourceProbeTest {

    private val official = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    private val mirror = "https://bmclapi2.bangbang93.com/mc/game/version_manifest_v2.json"

    @Test
    fun speedIsBytesPerSecond() {
        val result = ProbeResult(official, millis = 500L, bytes = 1024L * 1024L)
        assertEquals(2L * 1024L * 1024L, result.bytesPerSecond)
    }

    @Test
    fun failedProbeHasNoSpeed() {
        val result = ProbeResult(official, millis = 500L, bytes = 1024L, error = "HTTP 503")
        assertEquals(0L, result.bytesPerSecond)
        assertTrue(!result.ok)
    }

    @Test
    fun zeroBytesHasNoSpeed() {
        // 连上了但一个字节都没读到：算不出速度，不能让 0/0 变成无穷大把界面撑爆
        assertEquals(0L, ProbeResult(official, millis = 0L, bytes = 0L).bytesPerSecond)
    }

    @Test
    fun fastestIgnoresFailuresAndEmptyReads() {
        val results = listOf(
            ProbeResult(official, 100L, 0L, error = "连接超时"),
            ProbeResult(official, 800L, 200_000L),
            ProbeResult(mirror, 100L, 0L),
            ProbeResult(mirror, 400L, 400_000L),
        )
        assertEquals(mirror, SourceProbe.fastest(results)?.url)
    }

    @Test
    fun fastestIsNullWhenNothingWorked() {
        val results = listOf(
            ProbeResult(official, 100L, 0L, error = "连接超时"),
            ProbeResult(mirror, 900L, 0L),
        )
        assertNull(SourceProbe.fastest(results))
    }

    @Test
    fun suggestedSourceFollowsTheWinner() {
        val mirrorWins = listOf(
            ProbeResult(official, 900L, 100_000L),
            ProbeResult(mirror, 200L, 100_000L),
        )
        assertEquals(DownloadSource.MIRROR, SourceProbe.suggestedSource(mirrorWins))

        val officialWins = listOf(
            ProbeResult(official, 100L, 100_000L),
            ProbeResult(mirror, 900L, 100_000L),
        )
        assertEquals(DownloadSource.AUTO, SourceProbe.suggestedSource(officialWins))
    }

    @Test
    fun noSuggestionWhenNothingWorked() {
        assertNull(SourceProbe.suggestedSource(listOf(ProbeResult(official, 100L, 0L, error = "HTTP 404"))))
        assertNull(SourceProbe.suggestedSource(emptyList()))
    }

    @Test
    fun describeReportsFailureVerbatim() {
        assertEquals("没测成：HTTP 503", SourceProbe.describe(ProbeResult(official, 10L, 0L, error = "HTTP 503")))
    }

    @Test
    fun describeSaysWhenNothingCameBack() {
        assertEquals("连上了但没读到数据", SourceProbe.describe(ProbeResult(official, 10L, 0L)))
    }

    @Test
    fun describeCarriesBothSizeAndSpeed() {
        val text = SourceProbe.describe(ProbeResult(official, millis = 500L, bytes = 256L * 1024L))
        assertTrue(text.contains("256.0 KB"), text)
        assertTrue(text.contains("500 毫秒"), text)
        assertTrue(text.contains("/秒"), text)
    }

    @Test
    fun longProbesAreReadInSeconds() {
        val text = SourceProbe.describe(ProbeResult(official, millis = 2_400L, bytes = 1024L))
        assertTrue(text.contains("2.4 秒"), text)
    }

    // ---- 下面几条走的是「测速器 ↔ 传输层」这条缝：用假的 Http 顶替本机网络。
    // 真连网的那部分在 JvmHttpTest 里测（`probe 读够就断开`）。

    private class FakeHttp(
        private val answer: (HttpRequest) -> Outcome<ProbeReading>,
    ) : Http {
        // 测速是并发发请求的，普通 ArrayList 在这种写入下会丢元素（第一版就是这么红的）。
        val requests = java.util.concurrent.CopyOnWriteArrayList<HttpRequest>()

        override suspend fun execute(request: HttpRequest): Outcome<HttpResponse> =
            Outcome.Failed(FailureReason(stage = "不该走这条", message = "测速只该用 probe"))

        override suspend fun download(request: HttpRequest, maxBytes: Long): Outcome<HttpBinary> =
            Outcome.Failed(FailureReason(stage = "不该走这条", message = "测速只该用 probe"))

        override suspend fun probe(request: HttpRequest, maxBytes: Long): Outcome<ProbeReading> {
            requests += request
            return answer(request)
        }

        override suspend fun stream(
            request: HttpRequest,
            onStart: suspend (Int, Map<String, String>) -> Boolean,
            onChunk: suspend (ByteArray, Int) -> Boolean,
        ): Outcome<HttpStreamResult> =
            Outcome.Failed(FailureReason(stage = "不该走这条", message = "测速只该用 probe"))
    }

    @Test
    fun probeAsksForARangeAndRefusesCompression() = runBlocking<Unit> {
        val http = FakeHttp { Outcome.Ok(ProbeReading(status = 206, bytes = 1024L, millis = 20L)) }
        SourceProbe(http).probe(listOf(official), bytes = 1024)

        val sent = http.requests.single()
        assertEquals("identity", sent.headers["Accept-Encoding"], "gzip 会让 Range 的偏移对不上")
        assertEquals("bytes=0-1023", sent.headers["Range"])
        assertEquals(SourceProbe.DEFAULT_TIMEOUT_MS, sent.readTimeoutMillis, "测速不能卡十几秒")
    }

    @Test
    fun probeTurnsRejectionIntoAnErrorLine() = runBlocking<Unit> {
        val http = FakeHttp { Outcome.Ok(ProbeReading(status = 404, bytes = 0L, millis = 30L)) }
        val results = SourceProbe(http).probe(listOf(official))

        assertEquals("没测成：HTTP 404", SourceProbe.describe(results.single()))
    }

    @Test
    fun probeTurnsTransportFailureIntoAnErrorLine() = runBlocking<Unit> {
        val http = FakeHttp {
            Outcome.Failed(FailureReason(stage = "访问网络", message = "连接超时"))
        }
        val results = SourceProbe(http).probe(listOf(official))

        val only = results.single()
        assertEquals("连接超时", only.error)
        assertEquals(0L, only.bytes)
        assertTrue(only.millis >= 1L, "失败也要有个毫秒数，不能是 0")
    }

    @Test
    fun probeKeepsOrderAndDropsBlankAndRepeatUrls() = runBlocking<Unit> {
        val http = FakeHttp { request ->
            // 第一条慢一点，验证「先返回」不会挤到前面去
            val millis = if (request.url == official) 200L else 20L
            Outcome.Ok(ProbeReading(status = 200, bytes = 4096L, millis = millis))
        }
        val results = SourceProbe(http).probe(listOf(official, "", official, mirror))

        assertEquals(listOf(official, mirror), results.map { it.url })
        assertEquals(2, http.requests.size, "空地址与重复地址不该发出去")
    }
}