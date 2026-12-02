package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerInstallerTest {

    @Test
    fun `eula 文件里写的是同意而不是空文件`() {
        val text = ServerInstaller.eulaText()
        assertTrue(text.contains("eula=true"), "没有 eula=true 服务端照样会退出")
        assertTrue(text.contains("EULA"), "注释里的许可协议地址要留着，用户得知道自己在同意什么")
    }

    @Test
    fun `读到 eula=true 就算已经同意`() {
        assertTrue(ServerInstaller.eulaAgreed(ServerInstaller.eulaText()))
    }

    @Test
    fun `大小写与空格都不影响同意判定`() {
        assertTrue(ServerInstaller.eulaAgreed("EULA = TRUE"))
        assertTrue(ServerInstaller.eulaAgreed("  eula=true  "))
        assertTrue(ServerInstaller.eulaAgreed("level-name=world\neula = True"))
    }

    @Test
    fun `没同意或者只有注释行都算没同意`() {
        assertFalse(ServerInstaller.eulaAgreed("eula=false"))
        assertFalse(ServerInstaller.eulaAgreed("# eula=true"))
        assertFalse(ServerInstaller.eulaAgreed("#By changing the setting below to TRUE you are indicating your agreement to our EULA (https://aka.ms/MinecraftEULA)."))
        assertFalse(ServerInstaller.eulaAgreed(""))
    }

    @Test
    fun `开服脚本会先切到自己所在的目录`() {
        // 服务端把存档写在工作目录：双击 bat 时工作目录不一定是脚本目录
        val bat = ServerInstaller.startScriptText(isWindows = true, memoryMb = 4096)
        assertTrue(bat.contains("cd /d %~dp0"))
        val sh = ServerInstaller.startScriptText(isWindows = false, memoryMb = 4096)
        assertTrue(sh.contains("dirname"))
    }

    @Test
    fun `开服脚本里的内存就是给的那一档`() {
        val bat = ServerInstaller.startScriptText(isWindows = true, memoryMb = 4096)
        assertTrue(bat.contains("-Xmx4096M"), bat)
        assertTrue(bat.contains("-Xms2048M"), "最小堆取一半，别让服务端一上来就吃掉整份内存")
    }

    @Test
    fun `内存给得太小或太大都会被夹到能用的范围`() {
        assertTrue(ServerInstaller.startScriptText(true, memoryMb = 1).contains("-Xmx512M"))
        assertTrue(ServerInstaller.startScriptText(true, memoryMb = 999_999).contains("-Xmx32768M"))
    }

    @Test
    fun `开服脚本一定是 jar 加 nogui`() {
        val bat = ServerInstaller.startScriptText(isWindows = true, memoryMb = 2048)
        assertTrue(bat.contains("server.jar"))
        assertTrue(bat.contains("nogui"), "不加 nogui 会多弹一个图形界面")
    }

    @Test
    fun `代理端的开服脚本不带 nogui`() {
        // Velocity / Waterfall 不是 Minecraft 服务端：多给一个 nogui 会被当成未知选项直接退出
        val bat = ServerInstaller.startScriptText(true, 2048, "velocity.jar", proxy = true)
        assertTrue(bat.contains("velocity.jar"), bat)
        assertFalse(bat.contains("nogui"), "代理端带上 nogui 就起不来：" + bat)
        val sh = ServerInstaller.startScriptText(false, 2048, "waterfall.jar", proxy = true)
        assertFalse(sh.contains("nogui"), sh)
    }

    @Test
    fun `服务端的开服脚本仍然带 nogui`() {
        val bat = ServerInstaller.startScriptText(true, 2048, "paper.jar")
        assertTrue(bat.contains("paper.jar"))
        assertTrue(bat.contains("paper.jar nogui"), "jar 名字换了 nogui 也得跟着在：" + bat)
    }

    @Test
    fun `bat 用 CRLF 行尾而 sh 用 LF`() {
        // Windows 的 cmd 读不了纯 LF 的 bat，会把整行拼错
        val bat = ServerInstaller.startScriptText(isWindows = true, memoryMb = 2048)
        assertTrue(bat.contains("\r\n"))
        assertTrue(bat.endsWith("\r\n"))
        val sh = ServerInstaller.startScriptText(isWindows = false, memoryMb = 2048)
        assertFalse(sh.contains("\r"))
        assertTrue(sh.startsWith("#!/bin/sh"))
    }

    @Test
    fun `结束时会停住窗口而不是一闪而过`() {
        val bat = ServerInstaller.startScriptText(isWindows = true, memoryMb = 2048)
        assertTrue(bat.contains("pause"), "双击开服崩了要能看见报错")
    }

    @Test
    fun `版本号是空的就返失败而不是抛`() = runBlocking<Unit> {
        // 参数错也要走返回值：抛出去的话界面上只能显示一句 e.message，没法给建议。
        val result = ServerInstaller.install(FsPath(tempSubDir()), versionId = "   ")
        val failed = result as? Outcome.Failed ?: error("应该是失败，实际是 $result")
        assertEquals("准备目录", failed.reason.stage)
        assertTrue(failed.reason.message.contains("版本号"), "原因要说清是版本号没填：${failed.reason.message}")
        assertTrue(!failed.reason.hint.isNullOrBlank(), "失败要给用户一句能照做的提示")
    }

    @Test
    fun `目标目录被同名文件占住时返失败而不是抛`() = runBlocking<Unit> {
        // 拿一个真实存在的文件当「目录」传进去，建目录必然失败；这一步之前不会发请求。
        val blocker = Files.createTempFile("platypus-server-blocker", ".tmp")
        try {
            val result = ServerInstaller.install(FsPath(blocker.toAbsolutePath().toString()), versionId = "1.20.1")
            val failed = result as? Outcome.Failed ?: error("应该是失败，实际是 $result")
            assertEquals("准备目录", failed.reason.stage)
            assertTrue(failed.reason.message.contains("建不了目录"), "原因要指出是哪一步失败：${failed.reason.message}")
            assertTrue(!failed.reason.hint.isNullOrBlank(), "失败要给用户一句能照做的提示")
        } finally {
            Files.deleteIfExists(blocker)
        }
    }

    private fun tempSubDir(): String =
        (System.getProperty("java.io.tmpdir") ?: ".").replace('\\', '/').trimEnd('/') +
            "/platypus-server-test-" + System.nanoTime()
}
