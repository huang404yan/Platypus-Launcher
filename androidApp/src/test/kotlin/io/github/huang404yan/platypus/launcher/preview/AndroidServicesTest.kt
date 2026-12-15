package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * 安卓组合根里那几条只算路径、不碰 Android API 的部分。
 *
 * 单独盯住它们的理由：这四个配置文件一旦有一处拼错，症状是「设置存进去了但界面读不到」，
 * 而且分布在 34 个页面里、看任何单个页面都发现不了。所以钉住两件事 ——
 * 四个文件必须落在同一个 `<根>/platypus/` 下，且文件名各是各的。
 *
 * 走两跳读设置那条（[AndroidServices.settingsOf]）也在这里测：它是从 Theme.kt 里五个
 * 各抄一遍的实现收过来的，收错了就会「改了游戏目录，主题却还按老目录走」。
 *
 * 这里一律传显式的游戏目录，不调 [AndroidServices.gameRoot] —— 那条要读
 * `Environment.getExternalStorageDirectory()`，在本机 JVM 单测里拿不到。
 */
class AndroidServicesTest {

    private fun tempRoot(tag: String) =
        Files.createTempDirectory(tag).toFile().toFsPath()

    @Test
    fun configFilesAllLiveInTheSamePlatypusFolder() {
        val root = tempRoot("platypus-config-")
        val files = AndroidServices.configFiles(root)
        val dir = files.directory.text
        assertEquals(dir, files.settings.text.substringBeforeLast('/'))
        assertEquals(dir, files.instances.text.substringBeforeLast('/'))
        assertEquals(dir, files.servers.text.substringBeforeLast('/'))
        assertEquals(dir, files.accounts.text.substringBeforeLast('/'))
        assertTrue(dir.endsWith("platypus"), "四个文件应落在 platypus 目录下，实际是 " + dir)
    }

    @Test
    fun configFileNamesAreDistinct() {
        val files = AndroidServices.configFiles(tempRoot("platypus-names-"))
        val names = setOf(
            files.settings.text.substringAfterLast('/'),
            files.instances.text.substringAfterLast('/'),
            files.servers.text.substringAfterLast('/'),
            files.accounts.text.substringAfterLast('/'),
        )
        assertEquals(4, names.size, "四个文件名不能重样，实际是 " + names)
        assertEquals("settings.json", files.settings.text.substringAfterLast('/'))
        assertEquals("instances.json", files.instances.text.substringAfterLast('/'))
        assertEquals("servers.json", files.servers.text.substringAfterLast('/'))
        assertEquals("accounts.json", files.accounts.text.substringAfterLast('/'))
    }

    @Test
    fun explicitGameRootIsUsedInsteadOfTheDefaultOne() {
        val root = tempRoot("platypus-explicit-")
        val files = AndroidServices.configFiles(root)
        assertTrue(
            files.settings.text.startsWith(root.normalized().text),
            "传进来的游戏目录应决定配置文件位置，实际是 " + files.settings.text,
        )
    }

    @Test
    fun settingsFollowTheGameRootWrittenInsideThem() = runBlocking {
        val first = tempRoot("platypus-hop-a-")
        val second = tempRoot("platypus-hop-b-")
        // 第一份设置里写着「真正的游戏目录在 second」
        AndroidServices.settings(first).save(LauncherSettings(defaultGameRoot = second.normalized().text))
        AndroidServices.settings(second).save(LauncherSettings(offlineUsername = "第二个目录"))

        val effective = AndroidServices.settingsOf(first)
        assertEquals("第二个目录", effective.offlineUsername)
    }

    @Test
    fun blankGameRootKeepsTheFirstCopy() = runBlocking {
        val first = tempRoot("platypus-hop-blank-")
        AndroidServices.settings(first).save(LauncherSettings(offlineUsername = "第一个目录"))
        assertEquals("第一个目录", AndroidServices.settingsOf(first).offlineUsername)
    }

    @Test
    fun pointedAtItselfNoSecondHop() = runBlocking {
        val first = tempRoot("platypus-hop-self-")
        AndroidServices.settings(first).save(
            LauncherSettings(defaultGameRoot = first.normalized().text, offlineUsername = "自己"),
        )
        assertEquals("自己", AndroidServices.settingsOf(first).offlineUsername)
    }

    @Test
    fun importTargetsOnlyCountDirectoriesThatHaveVersions() {
        val storage = tempRoot("platypus-import-")
        // .minecraft 里有 versions/ 才算数；minecraft 只是个空壳，指过去一样是白跑一趟。
        Files.createDirectories(java.io.File(storage.child(".minecraft").child("versions").text).toPath())
        Files.createDirectories(java.io.File(storage.child("minecraft").text).toPath())

        val found = AndroidServices.importTargets(currentRoot = storage.child("Platypus").child("game").text, storageRoot = storage)

        assertEquals(1, found.size, "只该认出带 versions/ 的那个，实际是 " + found.map { it.first.text })
        assertTrue(found[0].first.text.endsWith(".minecraft"), "认出来的应是 .minecraft，实际是 " + found[0].first.text)
        assertEquals("老位置 .minecraft", found[0].second)
        assertEquals(UiStringsZhCn.gameSourceLegacyDotMinecraft, found[0].second)
    }

    @Test
    fun importTargetsLabelFollowsLanguage() {
        val storage = tempRoot("platypus-import-en-")
        Files.createDirectories(java.io.File(storage.child(".minecraft").child("versions").text).toPath())

        val found = AndroidServices.importTargets(
            currentRoot = storage.child("Platypus").child("game").text,
            storageRoot = storage,
            strings = UiStringsEnUs,
        )

        assertEquals(1, found.size)
        assertEquals("Old location .minecraft", found[0].second)
        assertEquals(UiStringsEnUs.gameSourceLegacyDotMinecraft, found[0].second)
    }

    @Test
    fun importTargetsSkipTheDirectoryAlreadyInUse() {
        val storage = tempRoot("platypus-import-self-")
        val legacy = storage.child(".minecraft")
        Files.createDirectories(java.io.File(legacy.child("versions").text).toPath())

        val found = AndroidServices.importTargets(currentRoot = legacy.text, storageRoot = storage)

        assertTrue(found.isEmpty(), "已经在用的目录不该再出现，实际是 " + found.map { it.first.text })
    }
}
