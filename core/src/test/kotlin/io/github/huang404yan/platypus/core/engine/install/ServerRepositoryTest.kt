package io.github.huang404yan.platypus.core.engine.install

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.contract.fs.parent

class ServerRepositoryTest {

    /** 写盘应当成功。失败时把原因原样打出来 —— 只说「应当成功」看不出是权限还是磁盘满。 */
    private fun Outcome<*>.mustOk() {
        assertTrue(this is Outcome.Ok, "写盘应当成功，实际是 " + this)
    }

    private fun failure(done: Outcome<*>): FailureReason {
        assertTrue(done is Outcome.Failed, "应当返失败，实际是 " + done)
        return (done as Outcome.Failed).reason
    }

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-server-repo").toFile().toFsPath()

    private fun entry(
        id: String = "server-a",
        name: String = "mc-server",
        kind: ServerKind = ServerKind.PAPER,
        gameVersion: String = "1.20.1",
        loaderVersion: String? = "196",
        directory: String,
        memoryMb: Int = 2048,
        createdAt: Long = 0L,
    ) = ServerEntry(
        id = id,
        name = name,
        kind = kind,
        gameVersion = gameVersion,
        loaderVersion = loaderVersion,
        directory = directory,
        memoryMb = memoryMb,
        createdAt = createdAt,
    )

    @Test
    fun 存一条能原样读回来() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))
            val dir = root.child("mc-server").text
            repo.save(entry(directory = dir, memoryMb = 4096)).mustOk()

            val all = repo.list()
            assertEquals(1, all.size)
            val saved = all.first()
            assertEquals("server-a", saved.id)
            assertEquals(ServerKind.PAPER, saved.kind)
            assertEquals("1.20.1", saved.gameVersion)
            assertEquals("196", saved.loaderVersion)
            assertEquals(4096, saved.memoryMb)
            assertEquals(dir, saved.directory)
            // 没给创建时间也要补上一个，否则按时间排序会乱
            assertTrue(saved.createdAt > 0)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 同一个目录再存一次不会长出第二条() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))
            val dir = root.child("mc-server").text
            repo.save(entry(id = "server-a", directory = dir, memoryMb = 2048)).mustOk()
            // 重装同一个服务端会拿到新 id，但目录一样 —— 列表里只该有一条
            repo.save(entry(id = "server-b", directory = dir, memoryMb = 8192)).mustOk()

            val all = repo.list()
            assertEquals(1, all.size)
            assertEquals(8192, all.first().memoryMb)
            assertEquals("server-b", all.first().id)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 目录写法不同也认作同一个() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))
            repo.save(entry(id = "a", directory = "D:\\mc-server")).mustOk()
            // 反斜杠换正斜杠、大小写不同、多一层引号，都还是同一个目录
            repo.save(entry(id = "b", directory = "\"d:/MC-Server\"")).mustOk()

            assertEquals(1, repo.list().size)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 内存被夹到合法范围() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))
            repo.save(entry(id = "low", directory = root.child("low").text, memoryMb = 64)).mustOk()
            repo.save(entry(id = "high", directory = root.child("high").text, memoryMb = 1_000_000)).mustOk()

            assertEquals(512, repo.list().first { it.id == "low" }.memoryMb)
            assertEquals(32768, repo.list().first { it.id == "high" }.memoryMb)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 删除只影响指定的那条() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))
            repo.save(entry(id = "a", directory = root.child("a").text)).mustOk()
            repo.save(entry(id = "b", directory = root.child("b").text)).mustOk()

            repo.remove("a").mustOk()
            assertEquals(listOf("b"), repo.list().map { it.id })
            // 删不存在的 id 不抛异常，也不改文件
            repo.remove("nope").mustOk()
            assertEquals(listOf("b"), repo.list().map { it.id })
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 索引文件坏了当没有而不是崩掉() = runBlocking {
        val root = tempDir()
        try {
            val file = JsonServerRepository.defaultIndexFile(root)
            LocalFiles.makeDirs(file.parent ?: root)
            LocalFiles.writeText(file, "{ 这不是 json")
            val repo = JsonServerRepository(file)

            assertTrue(repo.list().isEmpty())
            // 坏文件不该把后续登记也堵死：存一条之后能正常读回
            repo.save(entry(directory = root.child("mc-server").text)).mustOk()
            assertEquals(1, repo.list().size)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 空的id与空目录挡在写盘之前() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))
            // 参数不合法也是「没登记成」，不是异常：说清哪一条不对
            val noId = failure(repo.save(entry(id = "", directory = "D:/x")))
            assertTrue(noId.message.contains("没有 id"), noId.message)
            assertEquals("登记服务端", noId.stage)
            val noDir = failure(repo.save(entry(directory = "  ")))
            assertTrue(noDir.message.contains("没有目录"), noDir.message)
            assertTrue(repo.list().isEmpty())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 写不进盘时如实说而不是假装存上了() = runBlocking {
        val root = tempDir()
        try {
            // 让写盘的第一步（建目录）就失败：platypus 这个名字被一个普通文件占了。
            // 改造前这里返 Unit，界面以为登记好了，下次打开列表里什么都没有。
            LocalFiles.writeText(root.child("platypus"), "挡住")
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))

            val reason = failure(repo.save(entry(directory = root.child("mc-server").text)))
            assertEquals("写文件", reason.stage)
            assertTrue(reason.message.contains("建不出目录"), reason.message)
            assertTrue(!reason.hint.isNullOrBlank(), "写盘失败要告诉用户下一步怎么办")
            assertTrue(repo.list().isEmpty())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun 默认索引跟实例索引放在一起() {
        val root = FsPath("C:/mc")
        assertEquals(
            root.child("platypus/servers.json").text,
            JsonServerRepository.defaultIndexFile(root).text,
        )
    }

    @Test
    fun 标题写成加载器加版本() {
        assertEquals(
            "Paper 1.20.1 196",
            entry(kind = ServerKind.PAPER, directory = "D:/x").titleOf(),
        )
        assertEquals(
            "原版 1.20.1",
            entry(kind = ServerKind.VANILLA, loaderVersion = null, directory = "D:/x").titleOf(),
        )
        assertEquals(
            "Forge 1.20.1 47.4.0",
            entry(kind = ServerKind.FORGE, loaderVersion = "47.4.0", directory = "D:/x").titleOf(),
        )
    }

    @Test
    fun 安装结果能直接变成登记条目() {
        val dir = FsPath("D:/servers/paper-1.20.1")
        val result = ServerInstaller.ServerInstallResult(
            versionId = "1.20.1",
            dir = dir,
            jar = dir.child("server.jar"),
            eulaFile = dir.child("eula.txt"),
            startScript = dir.child("start.bat"),
            downloadedBytes = 43_230_582L,
            javaMajorVersion = 17,
            kind = ServerKind.PAPER,
            loaderVersion = "196",
        )

        val entry = serverEntryOf(result, memoryMb = 4096, javaPath = "C:/jdk17/bin/java.exe")
        assertEquals("1.20.1", entry.gameVersion)
        assertEquals(ServerKind.PAPER, entry.kind)
        assertEquals("196", entry.loaderVersion)
        assertEquals(dir.text, entry.directory)
        assertEquals("paper-1.20.1", entry.name)
        assertEquals(4096, entry.memoryMb)
        assertEquals("C:/jdk17/bin/java.exe", entry.javaPath)
        assertTrue(entry.id.startsWith("server-"))
    }

    @Test
    fun 列表按创建时间排() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonServerRepository(JsonServerRepository.defaultIndexFile(root))
            // 故意先存晚的那个
            repo.save(entry(id = "late", directory = root.child("late").text, createdAt = 2_000L)).mustOk()
            repo.save(entry(id = "early", directory = root.child("early").text, createdAt = 1_000L)).mustOk()

            assertEquals(listOf("early", "late"), repo.list().map { it.id })
        } finally {
            LocalFiles.deleteTree(root)
        }
    }
}
