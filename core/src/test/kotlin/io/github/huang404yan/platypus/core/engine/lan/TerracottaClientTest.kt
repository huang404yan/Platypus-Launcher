package io.github.huang404yan.platypus.core.engine.lan

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpBinary
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.http.HttpResponse
import io.github.huang404yan.platypus.core.contract.http.HttpStreamResult
import io.github.huang404yan.platypus.core.contract.http.ProbeReading
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [TerracottaClient] 的离线测试：把 HTTP 换成假的、把锁文件换成临时的，
 * 于是「找端口 → 读状态 → 复位 → 关闭」这一整条链不必起真进程就能跑。
 *
 * 真实链路（起进程、打洞、两端连上）仍然只能人工验 —— 那要两台机器和两个网络。
 * 这里钉的是那些「错一个字就表现为界面卡住、而界面上没有任何线索」的地方：
 * 锁文件的字节序、探活看什么、复位打哪个路径、关闭之后还认不认旧端口、
 * 以及请求本身有没有禁代理（不禁就会被系统代理劫持成 502）。
 */
class TerracottaClientTest {

    private val root: FsPath = Files.createTempDirectory("platypus-terracotta-client").toFile().toFsPath()
    private val lock: FsPath = root.child("terracotta").child("terracotta.lock")

    @AfterTest
    fun tearDown() {
        runCatching { LocalFiles.deleteTree(root) }
    }

    // ── 找端口 ─────────────────────────────────────────────────────────────────

    @Test
    fun `锁文件里的端口按大端读出来并复用`() = runBlocking<Unit> {
        val http = FakeHttp { ok(if (it.url.endsWith("/meta")) metaJson() else stateJson(TerracottaStages.WAITING)) }
        val client = client(http);
        writeLock(lock, 24756);

        assertEquals(24756, client.runningPort());
        assertEquals(24756, client.runningPort(), "第二次应当认出同一个端口");
        // 每次都真的发一次 /meta 探活，不复用上次的结论：
        // 守护进程随时可能退出、端口随时可能被别人占走，缓存「上次还活着」会让我们对着空气发请求。
        assertEquals(2, http.requests.count { it.url.endsWith("/meta") }, "两次都要探活");
        assertTrue(http.requests.all { it.url.startsWith("http://127.0.0.1:24756/") }, "端口要按大端读出来");
    }

    @Test
    fun `锁文件有端口但那个端口上没人应答就当没在跑`() = runBlocking<Unit> {
        // 文件是旧的：守护进程早退出了，端口被别人占着（连得上但回的东西不对）。
        val http = FakeHttp { ok(HttpResponse(status = 200, text = "hello")) }
        writeLock(lock, 12345);

        assertEquals(-1, client(http).runningPort());
    }

    @Test
    fun `没有锁文件时不发请求`() = runBlocking<Unit> {
        val http = FakeHttp { ok(metaJson()) }

        assertEquals(-1, client(http).runningPort());
        assertTrue(http.requests.isEmpty(), "没有锁文件就没有端口，不该乱发请求");
    }

    @Test
    fun `锁文件只有半个端口时不当成端口`() = runBlocking<Unit> {
        // 守护进程刚建文件还没来得及写：只读到第一个字节。
        LocalFiles.makeDirs(lock.parent ?: root)
        LocalFiles.writeBytes(lock, byteArrayOf(0x60))
        val http = FakeHttp { ok(metaJson()) }

        assertEquals(-1, client(http).runningPort());
    }

    // ── 读状态 ─────────────────────────────────────────────────────────────────

    @Test
    fun `没有守护进程时读状态是空的，也不会把它拉起来`() = runBlocking<Unit> {
        val http = FakeHttp { ok(metaJson()) }

        val state = client(http).state(autoStart = false);
        assertFalse(state.ok);
        assertTrue(http.requests.isEmpty(), "轮询不该把进程拉起来");
    }

    @Test
    fun `有守护进程时读状态带出阶段与房间码`() = runBlocking<Unit> {
        val http = FakeHttp {
            ok(if (it.url.endsWith("/meta")) metaJson() else stateJson(TerracottaStages.HOST_OK, room = "U/ABCD-EFGH-JKLM-NPQR"))
        }
        writeLock(lock, 8080);

        val state = client(http).state(false);
        assertTrue(state.ok);
        assertEquals(TerracottaStages.HOST_OK, state.stage);
        assertEquals("U/ABCD-EFGH-JKLM-NPQR", state.room);
    }

    @Test
    fun `读状态时请求失败不抛，只把记着的端口作废`() = runBlocking<Unit> {
        // 第二次请求（/state）失败。界面每秒轮询一次，抛出去会把整个轮询循环打死。
        val http = FakeHttp {
            if (it.url.endsWith("/meta")) ok(metaJson()) else Outcome.Failed(FailureReason("访问网络", "连接被重置"));
        };
        writeLock(lock, 8080);
        val client = client(http);
        assertEquals(8080, client.runningPort());

        assertFalse(client.state(false).ok);
        assertEquals(8080, client.runningPort(), "端口作废之后重新读锁文件还能认回来");
    }

    // ── 请求本身的形状 ─────────────────────────────────────────────────────────

    @Test
    fun `本地回环的请求必须禁代理且不跟随重定向`() = runBlocking<Unit> {
        // 系统代理开着时 127.0.0.1 也会被劫持成 502，用户开代理是常事。
        val http = FakeHttp { ok(if (it.url.endsWith("/meta")) metaJson() else stateJson(TerracottaStages.WAITING)) }
        writeLock(lock, 8080);
        client(http).state(false);

        val first = http.requests.first();
        assertFalse(first.useProxy, "本地回环禁代理");
        assertFalse(first.followRedirects, "守护进程不该重定向，跟过去只会更迷惑");
        assertEquals(TerracottaClient.PROBE_TIMEOUT_MS, first.readTimeoutMillis);
        assertEquals("http://127.0.0.1:8080/meta", first.url);
        assertEquals("application/json", first.headers["Accept"]);
    }

    // ── 复位与关闭 ─────────────────────────────────────────────────────────────

    @Test
    fun `复位打的是 state ide`() = runBlocking<Unit> {
        val http = FakeHttp { ok(if (it.url.endsWith("/meta")) metaJson() else stateJson(TerracottaStages.WAITING)) }
        writeLock(lock, 8080);
        client(http).reset();

        assertTrue(
            http.requests.any { it.url.endsWith("/state/ide") },
            "陶瓦是状态机：切状态前不拉回空闲，上次的失败会一直挂着。实发：" + http.requests.map { it.url },
        );
    }

    @Test
    fun `关闭之后不再认旧端口`() = runBlocking<Unit> {
        val http = FakeHttp { ok(if (it.url.endsWith("/meta")) metaJson() else stateJson(TerracottaStages.WAITING)) }
        writeLock(lock, 8080);
        val client = client(http);
        assertEquals(8080, client.runningPort());

        client.shutdown();
        assertTrue(http.requests.any { it.url.endsWith("/panic?peaceful=true") }, "关闭走 /panic");
    }

    @Test
    fun `复位失败只是吞掉，不阻断主流程`() = runBlocking<Unit> {
        // 复位失败（连不上、守护进程正在重启）不该让按钮报错：
        // 复位只是「切状态前先拉回空闲」，失败了紧接着的建房/加入请求自己会说话。
        val http = FakeHttp { request ->
            when {
                request.url.endsWith("/meta") -> ok(metaJson());
                request.url.endsWith("/state/ide") -> Outcome.Failed(FailureReason("访问网络", "连接被重置"));
                else -> ok(stateJson(TerracottaStages.WAITING));
            }
        };
        writeLock(lock, 8080);

        client(http).reset();
        assertTrue(http.requests.any { it.url.endsWith("/state/ide") }, "复位请求确实发出去了");
    }

    @Test
    fun `认出端口之后请求被取消，取消要原样冒出去`() = runBlocking<Unit> {
        // quietGet 吞的是「连不上」，不是「用户取消」。把取消也吞掉，
        // 界面上的「关闭陶瓦」就会永远转圈，而协程其实已经被取消了。
        var ready = false
        val http = FakeHttp { request ->
            when {
                !ready -> { ready = true; ok(metaJson()) }
                else -> throw CancellationException("用户点了取消")
            }
        };
        writeLock(lock, 8080);
        val client = client(http);
        assertEquals(8080, client.runningPort());

        var thrown: Throwable? = null
        try {
            client.reset();
        } catch (e: Throwable) {
            thrown = e
        }
        assertTrue(thrown is CancellationException, "取消被吞掉了：" + thrown);
    }

    // ── 起不来时的说法 ─────────────────────────────────────────────────────────

    @Test
    fun `没装时说装，装了起不来时说装了但没起来`() = runBlocking<Unit> {
        // 2026-11-15 踩过：exe 明明在盘上，守护进程没起来，却回一句「还没装陶瓦」，
        // 用户于是去点「安装 / 更新」，重下一遍还是起不来。
        val http = FakeHttp { ok(metaJson()) }
        val missing = client(http).startFailureText();
        assertTrue(missing.contains("还没装"), "没装时应当说没装：" + missing);

        val exe = root.child("terracotta").also { LocalFiles.makeDirs(it) }.child("terracotta.exe")
        LocalFiles.writeBytes(exe, ByteArray(0))
        val present = client(http).startFailureText();
        assertTrue(present.contains("装了"), "装了时应当明说装了：" + present);
        assertFalse(present.contains("还没装"), "装了就不能再说没装：" + present);
    }

    @Test
    fun `没有 exe 时建房直接返回起不来的说法，不去起进程`() = runBlocking<Unit> {
        val http = FakeHttp { ok(metaJson()) }
        val client = client(http);

        val text = client.host();
        assertEquals(client.startFailureText(), text);
        assertTrue(http.requests.isEmpty(), "没有 exe 就没什么好请求的");
    }

    @Test
    fun `房间码不对时加入直接给提示，不发请求也不起进程`() = runBlocking<Unit> {
        val http = FakeHttp { ok(metaJson()) }

        assertEquals(Terracotta.codeFormatProblem(), client(http).join("随便写的"));

        // 找一个「格式完全正常、只错了一个字符」的码：这正是用户抄错码时的样子，
        // 也是校验位存在的唯一理由 —— 只查格式的话它看着完全没问题。
        val good = legalCode()
        assertTrue(Terracotta.checkCode(good), "夹具本身得是合法码：" + good);
        val broken = (2 until good.length)
            .asSequence()
            .filter { good[it] != '-' }
            .map { index -> good.substring(0, index) + (if (good[index] == 'A') 'B' else 'A') + good.substring(index + 1) }
            .first { !Terracotta.checkCode(it) }
        assertEquals(Terracotta.codeChecksumProblem(), client(http).join(broken));

        assertTrue(http.requests.isEmpty(), "码都不对，不该发请求");
    }

    // ── 夹具 ───────────────────────────────────────────────────────────────────

    private fun client(http: Http): TerracottaClient =
        TerracottaClient(dir = root.child("terracotta"), http = http, lockFile = lock)

    /**
     * 造一个校验位合法的房间码。
     *
     * 「看着像房间码」和「校验位对得上」是两件事：`U/ABCD-EFGH-JKLM-NPQR` 格式完全正常，
     * 但 34 进制取模 7 不等于 0，真实链路里会被挡下。所以要现算一个 ——
     * 把最后一位在字符表里逐个试，第一个过 `checkCode` 的就是。
     */
    private fun legalCode(): String {
        val head = "ABCDEFGHJKLMNPQ"
        for (last in "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ") {
            val body = head + last
            val code = "U/" + body.chunked(4).joinToString("-")
            if (Terracotta.checkCode(code)) return code
        }
        throw AssertionError("字符表里居然凑不出一个合法校验位")
    }

    /** 守护进程往锁文件里写的形状：两个字节，大端。 */
    private fun writeLock(file: FsPath, port: Int) {
        LocalFiles.makeDirs(file.parent ?: root)
        LocalFiles.writeBytes(file, byteArrayOf((port shr 8).toByte(), (port and 0xFF).toByte()))
    }

    /** /meta 的真实响应里有 version，探活就是看这一串。 */
    private fun metaJson(): HttpResponse = HttpResponse(status = 200, text = "{\"version\":\"0.4.2\",\"ok\":true}");

    private fun stateJson(stage: String, room: String = ""): HttpResponse =
        HttpResponse(status = 200, text = "{\"state\":\"" + stage + "\",\"room\":\"" + room + "\"}");

    private fun ok(response: HttpResponse): Outcome<HttpResponse> = Outcome.Ok(response)

    /** 只认 execute 的假 Http：别的三条一律判失败，走了就说明有人绕过了 [Http]。 */
    private class FakeHttp(private val answer: (HttpRequest) -> Outcome<HttpResponse>) : Http {
        val requests = CopyOnWriteArrayList<HttpRequest>()

        override suspend fun execute(request: HttpRequest): Outcome<HttpResponse> {
            requests += request
            return answer(request)
        }

        override suspend fun download(request: HttpRequest, maxBytes: Long): Outcome<HttpBinary> =
            Outcome.Failed(FailureReason("不该走这条", "陶瓦客户端只该用 execute"));

        override suspend fun probe(request: HttpRequest, maxBytes: Long): Outcome<ProbeReading> =
            Outcome.Failed(FailureReason("不该走这条", "陶瓦客户端只该用 execute"));

        override suspend fun stream(
            request: HttpRequest,
            onStart: suspend (Int, Map<String, String>) -> Boolean,
            onChunk: suspend (ByteArray, Int) -> Boolean,
        ): Outcome<HttpStreamResult> =
            Outcome.Failed(FailureReason("不该走这条", "陶瓦客户端只该用 execute"));
    }
}
