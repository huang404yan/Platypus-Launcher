package io.github.huang404yan.platypus.core.engine.runtime

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 安卓 Java 运行时服务这块的单测。
 *
 * 全程不联网：盘的形状用临时目录造，下载那一层换成假实现。
 * 真要下一份 FCL 的 JRE 是整机上的事，单测里不该依赖 GitHub。
 */
class AndroidJavaRuntimeServiceTest {

    private val root: FsPath = Files.createTempDirectory("platypus-android-jre").toFile().toFsPath()

    /** 造一套「看着能用」的 JRE：bin/java、release、lib/server/libjvm.so 三样齐。 */
    private fun makeJre(
        dir: FsPath,
        version: String = "17.0.9",
        arch: String = "aarch64",
        withLibJvm: Boolean = true,
    ): FsPath {
        LocalFiles.makeDirs(dir.child("bin"))
        LocalFiles.writeText(dir.child("bin/java"), "#!/bin/sh\n")
        LocalFiles.makeDirs(dir.child("lib/server"))
        if (withLibJvm) LocalFiles.writeBytes(dir.child("lib/server/libjvm.so"), ByteArray(8))
        LocalFiles.writeText(
            dir.child("release"),
            "IMPLEMENTOR=\"Eclipse Adoptium\"\n" +
                "JAVA_VERSION=\"" + version + "\"\n" +
                "OS_ARCH=\"" + arch + "\"\n" +
                "OS_NAME=\"Linux\"\n",
        )
        return dir
    }

    private val service = AndroidJavaRuntimeService(root, abi = "arm64-v8a")

    // ---------- release 文件 ----------

    @Test
    fun `release 文件里的等号与引号都按格式处理`() {
        val parsed = JavaReleaseFile.parse(
            "JAVA_VERSION=\"17.0.9\"\n" +
                "OS_ARCH=aarch64\n" +
                "# 注释行不算\n" +
                "\n" +
                "IMPLEMENTOR=\"Eclipse Adoptium\"\n",
        )
        assertEquals("17.0.9", parsed["JAVA_VERSION"])
        assertEquals("aarch64", parsed["OS_ARCH"])
        assertEquals("Eclipse Adoptium", parsed["IMPLEMENTOR"])
        assertEquals(3, parsed.size)
    }

    @Test
    fun `release 文件缺失或读不到时返回空表而不是抛异常`() {
        val missing = root.child("no-such-jre")
        assertTrue(JavaReleaseFile.read(missing).isEmpty())
        assertEquals(null, JavaReleaseFile.majorOf(JavaReleaseFile.read(missing)))
    }

    @Test
    fun `主版本从 JAVA_VERSION 里认出来`() {
        assertEquals(17, JavaReleaseFile.majorOf(mapOf("JAVA_VERSION" to "17.0.9")))
        assertEquals(8, JavaReleaseFile.majorOf(mapOf("JAVA_VERSION" to "1.8.0_402")))
        assertEquals(25, JavaReleaseFile.majorOf(mapOf("JAVA_VERSION" to "25.0.5.0.3")))
        assertNull(JavaReleaseFile.majorOf(mapOf("JAVA_VERSION" to "not-a-version")))
        assertNull(JavaReleaseFile.majorOf(emptyMap()))
    }

    // ---------- 盘上认版本 ----------

    @Test
    fun `认出盘上那套 JRE 的版本与架构`() {
        val home = makeJre(root.child("jre17-arm64-v8a"))
        val runtime = assertNotNull(service.runtimeOf(home))
        assertEquals(17, runtime.majorVersion)
        assertEquals(home.text, runtime.path)
        assertEquals("aarch64", runtime.arch)
        assertEquals(64, runtime.bits)
        assertEquals("Eclipse Adoptium", runtime.vendor)
        assertTrue(runtime.managed)
    }

    @Test
    fun `少了 libjvm 的目录不算能用`() {
        val broken = makeJre(root.child("jre21-arm64-v8a"), version = "21.0.1", withLibJvm = false)
        // bin/java 与 release 都在，但虚拟机本体没解出来。
        assertTrue(AndroidJavaInstaller.isInstalled(broken))
        assertFalse(AndroidJavaRuntimeService.canLaunch(broken))
        assertNull(service.runtimeOf(broken))
    }

    @Test
    fun `release 没写版本号时退回目录名`() {
        val home = makeJre(root.child("jre25-arm64-v8a"))
        LocalFiles.writeText(home.child("release"), "OS_ARCH=\"aarch64\"\n")
        val runtime = assertNotNull(service.runtimeOf(home))
        assertEquals(25, runtime.majorVersion)
    }

    @Test
    fun `目录名解析只认 jre 前缀加数字`() {
        assertEquals(17, AndroidJavaRuntimeService.majorFromDirName("jre17-arm64-v8a"))
        assertEquals(8, AndroidJavaRuntimeService.majorFromDirName("jre8-x86"))
        assertNull(AndroidJavaRuntimeService.majorFromDirName("jdk17"))
        assertNull(AndroidJavaRuntimeService.majorFromDirName("jre"))
        assertNull(AndroidJavaRuntimeService.majorFromDirName("17"))
    }

    @Test
    fun `detect 只报能用的那几套并按版本升序`() {
        makeJre(root.child("jre21-arm64-v8a"), version = "21.0.1")
        makeJre(root.child("jre8-arm64-v8a"), version = "1.8.0_402")
        makeJre(root.child("jre17-arm64-v8a"), version = "17.0.9", withLibJvm = false)
        val majors = kotlinx.coroutines.runBlocking { service.detect() }.map { it.majorVersion }
        assertEquals(listOf(8, 21), majors)
    }

    // ---------- component 名字 ----------

    @Test
    fun `component 名字能写也能读回来`() {
        val name = AndroidJavaRuntimeService.componentOf(17, "arm64-v8a")
        assertEquals("android-jre17-arm64-v8a", name)
        assertEquals(17 to "arm64-v8a", AndroidJavaRuntimeService.parseComponent(name))
        assertEquals(21 to null, AndroidJavaRuntimeService.parseComponent("android-jre21"))
        assertNull(AndroidJavaRuntimeService.parseComponent("jre-legacy"))
        assertNull(AndroidJavaRuntimeService.parseComponent("android-jreabc"))
    }

    // ---------- catalog ----------

    @Test
    fun `catalog 列出这个 ABI 能下的四档并标出已装`() {
        makeJre(root.child("jre17-arm64-v8a"))
        val offers = kotlinx.coroutines.runBlocking { service.catalog() }
        assertEquals(listOf(8, 17, 21, 25), offers.map { it.majorVersion })
        val installed = offers.filter { it.installed }
        assertEquals(1, installed.size)
        assertEquals(17, installed.first().majorVersion)
        assertEquals(AndroidJavaRuntimeService.componentOf(17, "arm64-v8a"), installed.first().component)
        assertTrue(offers.first { it.majorVersion == 8 }.installedPath == null)
    }

    @Test
    fun `架构不认识时 catalog 是空表而不报错`() {
        val none = AndroidJavaRuntimeService(root, abi = null)
        assertEquals(emptyList(), kotlinx.coroutines.runBlocking { none.catalog() })
    }

    // ---------- ensure / download ----------

    @Test
    fun `ensure 命中盘上已有时不去下载`() {
        makeJre(root.child("jre17-arm64-v8a"))
        var installs = 0
        val counting = AndroidJavaRuntimeService(
            root,
            abi = "arm64-v8a",
            installer = { _, _, _, _, _ -> installs++; root.child("unused") },
        )
        val done = kotlinx.coroutines.runBlocking { counting.ensure(17) }
        val runtime = (done as? Outcome.Ok)?.value ?: error("应该拿到盘上那一份，实际是 " + done)
        assertEquals(17, runtime.majorVersion)
        assertEquals(0, installs)
    }

    @Test
    fun `ensure 缺那一版时交给下载那一层`() {
        val installed = mutableListOf<Int>()
        val fake = AndroidJavaRuntimeService(
            root,
            abi = "arm64-v8a",
            installer = { target, offer, _, _, onProgress ->
                installed += offer.majorVersion
                onProgress(AndroidJavaProgress("完成", "fake", 1L, 1L))
                makeJre(target.child("jre" + offer.majorVersion + "-" + offer.abi), version = "21.0.1")
            },
        )
        val done = kotlinx.coroutines.runBlocking { fake.ensure(21) }
        val runtime = (done as? Outcome.Ok)?.value ?: error("应该装成功，实际是 " + done)
        assertEquals(listOf(21), installed)
        assertEquals(21, runtime.majorVersion)
    }

    @Test
    fun `没有可用 ABI 时下载返失败而不是抛`() {
        val none = AndroidJavaRuntimeService(root, abi = null)
        val done = kotlinx.coroutines.runBlocking { none.download(17, null) }
        val failed = done as? Outcome.Failed ?: error("应该是失败，实际是 " + done)
        assertTrue(failed.reason.message.contains("架构"), failed.reason.message)
        assertEquals("download", failed.reason.stage)
        assertTrue(!failed.reason.hint.isNullOrBlank(), "失败要给用户一句能照做的提示")
    }

    @Test
    fun `要一个上游没发过的版本时说清能下哪些`() {
        val fake = AndroidJavaRuntimeService(root, abi = "x86", installer = { _, _, _, _, _ -> root.child("unused") })
        // jre25 没有 32 位 x86 的包。
        val done = kotlinx.coroutines.runBlocking { fake.download(25, null) }
        val failed = done as? Outcome.Failed ?: error("应该是失败，实际是 " + done)
        assertTrue(failed.reason.message.contains("25"), failed.reason.message)
        assertTrue(!failed.reason.hint.isNullOrBlank(), "失败要给用户一句能照做的提示")
    }

    @Test
    fun `下载这一层失败时包成可读的话术`() {
        val fake = AndroidJavaRuntimeService(
            root,
            abi = "arm64-v8a",
            installer = { _, _, _, _, _ -> throw java.io.IOException("连不上") },
        )
        val done = kotlinx.coroutines.runBlocking { fake.download(17, null) }
        val failed = done as? Outcome.Failed ?: error("应该是失败，实际是 " + done)
        assertTrue(failed.reason.message.contains("连不上"), failed.reason.message)
        // 原始异常要带在 reason 里，日志与诊断才拿得到堆栈；界面只显示 message。
        assertTrue(failed.reason.cause is java.io.IOException, "cause 应该是那个 IOException")
    }

    @Test
    fun `libjvm 在 lib 根上时相对名就是它自己`() {
        val home = root.child("jre-flat")
        LocalFiles.makeDirs(home.child("lib"))
        LocalFiles.writeBytes(home.child("lib/libjvm.so"), ByteArray(4))
        assertEquals("libjvm.so", AndroidJavaRuntimeService.libJvmRelativePath(home))
        assertTrue(AndroidJavaRuntimeService.hasLibJvm(home))
    }

    @Test
    fun `Linux 构建常见的 lib server 下也认`() {
        val home = root.child("jre-server")
        LocalFiles.makeDirs(home.child("lib/server"))
        LocalFiles.writeBytes(home.child("lib/server/libjvm.so"), ByteArray(4))
        assertEquals("server/libjvm.so", AndroidJavaRuntimeService.libJvmRelativePath(home))
    }

    @Test
    fun `再套一层架构名时也能找出来，且给的是相对 lib 的路径`() {
        val home = root.child("jre-nested")
        LocalFiles.makeDirs(home.child("lib/aarch64/server"))
        LocalFiles.writeBytes(home.child("lib/aarch64/server/libjvm.so"), ByteArray(4))
        assertEquals("aarch64/server/libjvm.so", AndroidJavaRuntimeService.libJvmRelativePath(home))
    }

    @Test
    fun `连 lib 目录都没有时返 null，不猜`() {
        val home = root.child("jre-empty")
        LocalFiles.makeDirs(home)
        assertNull(AndroidJavaRuntimeService.libJvmRelativePath(home))
        assertFalse(AndroidJavaRuntimeService.hasLibJvm(home))
        assertNull(AndroidJavaRuntimeService.libJvmRelativePath(root.child("no-such-jre")))
    }

    @Test
    fun `有 lib 但里面没有 libjvm 时也返 null`() {
        val home = root.child("jre-nolibjvm")
        LocalFiles.makeDirs(home.child("lib/server"))
        LocalFiles.writeBytes(home.child("lib/server/别的.so"), ByteArray(4))
        assertNull(AndroidJavaRuntimeService.libJvmRelativePath(home))
    }
}
