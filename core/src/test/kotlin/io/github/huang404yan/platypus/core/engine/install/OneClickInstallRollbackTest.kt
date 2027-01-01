package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 安装失败之后盘上还剩什么。
 *
 * 守的是一句很容易说出口却很难做到的话：「失败就失败，别留下半个版本」。
 * 判据全部是磁盘事实——失败那一刻 versions/ 下有没有多出目录、老实例的文件还在不在——
 * 而不是「代码里有没有写 delete」。
 */
class OneClickInstallRollbackTest {

    private lateinit var root: File
    private lateinit var game: File
    private lateinit var versions: File

    @BeforeTest
    fun setUp() {
        root = createTempDirectory("platypus-rollback-").toFile()
        game = File(root, "game").apply { mkdirs() }
        versions = File(game, "versions").apply { mkdirs() }
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun 本次新建的版本目录会被删掉() {
        val fresh = File(versions, "1.21.4").apply { mkdirs() }
        File(fresh, "1.21.4.json").writeText("{}")
        removeVersionDirsCreatedByInstall(
            gameDir = game.toFsPath(),
            finalVersionDir = fresh.toFsPath(),
            copiedDir = null,
            preexistingVersionIds = emptySet(),
        )
        assertFalse(fresh.exists(), "装到一半新建的目录必须删掉")
    }

    @Test
    fun 不在本次归属里的并发目录不会被连坐删掉() {
        val fresh = File(versions, "1.21.4").apply { mkdirs() }
        File(fresh, "1.21.4.json").writeText("{}")
        val other = File(versions, "26.4.1").apply { mkdirs() }
        File(other, "26.4.1.json").writeText("{}")
        removeVersionDirsCreatedByInstall(
            gameDir = game.toFsPath(),
            finalVersionDir = fresh.toFsPath(),
            copiedDir = null,
            preexistingVersionIds = emptySet(),
        )
        assertFalse(fresh.exists(), "本次任务自己的目录应删掉")
        assertTrue(other.isDirectory, "别的并发任务刚建的目录绝不能被连坐删掉")
        assertTrue(File(other, "26.4.1.json").isFile, "别人目录里的 json 必须还在")
    }

    @Test
    fun 装之前就在的老版本目录不动() {
        val old = File(versions, "1.20.1").apply { mkdirs() }
        val jar = File(old, "1.20.1.jar").apply { writeText("老实例的 jar") }
        val saves = File(old, "saves/world/level.dat").apply {
            parentFile.mkdirs()
            writeText("存档")
        }
        removeVersionDirsCreatedByInstall(
            gameDir = game.toFsPath(),
            finalVersionDir = old.toFsPath(),
            copiedDir = null,
            preexistingVersionIds = setOf("1.20.1"),
        )
        assertTrue(old.isDirectory, "老版本目录被连坐删掉了")
        assertEquals("老实例的 jar", jar.readText())
        assertEquals("存档", saves.readText())
    }

    @Test
    fun 清理时顺带撤掉正在装标记() {
        val fresh = File(versions, "1.21.4").apply { mkdirs() }
        File(fresh, InstallMark.FILE_NAME).writeText("装到一半")
        removeVersionDirsCreatedByInstall(
            gameDir = game.toFsPath(),
            finalVersionDir = fresh.toFsPath(),
            copiedDir = null,
            preexistingVersionIds = emptySet(),
        )
        assertFalse(File(fresh, InstallMark.FILE_NAME).exists(), "目录都删了，标记不该还留着")
    }

    @Test
    fun 不会把整个_versions_目录当成版本目录删掉() {
        val old = File(versions, "1.20.1").apply { mkdirs() }
        // 版本号传空时算出来的目录就是 versions/ 本身。这一层必须挡住：
        // 真去删它，等于一次失败把用户所有实例连同存档一起抹掉。
        removeVersionDirsCreatedByInstall(
            gameDir = game.toFsPath(),
            finalVersionDir = versions.toFsPath(),
            copiedDir = null,
            preexistingVersionIds = setOf("1.20.1"),
        )
        assertTrue(versions.isDirectory, "versions/ 本身不能被当成版本目录删掉")
        assertTrue(old.isDirectory, "versions/ 下的实例也不能被连坐删掉")
    }

    @Test
    fun 装失败后不留目录也不动老实例() {
        val old = File(versions, "1.20.1").apply { mkdirs() }
        File(old, "1.20.1.json").writeText("{}")
        val result = runBlocking {
            OneClickInstaller.install(
                gameDir = game.toFsPath(),
                // 空版本号在建目录之前就被挡下，走不到下载，用例不需要网络。
                versionId = "",
                javaRuntimes = NoJava,
                instances = NoInstances,
            )
        }
        assertIs<Outcome.Failed>(result)
        assertTrue(old.isDirectory, "老版本目录被连坐删掉了")
        assertEquals(
            listOf("1.20.1"),
            versions.listFiles().orEmpty().filter { it.isDirectory }.map { it.name },
            "失败之后 versions/ 下只该剩装之前就有的那些",
        )
    }

    /** 探测永远返回空表：本组的失败都发生在下载之前，用不到 Java。 */
    private object NoJava : JavaRuntimeService {
        override suspend fun detect(): List<JavaRuntime> = emptyList()
        override suspend fun ensure(major: Int, strings: io.github.huang404yan.platypus.core.engine.i18n.UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> =
            Outcome.Failed(io.github.huang404yan.platypus.core.contract.FailureReason("测试", "不该走到这一步"))
    }

    /** 内存里的空实例表：登记的写入在这组用例里没有意义。 */
    private object NoInstances : InstanceRepository {
        override suspend fun list(): List<Instance> = emptyList()
        override suspend fun find(id: String): Instance? = null
        override suspend fun save(instance: Instance) = Unit
        override suspend fun remove(id: String) = Unit
    }
}
