package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.install.JsonServerRepository
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServerMemoryEditTest {

    private fun tempServerDir(): Path = Files.createTempDirectory("platypus-server-memory")

    private fun repo(dir: Path): JsonServerRepository =
        JsonServerRepository(FsPath(dir.resolve("registry.json").toString()))

    private fun entry(dir: Path) = ServerEntry(
        id = "server-test",
        name = "test",
        gameVersion = "1.20.1",
        directory = dir.toString(),
        memoryMb = 2048,
    )

    @Test
    fun `改启动脚本的 Xmx 并同步登记`() = runBlocking<Unit> {
        val dir = tempServerDir()
        val script = dir.resolve("start.bat")
        java.nio.file.Files.writeString(
            script,
            "java -Xms1024M -Xmx2048M -jar server.jar nogui\r\n",
        )
        val repository = repo(dir)
        val saved = repository.save(entry(dir))
        assertTrue(saved is Outcome.Ok)

        val result = changeServerMemory(repository, FsPath(dir.toString()), 4096)

        assertTrue(result is Outcome.Ok)
        assertEquals(4096, (result as Outcome.Ok).value)
        val text = java.nio.file.Files.readString(script)
        assertTrue(text.contains("-Xms2048M -Xmx4096M"))
        val listed = repository.list()
        assertEquals(4096, listed.single().memoryMb)
    }

    @Test
    fun `没有启动脚本时改 user_jvm_args`() = runBlocking<Unit> {
        val dir = tempServerDir()
        val userJvm = dir.resolve("user_jvm_args.txt")
        java.nio.file.Files.writeString(userJvm, "#-Xmx4G\n")
        val repository = repo(dir)
        repository.save(entry(dir))

        val result = changeServerMemory(repository, FsPath(dir.toString()), 8192)

        assertTrue(result is Outcome.Ok)
        val text = java.nio.file.Files.readString(userJvm)
        assertTrue(text.contains("-Xmx8192M"))
        assertEquals(8192, repository.list().single().memoryMb)
    }

    @Test
    fun `目录里没有脚本就失败`() = runBlocking<Unit> {
        val dir = tempServerDir()
        val result = changeServerMemory(repo(dir), FsPath(dir.toString()), 4096)
        assertTrue(result is Outcome.Failed)
        assertEquals(
            UiTexts.of(LauncherLanguage.ZH_CN)[UiText.SERVERCFG_MEMORY_NO_SCRIPT],
            (result as Outcome.Failed).reason.message,
        )
    }

    @Test
    fun `脚本里没有 Xmx 行就失败`() = runBlocking<Unit> {
        val dir = tempServerDir()
        java.nio.file.Files.writeString(
            dir.resolve("start.bat"),
            "java -jar server.jar nogui\r\n",
        )
        val result = changeServerMemory(repo(dir), FsPath(dir.toString()), 4096)
        assertTrue(result is Outcome.Failed)
        assertTrue((result as Outcome.Failed).reason.message.contains("-Xmx"))
    }
}
