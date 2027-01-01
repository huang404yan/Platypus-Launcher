package io.github.huang404yan.platypus.core.engine.settings

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.download.DownloadPreference
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsRepositoryTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-settings-test").toFile().toFsPath()

    @Test
    fun missingFileFallsBackToDefaults() = runBlocking {
        val dir = tempDir()
        try {
            val repo = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir))
            val settings = repo.load()
            assertEquals(LauncherSettings.DEFAULT_OFFLINE_USERNAME, settings.offlineUsername)
            assertEquals("", settings.defaultGameRoot)
            assertEquals(2048, settings.defaultMemoryMb)
            assertEquals(0L, settings.updatedAt)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun saveThenLoadRoundTrips() = runBlocking {
        val dir = tempDir()
        try {
            val repo = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir))
            val saved = repo.save(
                LauncherSettings(
                    offlineUsername = "Steve",
                    defaultGameRoot = """D:\Games\.minecraft""",
                    defaultMemoryMb = 8192,
                ),
            )
            assertTrue(saved.updatedAt > 0)
            assertEquals("Steve", saved.offlineUsername)

            val reloaded = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir)).load()
            assertEquals("Steve", reloaded.offlineUsername)
            // 原样往返：只去首尾空白与引号，不换分隔符（后面要直接 File(path) 用）
            assertEquals("D:\\Games\\.minecraft", reloaded.defaultGameRoot)
            assertEquals(8192, reloaded.defaultMemoryMb)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun saveNormalizesOutOfRangeValues() = runBlocking {
        val dir = tempDir()
        try {
            val repo = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir))
            val saved = repo.save(
                LauncherSettings(offlineUsername = "   ", defaultGameRoot = "  ", defaultMemoryMb = 1),
            )
            assertEquals(LauncherSettings.DEFAULT_OFFLINE_USERNAME, saved.offlineUsername)
            assertEquals("", saved.defaultGameRoot)
            assertEquals(512, saved.defaultMemoryMb)

            val huge = repo.save(LauncherSettings(offlineUsername = "Alex", defaultMemoryMb = 999_999))
            assertEquals(32768, huge.defaultMemoryMb)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun corruptedFileFallsBackToDefaultsInsteadOfThrowing() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            LocalFiles.makeDirs(file.parent!!)
            LocalFiles.writeText(file, "{ 这不是 json")
            val settings = JsonSettingsRepository(file).load()
            assertEquals(LauncherSettings.DEFAULT_OFFLINE_USERNAME, settings.offlineUsername)
            assertEquals(2048, settings.defaultMemoryMb)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun unknownFieldsAreIgnored() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            LocalFiles.makeDirs(file.parent!!)
            LocalFiles.writeText(
                file,
                """{"offlineUsername":"Notch","futureField":{"a":1},"uiMode":"simple","defaultMemoryMb":4096}""",
            )
            val settings = JsonSettingsRepository(file).load()
            assertEquals("Notch", settings.offlineUsername)
            assertEquals(4096, settings.defaultMemoryMb)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun clientIdRoundTripsAndIsTrimmed() = runBlocking {
        val dir = tempDir()
        try {
            val repo = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir))
            // 用户是从 Azure 门户复制的，前后很容易带空格或引号。
            val saved = repo.save(
                LauncherSettings(microsoftClientId = "  \"12345678-1234-1234-1234-123456789abc\" "),
            )
            assertEquals("12345678-1234-1234-1234-123456789abc", saved.microsoftClientId)

            val reloaded = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir)).load()
            assertEquals("12345678-1234-1234-1234-123456789abc", reloaded.microsoftClientId)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun oldSettingsFileWithoutClientIdStillLoads() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            LocalFiles.makeDirs(file.parent!!)
            // preview.9 之前的文件没有这个字段，读出来必须是空串而不是抛异常。
            LocalFiles.writeText(file, """{"offlineUsername":"Notch","defaultMemoryMb":4096}""")
            val settings = JsonSettingsRepository(file).load()
            assertEquals("", settings.microsoftClientId)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    /**
     * 托盘开关（2026-11-22 加）：默认关，且旧设置文件里没有这一格时读出来也是关。
     *
     * 默认关是这个开关的全部意义所在 —— 老版本「装上托盘就一直是托盘」，
     * 用户点 × 以为退了、进程其实还在。这条测试同时钉住两件事：新字段的默认值，
     * 以及「老文件缺这一格不抛异常」（照 oldSettingsFileWithoutClientIdStillLoads 的路子）。
     */
    @Test
    fun trayIsOffByDefaultAndOldFileWithoutItStillLoads() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            LocalFiles.makeDirs(file.parent!!)
            // preview.24 之前的文件没有 trayEnabled 这一格。
            LocalFiles.writeText(file, """{"offlineUsername":"Notch","defaultMemoryMb":4096}""")
            val settings = JsonSettingsRepository(file).load()
            assertEquals(false, settings.trayEnabled)

            // 打开之后能原样往返，不然设置页那个勾选下次开程序就白给了。
            val saved = JsonSettingsRepository(file).save(settings.copy(trayEnabled = true))
            assertTrue(saved.trayEnabled)
            assertTrue(JsonSettingsRepository(file).load().trayEnabled)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun `下载连接数存进设置也不会越界`() = runBlocking {
        val dir = tempDir()
        try {
            val repo = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir))
            // 手改设置文件能写进任意数；读回来必须已经被夹到合法区间。
            val saved = repo.save(LauncherSettings(downloadConnections = 99999))
            assertEquals(DownloadPreference.MAX_CONNECTIONS, saved.downloadConnections)
            assertEquals(DownloadPreference.MAX_CONNECTIONS, repo.load().downloadConnections)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun `parallelTasks 存进设置也不会越界`() = runBlocking {
        val dir = tempDir()
        try {
            val repo = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir))
            // 手改设置文件能写进任意数；读回来必须已经被夹到合法区间。
            assertEquals(
                LauncherSettings.MAX_PARALLEL_TASKS,
                repo.save(LauncherSettings(parallelTasks = 99)).parallelTasks,
            )
            assertEquals(LauncherSettings.MAX_PARALLEL_TASKS, repo.load().parallelTasks)
            // 0 与负数一律回落到默认值：老设置文件里没有这一格时反序列化出来就是 0，
            // 若不回落，「没设过」会变成「一个都不许跑」。
            assertEquals(
                LauncherSettings.DEFAULT_PARALLEL_TASKS,
                repo.save(LauncherSettings(parallelTasks = 0)).parallelTasks,
            )
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun defaultFileLivesNextToInstancesIndex() {
        val dir = tempDir()
        try {
            val settings = JsonSettingsRepository.defaultFile(dir)
            val instances = io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository.defaultIndexFile(dir)
            assertEquals(instances.parent, settings.parent)
            assertEquals("settings.json", settings.name)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun saveKeepsUserFilledCredentialsWhenIncomingIsBlank() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            val repo = JsonSettingsRepository(file)
            repo.save(
                LauncherSettings(
                    microsoftClientId = "12345678-1234-1234-1234-123456789abc",
                    serverBase = "https://mirror.example.com/bmclapi",
                    curseForgeApiKey = "cf-key",
                ),
            )
            // 模拟「别的调用点拿着一份新建的设置写盘」：三格都是空串。
            val saved = repo.save(LauncherSettings(offlineUsername = "Alex"))
            assertEquals("12345678-1234-1234-1234-123456789abc", saved.microsoftClientId)
            assertEquals("https://mirror.example.com/bmclapi", saved.serverBase)
            assertEquals("cf-key", saved.curseForgeApiKey)
            assertEquals("Alex", saved.offlineUsername)

            val reloaded = JsonSettingsRepository(file).load()
            assertEquals("12345678-1234-1234-1234-123456789abc", reloaded.microsoftClientId)
            assertEquals("https://mirror.example.com/bmclapi", reloaded.serverBase)
            assertEquals("cf-key", reloaded.curseForgeApiKey)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun saveWithKeepUserFilledFalseReallyClearsThem() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            val repo = JsonSettingsRepository(file)
            repo.save(
                LauncherSettings(
                    microsoftClientId = "12345678-1234-1234-1234-123456789abc",
                    serverBase = "https://mirror.example.com/bmclapi",
                    curseForgeApiKey = "cf-key",
                ),
            )
            // 用户在界面上亲手清空：这时候必须真的写成空。
            val saved = repo.save(LauncherSettings(), keepUserFilled = false)
            assertEquals("", saved.microsoftClientId)
            assertEquals("", saved.serverBase)
            assertEquals("", saved.curseForgeApiKey)
            assertEquals("", JsonSettingsRepository(file).load().microsoftClientId)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun saveSalvagesCredentialsFromADamagedFile() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            LocalFiles.makeDirs(file.parent!!)
            // 用户手改坏了一处（这里大括号没闭合），但三格其实都还在。
            // 注意不能只少一个逗号：解析器是宽松模式，那种程度它照样吃得下。
            LocalFiles.writeText(
                file,
                """{"microsoftClientId":"12345678-1234-1234-1234-123456789abc","serverBase":"https://mirror.example.com/bmclapi","curseForgeApiKey":""",
            )
            val saved = JsonSettingsRepository(file).save(LauncherSettings(offlineUsername = "Alex"))
            assertEquals("12345678-1234-1234-1234-123456789abc", saved.microsoftClientId)
            assertEquals("https://mirror.example.com/bmclapi", saved.serverBase)
            // 损坏原文要留档，用户能手工找回别的字段。
            val broken = File(file.parent!!.text).listFiles().orEmpty().filter { it.name.startsWith("settings.json.broken-") }
            assertEquals(1, broken.size)
            assertTrue(broken[0].readText(Charsets.UTF_8).contains("mirror.example.com"))
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun saveKeepsThePreviousVersionAsBak() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            val repo = JsonSettingsRepository(file)
            repo.save(LauncherSettings(offlineUsername = "Steve"))
            repo.save(LauncherSettings(offlineUsername = "Alex"))
            val bak = File(file.text + ".bak")
            assertTrue(bak.isFile)
            assertTrue(bak.readText(Charsets.UTF_8).contains("Steve"))

            // 内容没变的重复落盘不该刷 .bak（updatedAt 变了也不算内容变）。
            bak.setLastModified(1_000L)
            repo.save(LauncherSettings(offlineUsername = "Alex"))
            assertEquals(1_000L, bak.lastModified())
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    /**
     * [SettingsRepository.edit] 的第一条：只说自己要改的那一格，其余字段原样留着。
     *
     * 这条钉住的是一个真实踩过的坑：设置页原来十处写盘各自手写一份 `base.copy(十几个字段)`，
     * 托盘开关那批漏了一处，点别的即时开关就把托盘设置冲回「关」。改成 edit 之后，
     * 调用点不该再有能力「漏字段」。
     */
    @Test
    fun editOnlyTouchesTheFieldItNames() = runBlocking {
        val dir = tempDir()
        try {
            val repo = JsonSettingsRepository(JsonSettingsRepository.defaultFile(dir))
            repo.save(
                LauncherSettings(
                    offlineUsername = "Steve",
                    defaultMemoryMb = 8192,
                    gameLanguage = "zh_cn",
                    trayEnabled = true,
                ),
            )
            // 只改配色：别的字段一个都不许动。
            val after = repo.edit { it.copy(theme = "dark") }
            assertEquals("dark", after.theme)
            assertEquals("Steve", after.offlineUsername)
            assertEquals(8192, after.defaultMemoryMb)
            assertEquals("zh_cn", after.gameLanguage)
            assertEquals(true, after.trayEnabled)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    /** [SettingsRepository.edit] 的第二条：改动落在盘上，重新开一个仓库也读得到。 */
    @Test
    fun editLandsOnDisk() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            JsonSettingsRepository(file).edit { it.copy(downloadConnections = 32) }
            assertEquals(32, JsonSettingsRepository(file).load().downloadConnections)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun newsSettingsDefaultOnAndCollapsedTranslatePersist() = runBlocking {
        val defaults = LauncherSettings()
        assertTrue(defaults.showNews, "新闻卡片默认显示")
        assertEquals(false, defaults.newsCollapsed, "新闻卡片默认展开")
        assertEquals(false, defaults.translateNews, "翻译默认关")
        assertEquals("", defaults.translateEndpoint)

        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            val repo = JsonSettingsRepository(file)
            repo.edit {
                it.copy(
                    showNews = false,
                    newsCollapsed = true,
                    translateNews = true,
                    translateEndpoint = " https://translate.example.com/translate/ ",
                )
            }
            val reloaded = JsonSettingsRepository(file).load()
            assertEquals(false, reloaded.showNews)
            assertEquals(true, reloaded.newsCollapsed)
            assertEquals(true, reloaded.translateNews)
            assertEquals("https://translate.example.com/translate", reloaded.translateEndpoint)

            // 旧文件没有这四格：读出来仍是默认显示、展开、不翻译。
            LocalFiles.writeText(file, """{"offlineUsername":"Notch","defaultMemoryMb":4096}""")
            val old = JsonSettingsRepository(file).load()
            assertTrue(old.showNews)
            assertEquals(false, old.newsCollapsed)
            assertEquals(false, old.translateNews)
            assertEquals("", old.translateEndpoint)

            // 填歪的地址按空串处理，回落到内置默认端点。
            val cleaned = repo.edit { it.copy(translateEndpoint = "not a url") }
            assertEquals("", cleaned.translateEndpoint)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    /**
     * [SettingsRepository.edit] 的第三条：读与写在同一把锁里。
     *
     * 默认实现是 load 再 save，两次进锁，中间另一次写盘插进来就会被旧值盖回去。
     * 这里并发地「改配色」与「改下载连接数」，跑完之后两者都必须留在盘上 ——
     * 谁能赢不重要，谁被吞了就是 bug。
     */
    @Test
    fun concurrentEditsDoNotSwallowEachOther() = runBlocking {
        val dir = tempDir()
        try {
            val file = JsonSettingsRepository.defaultFile(dir)
            val repo = JsonSettingsRepository(file)
            repo.save(LauncherSettings(offlineUsername = "Steve"))
            val jobs = (1..20).map { i ->
                async(Dispatchers.IO) {
                    if (i % 2 == 0) {
                        repo.edit { it.copy(theme = "dark") }
                    } else {
                        repo.edit { it.copy(downloadConnections = 32) }
                    }
                }
            }
            jobs.awaitAll()
            val finalSettings = JsonSettingsRepository(file).load()
            assertEquals("dark", finalSettings.theme)
            assertEquals(32, finalSettings.downloadConnections)
            assertEquals("Steve", finalSettings.offlineUsername)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }
}
