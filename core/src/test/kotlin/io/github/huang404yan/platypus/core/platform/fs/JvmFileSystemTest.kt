package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.PathKind
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class JvmFileSystemTest {

    private val fs = JvmFileSystem()

    // GitHub 的 Windows runner 上 %TEMP% 是 8.3 短名（…\RUNNER~1\…），fs.resolve 的 canonicalFile 会展开成长名；
    // 临时目录先规范掉，期望值才不会拿短名去跟长名比（CI 上 `resolve 把点点折掉` 就栽在这）。
    private fun tempDir(): File = Files.createTempDirectory("platypus-fs-test").toFile().canonicalFile

    private fun path(file: File): FsPath = FsPath(file.absolutePath.replace('\\', '/'))

    private fun <T> ok(outcome: Outcome<T>): T = when (outcome) {
        is Outcome.Ok -> outcome.value
        is Outcome.Failed -> throw AssertionError(outcome.reason.stage + "：" + outcome.reason.message)
        Outcome.Cancelled -> throw AssertionError("被取消了")
    }

    private fun <T> failed(outcome: Outcome<T>): String = when (outcome) {
        is Outcome.Ok -> throw AssertionError("本来该失败，却成功了")
        is Outcome.Failed -> outcome.reason.message
        Outcome.Cancelled -> throw AssertionError("被取消了，不是失败")
    }

    @Test
    fun `stat 一次说清是文件还是目录还是不在`() = runBlocking<Unit> {
        val dir = tempDir()
        val file = File(dir, "a.txt")
        file.writeText("hello")

        val dirStat = ok(fs.stat(path(dir)))
        assertEquals(PathKind.DIRECTORY, dirStat.kind)
        assertTrue(dirStat.isDirectory)
        assertTrue(dirStat.exists)

        val fileStat = ok(fs.stat(path(file)))
        assertEquals(PathKind.FILE, fileStat.kind)
        assertEquals(5L, fileStat.bytes)
        assertTrue(fileStat.isFile)

        val gone = ok(fs.stat(path(File(dir, "nope.txt"))))
        assertEquals(PathKind.MISSING, gone.kind)
        assertFalse(gone.exists, "不存在不是失败，是一个正常答案")
    }

    @Test
    fun `list 只给一层且不存在就是空表`() = runBlocking<Unit> {
        val dir = tempDir()
        File(dir, "a.txt").writeText("1")
        File(dir, "sub").mkdirs()
        File(File(dir, "sub"), "deep.txt").writeText("2")

        val entries = ok(fs.list(path(dir)))
        assertEquals(setOf("a.txt", "sub"), entries.map { it.name }.toSet(), "不递归，只看一层")
        assertEquals(PathKind.FILE, entries.first { it.name == "a.txt" }.kind)
        assertEquals(1L, entries.first { it.name == "a.txt" }.bytes)

        assertTrue(ok(fs.list(path(File(dir, "none")))).isEmpty(), "目录不在就是空表，不是失败")
    }

    @Test
    fun `list 一并给出大小与修改时间`() = runBlocking<Unit> {
        // 列完目录最常见的两件事就是按大小排、按时间排（存档、崩溃报告都是后者）。
        // 分开就得每项再 stat 一次，中间被删就自相矛盾。
        val dir = tempDir()
        val file = File(dir, "a.txt")
        file.writeText("123")
        val stamp = 1_700_000_000_000L
        file.setLastModified(stamp)

        val entry = ok(fs.list(path(dir))).first { it.name == "a.txt" }
        assertEquals(3L, entry.bytes)
        assertEquals(stamp, entry.lastModified, "秒级截断的平台这里会差，Windows 不会")
    }

    @Test
    fun `不存在的项修改时间是零`() = runBlocking<Unit> {
        val dir = tempDir()
        val stat = ok(fs.stat(path(File(dir, "nope.txt"))))
        assertEquals(0L, stat.lastModified)
    }

    @Test
    fun `读写文本能来回`() = runBlocking<Unit> {
        val dir = tempDir()
        val file = File(dir, "sub/dir/a.txt")
        ok(fs.writeText(path(file), "中文也要对"))
        assertTrue(file.isFile)
        assertEquals("中文也要对", ok(fs.readText(path(file))))
    }

    @Test
    fun `读不存在的文件说清是哪个文件`() = runBlocking<Unit> {
        val dir = tempDir()
        val message = failed(fs.readText(path(File(dir, "nope.txt"))))
        assertTrue(message.contains("找不到"), message)
    }

    @Test
    fun `原子写在目标已存在时也要成功`() = runBlocking<Unit> {
        // 这条是本轮最要紧的一条：整个旧实现就坏在 `File.renameTo` 目标存在时返回 false，
        // 于是第二次起全都退化成直接覆盖。这里连写三次，每次都要成功且内容都对。
        val dir = tempDir()
        val file = File(dir, "settings.json")
        ok(fs.writeAtomically(path(file), "first".toByteArray()))
        ok(fs.writeAtomically(path(file), "second".toByteArray()))
        ok(fs.writeAtomically(path(file), "third".toByteArray()))
        assertEquals("third", file.readText())
    }

    @Test
    fun `原子写完不留临时文件`() = runBlocking<Unit> {
        val dir = tempDir()
        val file = File(dir, "a.txt")
        ok(fs.writeAtomically(path(file), "x".toByteArray()))
        assertEquals(
            listOf("a.txt"),
            dir.listFiles()!!.map { it.name }.sorted(),
            "写完不能留下 .part",
        )
    }

    @Test
    fun `要留旧版本时多一份 bak`() = runBlocking<Unit> {
        val dir = tempDir()
        val file = File(dir, "a.txt")
        ok(fs.writeAtomically(path(file), "old".toByteArray()))
        ok(fs.writeAtomically(path(file), "new".toByteArray(), keepPrevious = true))
        assertEquals("new", file.readText())
        assertEquals("old", File(dir, "a.txt.bak").readText(), "bak 里是上一版")
    }

    @Test
    fun `建目录幂等`() = runBlocking<Unit> {
        val dir = tempDir()
        val deep = File(dir, "a/b/c")
        ok(fs.makeDirs(path(deep)))
        assertTrue(deep.isDirectory)
        ok(fs.makeDirs(path(deep)))
        assertTrue(deep.isDirectory, "已经存在算成功")
    }

    @Test
    fun `删文件与删空目录都行，删有东西的目录要说清楚`() = runBlocking<Unit> {
        val dir = tempDir()
        val file = File(dir, "a.txt").also { it.writeText("x") }
        ok(fs.delete(path(file)))
        assertFalse(file.exists())

        val empty = File(dir, "empty").also { it.mkdirs() }
        ok(fs.delete(path(empty)))
        assertFalse(empty.exists())

        val full = File(dir, "full").also { it.mkdirs() }
        File(full, "x.txt").writeText("1")
        val message = failed(fs.delete(path(full)))
        assertTrue(message.contains("还有东西"), message)
        assertTrue(full.isDirectory, "报错了就别动它")

        ok(fs.delete(path(File(dir, "nope.txt"))))
        assertFalse(File(dir, "nope.txt").exists(), "删不存在的东西算成功，幂等")
    }

    @Test
    fun `搬移的覆盖要显式要`() = runBlocking<Unit> {
        val dir = tempDir()
        val from = File(dir, "from.txt").also { it.writeText("new") }
        val to = File(dir, "to.txt").also { it.writeText("old") }

        failed(fs.move(path(from), path(to)))
        assertEquals("old", to.readText(), "没说要覆盖就不能动目标")
        assertTrue(from.isFile, "失败了来源不能消失")

        ok(fs.move(path(from), path(to), replace = true))
        assertEquals("new", to.readText())
        assertFalse(from.exists())
    }

    @Test
    fun `复制给出字节数与进度`() = runBlocking<Unit> {
        val dir = tempDir()
        val source = File(dir, "a.bin").also { it.writeBytes(ByteArray(200_000) { (it % 251).toByte() }) }
        val target = File(dir, "sub/b.bin")
        val seen = mutableListOf<Long>()
        val copied = ok(fs.copy(path(source), path(target)) { done, _ -> seen += done })

        assertEquals(200_000L, copied)
        assertEquals(source.readBytes().toList(), target.readBytes().toList())
        assertTrue(seen.isNotEmpty(), "大文件要报进度")
        assertEquals(200_000L, seen.last())
    }

    @Test
    fun `算摘要对得上已知值`() = runBlocking<Unit> {
        val dir = tempDir()
        val file = File(dir, "a.txt").also { it.writeText("abc") }
        assertEquals(
            "a9993e364706816aba3e25717850c26c9cd0d89d",
            ok(fs.digest(path(file))),
            "SHA-1 的 abc 是固定值",
        )
    }

    @Test
    fun `resolve 把点点折掉`() = runBlocking<Unit> {
        val dir = tempDir()
        val sub = File(dir, "a").also { it.mkdirs() }
        val weird = File(sub, "../a/b.txt")
        val resolved = ok(fs.resolve(path(weird)))
        assertEquals(path(File(sub, "b.txt")).text, resolved.text)
    }

    @Test
    fun `isInside 解析之后才比，绕过就走不出去`() = runBlocking<Unit> {
        val root = tempDir()
        val outside = tempDir()
        assertTrue(ok(fs.isInside(path(File(root, "a/b.txt")), path(root))))
        assertTrue(ok(fs.isInside(path(root), path(root))), "相等算在里面")
        assertFalse(ok(fs.isInside(path(outside), path(root))))
        // ../ 想跑出去：纯字符串会看出「root/../outside」不在 root 里，但关键是解析完
        // 也不能把自己算成在里面 —— 这一条防止「zip 条目写着 ../ 就写到外面去」。
        assertFalse(ok(fs.isInside(path(File(root, "../" + outside.name + "/x.txt")), path(root))))
    }

    @Test
    fun `前缀相同的兄弟目录不算在里面`() = runBlocking<Unit> {
        val dir = tempDir()
        val game = File(dir, "game").also { it.mkdirs() }
        val game2 = File(dir, "game2").also { it.mkdirs() }
        assertFalse(ok(fs.isInside(path(File(game2, "a.txt")), path(game))))
        assertNotEquals(path(game).text, path(game2).text)
    }
}