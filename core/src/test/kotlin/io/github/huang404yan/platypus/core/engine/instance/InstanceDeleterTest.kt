package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.PathCompare
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 实例删除的回归测试。
 *
 * 这里每一条都是「删错了就找不回来」的分支：越界删除、共用目录、存档丢失、
 * 删到一半失败后目录再也回不去。所以断言写得很细，不只断言「返回 false」。
 */
class InstanceDeleterTest {

    private val roots = mutableListOf<FsPath>()

    @AfterTest
    fun cleanup() {
        roots.forEach { root ->
            // 测试里会故意造只读文件，先放开再删，否则临时目录会留在磁盘上。
            runCatching { LocalFiles.walkFiles(root).forEach { File(it.text).setWritable(true) } }
            LocalFiles.deleteTree(root)
        }
        roots.clear()
    }

    private fun tempRoot(): FsPath {
        val root = Files.createTempDirectory("platypus-delete").toFile().toFsPath()
        roots += root
        LocalFiles.makeDirs(root.child("versions"))
        return root
    }

    /** 造一个版本目录：<root>/versions/<id>/ 下放 client.jar、可选 saves/ 与 mods/。 */
    private fun makeVersion(
        root: FsPath,
        id: String,
        jarBytes: Int = 32,
        saves: List<String> = emptyList(),
        mods: Boolean = false,
    ): FsPath {
        val dir = root.child("versions").child(id)
        LocalFiles.makeDirs(dir)
        LocalFiles.writeText(dir.child(id + ".json"), """{ "id": "$id" }""")
        LocalFiles.writeBytes(dir.child("client.jar"), ByteArray(jarBytes) { 7 })
        if (mods) {
            LocalFiles.makeDirs(dir.child("mods"))
            LocalFiles.writeBytes(dir.child("mods").child("a.jar"), ByteArray(10) { 1 })
        }
        saves.forEach { name ->
            val world = dir.child("saves").child(name)
            LocalFiles.makeDirs(world)
            LocalFiles.writeBytes(world.child("level.dat"), ByteArray(16) { 2 })
        }
        return dir
    }

    @Test
    fun `inspect 统计出文件数与字节数，delete 后目录真的没了`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1", jarBytes = 32, mods = true)

        val plan = InstanceDeleter.inspect(root, "1.20.1")

        assertTrue(plan.deletable, plan.refusalReason)
        assertEquals(PathCompare.resolve(dir), PathCompare.resolve(plan.versionDir))
        // 1.20.1.json + client.jar（32）+ mods/a.jar（10），json 长度按实际文件算
        val expectedBytes = LocalFiles.sizeOrZero(dir.child("1.20.1.json")) + 32L + 10L
        assertEquals(3, plan.fileCount)
        assertEquals(expectedBytes, plan.totalBytes)
        assertEquals(32L, LocalFiles.sizeOrZero(dir.child("client.jar")))
        assertTrue(plan.hasMods)
        assertFalse(plan.hasSaves)
        assertTrue(plan.sharedWith.isEmpty())

        val outcome = InstanceDeleter.delete(plan)

        assertTrue(outcome.ok, outcome.summary())
        assertEquals(3, outcome.deletedFiles)
        assertEquals(plan.totalBytes, outcome.freedBytes)
        assertFalse(LocalFiles.isDirectory(dir), "目录必须被彻底删掉")
        assertFalse(LocalFiles.isDirectory(plan.versionDir))
    }

    @Test
    fun `版本目录不存在时拒绝，并且什么都不删`() {
        val root = tempRoot()

        val plan = InstanceDeleter.inspect(root, "9.9.9")

        assertEquals(DeletionRefusal.VERSION_DIR_MISSING, plan.refusal)
        assertFalse(plan.deletable)
        assertTrue(plan.refusalReason.contains("不存在"), plan.refusalReason)

        val outcome = InstanceDeleter.delete(plan)
        assertFalse(outcome.ok)
        assertNotNull(outcome.failure)
        assertTrue(LocalFiles.isDirectory(root.child("versions")))
    }

    @Test
    fun `路径越界时拒绝，哪怕那个目录真的存在`() {
        val root = tempRoot()
        // versions/../outside 真的建出来：如果只判「存在」就会把游戏目录外面的东西删掉。
        val outside = root.child("outside")
        LocalFiles.makeDirs(outside)
        LocalFiles.writeText(outside.child("precious.txt"), "别删我")

        val plan = InstanceDeleter.inspect(root, "../outside")

        assertEquals(DeletionRefusal.OUTSIDE_GAME_ROOT, plan.refusal)
        assertFalse(plan.deletable)
        assertTrue(plan.refusalReason.contains("拒绝删除"), plan.refusalReason)

        val outcome = InstanceDeleter.delete(plan)
        assertFalse(outcome.ok)
        assertTrue(LocalFiles.isFile(outside.child("precious.txt")), "越界目标的文件不能被动过")
    }

    @Test
    fun `绝对路径形式的 id 也不许删`() {
        val root = tempRoot()
        val outside = root.child("elsewhere")
        LocalFiles.makeDirs(outside)
        LocalFiles.writeText(outside.child("keep.txt"), "留着")

        val plan = InstanceDeleter.inspect(root, outside.text)

        // File(versions, 绝对路径) 在各平台上拼出来的东西不一样；不管落在「越界」还是
        // 「不存在」哪一支，结论都必须是不能删，而且目标没被碰过。
        assertFalse(plan.deletable)
        assertTrue(LocalFiles.isFile(outside.child("keep.txt")))
    }

    @Test
    fun `两个实例登记同一个目录时拒绝删除`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1")
        val index = JsonInstanceRepository.defaultIndexFile(root)

        val a = Instance(id = "1.20.1", name = "原版", gameVersion = "1.20.1", directory = dir.text, registered = true)
        val b = Instance(id = "1.20.1-copy", name = "副本", gameVersion = "1.20.1", directory = dir.text, registered = true)
        // 直接写文件，避免在单测里引入协程：snapshot() 读的就是这份 JSON。
        writeIndex(index, listOf(a, b))

        val plan = InstanceDeleter.inspect(root, "1.20.1", index)

        assertEquals(DeletionRefusal.SHARED_BY_INSTANCES, plan.refusal)
        assertEquals(1, plan.sharedWith.size, plan.sharedWith.joinToString())
        assertTrue(plan.sharedWith.first().contains("副本"), plan.sharedWith.joinToString())
        assertTrue(LocalFiles.isDirectory(plan.versionDir), "inspect 只读，不许动磁盘")

        val outcome = InstanceDeleter.delete(plan)
        assertFalse(outcome.ok)
        assertTrue(LocalFiles.isDirectory(dir), "共用目录必须原样留着")
        assertTrue(LocalFiles.isFile(dir.child("client.jar")))
    }

    @Test
    fun `自己那一条同名登记不算共用`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1")
        val index = JsonInstanceRepository.defaultIndexFile(root)
        writeIndex(
            index,
            listOf(Instance(id = "1.20.1", name = "原版", gameVersion = "1.20.1", directory = dir.text, registered = true)),
        )

        val plan = InstanceDeleter.inspect(root, "1.20.1", index)

        assertTrue(plan.deletable, plan.refusalReason)
        assertTrue(plan.sharedWith.isEmpty())
    }

    @Test
    fun `勾选连存档一起删时目录整个消失`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1", saves = listOf("world-a"))

        val plan = InstanceDeleter.inspect(root, "1.20.1")
        assertTrue(plan.hasSaves)
        assertEquals(1, plan.savesFileCount)
        assertTrue(plan.savesBytes > 0L)

        val outcome = InstanceDeleter.delete(plan, includeSaves = true)

        assertTrue(outcome.ok, outcome.summary())
        assertFalse(LocalFiles.isDirectory(dir))
        assertNull(outcome.savesMovedTo)
        assertFalse(outcome.savesKept)
    }

    @Test
    fun `默认保留存档：搬进 platypus 的 saves-backup 并说明位置`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1", saves = listOf("world-a"))

        val plan = InstanceDeleter.inspect(root, "1.20.1")
        val outcome = InstanceDeleter.delete(plan, includeSaves = false)

        assertTrue(outcome.ok, outcome.summary())
        assertFalse(LocalFiles.isDirectory(dir), "版本目录要删掉，否则「删了」就成了假话")
        assertTrue(outcome.savesKept)
        val moved = outcome.savesMovedTo
        assertNotNull(moved, "保留存档时一定要告诉用户搬去哪了")
        assertTrue(LocalFiles.isDirectory(moved))
        // 存档内容一字节不少：world-a/level.dat 16 字节。
        val level = moved.child("world-a").child("level.dat")
        assertTrue(LocalFiles.isFile(level), level.text)
        assertEquals(16L, LocalFiles.sizeOrZero(level))
        assertTrue(moved.text.contains("/platypus/saves-backup/"), moved.text)
    }

    @Test
    fun `删到一半遇到只读文件失败时把目录名改回来`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1", jarBytes = 8)
        val locked = File(dir.child("locked.dat").text)
        locked.writeBytes(ByteArray(4) { 3 })
        locked.setReadOnly()

        // 先确认这台机器上只读文件真的删不掉；删得掉（某些文件系统/权限）就跳过这条。
        val probe = File(dir.child("probe.lock").text)
        probe.writeBytes(ByteArray(1) { 9 })
        probe.setReadOnly()
        val readonlyBlocks = !probe.delete()
        probe.setWritable(true)
        probe.delete()
        if (!readonlyBlocks) {
            locked.setWritable(true)
            println("SKIP 当前文件系统不阻止删除只读文件，无法构造中途失败")
            return
        }

        val plan = InstanceDeleter.inspect(root, "1.20.1")
        val outcome = InstanceDeleter.delete(plan, includeSaves = true)

        assertFalse(outcome.ok, "只读文件必须让删除以失败收场，不能假装成功")
        assertTrue(outcome.rolledBack, outcome.summary())
        // 回滚后原路径还在，用户还能进去手工处理。
        assertTrue(LocalFiles.isDirectory(dir), "回滚后目录必须回到原来的名字")
        assertTrue(LocalFiles.isFile(dir.child("locked.dat")))
        assertNotNull(outcome.failure)
        assertTrue(outcome.failure.path.endsWith("locked.dat"), outcome.failure.path)
        // 失败时不能让用户以为目录还在原地——要么改回原名，要么明确给出现名。
        assertNotNull(outcome.renamedTo)

        // 清场：不放开只读会让 AfterTest 删不掉临时目录。
        locked.setWritable(true)
    }

    @Test
    fun `moveToRecycleBin 只改名不递归删`() {
        val root = tempRoot()
        val dir = makeVersion(root, "1.20.1")

        val plan = InstanceDeleter.inspect(root, "1.20.1")
        val outcome = InstanceDeleter.delete(plan, moveToRecycleBin = true)

        assertTrue(outcome.ok, outcome.summary())
        assertFalse(LocalFiles.isDirectory(dir), "原名必须消失")
        val renamed = outcome.renamedTo
        assertNotNull(renamed)
        assertTrue(LocalFiles.isDirectory(renamed))
        assertTrue(renamed.name.startsWith("1.20.1.deleting-"), renamed.name)
        assertEquals(0, outcome.deletedFiles)
    }

    @Test
    fun `formatBytes 给出人能读的大小`() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("1023 B", formatBytes(1023))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.0 MB", formatBytes(1024L * 1024L))
        assertEquals("1.50 GB", formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }

    /** 造一个带 inheritsFrom 的加载器版本目录。 */
    private fun makeLoaderVersion(root: FsPath, id: String, inheritsFrom: String): FsPath {
        val dir = root.child("versions").child(id)
        LocalFiles.makeDirs(dir)
        LocalFiles.writeText(dir.child(id + ".json"), """{ "id": "$id", "inheritsFrom": "$inheritsFrom" }""")
        LocalFiles.writeBytes(dir.child("client.jar"), ByteArray(32) { 7 })
        return dir
    }

    @Test
    fun `删带加载器的实例把 inheritsFrom 指向的原版目录一并删净`() {
        val root = tempRoot()
        val forgeDir = makeLoaderVersion(root, "1.20.1-forge-47.2.0", "1.20.1")
        val baseDir = root.child("versions").child("1.20.1")
        LocalFiles.makeDirs(baseDir)
        LocalFiles.writeText(baseDir.child("1.20.1.json"), """{ "id": "1.20.1" }""")
        LocalFiles.writeBytes(baseDir.child("1.20.1.jar"), ByteArray(16) { 3 })

        val plan = InstanceDeleter.inspect(root, "1.20.1-forge-47.2.0")

        assertTrue(plan.deletable, plan.refusalReason)
        assertEquals(listOf("1.20.1"), plan.loaderArtifactDirs.map { it.name })
        assertEquals(4, plan.fileCount, "加载器 2 个文件 + 原版目录 2 个文件")

        val outcome = InstanceDeleter.delete(plan)

        assertTrue(outcome.ok, outcome.summary())
        assertEquals(4, outcome.deletedFiles)
        assertFalse(LocalFiles.isDirectory(forgeDir))
        assertFalse(LocalFiles.isDirectory(baseDir), "inheritsFrom 指向的原版目录要一并删净，不能再扫成原版实例")
    }

    @Test
    fun `原版目录里有存档时不连带删`() {
        val root = tempRoot()
        val forgeDir = makeLoaderVersion(root, "1.20.1-forge-47.2.0", "1.20.1")
        val baseDir = root.child("versions").child("1.20.1")
        LocalFiles.makeDirs(baseDir.child("saves").child("world"))
        LocalFiles.writeText(baseDir.child("1.20.1.json"), """{ "id": "1.20.1" }""")

        val plan = InstanceDeleter.inspect(root, "1.20.1-forge-47.2.0")

        assertTrue(plan.loaderArtifactDirs.isEmpty(), "有用户存档的原版目录不能连带删：" + plan.loaderArtifactDirs)
        val outcome = InstanceDeleter.delete(plan)
        assertTrue(outcome.ok, outcome.summary())
        assertTrue(LocalFiles.isDirectory(baseDir), "带存档的原版目录要原样留着")
        assertFalse(LocalFiles.isDirectory(forgeDir))
    }

    @Test
    fun `原版目录被别的登记指着或被别的版本继承时不连带删`() {
        val shared = tempRoot()
        val sharedForge = makeLoaderVersion(shared, "1.20.1-forge-47.2.0", "1.20.1")
        val baseDir = shared.child("versions").child("1.20.1")
        LocalFiles.makeDirs(baseDir)
        LocalFiles.writeText(baseDir.child("1.20.1.json"), """{ "id": "1.20.1" }""")

        val sharedPlan = InstanceDeleter.inspect(
            shared,
            "1.20.1-forge-47.2.0",
            knownInstances = listOf(
                Instance(id = "vanilla", name = "原版", gameVersion = "1.20.1", directory = baseDir.text),
            ),
        )
        assertTrue(sharedPlan.loaderArtifactDirs.isEmpty(), "另一条登记指着它，那是用户自己的原版实例")
        val sharedOutcome = InstanceDeleter.delete(sharedPlan)
        assertTrue(sharedOutcome.ok, sharedOutcome.summary())
        assertTrue(LocalFiles.isDirectory(baseDir))
        assertFalse(LocalFiles.isDirectory(PathCompare.resolve(sharedForge)))

        val stacked = tempRoot()
        val stackedForge = makeLoaderVersion(stacked, "1.20.1-forge-47.2.0", "1.20.1")
        val stackedBase = stacked.child("versions").child("1.20.1")
        LocalFiles.makeDirs(stackedBase)
        LocalFiles.writeText(stackedBase.child("1.20.1.json"), """{ "id": "1.20.1" }""")
        makeLoaderVersion(stacked, "1.20.1-OptiFine_HD_U_I6", "1.20.1")

        val stackedPlan = InstanceDeleter.inspect(stacked, "1.20.1-forge-47.2.0")

        assertTrue(stackedPlan.loaderArtifactDirs.isEmpty(), "还有别的版本继承它，先删会把 OptiFine 弄残")
        val stackedOutcome = InstanceDeleter.delete(stackedPlan)
        assertTrue(stackedOutcome.ok, stackedOutcome.summary())
        assertTrue(LocalFiles.isDirectory(stackedBase))
        assertFalse(LocalFiles.isDirectory(PathCompare.resolve(stackedForge)))
    }

    /** 直接落一份 instances.json，字段与 JsonInstanceRepository 写出来的一致。 */
    private fun writeIndex(index: FsPath, instances: List<Instance>) {
        LocalFiles.makeDirs(index.parent ?: index)
        val text = instances.joinToString(",", "[", "]") { instance ->
            """
            {
              "id": "${instance.id}",
              "name": "${instance.name}",
              "gameVersion": "${instance.gameVersion}",
              "directory": "${instance.directory.replace("\\", "\\\\")}",
              "registered": true
            }
            """.trimIndent()
        }
        LocalFiles.writeText(index, text)
    }
}
