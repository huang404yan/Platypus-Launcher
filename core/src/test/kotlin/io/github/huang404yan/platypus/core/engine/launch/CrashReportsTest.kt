package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 崩溃报告读取与模组类归因：都只读盘/读字符串，不起进程、不联网。 */
class CrashReportsTest {

    private fun tempDir(name: String): FsPath = Files.createTempDirectory(name).toFile().toFsPath()

    private fun write(file: FsPath, text: String) {
        LocalFiles.makeDirs(file.parent ?: file)
        LocalFiles.writeText(file, text)
    }

    @Test
    fun `没有 crash-reports 目录时返回 null`() {
        val dir = tempDir("platypus-nocrash")
        assertNull(CrashReports.latest(dir))
        assertNull(CrashReports.read(dir))
    }

    @Test
    fun `取最新的一份并按修改时间而不是文件名`() {
        val dir = tempDir("platypus-crashpick")
        val reports = dir.child("crash-reports")
        // 名字故意反着来：按文件名排会选中旧的，按 mtime 排才选新的。
        val older = reports.child("crash-2026-11-09_23.59.59-client.txt")
        val newer = reports.child("crash-2026-11-08_00.00.01-client.txt")
        write(older, "Description: old\n")
        write(newer, "Description: new\n")
        LocalFiles.setLastModified(newer, 2_000_000_000_000L)
        LocalFiles.setLastModified(older, 1_000_000_000_000L)
        // 非 .txt 混进去，不该被选中。
        write(reports.child("notes.md"), "Description: nope\n")

        assertEquals(newer.name, CrashReports.latest(dir)?.name)
        assertEquals("new", CrashReports.read(dir)?.description)
    }

    @Test
    fun `能挑出 Description 与第一个异常`() {
        val dir = tempDir("platypus-crashparse")
        // 内容是 1.20.1 真实崩溃报告的前半截形状。
        write(
            dir.child("crash-reports/crash-2026-11-10_12.00.00-client.txt"),
            """
            ---- Minecraft Crash Report ----
            // I bet Cylons wouldn't have this problem.

            Time: 2026-11-10 12:00:00
            Description: Rendering screen

            java.lang.NullPointerException: Cannot invoke "net.minecraft.client.gui.screens.Screen.render(...)"
            	at net.minecraft.client.Minecraft.render(Minecraft.java:1000)
            	at net.minecraft.client.main.Main.main(Main.java:200)

            A detailed walkthrough of the error, its code path and all known details is as follows:
            """.trimIndent(),
        )
        val report = assertNotNull(CrashReports.read(dir))
        assertEquals("Rendering screen", report.description)
        assertTrue(report.exception.startsWith("java.lang.NullPointerException"))
        assertTrue(report.bytes > 0)
        assertEquals("crash-2026-11-10_12.00.00-client.txt", report.fileName)
    }

    @Test
    fun `没有 Description 行时不编造内容`() {
        assertEquals("", CrashReports.pickDescription("just any text\n"))
        assertEquals("", CrashReports.pickException("just any text\n\tat foo(Bar.java:1)"))
        // Caused by 也算第一个异常：有些报告外层只有一句 FormattedException，信息全在 Caused by。
        assertTrue(
            CrashReports.pickException("Caused by: java.lang.IllegalStateException: boom").startsWith("Caused by: java.lang.IllegalStateException"),
        )
    }

    // ── 归因：模组冲突 / 模组损坏 ───────────────────────────────────────

    @Test
    fun `认得出 Fabric 的不兼容模组与缺前置`() {
        // 原文来自真机实测（用户贴的 AppleSkin 缺 fabric-api 那份日志）。
        val lines = listOf(
            "[12:00:00] [main/INFO]: Loading Minecraft 1.20.1 with Fabric Loader 0.20.1",
            "[12:00:01] [main/ERROR]: Incompatible mods found!",
            "net.fabricmc.loader.impl.FormattedException: Some of your mods are incompatible with the game or each other!",
            "\t- Mod 'AppleSkin' (appleskin) 2.5.2+mc1.20.1 requires any version of fabric-api, which is missing!",
        )
        val diagnosis = assertNotNull(LaunchDiagnosis.diagnose(lines, exitCode = 1))
        assertTrue(diagnosis.contains("模组冲突或缺依赖"), diagnosis)
    }

    @Test
    fun `认得出 NeoForge 的依赖缺失文案`() {
        val lines = listOf(
            "[12:00:00] [main/ERROR]: Missing or unsupported mandatory dependencies:",
            "\tMod ID: 'create', Requested by: 'jei', Expected range: '[1.0,)', Actual version: '[MISSING]'",
        )
        val diagnosis = assertNotNull(LaunchDiagnosis.diagnose(lines, exitCode = 1))
        assertTrue(diagnosis.contains("模组冲突或缺依赖"), diagnosis)
    }

    @Test
    fun `模组 jar 损坏要能指出来`() {
        val lines = listOf(
            "[12:00:00] [main/ERROR]: Failed to load mod file mods/broken.jar",
            "java.util.zip.ZipException: zip END header not found",
            "\tat java.base/java.util.zip.ZipFile\$Source.findEND(ZipFile.java:1470)",
        )
        val diagnosis = assertNotNull(LaunchDiagnosis.diagnose(lines, exitCode = 1))
        assertTrue(diagnosis.contains("模组文件损坏"), diagnosis)
    }

    @Test
    fun `资源包 zip 坏了不该归成模组损坏`() {
        // 同一个 ZipException 也可能来自资源包：没有 mods 字样时不能乱扣帽子。
        val lines = listOf(
            "java.util.zip.ZipException: zip END header not found",
            "\tat net.minecraft.server.packs.FilePackResources.<init>(FilePackResources.java:40)",
        )
        val diagnosis = LaunchDiagnosis.diagnose(lines, exitCode = 1).orEmpty()
        assertTrue(!diagnosis.contains("模组文件损坏"), diagnosis)
        assertTrue(diagnosis.contains("退出码 1"), diagnosis)
    }

    @Test
    fun `模组冲突规则优先于后面的连带异常`() {
        // 真实日志里缺前置之后会跟一串 NoClassDefFoundError / NoSuchMethodError，
        // 这些是连带噪声，不能被当成「加载器库不完整」。
        val lines = listOf(
            "[12:00:01] [main/ERROR]: Incompatible mods found!",
            "\t- Mod 'AppleSkin' (appleskin) 2.5.2+mc1.20.1 requires any version of fabric-api, which is missing!",
            "java.lang.NoClassDefFoundError: cpw/mods/modlauncher/Launcher",
            "GradleWorkerMain",
        )
        val diagnosis = assertNotNull(LaunchDiagnosis.diagnose(lines, exitCode = 1))
        assertTrue(diagnosis.contains("模组冲突或缺依赖"), diagnosis)
    }

    @Test
    fun `进过主菜单的模组报错仍是噪声`() {
        val lines = listOf(
            "[12:00:00] [Render thread/INFO]: Setting user: Dev",
            "[12:00:10] [Render thread/WARN]: Incompatible mods found",
        )
        // 模组规则不设 skipWhenReachedMenu：进了主菜单再崩，模组冲突依然是有效归因，
        // 只有「离线 401」那种必然噪声才该被压掉。
        val diagnosis = LaunchDiagnosis.diagnose(lines, exitCode = 1).orEmpty()
        assertTrue(diagnosis.contains("模组冲突或缺依赖"), diagnosis)
    }

    // ── 结论层：报告本身要能说出一句「所以该怎么办」 ──────────────────

    @Test
    fun `读报告时顺手给出下一步建议`() {
        val dir = tempDir("platypus-crashadvice")
        write(
            dir.child("crash-reports/crash-2026-11-11_09.00.00-client.txt"),
            """
            ---- Minecraft Crash Report ----
            Time: 2026-11-11 09:00:00
            Description: Rendering overlay

            java.lang.NullPointerException: Cannot invoke "String.length()" because "name" is null
            	at net.minecraft.client.gui.components.DebugScreenOverlay.render(DebugScreenOverlay.java:100)
            """.trimIndent(),
        )
        val report = assertNotNull(CrashReports.read(dir))
        // 界面要显示的就是这一句：玩家不必自己把「Rendering overlay」翻译成动作。
        assertTrue(report.advice.isNotEmpty())
        assertTrue(report.advice.contains("光影"), report.advice)
    }

    @Test
    fun `报告里没有线索也要给兜底而不是空白`() {
        val dir = tempDir("platypus-crashadvice-fallback")
        write(
            dir.child("crash-reports/crash-2026-11-11_10.00.00-client.txt"),
            """
            ---- Minecraft Crash Report ----
            Time: 2026-11-11 10:00:00
            Description: Unexpected error

            java.lang.Throwable: something odd
            """.trimIndent(),
        )
        val report = assertNotNull(CrashReports.read(dir))
        assertEquals(CrashAdvice.fallback(), report.advice)
    }

    @Test
    fun `异常类名比 Description 具体时优先按异常归因`() {
        // 真实现场：Description 只写了一句笼统的 Unexpected error，
        // 真正的原因在异常类名里 —— 这时不该被笼统的 Description 抢先。
        val text = """
            Description: Unexpected error
            java.lang.OutOfMemoryError: Java heap space
        """.trimIndent()
        val advice = CrashAdvice.advise(text, "Unexpected error")
        assertTrue(advice.contains("内存"), advice)
    }

    @Test
    fun `越长的 Description 前缀越先比`() {
        // `Ticking block entity` 与 `Ticking memory connection` 都以 Ticking 开头，
        // 顺序错了两条会互相抢，测一下各自拿到的是自己那条。
        val blockEntity = CrashAdvice.advise("", "Ticking block entity")
        val memory = CrashAdvice.advise("", "Ticking memory connection")
        assertTrue(blockEntity.contains("方块实体"), blockEntity)
        assertTrue(memory.contains("网络包"), memory)
    }
}
