package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.engine.auth.OfflineProfile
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
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ServerPlayersTest {

    private val dir: FsPath = Files.createTempDirectory("platypus-players-test").toFile().toFsPath()

    @AfterTest
    fun tearDown() {
        runCatching { LocalFiles.deleteTree(dir) }
    }

    @Test
    fun `没有名单文件时是空表而不是报错`() {
        assertTrue(ServerPlayers.whitelist(dir).isEmpty())
        assertTrue(ServerPlayers.ops(dir).isEmpty())
    }

    @Test
    fun `写进去的白名单能读回来`() {
        val player = ServerPlayer(uuid = "069a79f4-44e9-4726-a5be-fca90e38aaf5", name = "Notch")
        ServerPlayers.addWhitelist(dir, player)
        val read = ServerPlayers.whitelist(dir)
        assertEquals(1, read.size)
        assertEquals("Notch", read[0].name)
        assertEquals("069a79f444e94726a5befca90e38aaf5", read[0].key)
    }

    @Test
    fun `同一个人加两次不会重复`() {
        val player = ServerPlayer(uuid = "069a79f4-44e9-4726-a5be-fca90e38aaf5", name = "Notch")
        ServerPlayers.addWhitelist(dir, player)
        ServerPlayers.addWhitelist(dir, player)
        assertEquals(1, ServerPlayers.whitelist(dir).size)
    }

    @Test
    fun `UUID 带不带横线都认得出是同一个人`() {
        ServerPlayers.addWhitelist(dir, ServerPlayer(uuid = "069a79f444e94726a5befca90e38aaf5", name = "Notch"))
        ServerPlayers.addWhitelist(dir, ServerPlayer(uuid = "069a79f4-44e9-4726-a5be-fca90e38aaf5", name = "Notch"))
        assertEquals(1, ServerPlayers.whitelist(dir).size)
    }

    @Test
    fun `删白名单只删那一个人`() {
        val a = ServerPlayer(uuid = "069a79f4-44e9-4726-a5be-fca90e38aaf5", name = "Notch")
        val b = ServerPlayer(uuid = OfflineProfile.uuidFor("xiaoming"), name = "xiaoming")
        ServerPlayers.addWhitelist(dir, a)
        ServerPlayers.addWhitelist(dir, b)
        ServerPlayers.removeWhitelist(dir, a.key)
        val left = ServerPlayers.whitelist(dir)
        assertEquals(1, left.size)
        assertEquals("xiaoming", left[0].name)
    }

    @Test
    fun `OP 能记等级，再加一次是改等级不是加一条`() {
        val player = ServerPlayer(uuid = OfflineProfile.uuidFor("xiaoming"), name = "xiaoming", level = 2)
        ServerPlayers.addOp(dir, player)
        ServerPlayers.addOp(dir, player.copy(level = 4))
        val read = ServerPlayers.ops(dir)
        assertEquals(1, read.size)
        assertEquals(4, read[0].level)
    }

    @Test
    fun `OP 等级超范围会被夹回 1 到 4`() {
        ServerPlayers.addOp(dir, ServerPlayer(uuid = OfflineProfile.uuidFor("aaa"), name = "aaa", level = 9))
        assertEquals(4, ServerPlayers.ops(dir)[0].level)
        ServerPlayers.addOp(dir, ServerPlayer(uuid = OfflineProfile.uuidFor("bbb"), name = "bbb", level = 0))
        assertEquals(1, ServerPlayers.ops(dir).first { it.name == "bbb" }.level)
    }

    @Test
    fun `空名单写出来是空数组不是空文件`() {
        ServerPlayers.writeWhitelist(dir, emptyList())
        val text = (LocalFiles.readText(dir.child(ServerPlayers.WHITELIST_NAME)) as? Outcome.Ok)?.value.orEmpty().trim()
        assertEquals("[]", text)
    }

    @Test
    fun `名字不合法时直接说清楚`() = runBlocking<Unit> {
        // lookup 现在是 suspend，assertFailsWith 的块不是 suspend，所以用 runCatching 取异常。
        for (name in listOf("", "has space", "a".repeat(17))) {
            val error = runCatching { ServerPlayers.lookup(name) }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException, "名字「" + name + "」该被拒，实际是 " + error)
        }
    }

    @Test
    fun `Mojang 查到账号时返回正版 UUID 并使用短超时`() = runBlocking<Unit> {
        val http = FakeHttp { request ->
            assertEquals("https://api.mojang.com/users/profiles/minecraft/Notch", request.url)
            assertEquals(8_000, request.connectTimeoutMillis)
            assertEquals(8_000, request.readTimeoutMillis)
            Outcome.Ok(HttpResponse(200, """{"id":"069a79f444e94726a5befca90e38aaf5","name":"Notch"}"""))
        }
        val found = ServerPlayers.lookupWith(" Notch ", UiStringsZhCn, http)
        assertEquals(PlayerLookup("Notch", "069a79f4-44e9-4726-a5be-fca90e38aaf5", PlayerLookupKind.MOJANG), found)
    }

    @Test
    fun `Mojang 明确说没有这个账号时按离线规则算`() = runBlocking<Unit> {
        for (status in listOf(204, 404)) {
            val http = FakeHttp { Outcome.Ok(HttpResponse(status)) }
            val found = ServerPlayers.lookupWith("Notch", UiStringsZhCn, http)
            assertEquals(PlayerLookupKind.OFFLINE, found.kind, "状态码 " + status)
            assertEquals(OfflineProfile.uuidFor("Notch"), found.uuid.replace("-", ""))
        }
    }

    @Test
    fun `Mojang 没问到时按离线算但必须标成推测`() = runBlocking<Unit> {
        val http = FakeHttp { Outcome.Failed(FailureReason("mojang-lookup", "网络断了")) }
        val found = ServerPlayers.lookupWith("Notch", UiStringsZhCn, http)
        assertEquals(PlayerLookupKind.ASSUMED_OFFLINE, found.kind)
        assertEquals(OfflineProfile.uuidFor("Notch"), found.uuid.replace("-", ""))
    }

    @Test
    fun `Mojang 返回错误状态或残缺档案时都不能说成明确没有`() = runBlocking<Unit> {
        val replies = listOf(
            Outcome.Ok(HttpResponse(503, "busy")),
            Outcome.Ok(HttpResponse(200, "{")),
            Outcome.Ok(HttpResponse(200, "{}")),
            Outcome.Ok(HttpResponse(200, "{\"name\":\"Notch\"}")),
        )
        for (reply in replies) {
            val http = FakeHttp { reply }
            val found = ServerPlayers.lookupWith("Notch", UiStringsZhCn, http)
            assertEquals(PlayerLookupKind.ASSUMED_OFFLINE, found.kind, "响应：" + reply)
        }
    }

    @Test
    fun `Mojang 查询返回取消结果时原样抛出取消`() = runBlocking<Unit> {
        val http = FakeHttp { Outcome.Cancelled }
        val thrown = assertFailsWith<CancellationException> {
            ServerPlayers.lookupWith("Notch", UiStringsZhCn, http)
        }
        assertEquals(UiStringsZhCn.serverPlayerLookupCancelled, thrown.message)
    }

    @Test
    fun `Mojang 查询抛取消时原样抛出同一个异常`() = runBlocking<Unit> {
        val cancel = CancellationException("调用方取消")
        val http = FakeHttp { throw cancel }
        val thrown = assertFailsWith<CancellationException> {
            ServerPlayers.lookupWith("Notch", UiStringsZhCn, http)
        }
        assertSame(cancel, thrown)
    }

    @Test
    fun `离线 UUID 与启动器自己算的是同一个`() {
        val offline = OfflineProfile.uuidFor("TestPlayer")
        assertEquals(32, offline.length)
        assertEquals(offline, ServerPlayers.dashUuid(ServerPlayers.dashUuid(offline)).replace("-", ""))
    }

    @Test
    fun `32 位转带横线的标准写法`() {
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", ServerPlayers.dashUuid("069a79f444e94726a5befca90e38aaf5"))
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", ServerPlayers.dashUuid("069a79f4-44e9-4726-a5be-fca90e38aaf5"))
    }

    @Test
    fun `权限等级跟着界面语言说话`() {
        assertTrue(ServerPlayers.levelLabel(4).startsWith("4"))
        assertTrue(ServerPlayers.levelLabel(9).startsWith("4"))
        assertTrue(ServerPlayers.levelLabel(0).startsWith("1"))
        assertTrue(ServerPlayers.levelLabel(4, UiStringsZhCn).contains("全部权限"))
        assertEquals("4 · Full permissions", ServerPlayers.levelLabel(4, UiStringsEnUs))
    }

    private class FakeHttp(private val answer: (HttpRequest) -> Outcome<HttpResponse>) : Http {
        override suspend fun execute(request: HttpRequest): Outcome<HttpResponse> = answer(request)

        override suspend fun download(request: HttpRequest, maxBytes: Long): Outcome<HttpBinary> =
            error("玩家查询只该走 execute")

        override suspend fun probe(request: HttpRequest, maxBytes: Long): Outcome<ProbeReading> =
            error("玩家查询只该走 execute")

        override suspend fun stream(
            request: HttpRequest,
            onStart: suspend (Int, Map<String, String>) -> Boolean,
            onChunk: suspend (ByteArray, Int) -> Boolean,
        ): Outcome<HttpStreamResult> = error("玩家查询只该走 execute")
    }
}
