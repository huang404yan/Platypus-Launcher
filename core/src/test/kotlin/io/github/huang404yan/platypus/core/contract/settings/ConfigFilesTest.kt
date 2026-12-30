package io.github.huang404yan.platypus.core.contract.settings

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parent
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 启动器那几个配置文件的位置。
 *
 * 这些断言看着琐碎，它们存在的理由是「文件名在 core 里只许有一份拼法」——
 * 哪天有人把 `platypus` 换成别的名字、或者给某个文件挪了目录，这里会先红。
 */
class ConfigFilesTest {

    @Test
    fun `所有文件都在同一个目录下`() {
        val files = ConfigFiles.under(FsPath("C:/game"))
        assertEquals("C:/game/platypus/settings.json", files.settings.text)
        assertEquals("C:/game/platypus/instances.json", files.instances.text)
        assertEquals("C:/game/platypus/servers.json", files.servers.text)
        assertEquals("C:/game/platypus/accounts.json", files.accounts.text)
        assertEquals("C:/game/platypus/manifest-cache.json", files.manifestCache.text)
        assertEquals("C:/game/platypus/mod-updates.json", files.modUpdates.text)
        assertEquals("C:/game/platypus/launch-history.json", files.launchHistory.text)
    }

    @Test
    fun `目录一项就是这些文件所在处`() {
        val files = ConfigFiles.under(FsPath("C:/game"))
        assertEquals("C:/game/platypus", files.directory.text)
        assertEquals("C:/game/platypus", files.settings.parent?.text)
        assertEquals(files.directory, files.manifestCache.parent)
        assertEquals(files.directory, files.modUpdates.parent)
        assertEquals(files.directory, files.launchHistory.parent)
    }

    @Test
    fun `根目录末尾带斜杠也拼得对`() {
        val files = ConfigFiles.under(FsPath("C:/game/"))
        assertEquals("C:/game/platypus/settings.json", files.settings.text)
    }

    @Test
    fun `用户目录这种没有盘符的根也拼得对`() {
        val files = ConfigFiles.under(FsPath("C:/Users/zero/.platypus"))
        assertEquals("C:/Users/zero/.platypus/platypus/accounts.json", files.accounts.text)
    }

    @Test
    fun `这些文件互不相同`() {
        val files = ConfigFiles.under(FsPath("C:/game"))
        val all = listOf(
            files.settings,
            files.instances,
            files.servers,
            files.accounts,
            files.manifestCache,
            files.modUpdates,
            files.launchHistory,
        )
        assertEquals(7, all.toSet().size)
    }

    @Test
    fun `同一份根算两次得到同一结果`() {
        assertEquals(ConfigFiles.under(FsPath("C:/game")), ConfigFiles.under(FsPath("C:/game")))
    }
}
