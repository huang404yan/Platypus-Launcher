package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 导航结构的检查。
 *
 * 2026-11-15 改成 PCL 那样的「顶部横排五项 + 左侧一列二级」：
 * 启动 / 下载 / 联机 / 设置 / 更多。实例与版本设置不再是顶部项，
 * 它们是压栈的副页面（[Overlay]），所以这里也顺带钉住「哪几页没有二级项」。
 */
class NavigationTest {

    @Test
    fun `顶部只有五项，顺序是启动下载联机设置更多`() {
        assertEquals(5, Page.entries.size, "顶部项一多就又回到竖排侧栏那种「什么都摆上来」")
        // 这里钉的是顺序（键的顺序），不是某一国文字：文字在 UiStrings 里，
        // 一页一页翻译时会改，顺序改不改是另一件事。
        assertEquals(
            listOf("启动", "下载", "联机", "设置", "更多"),
            Page.entries.map { UiStringsZhCn.pageName(it) },
        )
    }

    @Test
    fun `实例与版本设置不在顶部，是副页面`() {
        // 玩家心里只有五件事；实例是「挑一个版本」这个动作，进去回来即可。
        assertTrue(Page.entries.none { it.name.contains("INSTANCE") })
        assertTrue(Page.entries.none { it.name.contains("ABOUT") })
        assertTrue(Page.entries.none { it.name.contains("HELP") })
        // 副页面用一个密封接口收口，这里只钉两个实现都能构造出来
        val select: Overlay = Overlay.InstanceSelect
        val setup: Overlay = Overlay.InstanceSetup("1.20.1")
        assertTrue(select is Overlay.InstanceSelect)
        assertTrue(setup is Overlay.InstanceSetup)
    }

    @Test
    fun `下载页的二级项顺序与原版游戏在前`() {
        val subs = PAGE_SUB_TABS.getValue(Page.DOWNLOAD)
        assertEquals(DOWNLOAD_TAB_VANILLA, subs.first().id)
        assertTrue(subs.any { it.id == DOWNLOAD_TAB_MODS })
        assertTrue(subs.any { it.id == DOWNLOAD_TAB_DATAPACKS })
        assertTrue(subs.any { it.id == DOWNLOAD_TAB_SERVER })
    }

    @Test
    fun `每个二级项的 id 在同一个页面里不重复`() {
        PAGE_SUB_TABS.forEach { (page, subs) ->
            val ids = subs.map { it.id }
            assertEquals(ids.size, ids.distinct().size, page.name + " 的二级项 id 重复了")
        }
    }

    @Test
    fun `默认二级项是列表里的第一个`() {
        assertEquals(DOWNLOAD_TAB_VANILLA, defaultSubTab(Page.DOWNLOAD))
        assertEquals(SETTINGS_TAB_LAUNCH, defaultSubTab(Page.SETTINGS))
        assertEquals(MORE_TAB_HELP, defaultSubTab(Page.MORE))
    }

    @Test
    fun `启动与联机没有二级项`() {
        // 启动页左栏是身份 + 内存 + 版本，联机页自己用两栏切换，都不需要再挂一列。
        assertEquals("", defaultSubTab(Page.LAUNCH))
        assertEquals("", defaultSubTab(Page.LINK))
    }

    @Test
    fun `整合包页故意不带刷新按钮`() {
        val sub = PAGE_SUB_TABS.getValue(Page.DOWNLOAD).first { it.id == DOWNLOAD_TAB_MODPACK }
        // 整合包页没有本地清单可刷新，放一个点了没反应的按钮比不放更糟
        assertFalse(sub.refreshable)
    }

    @Test
    fun `服务端页也没有可刷新的清单`() {
        val sub = PAGE_SUB_TABS.getValue(Page.DOWNLOAD).first { it.id == DOWNLOAD_TAB_SERVER }
        assertFalse(sub.refreshable)
    }

    @Test
    fun `设置里没有独立的 Java 页，Java 跟在启动设置卡后面`() {
        val subs = PAGE_SUB_TABS.getValue(Page.SETTINGS)
        assertTrue(
            subs.none { it.id == "java" },
            "「这个版本用哪个 Java」与「本机装了哪些 Java」是同一件事，拆两页反而要来回切",
        )
        assertEquals(SETTINGS_TAB_LAUNCH, subs.first().id)
        assertEquals("启动设置", UiStringsZhCn.subName(subs.first()))
    }

    @Test
    fun `设置里有一项账号`() {
        val subs = PAGE_SUB_TABS.getValue(Page.SETTINGS)
        assertEquals(SETTINGS_TAB_ACCOUNT, subs[1].id, "账号紧跟「启动设置」：它决定「以谁的身份进游戏」")
        assertEquals("账号", UiStringsZhCn.subName(subs[1]))
        // 账号页没有远端清单可刷新，登录状态由页面自己重读
        assertFalse(subs[1].refreshable)
    }

    @Test
    fun `设置里的下载配置不叫下载，与顶栏下载中心分开`() {
        val subs = PAGE_SUB_TABS.getValue(Page.SETTINGS)
        val download = subs.first { it.id == SETTINGS_TAB_DOWNLOAD }
        assertEquals("下载设置", UiStringsZhCn.subName(download))
        assertEquals("Download settings", UiTexts.of(LauncherLanguage.EN_US).subName(download))
        assertTrue(subs.none { UiStringsZhCn.subName(it) == UiStringsZhCn.pageName(Page.DOWNLOAD) })
    }

    @Test
    fun `设置里的启动配置不叫启动，与顶栏启动页分开`() {
        val subs = PAGE_SUB_TABS.getValue(Page.SETTINGS)
        val launch = subs.first { it.id == SETTINGS_TAB_LAUNCH }
        val en = UiTexts.of(LauncherLanguage.EN_US)
        assertEquals("启动设置", UiStringsZhCn.subName(launch))
        assertEquals("Launch settings", en.subName(launch))
        assertEquals("启动", UiStringsZhCn.pageName(Page.LAUNCH))
        assertEquals("Launch", en.pageName(Page.LAUNCH))
        assertTrue(subs.none { UiStringsZhCn.subName(it) == UiStringsZhCn.pageName(Page.LAUNCH) })
        assertTrue(subs.none { en.subName(it) == en.pageName(Page.LAUNCH) })
    }

    @Test
    fun `启动设置可以刷新 Java 清单`() {
        val sub = PAGE_SUB_TABS.getValue(Page.SETTINGS).first { it.id == SETTINGS_TAB_LAUNCH }
        assertTrue(sub.refreshable)
    }

    @Test
    fun `更多下面是帮助关于与诊断和百宝箱`() {
        val subs = PAGE_SUB_TABS.getValue(Page.MORE)
        assertEquals(
            listOf(MORE_TAB_HELP, MORE_TAB_ABOUT, MORE_TAB_DIAG, MORE_TAB_TOOLBOX),
            subs.map { it.id },
        )
        assertEquals(
            listOf("帮助", "关于与鸣谢", "诊断", "百宝箱"),
            subs.map { UiStringsZhCn.subName(it) },
        )
    }

    @Test
    fun `更多下面不再有新闻二级入口`() {
        // H20：新闻卡片迁到启动页信息区，二级入口移除，避免两个入口各拉一份。
        val subs = PAGE_SUB_TABS.getValue(Page.MORE)
        assertTrue(subs.none { it.id == "news" }, "「更多」下不该再有新闻入口")
    }

    @Test
    fun `界面和其他两页仍然不带刷新按钮`() {
        val settings = PAGE_SUB_TABS.getValue(Page.SETTINGS)
        for (id in listOf(SETTINGS_TAB_ACCOUNT, SETTINGS_TAB_UI, SETTINGS_TAB_OTHER)) {
            assertFalse(settings.first { it.id == id }.refreshable, id + " 没有远端清单可刷新")
        }
    }

    @Test
    fun `每个二级项都有中文名`() {
        PAGE_SUB_TABS.values.flatten().forEach {
            assertTrue(UiStringsZhCn.subName(it).isNotBlank(), it.id + " 没有名字")
        }
    }

    @Test
    fun `两套语言下每一项都说得出话`() {
        // 穷尽 here() 已经保证了「不会漏翻」，这一条拦的是另一种滑头：
        // 键在、值是空串。空串等于用户看到一片空白，比漏翻更难发现。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            Page.entries.forEach { page ->
                assertTrue(strings.pageName(page).isNotBlank(), page.name + " 在 " + language.id + " 下没有名字")
            }
            PAGE_SUB_TABS.values.flatten().forEach { sub ->
                assertTrue(strings.subName(sub).isNotBlank(), sub.id + " 在 " + language.id + " 下没有名字")
            }
            UiMode.entries.forEach { mode ->
                assertTrue(strings.modeName(mode).isNotBlank(), mode.id + " 在 " + language.id + " 下没有名字")
            }
        }
    }

    @Test
    fun `英文下确实换了话，不是把中文抄了一遍`() {
        // 两套实现长得很像，容易在其中一套里复制粘贴完忘了改。
        // 只比对一级项与模式名：这两组是纯功能词，任何语言下都不该撞车。
        val zh = UiTexts.of(LauncherLanguage.ZH_CN)
        val en = UiTexts.of(LauncherLanguage.EN_US)
        assertEquals(zh.pageName(Page.SETTINGS) != en.pageName(Page.SETTINGS), true)
        assertEquals(zh.modeName(UiMode.SIMPLE) != en.modeName(UiMode.SIMPLE), true)
    }
}
