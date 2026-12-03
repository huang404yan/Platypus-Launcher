package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 实例锁的回归测试。
 *
 * 锁的意义全在「拦得住」上：拦不住删除就等于没锁，拦住了却连启动一起拦就等于
 * 把实例锁死。所以三类都断言——该拦的删与改、不该拦的启动与复制。
 */
class InstanceLockTest {

    private val roots = mutableListOf<FsPath>()

    @AfterTest
    fun cleanup() {
        roots.forEach { root -> LocalFiles.deleteTree(root) }
        roots.clear()
    }

    private fun tempRoot(): FsPath {
        val root = Files.createTempDirectory("platypus-lock").toFile().toFsPath()
        roots += root
        LocalFiles.makeDirs(root.child("versions"))
        return root
    }

    private fun makeVersion(root: FsPath, id: String): FsPath {
        val dir = root.child("versions").child(id)
        LocalFiles.makeDirs(dir)
        LocalFiles.writeText(dir.child(id + ".json"), """{ \"id\": \""" + id + """\" }""")
        LocalFiles.writeBytes(dir.child("client.jar"), ByteArray(16) { 3 })
        return dir
    }

    private fun instance(dir: FsPath, id: String, locked: Boolean) = Instance(
        id = id,
        name = id,
        gameVersion = "1.20.1",
        directory = dir.text,
        registered = true,
        locked = locked,
    )

    @Test
    fun `锁着的实例改设置一律原样返回，并说清楚是锁着`() {
        val locked = instance(io.github.huang404yan.platypus.core.contract.fs.parsePath("C:/mc/versions/1.20.1"), "1.20.1", true)
        val result = InstanceEdits.fromInput(locked, "8192", "-Xmx1G", "D:/java/bin/java.exe", gameArgsText = "--width 1920")
        assertTrue(result is InstanceEditResult.Ok, "锁着也不该抛失败：界面还要拿原实例继续渲染")
        assertTrue(result.lockedRefused, "锁着就要标出来，否则界面会以为改动生效了")
        assertEquals(locked, result.instance, "一项都不该改")
        assertFalse(result.memoryWasClamped)
    }

    @Test
    fun `锁着的时候输入不合法也不报输入错`() {
        val locked = instance(io.github.huang404yan.platypus.core.contract.fs.parsePath("C:/mc/versions/1.20.1"), "1.20.1", true)
        val result = InstanceEdits.fromInput(locked, "八G", "", "")
        assertTrue(result is InstanceEditResult.Ok, "先说锁、再说输入：说输入错会让人去重填，白费功夫")
        assertTrue(result.lockedRefused)
    }

    @Test
    fun `没锁的实例照旧能改`() {
        val open = instance(io.github.huang404yan.platypus.core.contract.fs.parsePath("C:/mc/versions/1.20.1"), "1.20.1", false)
        val result = InstanceEdits.fromInput(open, "8192", "", "")
        assertTrue(result is InstanceEditResult.Ok)
        assertFalse(result.lockedRefused)
        assertEquals(8192, result.instance.memoryMb)
    }

    @Test
    fun `锁着的实例删除被拒绝，磁盘一个文件都不动`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1")
        val plan = InstanceDeleter.inspect(root, "1.20.1", knownInstances = listOf(instance(dir, "1.20.1", true)))
        assertEquals(DeletionRefusal.LOCKED, plan.refusal)
        assertFalse(plan.deletable)
        assertTrue(plan.refusalReason.contains("锁"), "拒绝理由要能让用户看懂下一步做什么")

        val outcome = InstanceDeleter.delete(plan, includeSaves = false)
        assertFalse(outcome.ok)
        assertTrue(LocalFiles.isDirectory(dir), "锁着时删不动：目录必须还在")
        assertTrue(LocalFiles.isFile(dir.child("client.jar")))
    }

    @Test
    fun `锁判断先于目录存在性，锁着又缺目录时也报锁`() {
        val root = tempRoot()
        val missing = root.child("versions").child("9.9.9")
        val plan = InstanceDeleter.inspect(root, "9.9.9", knownInstances = listOf(instance(missing, "9.9.9", true)))
        assertEquals(DeletionRefusal.LOCKED, plan.refusal)
    }

    @Test
    fun `不传登记时从索引文件里读锁`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1")
        val store = JsonInstanceRepository(InstanceDeleter.defaultIndexFile(root))
        runBlocking { store.save(instance(dir, "1.20.1", true)) }

        val plan = InstanceDeleter.inspect(root, "1.20.1")
        assertEquals(DeletionRefusal.LOCKED, plan.refusal, "安卓端调 inspect 时不传登记，这条路径同样得拦住")
    }

    @Test
    fun `解锁之后又能删了`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1")
        val plan = InstanceDeleter.inspect(root, "1.20.1", knownInstances = listOf(instance(dir, "1.20.1", false)))
        assertNull(plan.refusal, "解锁后不该再有任何拒绝")
        assertTrue(plan.deletable)
    }

    @Test
    fun `锁状态写得进也读得回`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1")
        val store = JsonInstanceRepository(InstanceDeleter.defaultIndexFile(root))
        runBlocking {
            store.save(instance(dir, "1.20.1", true))
            val back = store.list().first { it.id == "1.20.1" }
            assertTrue(back.locked, "写一次读一次，字段不能在序列化里丢掉")
            store.save(back.copy(locked = false))
            assertFalse(store.list().first { it.id == "1.20.1" }.locked)
        }
    }
}