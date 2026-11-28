package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 判「登记的实例还在不在盘上」。
 *
 * 这一组的核心不是「能挑出没了的」，而是**不能乱挑**：游戏目录暂时读不到时
 * （移动硬盘没插、网盘没挂载、权限被拒）一旦把整份登记当成已删除藏起来，
 * 用户看到的是「我的版本全没了」，而它们其实一条都没少。所以这里一半用例
 * 都在测「不该摘的时候没摘」。
 */
class VersionNamesTest {

    private fun instance(id: String, directory: String = "/root/versions/" + id) = Instance(
        id = id,
        name = id,
        gameVersion = "1.20.1",
        directory = directory,
    )

    private fun names(vararg values: String) = VersionNames(values.map { it.lowercase() }.toSet())

    @Test
    fun keepsInstancesThatStillExist() {
        val list = listOf(instance("1.20.1"), instance("1.20.1-fabric"))
        val result = pruneMissing(list, names("1.20.1", "1.20.1-fabric"))
        assertEquals(2, result.kept.size)
        assertTrue(result.missing.isEmpty())
    }

    @Test
    fun reportsTheOnesThatAreGone() {
        val list = listOf(instance("1.20.1"), instance("1.20.1-forge"))
        val result = pruneMissing(list, names("1.20.1"))
        assertEquals(listOf("1.20.1"), result.kept.map { it.id })
        assertEquals(listOf("1.20.1-forge"), result.missing.map { it.id })
    }

    @Test
    fun nullNamesChangeNothing() {
        // 这一条是整组里最重要的：读不到 versions/ 等于「不知道」，不等于「都没有」。
        val list = listOf(instance("1.20.1"), instance("1.20.1-forge"))
        val result = pruneMissing(list, null)
        assertEquals(list, result.kept)
        assertTrue(result.missing.isEmpty())
    }

    @Test
    fun emptyVersionsHidesEveryRegisteredInstance() {
        // versions/ 确实存在但是空的：这时候登记的条目是真的没地方待了，摘掉是对的。
        val list = listOf(instance("1.20.1"))
        val result = pruneMissing(list, names())
        assertTrue(result.kept.isEmpty())
        assertEquals(1, result.missing.size)
    }

    @Test
    fun nameComparisonIgnoresCase() {
        // Windows 与 macOS 上目录名不分大小写，1.20.1-Fabric 与 1.20.1-fabric 是同一个。
        val list = listOf(instance("1.20.1-Fabric"))
        val result = pruneMissing(list, names("1.20.1-fabric"))
        assertEquals(1, result.kept.size)
    }

    @Test
    fun trailingSlashAndQuotesDoNotHideAnExistingInstance() {
        // 手贴路径的人经常带引号、带结尾斜杠，那不该让实例被当成不存在。
        val list = listOf(
            instance("1.20.1", "\"/root/versions/1.20.1\""),
            instance("1.20.1-fabric", "/root/versions/1.20.1-fabric/"),
        )
        val result = pruneMissing(list, names("1.20.1", "1.20.1-fabric"))
        assertEquals(2, result.kept.size)
    }

    @Test
    fun windowsStyleDirectoryResolvesToTheLastSegment() {
        val list = listOf(instance("1.20.1", "D:\\games\\.minecraft\\versions\\1.20.1"))
        val result = pruneMissing(list, names("1.20.1"))
        assertEquals(1, result.kept.size)
    }

    @Test
    fun versionDirNameTakesTheLastSegment() {
        assertEquals("1.20.1", versionDirName("/root/versions/1.20.1"))
        assertEquals("1.20.1", versionDirName("/root/versions/1.20.1/"))
        assertEquals("1.20.1", versionDirName("\"D:\\root\\versions\\1.20.1\""))
    }

    @Test
    fun underReturnsNullWhenVersionsIsAbsent() {
        val dir = java.nio.file.Files.createTempDirectory("vn").toFile().toFsPath()
        try {
            assertNull(VersionNames.under(dir))
            // versions/ 建出来但一个子目录都没有：这是「空」而不是「读不到」，两者要分得开。
            LocalFiles.makeDirs(dir.child("versions"))
            val empty = VersionNames.under(dir)
            assertTrue(empty != null && empty.names.isEmpty())
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun underListsOnlyDirectoriesAndLowercasesThem() {
        val dir = java.nio.file.Files.createTempDirectory("vn").toFile().toFsPath()
        try {
            val versions = dir.child("versions")
            LocalFiles.makeDirs(versions.child("1.20.1"))
            LocalFiles.makeDirs(versions.child("1.20.1-Fabric"))
            // 版本目录里那个 json 是文件，不该进名单。
            LocalFiles.writeText(versions.child("1.20.1").child("1.20.1.json"), "{}")
            val list = VersionNames.under(dir)
            assertEquals(setOf("1.20.1", "1.20.1-fabric"), list?.names)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

@Test
    fun missingNoticeIsSilentWhenNothingWasPruned() {
        // 没有条目被摘掉就不该多出一行话：那会变成每次打开启动器都挂在列表上方的一句废话。
        assertNull(missingNotice(emptyList()))
    }

    @Test
    fun missingNoticeNamesEveryPrunedInstance() {
        val text = missingNotice(listOf(instance("1.20.1"), instance("1.20.1-forge")))
        assertTrue(text != null)
        assertTrue(text!!.contains("1.20.1"))
        assertTrue(text.contains("1.20.1-forge"))
        // 得说清楚「接回来就会重新出现」，否则用户以为登记被我们删了、得重新配一遍。
        assertTrue(text.contains("重新出现"))
    }

    @Test
    fun instancesFromAnotherRootAreJudgedByTheirOwnDirectory() {
        // 2026-11-22 用户报的：登记到其他目录的实例不显示在主页。
        // 起因是判活只认「这次扫的那个 versions/ 名单」，别处登记的实例当然不在名单里，
        // 于是整条被当成「目录没了」藏起来。别处的实例要用它自己那条目录判断。
        val here = java.nio.file.Files.createTempDirectory("root-here").toFile().toFsPath()
        val elsewhere = java.nio.file.Files.createTempDirectory("root-elsewhere").toFile().toFsPath()
        try {
            LocalFiles.makeDirs(here.child("versions").child("1.20.1"))
            val otherVersion = elsewhere.child("versions").child("1.20.1-fabric")
            LocalFiles.makeDirs(otherVersion)
            val list = listOf(
                instance("1.20.1", here.child("versions").child("1.20.1").text),
                instance("1.20.1-fabric", otherVersion.text),
            )
            val result = pruneMissing(list, VersionNames.of(listOf(here.child("versions").child("1.20.1"))), here)
            assertEquals(listOf("1.20.1", "1.20.1-fabric"), result.kept.map { it.id })
            assertTrue(result.missing.isEmpty())
        } finally {
            LocalFiles.deleteTree(here)
            LocalFiles.deleteTree(here)
        }
    }

    @Test
    fun instancesFromAnotherRootAreStillPrunedWhenTheirDirectoryIsGone() {
        // 别处的实例也不是永远留着：它自己那条目录真没了，照样摘掉。
        val here = java.nio.file.Files.createTempDirectory("root-here").toFile().toFsPath()
        try {
            LocalFiles.makeDirs(here.child("versions").child("1.20.1"))
            val gone = instance("1.20.1-forge", here.child("no-such-place/1.20.1-forge").text)
            val result = pruneMissing(listOf(gone), VersionNames.of(listOf(here.child("versions").child("1.20.1"))), here)
            assertTrue(result.kept.isEmpty())
            assertEquals(1, result.missing.size)
        } finally {
            LocalFiles.deleteTree(here)
        }
    }

    @Test
    fun nullRootFallsBackToTheNameListForEveryEntry() {
        // 调用方不知道扫的是哪个目录时（老路径、构造出来的 ScanResult），行为必须与加这个参数之前一样，
        // 不能因为多了一个参数就把判据放宽成 File.exists()。
        val list = listOf(instance("1.20.1", "/nowhere/versions/1.20.1"))
        val result = pruneMissing(list, names("1.20.1"), null)
        assertEquals(1, result.kept.size)
    }

    @Test
    fun isUnderComparesWholeSegmentsNotPrefixes() {
        // "/games/minecraft2" 不在 "/games/minecraft" 下面 —— 光比字符串前缀会误判。
        val root = FsPath("/games/minecraft")
        assertTrue(isUnder("/games/minecraft/versions/1.20.1", root))
        assertTrue(isUnder("\"D:\\games\\minecraft\\versions\\1.20.1\"", FsPath("D:/games/minecraft")))
        assertTrue(!isUnder("/games/minecraft2/versions/1.20.1", root))
        assertTrue(!isUnder("", root))
    }

    @Test
    fun scanCarriesTheVersionNamesItAlreadyListed() {
        val dir = java.nio.file.Files.createTempDirectory("vn").toFile().toFsPath()
        try {
            val versionDir = dir.child("versions").child("1.20.1")
            LocalFiles.makeDirs(versionDir)
            LocalFiles.writeText(versionDir.child("1.20.1.json"), "{\"id\":\"1.20.1\"}")
            val result = InstanceScanner.scan(dir)
            assertEquals(setOf("1.20.1"), result.versionNames?.names)
            assertEquals(1, result.instances.size)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }
}
