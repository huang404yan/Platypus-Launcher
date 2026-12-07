package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.install.ServerKind
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import io.github.huang404yan.platypus.core.engine.install.ServerPorts
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerAdoptionTest {

    private fun tempDir(): FsPath =
        Files.createTempDirectory("platypus-adopt-test").toFile().toFsPath()

    private fun server(root: FsPath): FsPath {
        val dir = root.child("srv")
        LocalFiles.makeDirs(dir)
        return dir
    }

    @Test
    fun paperIsRecognizedFromTheJarName() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("paper-1.20.1-196.jar"), "jar")
            LocalFiles.writeText(dir.child("start.bat"), "java -Xmx4G -jar paper-1.20.1-196.jar nogui")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(ServerKind.PAPER, found.kind)
            assertEquals("1.20.1", found.gameVersion)
            assertTrue(found.evidence.contains("paper"), found.evidence)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun mohistWinsOverPaperBecauseItsNameContainsBoth() {
        val base = tempDir()
        try {
            val dir = server(base)
            // Mohist 的 jar 名里带 paper 字样；先认 Paper 会把它认错。
            LocalFiles.writeText(dir.child("mohist-1.20.1-100-server.jar"), "jar")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(ServerKind.MOHIST, found.kind)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun forgeIsRecognizedFromTheLibrariesDir() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.makeDirs(dir.child("libraries/net/minecraftforge/forge/1.20.1-47.2.0"))
            LocalFiles.writeText(dir.child("run.bat"), "java @user_jvm_args.txt")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(ServerKind.FORGE, found.kind)
            assertTrue(found.evidence.contains("minecraftforge"), found.evidence)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun neoforgeWinsOverForge() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.makeDirs(dir.child("libraries/net/neoforged/neoforge"))
            LocalFiles.writeText(dir.child("run.bat"), "java @user_jvm_args.txt")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(ServerKind.NEOFORGE, found.kind)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun vanillaIsRecognizedFromServerJar() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("server.jar"), "jar")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(ServerKind.VANILLA, found.kind)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun versionPrefersTheLogOverTheFileName() {
        val base = tempDir()
        try {
            val dir = server(base)
            // jar 名里的版本故意写错，日志里写真的 —— 日志更可信。
            LocalFiles.writeText(dir.child("paper-1.19.4-500.jar"), "jar")
            LocalFiles.makeDirs(dir.child("logs"))
            LocalFiles.writeText(
                dir.child("logs/latest.log"),
                "[12:00:00] [Server thread/INFO]: Starting minecraft server version 1.20.1\n",
            )
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals("1.20.1", found.gameVersion)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun memoryIsReadFromTheScript() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("server.jar"), "jar")
            LocalFiles.writeText(dir.child("start.bat"), "java -Xmx6G -jar server.jar nogui")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(6 * 1024, found.memoryMb)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun portComesFromProperties() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("server.jar"), "jar")
            LocalFiles.writeText(dir.child("server.properties"), "server-port=25599\n")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(25599, found.port)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun missingPortFallsBackToTheDefault() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("server.jar"), "jar")
            val found = (ServerAdoption.detect(dir) as Outcome.Ok).value
            assertEquals(ServerPorts.DEFAULT_PORT, found.port)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun emptyDirIsRefused() {
        val base = tempDir()
        try {
            val dir = server(base)
            val failed = ServerAdoption.detect(dir) as Outcome.Failed
            assertEquals(ServerAdoption.STAGE_DETECT, failed.reason.stage)
            assertTrue(failed.reason.message.contains("也没有任何 jar"), failed.reason.message)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun missingDirIsRefused() {
        val base = tempDir()
        try {
            val failed = ServerAdoption.detect(base.child("nope")) as Outcome.Failed
            assertEquals(ServerAdoption.STAGE_DETECT, failed.reason.stage)
            assertTrue(failed.reason.message.contains("不是目录"), failed.reason.message)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun adoptBacksUpTheScriptAndLeavesTheOriginal() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("server.jar"), "jar")
            val script = dir.child("start.bat")
            LocalFiles.writeText(script, "java -Xmx2G -jar server.jar nogui")
            val done = (ServerAdoption.adopt(dir, entryId = "s1") as Outcome.Ok).value
            assertTrue(done.backedUp)
            assertEquals("start.bat.before-platypus", done.backup?.name)
            // 原件一个字都没动。
            assertEquals(
                "java -Xmx2G -jar server.jar nogui",
                (LocalFiles.readText(script) as Outcome.Ok).value,
            )
            assertTrue((LocalFiles.readText(done.backup!!) as Outcome.Ok).value.contains("-Xmx2G"))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun adoptingTwiceDoesNotOverwriteTheFirstBackup() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("server.jar"), "jar")
            val script = dir.child("start.bat")
            LocalFiles.writeText(script, "原样一")
            (ServerAdoption.adopt(dir, entryId = "s1") as Outcome.Ok)
            // 用户改过脚本，再接管一次。
            LocalFiles.writeText(script, "改过的")
            val second = (ServerAdoption.adopt(dir, entryId = "s1") as Outcome.Ok).value
            assertFalse(second.backedUp)
            // 备份里还是第一次那份，不能被第二次覆盖。
            assertEquals("原样一", (LocalFiles.readText(second.backup!!) as Outcome.Ok).value)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun adoptWithoutScriptSkipsBackup() {
        val base = tempDir()
        try {
            val dir = server(base)
            LocalFiles.writeText(dir.child("server.jar"), "jar")
            val done = (ServerAdoption.adopt(dir, entryId = "s1") as Outcome.Ok).value
            assertNull(done.backup)
            assertFalse(done.backedUp)
            assertEquals("srv", done.name)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun backupNameKeepsTheOriginalExtension() {
        assertEquals("start.bat.before-platypus", ServerAdoption.backupNameOf("start.bat"))
        assertEquals("run.sh.before-platypus", ServerAdoption.backupNameOf("run.sh"))
    }

    @Test
    fun titleReadsLikeARow() {
        val d = ServerAdoption.Detected(
            dir = FsPath("C:/x"),
            kind = ServerKind.PAPER,
            gameVersion = "1.20.1",
            loaderVersion = "196",
        )
        assertEquals("Paper 1.20.1 196", d.titleOf())
        assertEquals("Paper 1.20.1 196", d.titleOf(UiTexts.of(LauncherLanguage.EN_US)))
    }
}
