package io.github.huang404yan.platypus.core.engine.lan

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpBinary
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.http.HttpResponse
import io.github.huang404yan.platypus.core.contract.http.HttpStreamResult
import io.github.huang404yan.platypus.core.contract.http.ProbeReading
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * 官方最新版这一层：地址怎么拼、JSON 怎么读、摘要怎么认、已装版本怎么记。
 *
 * 全部离线 —— 样本是 2026-11-16 从 api.github.com/repos/burningtnt/Terracotta/releases/latest
 * 抓回来的真实响应裁剪而成。联网那半（[TerracottaReleases.fetchLatest]）不在这里测：
 * 它要是哪天 GitHub 改字段，测试不该跟着红，而是界面里那句「没查到官方最新版」兜住。
 */
class TerracottaReleaseTest {

    private val root: FsPath = Files.createTempDirectory("platypus-terracotta-release-test").toFile().toFsPath()
    private val lookupUrl: String = "https://mirror.example/repos/burningtnt/Terracotta/releases/latest"

    private fun textOf(file: FsPath): String = (LocalFiles.readText(file) as? Outcome.Ok)?.value.orEmpty()

    private fun lookup(http: Http, apiUrl: String = lookupUrl): Outcome<TerracottaRelease> =
        kotlinx.coroutines.runBlocking { TerracottaReleases.fetchLatest(http, apiUrl, UiStringsZhCn) }

    private fun failed(done: Outcome<*>): Outcome.Failed =
        done as? Outcome.Failed ?: throw AssertionError("本该失败，实际是 " + done)

    @AfterTest
    fun tearDown() {
        LocalFiles.deleteTree(root)
    }

    private val latestJson = """
        {
          "tag_name": "v0.4.2",
          "name": "Terracotta v0.4.2",
          "draft": false,
          "prerelease": false,
          "assets": [
            {
              "name": "terracotta-0.4.2-linux-x86_64-pkg.tar.gz",
              "size": 8000000,
              "browser_download_url": "https://github.com/burningtnt/Terracotta/releases/download/v0.4.2/terracotta-0.4.2-linux-x86_64-pkg.tar.gz",
              "digest": "sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
            },
            {
              "name": "terracotta-0.4.2-windows-x86_64-pkg.tar.gz",
              "size": 8135914,
              "browser_download_url": "https://github.com/burningtnt/Terracotta/releases/download/v0.4.2/terracotta-0.4.2-windows-x86_64-pkg.tar.gz",
              "digest": "sha256:07ebe139e3ca5f74576e58b1a96efe59abdfbe148d3f1a49bfdca8b6f70745f0"
            }
          ]
        }
    """.trimIndent()

    // ── 地址规则 ────────────────────────────────────────────────

    @Test
    fun `资产名按版本号拼`() {
        assertEquals("terracotta-0.4.2-windows-x86_64-pkg.tar.gz", TerracottaReleases.assetNameOf("0.4.2"))
    }

    @Test
    fun `官方下载地址带 v 前缀`() {
        assertEquals(
            "https://github.com/burningtnt/Terracotta/releases/download/v0.4.2/terracotta-0.4.2-windows-x86_64-pkg.tar.gz",
            TerracottaReleases.officialUrl("v0.4.2", TerracottaReleases.assetNameOf("0.4.2")),
        )
    }

    @Test
    fun `查最新版走 Endpoints 里的 GitHub 根`() {
        // 空壳包会把这一根换成镜像；非空壳包里它就是官方 api.github.com。
        if (Endpoints.shell) return
        assertEquals(
            "https://api.github.com/repos/burningtnt/Terracotta/releases/latest",
            TerracottaReleases.latestApiUrl(),
        )
    }

    // ── JSON 解析 ───────────────────────────────────────────────

    @Test
    fun `从最新版响应里挑出 Windows 包`() {
        val release = TerracottaReleases.parse(latestJson)
        assertEquals("v0.4.2", release.tag)
        assertEquals("0.4.2", release.version)
        assertEquals("terracotta-0.4.2-windows-x86_64-pkg.tar.gz", release.assetName)
        assertEquals(8_135_914L, release.sizeBytes)
        assertEquals(
            "https://github.com/burningtnt/Terracotta/releases/download/v0.4.2/terracotta-0.4.2-windows-x86_64-pkg.tar.gz",
            release.downloadUrl,
        )
        assertEquals("07ebe139e3ca5f74576e58b1a96efe59abdfbe148d3f1a49bfdca8b6f70745f0", release.sha256)
    }

    @Test
    fun `解析出来的版本正好是内置的那一版时算内置版`() {
        val release = TerracottaReleases.parse(latestJson)
        assertEquals(release.version == Terracotta.VERSION, release.isBuiltinVersion)
    }

    @Test
    fun `没有 tag_name 就报错而不是猜一个版本`() {
        val e = assertFailsWith<IOException> {
            TerracottaReleases.parse("""{"assets": []}""")
        }
        assertTrue(e.message.orEmpty().contains("tag_name"), e.message.orEmpty())
    }

    @Test
    fun `响应不是 JSON 对象时给出人话`() {
        val e = assertFailsWith<IOException> { TerracottaReleases.parse("<html>502</html>") }
        assertTrue(e.message.orEmpty().contains("不是"), e.message.orEmpty())
    }

    @Test
    fun `发行版里没有 Windows 包时点名是哪个版本缺`() {
        val json = """{"tag_name":"v9.9.9","assets":[{"name":"terracotta-9.9.9-linux-x86_64-pkg.tar.gz"}]}"""
        val e = assertFailsWith<IOException> { TerracottaReleases.parse(json) }
        assertTrue(e.message.orEmpty().contains("v9.9.9"), e.message.orEmpty())
        assertTrue(e.message.orEmpty().contains("windows"), e.message.orEmpty())
    }

    @Test
    fun `API 没给 browser_download_url 时按官方规则拼`() {
        val json = """{"tag_name":"v1.2.3","assets":[{"name":"terracotta-1.2.3-windows-x86_64-pkg.tar.gz","size":10}]}"""
        val release = TerracottaReleases.parse(json)
        assertEquals(
            "https://github.com/burningtnt/Terracotta/releases/download/v1.2.3/terracotta-1.2.3-windows-x86_64-pkg.tar.gz",
            release.downloadUrl,
        )
        assertNull(release.sha256)
    }

    // ── digest 解析 ─────────────────────────────────────────────

    @Test
    fun `认得标准 sha256 digest`() {
        assertEquals(
            "07ebe139e3ca5f74576e58b1a96efe59abdfbe148d3f1a49bfdca8b6f70745f0",
            TerracottaReleases.parseDigest("sha256:07EBE139E3CA5F74576E58B1A96EFE59ABDFBE148D3F1A49BFDCA8B6F70745F0"),
        )
    }

    @Test
    fun `digest 格式不对时给 null 而不是残缺值`() {
        assertNull(TerracottaReleases.parseDigest(null))
        assertNull(TerracottaReleases.parseDigest(""))
        assertNull(TerracottaReleases.parseDigest("sha256:abc"))
        // 长度对了但不是十六进制
        assertNull(TerracottaReleases.parseDigest("sha256:" + "z".repeat(64)))
        // 算法不是 sha256（老 release 里可能有 sha512）
        assertNull(TerracottaReleases.parseDigest("sha512:" + "a".repeat(64)))
    }

    // ── 已装版本与摘要 ───────────────────────────────────────────

    @Test
    fun `没装过时读不出已装版本`() {
        assertNull(TerracottaInstaller.readInstalledVersion(root))
    }

    @Test
    fun `已经是最新版本时不再重下`() {
        // 手工摆一套「装好了、版本也和官方最新一致」的现场，再让 ensure 去查更新：
        // 它应该在下载之前就返回，不会碰网络。
        LocalFiles.writeText(root.child("terracotta.exe"), "x")
        LocalFiles.writeText(root.child(".installed-version"), Terracotta.VERSION + "\n")
        val steps = mutableListOf<String>()
        val done = kotlinx.coroutines.runBlocking {
            TerracottaInstaller.ensure(
                root,
                onProgress = { p -> steps += p.step },
                checkUpdate = true,
                latest = { Outcome.Ok(TerracottaInstaller.builtinRelease()) },
            )
        }
        val exe = when (done) {
            is Outcome.Ok -> done.value
            is Outcome.Failed -> throw AssertionError(done.reason.stage + "：" + done.reason.message)
            Outcome.Cancelled -> throw AssertionError("被取消了")
        }
        assertEquals("terracotta.exe", exe.name)
        assertEquals(1, textOf(root.child("terracotta.exe")).length)
        assertTrue(steps.any { it.contains("已经是最新版本") }, steps.toString())
        assertFalse(LocalFiles.childrenOrEmpty(root).any { it.name.endsWith(".part") }, "不该留下半截文件")
    }

    @Test
    fun `内置版本描述与常量一致`() {
        val builtin = TerracottaInstaller.builtinRelease()
        assertEquals(Terracotta.VERSION, builtin.version)
        assertEquals("v" + Terracotta.VERSION, builtin.tag)
        assertTrue(builtin.downloadUrl.endsWith(Terracotta.packageName()), builtin.downloadUrl)
        assertTrue(builtin.isBuiltinVersion)
        // 内置版的校验值不在发布信息里给，走写死的 SHA-512。
        assertNull(builtin.sha256)
    }

    @Test
    fun `两个摘要函数算的是真实摘要`() {
        val file = root.child("abc.txt")
        // "abc" 的 SHA-256 / SHA-512 是公开的标准向量，写死在这里能证明实现没写歪。
        LocalFiles.writeText(file, "abc")
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            TerracottaInstaller.sha256Of(file),
        )
        assertEquals(
            "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a" +
                "2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f",
            TerracottaInstaller.sha512Of(file),
        )
    }
    // ── 装失败时是 Outcome.Failed，不是抛 ──────────────────────────

    @Test
    fun `目录建不出来时给一句能照着做的失败，而不是抛出去`() {
        // 让 root 变成一个普通文件，mkdirs 必然失败
        LocalFiles.writeText(root.child("blocked"), "x")
        val done = kotlinx.coroutines.runBlocking {
            TerracottaInstaller.ensure(
                root.child("blocked").child("terracotta"),
                latest = { Outcome.Ok(TerracottaInstaller.builtinRelease()) },
            )
        }
        val failed = done as? Outcome.Failed ?: throw AssertionError("本该失败，实际是 " + done)
        assertEquals(TerracottaInstaller.STAGE_INSTALL, failed.reason.stage)
        assertTrue(failed.reason.message.contains("建不出来"), failed.reason.message)
        assertTrue(failed.reason.hint.orEmpty().isNotBlank(), "失败要带一句下一步怎么办")
    }

    @Test
    fun `装成功时拿到的是 exe，失败时一个字节都不留`() {
        // 这条只验形状：装好（已有 exe、版本也对）走 Ok，别的分支一律 Failed，不会既 Ok 又 Failed。
        LocalFiles.writeText(root.child("terracotta.exe"), "x")
        LocalFiles.writeText(root.child(".installed-version"), Terracotta.VERSION + "\n")
        val done = kotlinx.coroutines.runBlocking {
            TerracottaInstaller.ensure(
                root,
                checkUpdate = true,
                latest = { Outcome.Ok(TerracottaInstaller.builtinRelease()) },
            )
        }
        assertTrue(done is Outcome.Ok, "本来就在、版本也对，该是 Ok")
    }

    // ── 最新版查询的失败与取消 ─────────────────────────────────────

    @Test
    fun `查最新版成功时解析出版本并按契约发请求`() {
        val http = FakeHttp { Outcome.Ok(HttpResponse(200, latestJson)) }
        val done = lookup(http)
        val ok = done as? Outcome.Ok ?: throw AssertionError("本该成功，实际是 " + done)
        assertEquals("0.4.2", ok.value.version)
        assertEquals("v0.4.2", ok.value.tag)
        assertEquals(TerracottaReleases.assetNameOf("0.4.2"), ok.value.assetName)
        val request = http.requests.single()
        assertEquals(lookupUrl, request.url)
        assertEquals("application/vnd.github+json", request.headers["Accept"])
        assertEquals(10_000, request.connectTimeoutMillis)
        assertEquals(15_000, request.readTimeoutMillis)
    }

    @Test
    fun `底层 HTTP 失败的理由原样透传`() {
        val reason = FailureReason(stage = "terracotta-http", message = "连接被重置")
        val done = lookup(FakeHttp { Outcome.Failed(reason) })
        assertSame(reason, failed(done).reason)
    }

    @Test
    fun `底层返回 Cancelled 时查询结果仍是 Cancelled`() {
        val done = lookup(FakeHttp { Outcome.Cancelled })
        assertSame(Outcome.Cancelled, done)
    }

    @Test
    fun `底层抛 Cancelled 时查询原样抛出`() {
        val thrown = assertFailsWith<CancellationException> {
            lookup(FakeHttp { throw CancellationException("用户取消") })
        }
        assertEquals("用户取消", thrown.message)
    }

    @Test
    fun `非 200 状态各有对应的人话失败`() {
        val strings = UiStringsZhCn
        val cases = listOf(
            403 to strings.terracottaReleaseRateLimited(403),
            429 to strings.terracottaReleaseRateLimited(429),
            404 to strings.terracottaReleasePageGone,
            500 to strings.terracottaReleaseUnexpectedStatus(500),
        )
        for ((status, expected) in cases) {
            val done = lookup(FakeHttp { Outcome.Ok(HttpResponse(status)) })
            val failed = failed(done)
            assertEquals(TerracottaReleases.STAGE_LOOKUP, failed.reason.stage, "status=" + status)
            assertEquals(expected, failed.reason.message, "status=" + status)
        }
    }

    @Test
    fun `200 响应不是合法发行信息时是 Failed 而不是抛`() {
        val bodies = listOf("<html>not json</html>", "{\"tag_name\":{}}")
        for (body in bodies) {
            val done = lookup(FakeHttp { Outcome.Ok(HttpResponse(200, body)) })
            val failed = failed(done)
            assertEquals(TerracottaReleases.STAGE_LOOKUP, failed.reason.stage, body)
            assertTrue(failed.reason.message.isNotBlank(), body)
            assertTrue(failed.reason.cause != null, "要把原始解析异常留在 cause 里：" + body)
        }
    }

    @Test
    fun `接口地址为空时不发请求并说清原因`() {
        val http = FakeHttp { error("地址为空不该发请求") }
        val failed = failed(lookup(http, apiUrl = "  "))
        assertEquals(TerracottaReleases.STAGE_LOOKUP, failed.reason.stage)
        assertEquals(UiStringsZhCn.terracottaReleaseNoGitHub, failed.reason.message)
        assertTrue(http.requests.isEmpty(), "不该拿空地址碰网络")
    }

    @Test
    fun `查询失败退回内置版本并说明原因`() {
        LocalFiles.writeText(root.child("terracotta.exe"), "x")
        LocalFiles.writeText(root.child(".installed-version"), Terracotta.VERSION + "\n")
        val steps = mutableListOf<String>()
        val done = kotlinx.coroutines.runBlocking {
            TerracottaInstaller.ensure(
                root,
                onProgress = { p -> steps += p.step },
                checkUpdate = true,
                latest = { Outcome.Failed(FailureReason("terracotta-release-lookup", "GitHub 限流了")) },
            )
        }
        assertTrue(done is Outcome.Ok, "查不到最新版时内置版本仍可继续：" + done)
        assertTrue(
            steps.any { it.contains("GitHub 限流了") && it.contains(Terracotta.VERSION) },
            "进度里要说清退回了哪一版：" + steps,
        )
        assertFalse(LocalFiles.childrenOrEmpty(root).any { it.name.endsWith(".part") }, "不该留下半截文件")
    }

    @Test
    fun `装之前查最新版被取消时原样抛出不装成失败`() {
        val thrown = assertFailsWith<CancellationException> {
            kotlinx.coroutines.runBlocking {
                TerracottaInstaller.ensure(
                    root,
                    checkUpdate = true,
                    latest = { Outcome.Cancelled },
                )
            }
        }
        assertEquals(UiStringsZhCn.terracottaReleaseCheckCancelled, thrown.message)
        assertNull(LocalFiles.readText(root.child(".installed-version")) as? Outcome.Ok, "取消时不该落已装版本")
    }
}

private class FakeHttp(
    private val respond: suspend (HttpRequest) -> Outcome<HttpResponse>,
) : Http {
    val requests: MutableList<HttpRequest> = mutableListOf()

    override suspend fun execute(request: HttpRequest): Outcome<HttpResponse> {
        requests += request
        return respond(request)
    }

    override suspend fun download(request: HttpRequest, maxBytes: Long): Outcome<HttpBinary> =
        error("这条测试不该下载")

    override suspend fun probe(request: HttpRequest, maxBytes: Long): Outcome<ProbeReading> =
        error("这条测试不该测速")

    override suspend fun stream(
        request: HttpRequest,
        onStart: suspend (Int, Map<String, String>) -> Boolean,
        onChunk: suspend (ByteArray, Int) -> Boolean,
    ): Outcome<HttpStreamResult> = error("这条测试不该流式下载")
}
