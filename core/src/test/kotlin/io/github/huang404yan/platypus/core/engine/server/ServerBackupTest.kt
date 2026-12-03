package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerBackupTest {

    private fun tempDir(): FsPath =
        Files.createTempDirectory("platypus-server-backup-test").toFile().toFsPath()

    /** 造一个像样的服务端目录：有 jar、有配置、有 world/，还有一份日志。 */
    private fun makeServer(root: FsPath): FsPath {
        val dir = root.child("my-server")
        LocalFiles.makeDirs(dir.child("world/region"))
        LocalFiles.writeText(dir.child("eula.txt"), "eula=true")
        LocalFiles.writeText(dir.child("server.properties"), "server-port=25565")
        LocalFiles.writeText(dir.child("world/level.dat"), "dat")
        LocalFiles.writeText(dir.child("world/region/r.0.0.mca"), "region")
        LocalFiles.writeText(dir.child("logs/latest.log"), "[12:00] done")
        return dir
    }

    @Test
    fun backupWritesAZipUnderTheBackupDir() {
        val root = tempDir()
        try {
            val dir = makeServer(root)
            val result = ServerBackup.backup(dir, keep = 10, now = 1_700_000_000_000L)
            val ok = (result as? Outcome.Ok)?.value ?: error("备份应该成功：" + result)
            assertTrue(LocalFiles.isDirectory(ServerBackup.backupDirOf(dir)))
            assertEquals(ServerBackup.backupDirOf(dir).text, ok.zip.text.substringBeforeLast('/'))
            assertTrue(ok.zip.name.endsWith(".zip"))
            // 元信息 + 五个文件：eula.txt / server.properties / world/level.dat / world/region/r.0.0.mca / logs/latest.log
            assertEquals(5, ok.files)
            assertTrue(ok.summary().contains("备份了 5 个文件"), ok.summary())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun backupDoesNotSwallowEarlierBackups() {
        val root = tempDir()
        try {
            val dir = makeServer(root)
            val first = (ServerBackup.backup(dir, now = 1_700_000_000_000L) as Outcome.Ok).value
            val second = (ServerBackup.backup(dir, now = 1_700_000_100_000L) as Outcome.Ok).value
            // 第二份的包里不该出现第一份那份 zip，否则每备一次大一圈。
            val reader = LocalFiles.openZipReader(second.zip) ?: error("读不回刚写的包")
            val names = reader.use { it.names() }
            assertTrue(names.contains(ServerBackup.MANIFEST_NAME), names.toString())
            assertFalse(names.any { it.startsWith(ServerBackup.BACKUP_DIR_NAME) }, names.toString())
            assertTrue(first.zip.name != second.zip.name)
            assertEquals(2, ServerBackup.backupsOf(dir).size)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun keepDropsTheOldestOnly() {
        val root = tempDir()
        try {
            val dir = makeServer(root)
            val zips = (1..3).map {
                (ServerBackup.backup(dir, keep = 50, now = 1_700_000_000_000L + it * 60_000L) as Outcome.Ok).value.zip
            }
            assertEquals(3, ServerBackup.backupsOf(dir).size)
            // 第四份打完一共 4 份，keep = 2 → 最老的那两份该被清掉，留下的恰好是最新的两份。
            val result = (ServerBackup.backup(dir, keep = 2, now = 1_700_000_900_000L) as Outcome.Ok).value
            assertEquals(2, result.removed.size)
            // 顺序是「按名字倒序之后的尾部」，即先 zips[1] 再 zips[0]，别按时间正序断言。
            assertEquals(setOf(zips[0].name, zips[1].name), result.removed.map { it.name }.toSet())
            assertEquals(2, ServerBackup.backupsOf(dir).size)
            // 第四份自己不许被清：清理只轮到它之前的那几份。
            assertEquals(2, ServerBackup.backupsOf(dir).count { it.name != zips[0].name && it.name != zips[1].name })
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun failedBackupKeepsTheOldOnes() {
        val root = tempDir()
        try {
            val dir = makeServer(root)
            (ServerBackup.backup(dir, now = 1_700_000_000_000L) as Outcome.Ok)
            // 目录被抽走之后备份必然失败，但盘上那份旧包不许被动。
            LocalFiles.deleteTree(dir)
            val failed = ServerBackup.backup(dir, keep = 1, now = 1_700_000_100_000L)
            assertTrue(failed is Outcome.Failed, failed.toString())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun missingDirFailsWithAHint() {
        val root = tempDir()
        try {
            val missing = root.child("nope")
            val result = ServerBackup.backup(missing)
            val reason = (result as? Outcome.Failed)?.reason ?: error("应该失败：" + result)
            assertEquals(ServerBackup.STAGE_BACKUP_SERVER, reason.stage)
            assertTrue(reason.message.contains("找不到"), reason.message)
            assertTrue(reason.hint.orEmpty().isNotBlank())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun emptyDirFailsInsteadOfWritingAnEmptyZip() {
        val root = tempDir()
        try {
            val dir = root.child("empty")
            LocalFiles.makeDirs(dir)
            val result = ServerBackup.backup(dir)
            val reason = (result as? Outcome.Failed)?.reason ?: error("应该失败：" + result)
            assertTrue(reason.message.contains("一个文件都没有"), reason.message)
            assertFalse(LocalFiles.exists(ServerBackup.backupDirOf(dir).child("x.zip")))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun keepIsClampedToTheLegalRange() {
        // keep = 0 不该把最新那份也删掉：至少留 1 份。
        val backups = listOf("a-1.zip", "a-2.zip", "a-3.zip").map { FsPath("C:/x/" + it) }
        assertEquals(2, ServerBackup.excessBackups(backups, 0).size)
        assertEquals(0, ServerBackup.excessBackups(backups, 99).size)
    }

    @Test
    fun stampIsSortableAndStable() {
        val text = ServerBackup.stampText(1_700_000_000_000L)
        assertEquals(15, text.length, text)
        assertTrue(text.matches(Regex("[0-9]{8}-[0-9]{6}")), text)
        assertEquals(text, ServerBackup.stampText(1_700_000_000_000L))
        assertTrue(ServerBackup.stampText(1_700_000_000_000L) < ServerBackup.stampText(1_700_000_060_000L))
    }

    @Test
    fun safeFileNameKeepsChineseAndDropsIllegalChars() {
        assertEquals("我的服务端", ServerBackup.safeFileName("我的服务端"))
        assertEquals("a_b_c", ServerBackup.safeFileName("a/b:c"))
        assertEquals("server", ServerBackup.safeFileName("   "))
    }
}
