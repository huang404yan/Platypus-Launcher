package io.github.huang404yan.platypus.core.engine.i18n

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.CreditKind
import io.github.huang404yan.platypus.core.Credits
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.engine.modpack.ModpackMeta
import io.github.huang404yan.platypus.core.engine.modpack.ModpackParse
import io.github.huang404yan.platypus.core.engine.guide.EmptyGuide
import io.github.huang404yan.platypus.core.engine.server.ServerAdvice
import io.github.huang404yan.platypus.core.engine.server.PlayerLookupKind
import io.github.huang404yan.platypus.core.engine.server.PropertyGroups
import io.github.huang404yan.platypus.core.engine.server.ServerPlayers
import io.github.huang404yan.platypus.core.engine.server.ServerProperties
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.download.DownloadFailure
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureKind
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/**
 * 文案表本身的两条底线。
 *
 * 这个文件故意不知道界面上有哪几页、哪几个二级项：它只保证「每一份实现都说得出话」
 * 与「两份实现真的不一样」。页面与键的对应关系在 ui 层的测试里核对。
 */
class UiStringsTest {

    @Test
    fun 每种语言拿到的是自己那份实现() {
        // 加第三种语言时，UiTexts.of 的 when 会逼着补一份实现，这条拦的是另一种错：
        // 两份枚举项都接到同一个 object 上（复制粘贴漏改），于是切语言什么都不变。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            assertTrue(strings === UiTexts.of(language), language.id + " 每次拿到的不是同一份")
        }
        val implementations = LauncherLanguage.entries.map { UiTexts.of(it) }.toSet()
        assertEquals(
            LauncherLanguage.entries.size,
            implementations.size,
            "有两种语言接到了同一份实现上",
        )
    }

    @Test
    fun 每个键在每种语言下都说得出话() {
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            UiText.entries.forEach { key ->
                val text = strings[key]
                // 穷尽 when 只保证「有分支」，拦不住写成空串。空串在界面上就是一片空白，
                // 比漏翻更难发现 —— 所以在这里拦。
                assertTrue(text.isNotBlank(), key.name + " 在 " + language.id + " 下是空的")
                assertEquals(text, text.trim(), key.name + " 在 " + language.id + " 下带了首尾空白")
            }
        }
    }

    @Test
    fun 两种语言确实不一样() {
        // 两套实现长得很像，最容易出的错是复制粘贴完忘了改。
        // 只挑纯功能词比对；页面名之类偶尔撞车（Launch / Launch）是正常的。
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val mustDiffer = listOf(
            UiText.PAGE_SETTINGS,
            UiText.PAGE_MORE,
            UiText.SUB_MODPACK,
            UiText.SUB_SETTINGS_OTHER,
            UiText.MODE_FULL,
            UiText.MODE_SIMPLE,
            UiText.LANGUAGE_TITLE,
            UiText.LANGUAGE_FOLLOW_SYSTEM,
            UiText.SHORTCUT_CLOSE_TOP,
            // 百宝箱：整页都是给用户看的话，两套里没有一句该长一样。
            UiText.TOOLBOX_TITLE,
            UiText.TOOLBOX_INTRO,
            UiText.TOOLBOX_JUNK_TITLE,
            UiText.TOOLBOX_JUNK_HINT,
            UiText.TOOLBOX_JUNK_NO_INSTANCE,
            UiText.TOOLBOX_JUNK_SCANNING,
            UiText.TOOLBOX_JUNK_NOT_SCANNED,
            UiText.TOOLBOX_JUNK_EMPTY,
            UiText.TOOLBOX_JUNK_SCANNING_SHORT,
            UiText.TOOLBOX_JUNK_RESCAN,
            UiText.TOOLBOX_JUNK_CLEANING,
            UiText.TOOLBOX_JUNK_CLEAN,
            UiText.TOOLBOX_JUNK_KEEP_NOTE,
            UiText.TOOLBOX_JUNK_CANCELLED,
            UiText.TOOLBOX_JUNK_TARGET_MISSING,
            UiText.TOOLBOX_JUNK_TARGET_EMPTY,
            UiText.TOOLBOX_SPACE_TITLE,
            UiText.TOOLBOX_SPACE_HINT,
            UiText.TOOLBOX_SPACE_ANALYZING,
            UiText.TOOLBOX_SPACE_NOT_ANALYZED,
            UiText.TOOLBOX_SPACE_EMPTY,
            UiText.TOOLBOX_SPACE_ANALYZING_SHORT,
            UiText.TOOLBOX_SPACE_REANALYZE,
            UiText.TOOLBOX_SPACE_FOOTNOTE,
            UiText.TOOLBOX_CONFIRM_TITLE,
            UiText.TOOLBOX_CONFIRM_BODY,
            UiText.TOOLBOX_CONFIRM_DELETE,
            UiText.TOOLBOX_CONFIRM_CANCEL,
            UiText.TOOLBOX_PICKER_LABEL,
            UiText.TOOLBOX_PICKER_PLACEHOLDER,
            UiText.TOOLBOX_LAYOUT_ISOLATED,
            UiText.TOOLBOX_LAYOUT_SHARED,
            UiText.TOOLBOX_CLEAN_NOTHING,
        )
        mustDiffer.forEach { key ->
            assertTrue(zh[key] != en[key], key.name + " 两种语言写成了一样的字：" + zh[key])
        }
    }

    @Test
    fun 带参数的那句话两种语言都带得进页面名() {
        // goTo 是这一层唯一把变量拼进句子的地方。中文用「」，英文用 “”。
        // 钉住的是「拼得进去」，不是具体用哪种括号 —— 换括号不该红。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val page = strings[UiText.PAGE_SETTINGS]
            val sentence = strings.goTo(page)
            assertTrue(sentence.contains(page), language.id + " 的 goTo 没带进页面名：" + sentence)
            assertTrue(sentence.length > page.length, language.id + " 的 goTo 只有页面名")
        }
    }

    @Test
    fun 百宝箱带数字的句子两种语言都把数字带进去了() {
        // 这几句在界面上的形态是「12 个文件 · 3.2 MB」与「12 files · 3.2 MB total」。
        // 断言的是「数字没丢」和「单位没翻译」，不是具体措辞 —— 改文案不该红。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)

            val line = strings.junkLine(12, "3.2 MB", truncated = false)
            assertTrue(line.contains("12"), language.id + " 的 junkLine 丢了文件数：" + line)
            assertTrue(line.contains("3.2 MB"), language.id + " 的 junkLine 丢了体积：" + line)
            assertTrue(!line.contains("超过上限") && !line.contains("over the cap"), "没截断却说了截断：" + line)
            assertTrue(
                strings.junkLine(12, "3.2 MB", truncated = true) != line,
                language.id + " 的 junkLine 在截断与不截断时说的一样",
            )

            val summary = strings.junkSummary(12, "3.2 MB", truncated = false)
            assertTrue(summary.contains("12") && summary.contains("3.2 MB"), language.id + " 的 junkSummary：" + summary)

            val space = strings.spaceSummary("3.2 MB", truncated = false)
            assertTrue(space.contains("3.2 MB"), language.id + " 的 spaceSummary 丢了体积：" + space)

            val hidden = strings.spaceHidden(3)
            assertTrue(hidden.contains("3"), language.id + " 的 spaceHidden 丢了条目数：" + hidden)

            val body = strings.confirmBody(12, "3.2 MB")
            assertTrue(body.contains("12") && body.contains("3.2 MB"), language.id + " 的 confirmBody：" + body)

            val root = strings.rootPath("C:/game")
            assertTrue(root.contains("C:/game"), language.id + " 的 rootPath 丢了路径：" + root)
        }
    }

    @Test
    fun 实例详情带数字的句子两种语言都把数字带进去了() {
        // 这一页的句子大半带一个数或一条路径（合并了几个文件、清单有几条、占了多大）。
        // 断言的是「数没丢、路径没丢」，不钉具体措辞 —— 改文案不该红。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)

            val game = strings.gameLine("1.20.1", "Fabric 0.15")
            assertTrue(game.contains("1.20.1") && game.contains("Fabric 0.15"), language.id + " 的 gameLine：" + game)
            // 没装加载器时不该多出一截「加载器 null」。
            assertTrue(!strings.gameLine("1.20.1", null).contains("null"), language.id + " 的 gameLine 带进了 null")

            val merge = strings.mergeDone(3, "C:/game")
            assertTrue(merge.contains("3") && merge.contains("C:/game"), language.id + " 的 mergeDone：" + merge)
            val partial = strings.mergePartial(2, 1, 4)
            assertTrue(
                partial.contains("2") && partial.contains("1") && partial.contains("4"),
                language.id + " 的 mergePartial 丢了其中一个数：" + partial,
            )

            val files = strings.fileCountLine(5, "3.2 MB")
            assertTrue(files.contains("5") && files.contains("3.2 MB"), language.id + " 的 fileCountLine：" + files)

            val progress = strings.repairProgress(3, 10, "1.2 MB", "5.0 MB")
            assertTrue(
                progress.contains("3") && progress.contains("10") &&
                    progress.contains("1.2 MB") && progress.contains("5.0 MB"),
                language.id + " 的 repairProgress：" + progress,
            )

            val header = strings.packListHeader(strings[UiText.DETAIL_RESOURCEPACKS], 4)
            assertTrue(header.contains("4"), language.id + " 的 packListHeader 丢了条目数：" + header)

            val missing = strings.dirUsageLine(exists = false, fileCount = 0, size = "0 B")
            assertEquals(strings[UiText.DETAIL_NONE], missing, language.id + " 的空目录没走「没有」那条")
            val used = strings.dirUsageLine(exists = true, fileCount = 5, size = "3.2 MB")
            assertTrue(used.contains("5") && used.contains("3.2 MB"), language.id + " 的 dirUsageLine：" + used)

            val dirs = strings.pendingDirsLine(listOf("mods", "saves"))
            assertTrue(dirs.contains("mods") && dirs.contains("saves"), language.id + " 的 pendingDirsLine：" + dirs)

            // 共用说明只在关着隔离时有；开着隔离时不能凭空多一句。
            assertEquals("", strings.sharedSuffix(isolated = true), language.id + " 的 sharedSuffix 开着隔离还说话")
            assertTrue(strings.sharedSuffix(isolated = false).isNotBlank(), language.id + " 的 sharedSuffix 是空的")
        }
    }

    @Test
    fun 实例详情的英文按单复数变() {
        // 中文永远说「1 个」，英文得说「1 file」。这条钉的是实现里真做了单复数。
        val en = UiStringsEnUs
        assertEquals("1 file", en.installedCount(1), "单个文件没有用单数")
        assertEquals("2 files", en.installedCount(2), "两个文件没有用复数")
        assertTrue(en.moreProblems(1).startsWith("1 file "), "还有一条时没有用单数：" + en.moreProblems(1))
        assertTrue(en.repairButton(2).contains("2 files"), "要补两个时没有用复数：" + en.repairButton(2))
    }

    @Test
    fun 英文的清理结果按单复数变() {
        // 中文永远说「1 个文件」，英文得说「1 file」。这条钉的是实现里真的做了单复数，
        // 而不是把 "files" 硬拼上去。
        val en = UiStringsEnUs
        assertTrue(en.cleanResult(1, "2.0 KB", 0).contains("1 file "), "单个文件没有用单数")
        assertTrue(en.cleanResult(2, "2.0 KB", 0).contains("2 files"), "两个文件没有用复数")
        assertTrue(en.cleanResult(2, "2.0 KB", 1).contains("1 file was"), "一个没删成时单数与 was 不对")
        assertTrue(en.cleanResult(2, "2.0 KB", 2).contains("2 files were"), "两个没删成时复数与 were 不对")
        // 一个都没删成时说的是「没什么可清的」，两种语言都得是那句短话。
        assertEquals(en[UiText.TOOLBOX_CLEAN_NOTHING], en.cleanResult(0, "0 B", 3))
    }
@Test
    fun 实例页带数字的句子两种语言都把数字带进去了() {
        // 实例页的半句话都夹着数、路径或名字，拼漏一处就会变成「已登记 … 个实例」。
        // 断言数没丢、分支没串（登记全部 vs 只登记搜到的、跟随默认 vs 手填），不钉措辞。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)

            val one = strings.registeredOne("1.20.1 生存")
            assertTrue(one.contains("1.20.1 生存"), language.id + " 的 registeredOne 丢了实例名：" + one)
            val noJava = strings.registeredOneNeedsJava("1.20.1", "21")
            assertTrue(noJava.contains("1.20.1") && noJava.contains("21"), language.id + " 的 registeredOneNeedsJava：" + noJava)

            val count = strings.registeredCount(3)
            assertTrue(count.contains("3"), language.id + " 的 registeredCount 丢了数量：" + count)
            val partial = strings.registeredPartial(3, 2, "磁盘满了")
            assertTrue(
                partial.contains("3") && partial.contains("2") && partial.contains("磁盘满了"),
                language.id + " 的 registeredPartial 丢了其中一个数或原因：" + partial,
            )

            assertEquals(
                strings[UiText.INSTANCE_REGISTER_ALL],
                strings.registerAllButton(filtered = false, count = 4).substringBefore("（").substringBefore(" ("),
                language.id + " 的 registerAllButton 没走「全部登记」那条",
            )
            assertEquals(
                strings[UiText.INSTANCE_REGISTER_ALL_FILTERED],
                strings.registerAllButton(filtered = true, count = 4).substringBefore("（").substringBefore(" ("),
                language.id + " 的 registerAllButton 没走「只登记搜到的」那条",
            )

            val counts = strings.instanceCountLine(false, 4, 9, 5, 4, 2)
            assertTrue(
                counts.contains("4") && counts.contains("9") && counts.contains("5") && counts.contains("2"),
                language.id + " 的 instanceCountLine 丢了其中一个数：" + counts,
            )
            // 没有提示时不该多出一个「0 条提示」。
            assertTrue(
                !strings.instanceCountLine(false, 4, 9, 5, 4, 0).contains("0"),
                language.id + " 的 instanceCountLine 在没提示时多说了话",
            )

            val built = strings.builtHint("1.20.1", 4096)
            assertTrue(built.contains("1.20.1") && built.contains("4096"), language.id + " 的 builtHint：" + built)
            val created = strings.createdInstance("1.20.1", 42L)
            assertTrue(created.contains("1.20.1") && created.contains("42"), language.id + " 的 createdInstance：" + created)

            val memory = strings.cardMemoryLine(2048, followsDefault = true, registered = false)
            assertTrue(memory.contains("2048"), language.id + " 的 cardMemoryLine 丢了内存：" + memory)
            assertTrue(
                strings.cardMemoryLine(2048, followsDefault = true, registered = true) !=
                    strings.cardMemoryLine(2048, followsDefault = false, registered = true),
                language.id + " 的 cardMemoryLine 没区分「跟随默认」",
            )
            assertTrue(
                strings.cardMemoryLine(2048, followsDefault = true, registered = true) !=
                    strings.cardMemoryLine(2048, followsDefault = true, registered = false),
                language.id + " 的 cardMemoryLine 没区分「已登记」",
            )

            val files = strings.deleteFileLine(12, "3.2 MB")
            assertTrue(files.contains("12") && files.contains("3.2 MB"), language.id + " 的 deleteFileLine：" + files)
            assertTrue(
                strings.deleteSavesLine(3, "1.0 MB", deleteToo = true) !=
                    strings.deleteSavesLine(3, "1.0 MB", deleteToo = false),
                language.id + " 的 deleteSavesLine 两种选择说成了一样的话",
            )

            val version = strings.cardVersionLine("1.20.1", "Fabric 0.15")
            assertTrue(version.contains("1.20.1") && version.contains("Fabric 0.15"), language.id + " 的 cardVersionLine：" + version)
            assertTrue(!strings.cardVersionLine("1.20.1", null).contains("null"), language.id + " 的 cardVersionLine 带进了 null")

            val progress = strings.installProgressLine("下载游戏文件", "mods", 45)
            assertTrue(progress.contains("下载游戏文件") && progress.contains("mods") && progress.contains("45"), language.id + " 的 installProgressLine：" + progress)
            assertTrue(!strings.installProgressLine("下载游戏文件", "", null).contains("null"), language.id + " 的 installProgressLine 带进了 null")

            // 还原/复制后登记失败那句必须带前导空格：它接在上一句后面。
            assertTrue(
                strings.filesKeptNotRegistered("磁盘满了").startsWith(" "),
                language.id + " 的 filesKeptNotRegistered 没有前导空格",
            )
            assertTrue(strings.dirMissingLine("C:/game").startsWith(" "), language.id + " 的 dirMissingLine 没有前导空格")
            assertTrue(strings.savesKeptAt("C:/game/saves").startsWith(" "), language.id + " 的 savesKeptAt 没有前导空格")
        }
    }

    @Test
    fun 模组区的数量说法跟着单复数走() {
        val en = UiStringsEnUs
        assertTrue(en.modCountLine(1, 1, 0).contains("1 mod installed"), "一个模组没有用单数：" + en.modCountLine(1, 1, 0))
        assertTrue(en.modCountLine(3, 2, 1).contains("3 mods installed"), "三个模组没有用复数：" + en.modCountLine(3, 2, 1))
        assertTrue(en.modDisabledHeader(1).contains("1 mod disabled"), "停用分组没用单数：" + en.modDisabledHeader(1))
        assertTrue(en.modDisabledHeader(2).contains("2 mods disabled"), "停用分组没用复数：" + en.modDisabledHeader(2))
        assertTrue(en.modUpdateSelected(1).contains("1 selected mod"), "选中一个没用单数：" + en.modUpdateSelected(1))
        assertTrue(en.modUpdateSelected(2).contains("2 selected mods"), "选中两个没用复数：" + en.modUpdateSelected(2))
        assertTrue(en.modAdoptSummary(1, 0, 0).contains("Copied 1 mod "), "搬一个没用单数：" + en.modAdoptSummary(1, 0, 0))
        assertTrue(en.modConflictTitle(1).contains("1 conflict"), "一条冲突没用单数：" + en.modConflictTitle(1))
        assertTrue(en.modConflictTitle(2).contains("2 conflicts"), "两条冲突没用复数：" + en.modConflictTitle(2))

        // 一个都没失败时不该多出一句「0 个失败」。
        assertTrue(!en.modBatchDone(3, 0).contains("failed"), "批量更新全成功却提了失败：" + en.modBatchDone(3, 0))
        assertTrue(en.modBatchDone(3, 1).contains("1 mod failed"), "批量更新失败数没说清楚：" + en.modBatchDone(3, 1))

        // 并列项的分隔符是语言自己的：中文全角分号，英文半角加分号空格。
        assertEquals("；", UiStringsZhCn.listSeparator(), "中文并列分隔符不对")
        assertEquals("; ", en.listSeparator(), "英文并列分隔符不对")
    }

    @Test
    fun 实例页的英文按单复数变() {
        val en = UiStringsEnUs
        assertEquals("1 instance", en.sectionCount(1), "单个实例没有用单数")
        assertEquals("2 instances", en.sectionCount(2), "两个实例没有用复数")
        assertTrue(en.manifestCountLine(1).startsWith("1 version"), "一个版本没有用单数：" + en.manifestCountLine(1))
        assertTrue(en.manifestCountLine(2).startsWith("2 versions"), "两个版本没有用复数：" + en.manifestCountLine(2))
        assertTrue(en.deleteFileLine(1, "1.0 KB").startsWith("1 file"), "单个文件没有用单数")
        assertTrue(en.deleteFileLine(2, "1.0 KB").startsWith("2 files"), "两个文件没有用复数")
    }

    @Test
    fun 存档页的数量说法跟着单复数走() {
        val en = UiStringsEnUs
        assertEquals("1 world, 1.2 MB in total.", en.savesWorldsSummary(1, "1.2 MB"), "一个世界没有用单数")
        assertEquals("3 worlds, 8.0 MB in total.", en.savesWorldsSummary(3, "8.0 MB"), "三个世界没有用复数")
        assertEquals("1 backup, all in C:/game/platypus/saves-backup", en.savesBackupSummary(1, "C:/game/platypus/saves-backup"), "一份备份没有用单数")
        assertEquals("2 backups, all in C:/game", en.savesBackupSummary(2, "C:/game"), "两份备份没有用复数")
        assertEquals("Restored: World (1 file).", en.savesRestoreDone("World", 1), "还原一个文件没有用单数")
        assertEquals("Restored: World (12 files).", en.savesRestoreDone("World", 12), "还原十二个文件没有用复数")
        assertEquals("Imported: World (1 file).", en.savesImportDone("World", 1), "导入一个文件没有用单数")
        assertEquals("1 file", en.savesFileCount(1), "单个文件没有用单数")
        assertEquals("2 files", en.savesFileCount(2), "两个文件没有用复数")

        // 带参句子两种语言都得把世界名、路径、大小原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            val scope = strings.savesScopeLine("C:/game/saves", isolated = true)
            assertTrue(scope.contains("C:/game/saves"), id + " 的 savesScopeLine 丢了路径：" + scope)
            val delete = strings.savesDeleteBody("Old World", "3.4 MB")
            assertTrue(delete.contains("Old World") && delete.contains("3.4 MB"), id + " 的 savesDeleteBody 丢了名字或大小：" + delete)
            val restore = strings.savesRestoreBody("2026-12-05 16:00", "2.0 MB")
            assertTrue(restore.contains("2026-12-05 16:00") && restore.contains("2.0 MB"), id + " 的 savesRestoreBody 丢了时间或大小：" + restore)
            val unreadable = strings.savesEditUnreadable("C:/game/saves/world/level.dat")
            assertTrue(unreadable.endsWith("C:/game/saves/world/level.dat"), id + " 的 savesEditUnreadable 没接上路径：" + unreadable)
            // 上一句接在「写进去了，但读不回来：」后面，英文要空一格、中文不用。
            assertEquals(
                strings[UiText.SAVES_WRITE_UNREADABLE] + (if (language == LauncherLanguage.ZH_CN) "" else " ") + "x.dat",
                strings.savesEditUnreadable("x.dat"),
                id + " 的 savesEditUnreadable 分隔不对",
            )
            // 设置摘要里的游戏模式名也得跟着语言走，不许漏成电话号码。
            val summary = strings.savesSettingsSummary("Old World", 1, 3, hardcore = true)
            assertTrue(summary.contains("Old World"), id + " 的 savesSettingsSummary 丢了世界名：" + summary)
            assertTrue(
                summary.contains(strings.savesGameTypeLabel(1)!!) && summary.contains(strings.savesDifficultyLabel(3)!!),
                id + " 的 savesSettingsSummary 丢了模式名或难度名：" + summary,
            )
        }
    }

    @Test
    fun 下载页的英文按单复数变() {
        val en = UiStringsEnUs
        assertEquals("1 version", en.downloadsVersionCount(1), "一个版本没有用单数")
        assertEquals("9 versions", en.downloadsVersionCount(9), "九个版本没有用复数")
        assertEquals("1.20.1 (1 version available)", en.downloadsLoaderPicked("1.20.1", 1), "一个可选没有用单数")
        assertEquals("1.20.1 (7 versions available)", en.downloadsLoaderPicked("1.20.1", 7), "七个可选没有用复数")

        // 带参句子两种语言都得把加载器名、版本号、数字原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            val picked = strings.downloadsLoaderPicked("0.15.0", 3)
            assertTrue(picked.contains("0.15.0") && picked.contains("3"), id + " 的 downloadsLoaderPicked 丢了版本号或数字：" + picked)
            val failed = strings.downloadsLoaderFailed("Fabric")
            assertTrue(failed.contains("Fabric"), id + " 的 downloadsLoaderFailed 丢了加载器名：" + failed)
            val title = strings.downloadsRowTitle("Quilt")
            assertTrue(title.contains("Quilt"), id + " 的 downloadsRowTitle 丢了加载器名：" + title)
            // 安装按钮在没勾加载器时是「一键安装」，勾了就把名字接上去。
            assertTrue(strings.downloadsInstallButton(null).isNotBlank(), id + " 的一键安装按钮空着")
            assertTrue(strings.downloadsInstallButton("Forge").contains("Forge"), id + " 的安装按钮丢了加载器名")
            // 卡住那句话要把步骤名和原因都带上。
            val stuck = strings.downloadsFailedLine("步骤名", "原因")
            assertTrue(stuck.contains("步骤名") && stuck.contains("原因"), id + " 的 downloadsFailedLine 丢了步骤或原因：" + stuck)
        }
    }

    @Test
    fun 服务端页的英文按单复数与语种变() {
        val en = UiStringsEnUs
        assertEquals("1 version", en.serverVersionCount(1), "一个版本没有用单数")
        assertEquals("9 versions", en.serverVersionCount(9), "九个版本没有用复数")

        // 带参句子两种语言都得把入参原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            val registry = strings.serverRegistryTitle(3)
            assertTrue(registry.contains("3"), id + " 的 serverRegistryTitle 丢了数量：" + registry)
            val memory = strings.serverMemoryLine(2048)
            assertTrue(memory.contains("2048"), id + " 的 serverMemoryLine 丢了内存数：" + memory)
            val dir = strings.serverDirLine("/tmp/srv")
            assertTrue(dir.contains("/tmp/srv"), id + " 的 serverDirLine 丢了目录：" + dir)
            val script = strings.serverStartScriptLine("start.sh")
            assertTrue(script.contains("start.sh"), id + " 的 serverStartScriptLine 丢了脚本名：" + script)
            val opening = strings.serverOpenedPath("/tmp/srv")
            assertTrue(opening.isNotBlank(), id + " 的 serverOpenedPath 空着")
            val preparing = strings.serverPreparingLine("Paper", "1.20.1")
            assertTrue(
                preparing.contains("Paper") && preparing.contains("1.20.1"),
                id + " 的 serverPreparingLine 丢了加载器名或版本号：" + preparing,
            )
            val task = strings.serverTaskTitle("Paper", "1.20.1")
            assertTrue(
                task.contains("Paper") && task.contains("1.20.1"),
                id + " 的 serverTaskTitle 丢了加载器名或版本号：" + task,
            )
            val forgot = strings.serverForgotten("我的服")
            assertTrue(forgot.contains("我的服"), id + " 的 serverForgotten 丢了名字：" + forgot)
            val failed = strings.serverRegistrySaveFailed("磁盘满了")
            assertTrue(failed.contains("磁盘满了"), id + " 的 serverRegistrySaveFailed 丢了原因：" + failed)
            val count = strings.serverVersionCount(7)
            assertTrue(count.contains("7"), id + " 的 serverVersionCount 丢了数量：" + count)
            val fallback = strings.serverManifestFallback("超时")
            assertTrue(fallback.contains("超时"), id + " 的 serverManifestFallback 丢了原始信息：" + fallback)
        }
    }

    @Test
    fun 账号页的英文按语序与语种变() {
        val en = UiStringsEnUs
        // 倒计时是「前缀 + 秒数 + 后缀」拼出来的，中英语序相反，这里钉住两边都把秒数带出去。
        val left = en.accountCodeRemaining(12)
        assertTrue(left.contains("12"), "英文倒计时丢了秒数：" + left)
        assertTrue(!left.contains("还剩"), "英文倒计时里混进了中文：" + left)
        // 秒数归零时两边都只说后半句，那句话来自同一个键。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            assertEquals(
                strings[UiText.ACCOUNT_CODE_NO_WAIT],
                strings.accountCodeRemaining(0),
                language.id + " 的倒计时归零后没有退回那句无秒数的话",
            )
        }

        // 重新登录与首次登录是两种说法，别让两个分支接到同一句上。
        assertEquals(2, setOf(en.accountLoginDone(false, "Steve"), en.accountLoginDone(true, "Steve")).size)
        assertEquals(2, setOf(en.accountLoginFailed(false, "超时"), en.accountLoginFailed(true, "超时")).size)

        // 带参句子两种语言都得把入参原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            val authlib = strings.accountAuthlibNote("/games/mc/platypus/authlib")
            assertTrue(authlib.contains("/games/mc/platypus/authlib"), id + " 的 accountAuthlibNote 丢了路径：" + authlib)
            val done = strings.accountLoginDone(false, "Steve")
            assertTrue(done.contains("Steve"), id + " 的 accountLoginDone 丢了名字：" + done)
            val reloginDone = strings.accountLoginDone(true, "Steve")
            assertTrue(reloginDone.contains("Steve"), id + " 的 accountLoginDone 重新登录分支丢了名字：" + reloginDone)
            val failed = strings.accountLoginFailed(false, "超时")
            assertTrue(failed.contains("超时"), id + " 的 accountLoginFailed 丢了原因：" + failed)
            val externalDone = strings.accountExternalLoginDone("Alex")
            assertTrue(externalDone.contains("Alex"), id + " 的 accountExternalLoginDone 丢了名字：" + externalDone)
            val externalFailed = strings.accountExternalLoginFailed("密码错")
            assertTrue(externalFailed.contains("密码错"), id + " 的 accountExternalLoginFailed 丢了原因：" + externalFailed)
            val removed = strings.accountRemoved("Steve")
            assertTrue(removed.contains("Steve"), id + " 的 accountRemoved 丢了名字：" + removed)
            val removeFailed = strings.accountRemoveFailed("文件被占")
            assertTrue(removeFailed.contains("文件被占"), id + " 的 accountRemoveFailed 丢了原因：" + removeFailed)
            val current = strings.accountCurrentLine("离线模式（Dev）")
            assertTrue(current.contains("离线模式（Dev）"), id + " 的 accountCurrentLine 丢了内容：" + current)
            val server = strings.accountServerLine("https://littleskin.cn/api/yggdrasil")
            assertTrue(server.contains("https://littleskin.cn/api/yggdrasil"), id + " 的 accountServerLine 丢了地址：" + server)
            val microsoft = strings.accountMicrosoftLine("00000000-0000-0000-0000-000000000000")
            assertTrue(microsoft.contains("00000000-0000-0000-0000-000000000000"), id + " 的 accountMicrosoftLine 丢了 uuid：" + microsoft)
            val last = strings.accountLastLoginLine("2026-12-06 10:51", strings[UiText.ACCOUNT_OWNS_GAME])
            assertTrue(last.contains("2026-12-06 10:51"), id + " 的 accountLastLoginLine 丢了时间：" + last)
            assertTrue(last.contains(strings[UiText.ACCOUNT_OWNS_GAME]), id + " 的 accountLastLoginLine 丢了持有状态：" + last)
        }
    }

    @Test
    fun 模组页的英文按分隔符与语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 并列多个名字时，分隔符本身就是语言的一部分：中文是顿号，英文是逗号加空格。
        assertEquals("Sodium、JEI", zh.modsNameList(listOf("Sodium", "JEI")))
        assertEquals("Sodium, JEI", en.modsNameList(listOf("Sodium", "JEI")))
        // 失败原因跟在模组名后面是括号补充，全角半角也得跟着语言走。
        assertEquals("Sodium（超时）", zh.modsFailReason("Sodium", "超时"))
        assertEquals("Sodium (超时)", en.modsFailReason("Sodium", "超时"))
        // 进度括号同理；比例未知时只说阶段。
        assertEquals("（下载 42%）", zh.modsProgressDetail("下载", 42))
        assertEquals("(下载 42%)", en.modsProgressDetail("下载", 42))
        assertEquals("（下载）", zh.modsProgressDetail("下载", null))
        assertEquals("(下载)", en.modsProgressDetail("下载", null))
        assertTrue(!en.modsProgressDetail("下载", 7).contains("（"), "英文进度里混进了全角括号")

        // 带参句子两种语言都得把入参原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("modsScanUnreadable", strings.modsScanUnreadable("/games/mc"), "/games/mc")
            must("modsDepLookupFailed", strings.modsDepLookupFailed("Sodium", "连不上"), "Sodium", "连不上")
            must("modsInstallFailed", strings.modsInstallFailed("Sodium", "连不上"), "Sodium", "连不上")
            must("modsInstallCancelled", strings.modsInstallCancelled("Sodium"), "Sodium")
            must(
                "modsInstalledInto",
                strings.modsInstalledInto("主世界", "Sodium", "0.5.8", "1.2 MB"),
                "主世界",
                "Sodium",
                "0.5.8",
                "1.2 MB",
            )
            must("modsTailRequired", strings.modsTailRequired(3), "3")
            must("modsTailOptional", strings.modsTailOptional(4), "4")
            must("modsTailIncompatible", strings.modsTailIncompatible(5), "5")
            must("modsTailEmbedded", strings.modsTailEmbedded(6), "6")
            must("modsDepsInstalled", strings.modsDepsInstalled(2, "Sodium、JEI"), "2", "Sodium")
            must("modsDepsMissing", strings.modsDepsMissing(3, "JEI"), "3", "JEI")
            must("modsDepsInstallFailed", strings.modsDepsInstallFailed("连不上"), "连不上")
            must("modsDroppedNonJar", strings.modsDroppedNonJar(3), "3")
            must("modsCopying", strings.modsCopying("sodium.jar"), "sodium.jar")
            must("modsLoaderLine", strings.modsLoaderLine("Fabric"), "Fabric")
            must("modsInstalling", strings.modsInstalling("sodium", "（下载 42%）"), "sodium", "42")
            must("modsPickInstanceTitle", strings.modsPickInstanceTitle(7), "7")
            must("modsInstanceChip", strings.modsInstanceChip("主世界", "1.21.4", "Fabric"), "主世界", "1.21.4", "Fabric")
            must("modsDownloadCount", strings.modsDownloadCount("12.3 万"), "12.3 万")
            must("modsAuthor", strings.modsAuthor("jellysquid"), "jellysquid")
            must("modsDepsRequiredTitle", strings.modsDepsRequiredTitle(2), "2")
            must("modsDepRequiredBy", strings.modsDepRequiredBy("Sodium、JEI"), "Sodium")
            must("modsOptionalTitle", strings.modsOptionalTitle(3), "3")
            must("modsDepSuggestedBy", strings.modsDepSuggestedBy("Sodium"), "Sodium")
            must("modsBlockingTitle", strings.modsBlockingTitle(4), "4")
            must("modsDepDeclaredBy", strings.modsDepDeclaredBy("Sodium"), "Sodium")
            must("modsEmbeddedTitle", strings.modsEmbeddedTitle(5), "5")
            must("modsDepBundledBy", strings.modsDepBundledBy("Sodium"), "Sodium")
            must("modsSkippedTitle", strings.modsSkippedTitle(6), "6")
            must("modsDepRequiredByShort", strings.modsDepRequiredByShort("Sodium"), "Sodium")
        }
    }

    @Test
    fun 整合包页的英文按句式与语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 时长三段各说各的话：中文用「秒 / 分 / 小时」，英文一律缩写，空格位置也不同。
        assertEquals("90 秒", zh.modpackDurationSeconds(90))
        assertEquals("90 seconds", en.modpackDurationSeconds(90))
        assertEquals("3 分 5 秒", zh.modpackDurationMinutes(3, 5))
        assertEquals("3 min 5 s", en.modpackDurationMinutes(3, 5))
        assertEquals("2 小时 7 分", zh.modpackDurationHours(2, 7))
        assertEquals("2 h 7 min", en.modpackDurationHours(2, 7))
        // 包名跟在文件数后面是括号补充：中文全角，英文半角且空一格；没有包名时都不留括号。
        assertEquals("12 个文件要下载（Sodium）", zh.modpackRemoteFileCount(12, "Sodium"))
        assertEquals("12 files to download (Sodium)", en.modpackRemoteFileCount(12, "Sodium"))
        assertEquals("12 个文件要下载", zh.modpackRemoteFileCount(12, ""))
        assertEquals("12 files to download", en.modpackRemoteFileCount(12, ""))
        // 「装齐没装齐」是同一句话的两个开头，不是两句话。
        assertEquals("导入完成：主世界", zh.modpackFinishedTitle("主世界", false))
        assertEquals("导入没装齐：主世界", zh.modpackFinishedTitle("主世界", true))
        assertEquals("Import finished: 主世界", en.modpackFinishedTitle("主世界", false))
        assertEquals("Import incomplete: 主世界", en.modpackFinishedTitle("主世界", true))

        // 带参句子两种语言都得把入参原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("modpackDropOneOnly", strings.modpackDropOneOnly("cobblemon.mrpack"), "cobblemon.mrpack")
            must("modpackRepairProgress", strings.modpackRepairProgress(3, 9, "1.2 MB", "4.8 MB"), "3", "9", "1.2 MB", "4.8 MB")
            must("modpackRepairDone", strings.modpackRepairDone(4), "4")
            must("modpackFormatLine", strings.modpackFormatLine("Modrinth（.mrpack）", "1.21.4"), "Modrinth", "1.21.4")
            must("modpackSourceLine", strings.modpackSourceLine("Technic", "1.12.2"), "Technic", "1.12.2")
            must("modpackFileCountSize", strings.modpackFileCountSize(17, "42.0 MB"), "17", "42.0 MB")
            must("modpackContentFiles", strings.modpackContentFiles(12, "mods、config"), "12", "mods、config")
            must("modpackRemoteFileCount", strings.modpackRemoteFileCount(8, "Sodium"), "8", "Sodium")
            must("modpackOverrideDirs", strings.modpackOverrideDirs("config、resources"), "config")
            must("modpackCanceledAt", strings.modpackCanceledAt("下载"), "下载")
            must("modpackFinishedTitle", strings.modpackFinishedTitle("主世界", true), "主世界")
            must(
                "modpackFinishedDetail",
                strings.modpackFinishedDetail(30, "120.0 MB", 12, 40, 7, strings.modpackDurationMinutes(2, 5)),
                "30",
                "120.0 MB",
                "12",
                "40",
                "7",
            )
            must("modpackDownloadsLine", strings.modpackDownloadsLine("jellysquid", "12.3 万"), "jellysquid", "12.3 万")
            must("modpackDownloadsLine", strings.modpackDownloadsLine("", "12.3 万"), "12.3 万")
            must("modpackDurationSeconds", strings.modpackDurationSeconds(90), "90")
            must("modpackDurationMinutes", strings.modpackDurationMinutes(3, 5), "3", "5")
            must("modpackDurationHours", strings.modpackDurationHours(2, 7), "2", "7")
        }
    }
    @Test
    fun 服务端配置页的英文按句式与语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 并列分隔符属语言：中文顿号、英文逗号加空格。
        assertEquals("只能选 和平、简单 之一。", zh.propErrChoice(listOf("和平", "简单")))
        assertEquals("Must be one of Peaceful, Easy.", en.propErrChoice(listOf("Peaceful", "Easy")))
        assertEquals("要在 1 到 65535 之间。", zh.propErrRange(1, 65535))
        assertEquals("Must be between 1 and 65535.", en.propErrRange(1, 65535))
        // 服务端在跑与没在跑是两句话，不是同一句换个词。
        assertEquals("已写入 /s/server.properties。", zh.serverConfigSaved("/s/server.properties", false))
        assertTrue(zh.serverConfigSaved("/s/server.properties", true).contains("重启之后才生效"))
        assertEquals("Wrote /s/server.properties.", en.serverConfigSaved("/s/server.properties", false))
        assertTrue(en.serverConfigSaved("/s/server.properties", true).contains("needs a restart"))
        // 括号与书名号跟着语种走。
        assertEquals("白名单（3）", zh.serverConfigWhitelistTitle(3))
        assertEquals("Whitelist (3)", en.serverConfigWhitelistTitle(3))
        assertEquals("管理员（0）", zh.serverConfigOpsTitle(0))
        assertEquals("Operators (0)", en.serverConfigOpsTitle(0))
        assertTrue(zh.serverConfigUnknownOption("FLAT").contains("「FLAT」"))
        assertTrue(en.serverConfigUnknownOption("FLAT").contains("\"FLAT\""))

        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("serverConfigInvalid", strings.serverConfigInvalid(2), "2")
            must("serverConfigSaved", strings.serverConfigSaved("/s/p.properties", true), "/s/p.properties")
            must("serverConfigSaveFailed", strings.serverConfigSaveFailed("denied"), "denied")
            must("serverConfigAddedToFile", strings.serverConfigAddedToFile("Steve"), "Steve")
            must("serverConfigAddedNextStart", strings.serverConfigAddedNextStart("Steve"), "Steve")
            must("serverConfigAssumedOffline", strings.serverConfigAssumedOffline("Steve"), "Steve", "UUID")
            must("serverConfigAddFailed", strings.serverConfigAddFailed("timeout"), "timeout")
            must("serverConfigWhitelistRemoved", strings.serverConfigWhitelistRemoved("Steve", true), "Steve")
            must("serverConfigWhitelistRemoved", strings.serverConfigWhitelistRemoved("Steve", false), "Steve")
            must("serverConfigWhitelistRemoveFailed", strings.serverConfigWhitelistRemoveFailed("locked"), "locked")
            must("serverConfigOpRemoved", strings.serverConfigOpRemoved("Steve"), "Steve")
            must("serverConfigOpRemoveFailed", strings.serverConfigOpRemoveFailed("locked"), "locked")
            must("serverConfigOpTrailing", strings.serverConfigOpTrailing(strings[UiText.SERVERPLAYER_LEVEL_4]), "4")
            must("serverConfigFilesNote", strings.serverConfigFilesNote("whitelist.json", "ops.json"), "whitelist.json", "ops.json")
            must("serverConfigUnknownOption", strings.serverConfigUnknownOption("FLAT"), "FLAT")
            must("serverNoticeRcon", strings.serverNoticeRcon("op Steve"), "op Steve")
            must("serverNoticeStdin", strings.serverNoticeStdin("op Steve"), "op Steve")
            must("serverNoticeNotRunning", strings.serverNoticeNotRunning("op Steve"), "op Steve")
            must("serverNoticeFailed", strings.serverNoticeFailed("op Steve", "closed"), "op Steve", "closed")
            must("serverLevelNotice", strings.serverLevelNotice(2, 4), "4", "2")
            assertEquals("", strings.serverLevelNotice(4, 4), id + " 的 serverLevelNotice 在等级一致时还在说话")
            // 每一条字段说明、每个选项都得说得出话。
            ServerProperties.FIELDS.forEach { field ->
                must("字段 " + field.key + " 的标题", strings[field.label])
                field.note?.let { must("字段 " + field.key + " 的说明", strings[it]) }
                field.options.forEach { (raw, key) -> must("字段 " + field.key + " 的选项 " + raw, strings[key]) }
            }
            PropertyGroups.ORDER.forEach { group ->
                if (group.isNotBlank()) must("分组 " + group, PropertyGroups.labelOf(group, strings))
            }
            PlayerLookupKind.entries.forEach { kind -> must("PlayerLookupKind." + kind.name, kind.labelOf(strings)) }
            (1..4).forEach { level -> must("levelLabel(" + level + ")", ServerPlayers.levelLabel(level, strings), level.toString()) }
        }
    }
    @Test
    fun 光影与资源包页的英文按句式与语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 并列分隔符与括号跟着语种走：中文顿号和全角括号，英文逗号加空格和半角括号。
        assertEquals("已装 Sodium.zip（1.20.1，1.2 MB）", zh.packsInstalled("Sodium.zip", "1.20.1", "1.2 MB"))
        assertEquals("Installed Sodium.zip (1.20.1, 1.2 MB)", en.packsInstalled("Sodium.zip", "1.20.1", "1.2 MB"))
        assertEquals("已装 · 3 个", zh.packsInstalledTitleCount(3))
        assertEquals("Installed · 3", en.packsInstalledTitleCount(3))
        // 位置的说法整句不一样，不是换个词。
        assertEquals("已把 Complementary 挪到第 2 位", zh.packsMoved("Complementary", 2))
        assertEquals("Moved Complementary to position 2", en.packsMoved("Complementary", 2))
        assertEquals("第 4 位 · 点条目可停用，按住可拖动换位置", zh.packsRowHint(4))
        assertEquals("Position 4 · click to disable, hold and drag to reorder", en.packsRowHint(4))
        // 同一个包的三种说法：标签页标题带「包」，单选名不带，示例是平台上的搜索词。
        assertEquals("光影包", zh[UiText.PACKS_TITLE_SHADER])
        assertEquals("Shader Packs", en[UiText.PACKS_TITLE_SHADER])
        assertEquals("光影", zh[UiText.PACKS_KIND_SHADER])
        assertEquals("shader pack", en[UiText.PACKS_KIND_SHADER])
        // 「选一个 + 名词」：中文不加空格，英文要加冠词。
        assertEquals("选一个光影", zh.packsPickFile(zh[UiText.PACKS_KIND_SHADER]))
        assertEquals("Pick a shader pack", en.packsPickFile(en[UiText.PACKS_KIND_SHADER]))

        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("packsMissing", strings.packsMissing("Sodium.zip"), "Sodium.zip")
            must("packsMoved", strings.packsMoved("Complementary", 2), "Complementary", "2")
            must("packsSearchNeedQuery", strings.packsSearchNeedQuery("bsl"), "bsl")
            must("packsInstalled", strings.packsInstalled("Sodium.zip", "1.20.1", "1.2 MB"), "Sodium.zip", "1.20.1", "1.2 MB")
            must("packsLocalNeedInstance", strings.packsLocalNeedInstance("shaderpacks"), "shaderpacks")
            must("packsDropNotZip", strings.packsDropNotZip(strings[UiText.PACKS_KIND_SHADER]), strings[UiText.PACKS_KIND_SHADER], ".zip")
            must("packsDroppedNonZip", strings.packsDroppedNonZip(3), "3")
            must("packsDropHint", strings.packsDropHint("shaderpacks"), "shaderpacks")
            must("packsPickFile", strings.packsPickFile(strings[UiText.PACKS_KIND_SHADER]), strings[UiText.PACKS_KIND_SHADER])
            must("packsSearchLabel", strings.packsSearchLabel(strings[UiText.PACKS_KIND_SHADER], "bsl"), "bsl")
            must("packsInstalledTitleCount", strings.packsInstalledTitleCount(4), "4")
            must("packsNoDir", strings.packsNoDir("resourcepacks"), "resourcepacks")
            must("packsEmpty", strings.packsEmpty("datapacks"), "datapacks")
            must("packsRowHint", strings.packsRowHint(2), "2")
            must("packsInstallTo", strings.packsInstallTo("shaderpacks"), "shaderpacks")
            // 三个包型各自的名字、标题、说明与示例都得说得出话。
            PackKind.entries.forEach { kind ->
                must("PackKind." + kind.name, kind.labelOf(strings))
            }
            must("PACKS_TITLE_RESOURCE", strings[UiText.PACKS_TITLE_RESOURCE])
            must("PACKS_TITLE_DATAPACK", strings[UiText.PACKS_TITLE_DATAPACK])
            must("PACKS_INTRO_SHADER", strings[UiText.PACKS_INTRO_SHADER], "shaderpacks")
            must("PACKS_INTRO_RESOURCE", strings[UiText.PACKS_INTRO_RESOURCE], "resourcepacks")
            must("PACKS_INTRO_DATAPACK", strings[UiText.PACKS_INTRO_DATAPACK], "datapacks")
            (1..3).forEach { n -> must("packsRowHint(" + n + ")", strings.packsRowHint(n), n.toString()) }
        }
    }

    @Test
    fun 搜索提示的英文按句式与语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 候选词的中英拼接：中文「中文 · 英文」，英文「英文 (中文)」。
        assertEquals("钠 · sodium", zh.searchTermChip("钠", "sodium"))
        assertEquals("sodium (钠)", en.searchTermChip("钠", "sodium"))
        // 说明句里得带上译过的英文词，不论哪种语言。
        assertTrue(zh.searchModrinthTried("sodium").contains("sodium"))
        assertTrue(en.searchModrinthTried("sodium").contains("sodium"))

        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("searchModrinthTried", strings.searchModrinthTried("sodium"), "sodium")
            must("searchTermChip", strings.searchTermChip("钠", "sodium"), "sodium", "钠")
            must("SEARCH_HINT_NO_TERM", strings[UiText.SEARCH_HINT_NO_TERM])
            must("SEARCH_HINT_TRIED", strings[UiText.SEARCH_HINT_TRIED])
            must("SEARCH_HINT_MODRINTH_NOTE", strings[UiText.SEARCH_HINT_MODRINTH_NOTE], "Modrinth")
            must("SEARCH_HINT_FEEDBACK", strings[UiText.SEARCH_HINT_FEEDBACK])
            must("SEARCH_HINT_POPULAR", strings[UiText.SEARCH_HINT_POPULAR])
            must("SEARCH_FEEDBACK_OPENED", strings[UiText.SEARCH_FEEDBACK_OPENED])
        }
    }

    @Test
    fun 安装步骤名与失败句子跟着界面语言走() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 枚举值本身不跟语言走：它要进日志与 FailureReason.stage。
        assertEquals("PLANNING", InstallStep.PLANNING.name)
        assertEquals(InstallStep.PLANNING, InstallStep.fromName("PLANNING"))
        assertNull(InstallStep.fromName("解析版本"))
        // 同一格在两种语言下是两句话，且都不是枚举名。
        assertNotEquals(InstallStep.PLANNING.labelOf(zh), InstallStep.PLANNING.labelOf(en))
        assertTrue(!InstallStep.PLANNING.labelOf(en).contains("规划"))
        assertTrue(!InstallStep.DONE.labelOf(en).contains("完成"))

        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("stepDetailLine", strings.stepDetailLine("下载游戏文件", "2.3 GB / 6.1 GB"), "下载游戏文件", "2.3 GB / 6.1 GB")
            // detail 与步骤名相同（Forge 校验步骤的老毛病）或为空时，只显示步骤名一遍。
            assertEquals("校验安装结果", strings.stepDetailLine("校验安装结果", "校验安装结果"))
            assertEquals("校验安装结果", strings.stepDetailLine("校验安装结果", ""))
            must("loaderFailedLine", strings.loaderFailedLine("Fabric", "写版本文件", "磁盘满了"), "Fabric", "写版本文件", "磁盘满了")
            must("gameInstallFailedLine", strings.gameInstallFailedLine("下载游戏文件", "连接超时"), "下载游戏文件", "连接超时")
            must("stepStuckLine", strings.stepStuckLine("安装 Fabric 加载器", "连接超时"), "安装 Fabric 加载器", "连接超时")
            must("stepLoaderInstall", strings.stepLoaderInstall("Fabric", "0.16.9"), "Fabric", "0.16.9")
            must("stepNeoForgeLookup", strings.stepNeoForgeLookup("1.21.1"), "1.21.1", "NeoForge")
            must("repairNetworkBroken", strings.repairNetworkBroken("连接被重置"), "连接被重置")
        }
        // 外语实现的「卡在哪一步」不该留着中文书名号。
        assertTrue(!en.stepStuckLine("X", "Y").contains("「"))
        assertTrue(zh.stepStuckLine("X", "Y").contains("「"))
    }

    @Test
    fun 诊断页的英文按句式与语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 前缀句的中英冒号不同：中文全角、英文半角加空格。
        assertEquals("启动器：X 1.0", zh.diagLauncherLine("X 1.0"))
        assertEquals("Launcher: X 1.0", en.diagLauncherLine("X 1.0"))
        assertEquals("游戏目录：/a（存在）", zh.diagGameRootLine("/a", true))
        assertEquals("Game folder: /a (exists)", en.diagGameRootLine("/a", true))
        assertEquals("Game folder: /a (missing)", en.diagGameRootLine("/a", false))
        // 并列分隔符属语言：中文顿号、英文逗号加空格；地址多了要数清。
        assertEquals("1.2.3.4、5.6.7.8（用了 1200 毫秒）", zh.networkAddressDetail(listOf("1.2.3.4", "5.6.7.8"), 1200L))
        assertEquals("1.2.3.4, 5.6.7.8 (1200 ms)", en.networkAddressDetail(listOf("1.2.3.4", "5.6.7.8"), 1200L))
        assertEquals("解析偏慢（a.com、b.com）", zh.networkSlowTitle(listOf("a.com", "b.com")))
        assertEquals("Slow resolve (a.com, b.com)", en.networkSlowTitle(listOf("a.com", "b.com")))
        // 单复数只在英文侧变：一份实现里数清了，另一份不能照抄。
        assertEquals("问题 1 · 提醒 1 · 正常 2", zh.networkCounts(1, 1, 2))
        assertEquals("1 problem · 1 warning · 2 passing checks", en.networkCounts(1, 1, 2))
        assertEquals("有 1 个问题要先解决。", zh.networkHeadline(3, 1, 0))
        assertEquals("1 problem to fix first.", en.networkHeadline(3, 1, 0))
        assertEquals("能连上，有 2 处值得看一眼。", zh.networkHeadline(3, 0, 2))
        assertEquals("2 things worth a look, but it connects.", en.networkHeadline(3, 0, 2))
        assertEquals("有 2 个问题", zh.networkLineLabel(2, 0))
        assertEquals("2 problems", en.networkLineLabel(2, 0))
        assertEquals("有提醒", zh.networkLineLabel(0, 1))
        assertEquals("Has warnings", en.networkLineLabel(0, 1))
        assertEquals("a.com 解析到 2 个地址", zh.networkResolveCountTitle("a.com", 2))
        assertEquals("a.com resolves to 2 addresses", en.networkResolveCountTitle("a.com", 2))
        assertEquals("有 3 个域名没测到", zh.networkMissingTitle(3))
        assertEquals("3 hostnames not tested", en.networkMissingTitle(3))
        assertEquals("已导出 3 个文件到 /x", zh.diagExportDone(3, "/x"))
        assertEquals("Exported 3 files to /x", en.diagExportDone(3, "/x"))
        assertEquals("3 个", zh.diagCountValue(3))
        assertEquals("3", en.diagCountValue(3))
        // 括号是细节补充：中文全角、英文半角且空一格；细节为空时不留空括号。
        assertEquals("网络 · 问题 · 标题（细节）", zh.networkFindingLine("问题", "标题", "细节"))
        assertEquals("Network · Problem · Title (detail)", en.networkFindingLine("Problem", "Title", "detail"))
        assertEquals("网络 · 问题 · 标题", zh.networkFindingLine("问题", "标题", ""))
        // 崩溃那几行：没填的部分不许留个裸分隔符。
        assertEquals("最近崩溃：a.txt", zh.diagCrashLine("a.txt", "", ""))
        assertEquals("Latest crash: a.txt", en.diagCrashLine("a.txt", "", ""))
        assertEquals("最近任务失败：无", zh.diagTaskFailuresNoneLine())
        assertEquals("Recent task failures: none", en.diagTaskFailuresNoneLine())
        assertEquals(
            "最近任务失败：t · 下载 · 标题 · 步骤：原因 · 细节",
            zh.diagTaskFailureLine("t", "下载", "标题", "步骤", "原因", "细节"),
        )
        assertEquals(
            "Recent task failure: t · 下载 · 标题 · 步骤: 原因 · 细节",
            en.diagTaskFailureLine("t", "下载", "标题", "步骤", "原因", "细节"),
        )
        // 时间或细节为空时不留裸分隔符。
        assertEquals("最近任务失败：下载 · 标题 · 步骤：原因", zh.diagTaskFailureLine("", "下载", "标题", "步骤", "原因", ""))
        assertEquals("Recent task failure: 下载 · 标题 · 步骤: 原因", en.diagTaskFailureLine("", "下载", "标题", "步骤", "原因", ""))
        assertEquals("/jdk · 启动器托管", zh.diagJavaValue("/jdk", "", true))
        assertEquals("/jdk · managed by the launcher", en.diagJavaValue("/jdk", "", true))
        assertEquals("Steve（微软）", zh.diagAccountName("Steve", "微软"))
        assertEquals("Steve (微软)", en.diagAccountName("Steve", "微软"))

        // 带参句子两种语言都得把入参原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("diagSystemLine", strings.diagSystemLine("Windows 11 amd64"), "Windows 11 amd64")
            must("diagJavaSelfLine", strings.diagJavaSelfLine("25", "Eclipse"), "25", "Eclipse")
            must("diagSettingsRootLine", strings.diagSettingsRootLine("/m"), "/m")
            must("diagInstancesLine", strings.diagInstancesLine(4), "4")
            must("diagJavaLine", strings.diagJavaLine("25", "/jdk"), "25", "/jdk")
            must("diagAccountLine", strings.diagAccountLine("Steve", "微软"), "Steve")
            must("diagCrashAdviceLine", strings.diagCrashAdviceLine("换个 Java"), "换个 Java")
            must("diagDetectFailed", strings.diagDetectFailed("权限不够"), "权限不够")
            must("diagExportFailed", strings.diagExportFailed("磁盘满了"), "磁盘满了")
            must("networkLinesHeader", strings.networkLinesHeader("正常"), "正常")
            must("networkHostResolveTitle", strings.networkHostResolveTitle("a.com"), "a.com")
            must("networkSlowDetail", strings.networkSlowDetail(2L), "2")
            must("networkProxySystemTitle", strings.networkProxySystemTitle("127.0.0.1:7890"), "127.0.0.1:7890")
            must("networkProxyUnknownDetail", strings.networkProxyUnknownDetail("127.0.0.1:7890"), "127.0.0.1:7890")
            must("networkMissingDetail", strings.networkMissingDetail(listOf("a.com", "b.com")), "a.com")
        }
    }


    @Test
    fun 安装与导入运行器的英文按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 括号与并列分隔符是语言细节：中文全角、英文半角加空格。
        assertEquals("（Fabric 0.15.0，3 个库）", zh.installLoaderLibraries("Fabric", "0.15.0", 3, ""))
        assertEquals(" (Fabric 0.15.0, 3 libraries)", en.installLoaderLibraries("Fabric", "0.15.0", 3, ""))
        assertTrue(zh.installLoaderLibraries("Fabric", "0.15.0", 3, "1.5 MB").endsWith("，1.5 MB）"))
        assertEquals("（Forge 47.4.0，官方安装器退出码 0，日志 a.log）", zh.installLoaderInstaller("Forge", "47.4.0", 0, "a.log"))
        assertEquals(
            " (Forge 47.4.0, installer exit code 0, log a.log)",
            en.installLoaderInstaller("Forge", "47.4.0", 0, "a.log"),
        )
        assertTrue(zh.installOutcomeTail(25, true, 4096, "45 秒").contains("（这次新下的）"))
        assertTrue(zh.installOutcomeTail(25, true, 4096, "45 秒").contains("，内存 4096 MB（可在启动页改），用时 45 秒"))
        assertTrue(en.installOutcomeTail(25, true, 4096, "45 seconds").contains(", 4096 MB of memory (change it on the launch page), 45 seconds elapsed"))
        assertTrue(en.installOutcomeTail(25, false, 4096, "45 seconds").contains("(already on this machine)"))
        // 书名号只在中文侧出现，英文用裸标题。
        assertEquals("《包》在平台上没有可装的版本。", zh.importNoVersionsOnPlatform("包"))
        assertEquals("No installable version of 包 on this platform.", en.importNoVersionsOnPlatform("包"))
        assertEquals("已取到《清单》1.0 的清单（3 个文件），下面确认后开始导入。", zh.importManifestReady("清单", "1.0", 3))
        assertEquals("Got the file list for 清单 1.0 (3 files). Review it below, then start the import.", en.importManifestReady("清单", "1.0", 3))
        assertEquals("已下载《包》1.0（1.5 MB），下面确认后开始导入。", zh.importDownloaded("包", "1.0", "1.5 MB"))
        assertEquals("Downloaded 包 1.0 (1.5 MB). Review it below, then start the import.", en.importDownloaded("包", "1.0", "1.5 MB"))
        // 占位说明点名谁在跑：中文用顿号，英文用逗号。
        assertEquals("现在还有别的长任务在跑，等它结束再试。", zh.importBusyWithOthers(emptyList()))
        assertEquals(
            "现在还有别的长任务在跑，等它结束再试。（现在在跑：装 A、装 B）",
            zh.importBusyWithOthers(listOf("装 A", "装 B")),
        )
        assertEquals("Another long task is running; wait for it to finish.", en.importBusyWithOthers(emptyList()))
        assertTrue(en.importBusyWithOthers(listOf("A", "B")).endsWith(" (running now: A, B)"))
        // 没有适配版本时那句把游戏版本与加载器都带上；两个都没有时不留双空格。
        assertEquals("《包》没有适配 1.20.1 / Fabric 的 .mrpack。换个游戏版本或加载器再试。", zh.importNoCompatiblePack("包", "1.20.1", "Fabric"))
        assertEquals("No .mrpack for 包 matches 1.20.1 / Fabric. Try another game version or loader.", en.importNoCompatiblePack("包", "1.20.1", "Fabric"))
        assertTrue(!zh.importNoCompatiblePack("包", null, "Fabric").contains("  /"))
        assertTrue(!en.importNoCompatiblePack("包", "", "Fabric").contains("  /"))
        // 带参句子两种语言都得把入参原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("installTaskTitle", strings.installTaskTitle("1.20.1"), "1.20.1")
            must("installParsingVersion", strings.installParsingVersion("1.20.1"), "1.20.1")
            must("installDoneTitle", strings.installDoneTitle("1.20.1"), "1.20.1")
            must("installDoneBody", strings.installDoneBody("45 秒"), "45 秒")
            must("installOutcomeHead", strings.installOutcomeHead("1.20.1"), "1.20.1")
            must("installLoaderLibraries", strings.installLoaderLibraries("Fabric", "0.15.0", 3, "1.5 MB"), "Fabric", "0.15.0", "3", "1.5 MB")
            must("installLoaderInstaller", strings.installLoaderInstaller("Forge", "47.4.0", 7, "a.log"), "Forge", "47.4.0", "7", "a.log")
            must("installOutcomeTail", strings.installOutcomeTail(25, true, 4096, "45 秒"), "25", "4096", "45 秒")
            must("importTaskTitle", strings.importTaskTitle("包"), "包")
            must("importNoVersionsOnPlatform", strings.importNoVersionsOnPlatform("包"), "包")
            must("importReadingManifest", strings.importReadingManifest("1.0"), "1.0")
            must("importManifestReady", strings.importManifestReady("清单", "1.0", 3), "清单", "1.0", "3")
            must("importDoneTitle", strings.importDoneTitle("实例"), "实例")
            must("importDoneBody", strings.importDoneBody(12, "45 秒"), "12", "45 秒")
            must("importMissingTitle", strings.importMissingTitle(2, "实例"), "2", "实例")
            must("importMissingBody", strings.importMissingBody(2), "2")
            must("importNoCompatiblePack", strings.importNoCompatiblePack("包", "1.20.1", "Fabric"), "包", "1.20.1", "Fabric")
            must("importVersionCount", strings.importVersionCount(3), "3")
            must("importDownloading", strings.importDownloading("a.mrpack"), "a.mrpack")
            must("importDownloaded", strings.importDownloaded("包", "1.0", "1.5 MB"), "包", "1.0", "1.5 MB")
            must("importBusyWithOthers", strings.importBusyWithOthers(listOf("装 A")), "装 A")
        }
    }

    @Test
    fun 联机页陶瓦卡的英文按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 房间码、版本号、路径、状态名这些零件顺序在两种语言里不一样，各看一条代表。
        assertEquals("已复制「房间码」：U/ABCD-EFGH-JKLM-NPQR", zh.linkTerracottaCopied("房间码", "U/ABCD-EFGH-JKLM-NPQR"))
        assertEquals("Copied “room code”: U/ABCD-EFGH-JKLM-NPQR", en.linkTerracottaCopied("room code", "U/ABCD-EFGH-JKLM-NPQR"))
        assertEquals("约 8 MB，下到 D:/game", zh.linkTerracottaDownloadSize("8 MB", "D:/game"))
        assertEquals("About 8 MB, downloaded to D:/game", en.linkTerracottaDownloadSize("8 MB", "D:/game"))
        assertTrue(zh.linkTerracottaStatusHostOkOffline("U/ABCD").contains("网络不可用"))
        assertTrue(en.linkTerracottaStatusHostOkOffline("U/ABCD").contains("network is currently unavailable"))
        assertFalse(zh.linkTerracottaStatusHostOkOffline("U/ABCD").contains("null"))
        // 带参句子两种语言都得把入参原样带进去，不许漏。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("linkTerracottaCopied", strings.linkTerracottaCopied("房间码", "U/ABCD"), "房间码", "U/ABCD")
            must("linkTerracottaInstalled", strings.linkTerracottaInstalled("0.5.2", "terracotta.exe"), "0.5.2", "terracotta.exe")
            must("linkTerracottaUpdated", strings.linkTerracottaUpdated("0.5.2", "terracotta.exe"), "0.5.2", "terracotta.exe")
            must("linkTerracottaDownloadSize", strings.linkTerracottaDownloadSize("8 MB", "D:/game"), "8 MB", "D:/game")
            must("linkTerracottaUpdateTo", strings.linkTerracottaUpdateTo("0.5.2"), "0.5.2")
            must("linkTerracottaVersionNoLatest", strings.linkTerracottaVersionNoLatest("0.5.1", "连不上"), "0.5.1", "连不上")
            must("linkTerracottaVersionNoLatest", strings.linkTerracottaVersionNoLatest("0.5.1", ""), "0.5.1")
            must("linkTerracottaVersionUnknownNoRecord", strings.linkTerracottaVersionUnknownNoRecord())
            must("linkTerracottaVersionUnknownWithLatest", strings.linkTerracottaVersionUnknownWithLatest("0.5.2"), "0.5.2")
            must("linkTerracottaVersionLatest", strings.linkTerracottaVersionLatest("0.5.2"), "0.5.2")
            must("linkTerracottaVersionDiff", strings.linkTerracottaVersionDiff("0.5.1", "0.5.2"), "0.5.1", "0.5.2")
            must("linkTerracottaJoinFailed", strings.linkTerracottaJoinFailed("连不上陶瓦"), "连不上陶瓦")
            must("linkTerracottaStartHostFailed", strings.linkTerracottaStartHostFailed("连不上陶瓦"), "连不上陶瓦")
            must("linkTerracottaHttpError", strings.linkTerracottaHttpError(500, "boom"), "500", "boom")
            must("linkTerracottaHttpError", strings.linkTerracottaHttpError(500, ""), "500")
            must("linkTerracottaTakeoverNewPending", strings.linkTerracottaTakeoverNewPending("U/OLD"), "U/OLD")
            must("linkTerracottaTakeoverNew", strings.linkTerracottaTakeoverNew("U/NEW", "U/OLD"), "U/NEW", "U/OLD")
            must("linkTerracottaHostRequested", strings.linkTerracottaHostRequested("房间已就绪"), "房间已就绪")
            must("linkTerracottaJoinStarted", strings.linkTerracottaJoinStarted("U/ABCD"), "U/ABCD")
            must("linkTerracottaStartFailed", strings.linkTerracottaStartFailed("D:/game/platypus"), "D:/game/platypus")
            must("linkTerracottaStatusHostStarting", strings.linkTerracottaStatusHostStarting("U/ABCD"), "U/ABCD")
            must("linkTerracottaStatusHostOk", strings.linkTerracottaStatusHostOk("U/ABCD"), "U/ABCD")
            must("linkTerracottaStatusHostOkOffline", strings.linkTerracottaStatusHostOkOffline("U/ABCD"), "U/ABCD")
            must("linkTerracottaStatusGuestConnecting", strings.linkTerracottaStatusGuestConnecting("U/ABCD"), "U/ABCD")
            must("linkTerracottaStatusGuestStarting", strings.linkTerracottaStatusGuestStarting("网络良好"), "网络良好")
            must("linkTerracottaStatusGuestOkWithUrl", strings.linkTerracottaStatusGuestOkWithUrl("127.0.0.1:25565"), "127.0.0.1:25565")
            must("linkTerracottaStatusFailed", strings.linkTerracottaStatusFailed("房主已断开"), "房主已断开")
            must("linkTerracottaStatusRaw", strings.linkTerracottaStatusRaw("brand-new-stage"), "brand-new-stage")
        }
    }

    @Test
    fun Java页的英文按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 带数字与语序差异的句子各看一条代表：中文「已就绪：路径」、英文「is ready: 路径」。
        assertEquals("Java 21 已就绪：D:/java/21", zh.javaDownloadDone(21, "D:/java/21"))
        assertEquals("Java 21 is ready: D:/java/21", en.javaDownloadDone(21, "D:/java/21"))
        assertEquals("正在下载 Java 17（42%）", zh.javaDownloadProgress(17, 42))
        assertEquals("Downloading Java 17 (42%)", en.javaDownloadProgress(17, 42))
        // 中文用「、」串版本名，英文用逗号；超过三个才提剩下的。
        assertEquals("1.20.1、1.20.2、1.20.4 等 5 个版本", zh.javaNeedNames(listOf("1.20.1", "1.20.2", "1.20.4"), 5))
        assertEquals("1.20.1, 1.20.2, 1.20.4 and 2 more versions", en.javaNeedNames(listOf("1.20.1", "1.20.2", "1.20.4"), 5))
        assertEquals("1.20.1、1.20.2", zh.javaNeedNames(listOf("1.20.1", "1.20.2"), 2))
        // 单复数只有英文要管。
        assertEquals("1 problem", en.javaCounts(1, 0, 0))
        assertEquals("2 problems · 1 warning · 3 passing checks", en.javaCounts(2, 1, 3))
        assertTrue(en.javaDiagnosisHeadline(0, 0, 0).contains("No Java"))
        assertEquals("1 problem to fix first.", en.javaDiagnosisHeadline(3, 1, 0))
        // 托管标记在中文里是紧跟路径的全角括号，英文带前导空格接在句子后面。
        assertEquals("（启动器下载的）", zh.javaManagedMark())
        assertEquals(" (downloaded by the launcher)", en.javaManagedMark())
        assertTrue(en.javaRecommendationReady(21, true).endsWith(" (downloaded by the launcher)."))
        assertFalse(zh.javaRecommendationReady(21, false).contains("启动器下载"))
        // 带参句子两种语言都得把入参原样带进去，不许漏、不许留空。
        LauncherLanguage.entries.forEach { language ->
            val strings = UiTexts.of(language)
            val id = language.id
            fun must(name: String, text: String, vararg parts: String) {
                assertTrue(text.isNotBlank(), id + " 的 " + name + " 是空的")
                parts.forEach { part ->
                    assertTrue(text.contains(part), id + " 的 " + name + " 丢了 " + part + "：" + text)
                }
            }
            must("javaCatalogFailed", strings.javaCatalogFailed("连不上"), "连不上")
            must("javaDownloadDone", strings.javaDownloadDone(21, "D:/java/21"), "21", "D:/java/21")
            must("javaDownloadCancelled", strings.javaDownloadCancelled())
            must("javaDownloadProgress", strings.javaDownloadProgress(17, 42), "17", "42")
            must("javaProgressLabel", strings.javaProgressLabel(17), "17")
            must("javaRedetectFailed", strings.javaRedetectFailed("没权限"), "没权限")
            must("javaManagedMark", strings.javaManagedMark())
            must("javaDeleteConfirmBody", strings.javaDeleteConfirmBody())
            must("javaDeleted", strings.javaDeleted(8, "D:/java/8"), "8", "D:/java/8")
            must("javaDeleteFailed", strings.javaDeleteFailed(8, "占用中"), "8", "占用中")
            must("javaNeedNames", strings.javaNeedNames(listOf("1.20.1"), 1), "1.20.1")
            // 中文说总数「等 9 个版本」、英文说剩下几份「and 6 more versions」，两种说法都对，
            // 这里只钉「名字带进去了、且比只有一个名字时长」，不锁具体措辞。
            must("javaNeedNames", strings.javaNeedNames(listOf("1.20.1"), 9), "1.20.1")
            assertTrue(
                strings.javaNeedNames(listOf("1.20.1"), 9).length >
                    strings.javaNeedNames(listOf("1.20.1"), 1).length,
                id + " 的 javaNeedNames 超过三个时没有补「还有多少」",
            )
            must("javaCounts", strings.javaCounts(0, 0, 0))
            must("javaCounts", strings.javaCounts(2, 1, 3), "2", "1", "3")
            must("javaDiagnosisHeadline", strings.javaDiagnosisHeadline(0, 0, 0))
            must("javaDiagnosisHeadline", strings.javaDiagnosisHeadline(4, 2, 0), "2")
            must("javaDiagnosisHeadline", strings.javaDiagnosisHeadline(4, 0, 1), "1")
            must("javaRecommendationUnknownNeed", strings.javaRecommendationUnknownNeed())
            must("javaRecommendationReady", strings.javaRecommendationReady(21, false), "21")
            must("javaRecommendationReady", strings.javaRecommendationReady(21, true), "21")
            must("javaRecommendationCanDownload", strings.javaRecommendationCanDownload(21), "21")
            must("javaRecommendationNotAvailable", strings.javaRecommendationNotAvailable(21, listOf(8, 17)), "21", "8", "17")
            must("javaRecommendationNotAvailable", strings.javaRecommendationNotAvailable(21, emptyList()), "21")
            must("javaDiagEmptyTitle", strings.javaDiagEmptyTitle())
            must("javaDiagEmptyDetail", strings.javaDiagEmptyDetail())
            must("javaDiagMissingPathTitle", strings.javaDiagMissingPathTitle(17), "17")
            must("javaDiagMissingPathDetail", strings.javaDiagMissingPathDetail("D:/java/17"), "D:/java/17")
            must("javaDiagManagedOutsideTitle", strings.javaDiagManagedOutsideTitle(17), "17")
            must("javaDiagManagedOutsideDetail", strings.javaDiagManagedOutsideDetail("D:/java/17"), "D:/java/17")
            must("javaDiagBitsTitle", strings.javaDiagBitsTitle(17, 32, 64), "17", "32", "64")
            must("javaDiagBitsDetail", strings.javaDiagBitsDetail("D:/java/17", 64), "D:/java/17", "64")
            must("javaDiagMissingMajorTitle", strings.javaDiagMissingMajorTitle(21), "21")
            must("javaDiagMissingMajorDetail", strings.javaDiagMissingMajorDetail(21), "21")
            must("javaDiagDuplicateTitle", strings.javaDiagDuplicateTitle(17, 2), "17")
            must("javaDiagDuplicateDetail", strings.javaDiagDuplicateDetail())
            must("javaDiagHealthyTitle", strings.javaDiagHealthyTitle(3), "3")
            must("javaDiagHealthyDetail", strings.javaDiagHealthyDetail())
        }
    }

    @Test
    fun 关于页的英文按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 三处带参句子：中文用全角冒号紧跟内容，英文用半角冒号加一个空格。
        assertEquals("已用默认浏览器打开：https://example.invalid", zh.aboutOpenedIn("https://example.invalid"))
        assertEquals("Opened in your default browser: https://example.invalid", en.aboutOpenedIn("https://example.invalid"))
        assertEquals("许可条款：Apache-2.0", zh.aboutLicenseTerms("Apache-2.0"))
        assertEquals("License terms: Apache-2.0", en.aboutLicenseTerms("Apache-2.0"))
        // 分组标题是「标签 · 条数」，两种语言共用这个分隔符，标签本身来自 CreditKind.labelOf。
        assertEquals("设计参考（未使用代码） · 6", zh.aboutKindGroup(zh[UiText.CREDIT_KIND_REFERENCE], 6))
        assertEquals("Design reference (no code used) · 6", en.aboutKindGroup(en[UiText.CREDIT_KIND_REFERENCE], 6))
        // 四组标签两种语言都得有话说，且不许四组撞成同一句。
        assertEquals(4, CreditKind.entries.map { it.labelOf(zh) }.toSet().size, "中文的四组标签有重复")
        assertEquals(4, CreditKind.entries.map { it.labelOf(en) }.toSet().size, "英文的四组标签有重复")
        // 整页 29 个键：两种语言都不许空，也不许两边是同一句（漏翻的典型就是复制过去没改）。
        val keys = listOf(
            UiText.ABOUT_TITLE, UiText.ABOUT_VERSION_LABEL, UiText.ABOUT_CHANNEL_LABEL,
            UiText.ABOUT_CHANNEL_SHELL, UiText.ABOUT_CHANNEL_PREVIEW, UiText.ABOUT_CHANNEL_STABLE,
            UiText.ABOUT_LICENSE_LABEL, UiText.ABOUT_REPO_LABEL, UiText.ABOUT_DISCLAIMER_TITLE,
            UiText.ABOUT_DOWNLOAD_TITLE, UiText.ABOUT_DOWNLOAD_INTRO, UiText.ABOUT_DOWNLOAD_DESKTOP,
            UiText.ABOUT_DOWNLOAD_ANDROID, UiText.ABOUT_OPEN_RELEASES, UiText.ABOUT_NO_URL,
            UiText.ABOUT_CREDITS_TITLE, UiText.ABOUT_DONATE_TITLE, UiText.ABOUT_DONATE_INTRO,
            UiText.ABOUT_DONATE_GO, UiText.ABOUT_SELF_TITLE, UiText.ABOUT_SELF_DONATE,
            UiText.ABOUT_KIND_CODE, UiText.ABOUT_KIND_REFERENCE, UiText.ABOUT_KIND_SPEC,
            UiText.ABOUT_KIND_LIBRARY, UiText.CREDIT_KIND_CODE, UiText.CREDIT_KIND_REFERENCE,
            UiText.CREDIT_KIND_SPEC, UiText.CREDIT_KIND_LIBRARY,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
        }
    }

    @Test
    fun 主框架的关窗与运行中提示按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 关窗标题：一个游戏与多个游戏在中文里量词不变，英文单复数要分开。
        assertEquals("还有一个游戏在跑", zh.appCloseTitle(1))
        assertEquals("还有 3 个游戏在跑", zh.appCloseTitle(3))
        assertEquals("A game is still running", en.appCloseTitle(1))
        assertEquals("3 games are still running", en.appCloseTitle(3))
        // 运行中卡片的标题四种分支：都在跑、只有长任务、一个游戏、多个游戏。
        assertEquals("现在没有在跑的东西", zh.appRunningTitle(0, 0))
        assertEquals("后台还有 2 件事", zh.appRunningTitle(0, 2))
        assertEquals("有一个游戏在跑", zh.appRunningTitle(1, 0))
        assertEquals("有 2 个游戏在跑", zh.appRunningTitle(2, 0))
        assertEquals("Nothing is running right now", en.appRunningTitle(0, 0))
        assertEquals("2 things running in the background", en.appRunningTitle(0, 2))
        assertEquals("One game is running", en.appRunningTitle(1, 0))
        assertEquals("2 games are running", en.appRunningTitle(2, 0))
        // 长任务那一行：中文用全角括号紧跟，英文用半角括号加空格。
        assertEquals("安装模组（50%）", zh.appTaskProgress("安装模组", 50))
        assertEquals("Installing mods (50%)", en.appTaskProgress("Installing mods", 50))
        // 整族 13 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.APP_CLOSE_HIDE_TO_BODY, UiText.APP_CLOSE_NO_TRAY_BODY, UiText.APP_CLOSE_KEEP_OPEN,
            UiText.APP_CLOSE_HIDE_TO_TRAY, UiText.APP_CLOSE_QUIT_ONLY, UiText.APP_CLOSE_STOP_GAMES,
            UiText.APP_RUNNING_NONE, UiText.APP_RUNNING_TASKS_HEADER, UiText.APP_RUNNING_CANCEL_HINT,
            UiText.APP_RUNNING_GO_LAUNCH, UiText.APP_RUNNING_OK, UiText.APP_RUNNING_LATER,
            UiText.APP_SEARCH_TOOLTIP,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
        }
    }

    @Test
    fun 服务端备份与定时卡的说明按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 备份那行：没有备份时说清放哪、留几份；有备份时先报份数。
        assertTrue(zh.schedBackupSummary(0, "platypus-backups", 10).startsWith("还没有备份。"))
        assertTrue(zh.schedBackupSummary(0, "platypus-backups", 10).contains("默认留 10 份"))
        assertTrue(zh.schedBackupSummary(3, "platypus-backups", 10).contains("已有 3 份备份"))
        assertEquals("No backups yet. Kept in platypus-backups inside the server folder, 10 backups by default",
            en.schedBackupSummary(0, "platypus-backups", 10))
        // 英文单复数要对：1 份不能写 backups。
        assertTrue(en.schedBackupSummary(1, "platypus-backups", 10).contains("1 backup so far"))
        assertTrue(en.schedBackupSummary(1, "platypus-backups", 1).contains("1 backup by default"))
        // 自动重启那行：停手阈值 0 走「不限次数」分支。
        assertTrue(zh.schedRestartSummary("10→30→60", 0).contains("不限次数"))
        assertTrue(zh.schedRestartSummary("10→30→60", 3).contains("连续 3 次没起来就停手"))
        assertTrue(en.schedRestartSummary("10→30→60", 0).contains("no limit"))
        assertTrue(en.schedRestartSummary("10→30→60", 3).contains("give up after 3 failed attempts"))
        assertTrue(en.schedRestartSummary("10→30→60", 1).contains("1 failed attempt"))
        // 整族 14 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.SCHED_CARD_TITLE, UiText.SCHED_BACKUP_TITLE, UiText.SCHED_BACKUP_BUSY,
            UiText.SCHED_BACKUP_NOW, UiText.SCHED_RESTART_TITLE, UiText.SCHED_RESTART_OFF,
            UiText.SCHED_RESTART_UNLIMITED, UiText.SCHED_TASKS_TITLE, UiText.SCHED_TASKS_HINT,
            UiText.SCHED_TASK_AT_LABEL, UiText.SCHED_TASK_COMMAND_LABEL, UiText.SCHED_TASK_DELETE,
            UiText.SCHED_TASK_BAD_TIME, UiText.SCHED_TASK_ADD,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
        }
    }

    @Test
    fun 分组对话框的提示按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 分组与批量分组两个对话框的标题都带实例名。
        assertEquals("给「新实例」分组", zh.groupDialogTitle("新实例"))
        assertEquals("Group “new instance”", en.groupDialogTitle("new instance"))
        assertEquals("给「1.20 联机」改名", zh.groupRenameTitle("1.20 联机"))
        assertEquals("Rename “1.20 multiplayer”", en.groupRenameTitle("1.20 multiplayer"))
        // 改名说明要报这组有几个，英文单复数要对。
        assertTrue(zh.groupRenameHint(3).startsWith("这组现在有 3 个实例"))
        assertTrue(en.groupRenameHint(1).startsWith("1 instance in this group"))
        assertTrue(en.groupRenameHint(3).startsWith("3 instances in this group"))
        // 选中计数与表单标题带数字。
        assertEquals("选了 2 / 5 个", zh.groupSelectedCount(2, 5))
        assertEquals("2 of 5 selected", en.groupSelectedCount(2, 5))
        assertEquals("组名（最多 12 个字）", zh.groupNameLabel(12))
        assertEquals("Group name (up to 12 characters)", en.groupNameLabel(12))
        assertEquals("组名（最多 12 个字，留空即移出分组）", zh.groupBatchNameLabel(12))
        assertEquals("新组名（最多 12 个字）", zh.groupRenameNameLabel(12))
        // 列表里的一行：未分组走既有键，分组的走带参方法。
        assertEquals("组 1.20 联机", zh.groupEntryLabeled("1.20 联机"))
        assertEquals("Group 1.20 multiplayer", en.groupEntryLabeled("1.20 multiplayer"))
        // 整族 12 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.GROUP_BATCH_TITLE, UiText.GROUP_BATCH_HINT, UiText.GROUP_DIALOG_HINT,
            UiText.GROUP_KNOWN_HEADER, UiText.GROUP_SELECT_ALL, UiText.GROUP_CLEAR,
            UiText.GROUP_ENTRY_LABELED, UiText.GROUP_SAVE, UiText.GROUP_CANCEL,
            UiText.GROUP_RENAME_TITLE, UiText.GROUP_RENAME_HINT, UiText.GROUP_MERGE_HINT,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
        }
    }

    @Test
    fun 导出整合包的包内提示按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 读不了某个文件：中文用全角冒号接原因，英文用半角冒号。
        assertEquals("读不了 sodium.jar：没有权限", zh.exportReadFailed("sodium.jar", "没有权限"))
        assertEquals("Cannot read sodium.jar: permission denied", en.exportReadFailed("sodium.jar", "permission denied"))
        assertEquals("读不了 sodium.jar", zh.exportReadEntryFailed("sodium.jar"))
        assertEquals("Cannot read sodium.jar", en.exportReadEntryFailed("sodium.jar"))
        assertEquals("算 sodium.jar 的摘要时被取消", zh.exportHashCancelled("sodium.jar"))
        assertEquals("Cancelled while hashing sodium.jar", en.exportHashCancelled("sodium.jar"))
        // 没东西可导出：中文顿号、英文逗号列目录名。
        assertEquals(
            "这个实例的 mods、config 里没有可导出的文件。换一个实例，或者先装点模组。",
            zh.exportNothingToExport(listOf("mods", "config")),
        )
        assertTrue(en.exportNothingToExport(listOf("mods", "config")).startsWith("There is nothing to export in mods, config"))
        // 核对失败：站点名是品牌名不翻，原因跟在括号里。
        assertTrue(zh.exportLookupFailed("Modrinth", "网络不通").startsWith("向 Modrinth 核对文件失败（网络不通）"))
        assertTrue(en.exportLookupFailed("Modrinth", "network unreachable").startsWith("Could not check files against Modrinth"))
        // 对上 CurseForge 的文件数：英文单复数要对。
        assertTrue(zh.exportCurseMatched(3).startsWith("有 3 个文件能对上 CurseForge"))
        assertTrue(en.exportCurseMatched(1).startsWith("One file matches"))
        assertTrue(en.exportCurseMatched(3).startsWith("3 files match"))
        // 加载器两种格式都没有标准写法。
        assertTrue(zh.exportLoaderUnsupported("OPTIFINE").startsWith("这个实例的加载器是 OPTIFINE"))
        assertTrue(en.exportLoaderUnsupported("OPTIFINE").startsWith("This instance uses OPTIFINE"))
        // 没记加载器版本：中文把加载器名插在句中，英文插在 a 后面。
        assertEquals("实例没记加载器版本，FORGE 这一项没能写进包里，导入方要自己选一个", zh.exportLoaderVersionMissing("FORGE"))
        assertTrue(en.exportLoaderVersionMissing("FORGE").startsWith("The instance did not record a FORGE version"))
        // 写不进文件。
        assertEquals("写不进这个文件：/tmp/a.zip", zh.exportWriteFailed("/tmp/a.zip"))
        assertEquals("Cannot write /tmp/a.zip", en.exportWriteFailed("/tmp/a.zip"))
        // 整族 14 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.EXPORT_STEP_COLLECT, UiText.EXPORT_STEP_CHECK_MODRINTH,
            UiText.EXPORT_STEP_FINGERPRINT, UiText.EXPORT_STEP_CHECK_CURSEFORGE,
            UiText.EXPORT_STEP_WRITE_ZIP, UiText.EXPORT_STEP_HASH, UiText.EXPORT_STEP_DONE,
            UiText.EXPORT_NETWORK_DOWN, UiText.EXPORT_OFFLINE_NOTE, UiText.EXPORT_CANCELLED,
            UiText.EXPORT_DEFAULT_AUTHOR, UiText.EXPORT_FORMAT_MCBBS_LABEL,
            UiText.EXPORT_FORMAT_CURSE_LABEL, UiText.EXPORT_FORMAT_MRPACK_LABEL,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
            assertEquals(zh[key], zh[key].trim(), key.name + " 在 zh_cn 下带了首尾空白")
            assertEquals(en[key], en[key].trim(), key.name + " 在 en_us 下带了首尾空白")
        }
    }

    @Test
    fun 检查更新卡与接管卡与截图页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 失败那一行：有建议就接在原因后面，没有建议只显示原因。
        assertEquals("网络不通 换一个网络再试", zh.reasonLine("网络不通", "换一个网络再试"))
        assertEquals("网络不通", zh.reasonLine("网络不通", "  "))
        assertEquals("network unreachable try another network", en.reasonLine("network unreachable", "try another network"))
        assertEquals("network unreachable", en.reasonLine("network unreachable", ""))
        // 检查更新：版本号是数字，中文插在句子里，英文也插在句子里。
        assertEquals("正在问 GitHub 上有没有比 0.8.0 更新的发布。", zh.updateChecking("0.8.0"))
        assertEquals("这一版（0.8.0）就是最新的。", zh.updateUpToDate("0.8.0"))
        assertEquals("新版 0.9.0 已经发布（你现在是 0.8.0）。", zh.updateAvailable("0.9.0", "0.8.0"))
        assertEquals("0.9.0 has been released (you are on 0.8.0).", en.updateAvailable("0.9.0", "0.8.0"))
        assertEquals("发布于 2026-12-09", zh.updatePublishedOn("2026-12-09"))
        assertEquals("Download .msi (12.3 MB)", en.updateDownloadMsi("12.3 MB"))
        // 发布说明被截断：中文用全角括号，英文单复数要对。
        assertTrue(zh.updateMoreLines("a\nb", 3).endsWith("（还有 3 行，去发布页看全部）"))
        assertTrue(en.updateMoreLines("a\nb", 1).contains("1 more line"))
        assertTrue(en.updateMoreLines("a\nb", 3).contains("3 more lines"))
        // 接管卡：中文用全角冒号，英文用半角冒号；括号里的说明各自成套。
        assertEquals("认出来了：Paper。", zh.adoptRecognized("Paper"))
        assertEquals("Recognised: Paper.", en.adoptRecognized("Paper"))
        assertEquals("文件都看过了，但登记没写进去：权限不足", zh.adoptSaveFailed("权限不足"))
        assertEquals("依据：jar 文件名 paper", zh.adoptEvidence("jar 文件名 paper"))
        assertEquals("原脚本里的内存：4096 MB；端口 25565", zh.adoptMemory(4096, 25565))
        assertEquals(
            "开服脚本：start.bat（接管时备份一份，原件不动）",
            zh.adoptScript("start.bat"),
        )
        // 截图页：中文量词在数字后面，英文要单复数。
        assertEquals("共 3 张，占 1.2 MB", zh.shotsTotal(3, "1.2 MB"))
        assertTrue(en.shotsTotal(1, "1.2 MB").startsWith("1 screenshot"))
        assertTrue(en.shotsTotal(3, "1.2 MB").startsWith("3 screenshots"))
        assertEquals("今天 · 3 张", zh.shotsDayHeader("今天", 3))
        assertEquals("Today · 1 shot", en.shotsDayHeader("Today", 1))
        assertEquals("已交给系统打开 2026-12-09_1.png。", zh.shotsOpened("2026-12-09_1.png"))
        // 整族 40 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.UPDATE_TITLE, UiText.UPDATE_STATUS_UP_TO_DATE, UiText.UPDATE_STATUS_CHECKING,
            UiText.UPDATE_STATUS_AVAILABLE, UiText.UPDATE_STATUS_FAILED, UiText.UPDATE_IDLE,
            UiText.UPDATE_DOWNLOAD_ZIP, UiText.UPDATE_OPEN_RELEASES, UiText.UPDATE_CHECK_AGAIN,
            UiText.UPDATE_CHECK_NOW, UiText.UPDATE_SELF_REPLACE_NOTE, UiText.UPDATE_SIZE_UNKNOWN,
            UiText.ADOPT_NEED_DIR, UiText.ADOPT_CHECK_CANCELLED, UiText.ADOPT_NO_BACKEND,
            UiText.ADOPT_CANCELLED, UiText.ADOPT_TITLE, UiText.ADOPT_INTRO, UiText.ADOPT_DIR_LABEL,
            UiText.ADOPT_DIR_PLACEHOLDER, UiText.ADOPT_PICK_DIR, UiText.ADOPT_PICK_BUTTON,
            UiText.ADOPT_CHECK, UiText.ADOPT_ADOPT,
            UiText.SHOTS_TITLE, UiText.SHOTS_INTRO, UiText.SHOTS_DIR_TITLE, UiText.SHOTS_DIR_OPENED,
            UiText.SHOTS_OPEN_DIR, UiText.SHOTS_READING, UiText.SHOTS_READING_ELLIPSIS,
            UiText.SHOTS_UNREADABLE, UiText.SHOTS_NONE_TITLE, UiText.SHOTS_NONE_BODY,
            UiText.SHOTS_EMPTY_TITLE, UiText.SHOTS_EMPTY_BODY, UiText.SHOTS_GROUP_HINT,
            UiText.SHOTS_CANNOT_OPEN, UiText.SHOTS_TODAY, UiText.SHOTS_YESTERDAY,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
            assertEquals(zh[key], zh[key].trim(), key.name + " 在 zh_cn 下带了首尾空白")
            assertEquals(en[key], en[key].trim(), key.name + " 在 en_us 下带了首尾空白")
        }
    }

    @Test
    fun 复制实例与多人服务器与查服务器卡的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 复制对话框：撞名提示把版本名插在句子中间，两种语言各自成句。
        assertEquals(
            "撞名不会覆盖：真被占了会自动往后找 1.21.4_3、_4。",
            zh.copyIdHint("1.21.4"),
        )
        assertTrue(en.copyIdHint("1.21.4").contains("1.21.4_2"))
        // 复制进度与结果：中文量词在数字后面，英文要单复数。
        assertEquals("正在复制：3 个文件，2 KB", zh.copyProgress(3, "2 KB"))
        assertEquals("Copying: 3 files, 2 KB", en.copyProgress(3, "2 KB"))
        assertEquals("Copying: 1 file, 2 KB", en.copyProgress(1, "2 KB"))
        assertEquals("复制好了：1.21.4_2（3 个文件，2 KB）。", zh.copyResultHead("1.21.4_2", 3, "2 KB"))
        assertEquals("Copied: 1.21.4_2 (1 file, 2 KB).", en.copyResultHead("1.21.4_2", 1, "2 KB"))
        // 带没带子目录：空列表说「只带了版本文件」，非空要把目录名用各自的顿号连起来。
        assertEquals(zh[UiText.COPY_RESULT_VERSION_ONLY], zh.copyResultCarried(emptyList()))
        assertEquals("带上了 saves、mods。", zh.copyResultCarried(listOf("saves", "mods")))
        assertEquals("Included saves, mods.", en.copyResultCarried(listOf("saves", "mods")))
        assertEquals("有 2 个文件没拷成，那个目录可能读不了，自己看一眼。", zh.copyResultFailed(2))
        assertTrue(en.copyResultFailed(2).contains("2 files"))
        assertTrue(en.copyResultFailed(1).contains("1 file"))
        assertEquals("有 5 个文件目标里已经有了，没覆盖。", zh.copyResultSkipped(5))
        assertTrue(en.copyResultSkipped(5).contains("5 files"))
        // 多人服务器页：路径与备份名插在句子里，两种语言都不许拼出两个空格。
        assertEquals(
            "这里的读写目标是 D:/game/servers.dat。保存前会把原文件复制成 servers.dat.bak，写坏了还能拿回来。",
            zh.serverListTargetNote("D:/game/servers.dat", "servers.dat.bak"),
        )
        assertTrue(en.serverListTargetNote("D:/game/servers.dat", "servers.dat.bak").contains("servers.dat.bak"))
        // 服务器条数：中文「个」，英文单复数。
        assertEquals("1 个服务器。", zh.serverListCount(1))
        assertEquals("3 个服务器。", zh.serverListCount(3))
        assertEquals("1 server.", en.serverListCount(1))
        assertEquals("3 servers.", en.serverListCount(3))
        assertEquals("已保存到 D:/game/servers.dat，下次打开游戏就能在多人列表里看到。", zh.serverListSaved("D:/game/servers.dat"))
        assertTrue(en.serverListSaved("D:/game/servers.dat").contains("D:/game/servers.dat"))
        // 查服务器卡：人数、延迟、协议三段的单位跟着语种走。
        assertEquals("在线 3 / 20", zh.serverStatusPlayers(3, 20))
        assertEquals("3 / 20 online", en.serverStatusPlayers(3, 20))
        assertEquals("延迟 42 ms", zh.serverStatusLatency(42L))
        assertEquals("42 ms latency", en.serverStatusLatency(42L))
        assertEquals("play.example.com:25565 · 协议 765 · 带图标", zh.serverStatusProtocol("play.example.com:25565", 765, true))
        assertEquals("play.example.com:25565 · 协议 765", zh.serverStatusProtocol("play.example.com:25565", 765, false))
        assertEquals("play.example.com:25565 · protocol 765 · with icon", en.serverStatusProtocol("play.example.com:25565", 765, true))
        assertEquals("查询失败：连不上", zh.serverStatusQueryFailed("连不上"))
        assertEquals("Query failed: unreachable", en.serverStatusQueryFailed("unreachable"))
        // 整族 40 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.COPY_TITLE, UiText.COPY_ID_LABEL, UiText.COPY_SCOPE_TITLE,
            UiText.COPY_SCOPE_VERSION_ONLY_LABEL, UiText.COPY_SCOPE_VERSION_ONLY_DETAIL,
            UiText.COPY_SCOPE_WITH_SAVES_LABEL, UiText.COPY_SCOPE_WITH_SAVES_DETAIL,
            UiText.COPY_SCOPE_WITH_DATA_LABEL, UiText.COPY_SCOPE_WITH_DATA_DETAIL,
            UiText.COPY_PROGRESS_FILES, UiText.COPY_BUSY, UiText.COPY_CONFIRM,
            UiText.COPY_RESULT_VERSION_ONLY,
            UiText.SLIST_TITLE, UiText.SLIST_CARD_TITLE, UiText.SLIST_READING,
            UiText.SLIST_READING_ELLIPSIS, UiText.SLIST_ADD, UiText.SLIST_SAVING,
            UiText.SLIST_DIR_OPENED, UiText.SLIST_OPEN_DIR, UiText.SLIST_DIRTY,
            UiText.SLIST_NAME_LABEL, UiText.SLIST_ADDR_LABEL, UiText.SLIST_DELETE,
            UiText.SLIST_SUMMARY_EMPTY, UiText.SLIST_ADDR_EMPTY, UiText.SLIST_ADDR_BROKEN,
            UiText.SLIST_NOTICE_CANCELLED,
            UiText.SRVSTATUS_TITLE, UiText.SRVSTATUS_INTRO, UiText.SRVSTATUS_ADDR_LABEL,
            UiText.SRVSTATUS_BUSY, UiText.SRVSTATUS_QUERY, UiText.SRVSTATUS_PARSE_ERROR,
            UiText.SRVSTATUS_NO_IMPL, UiText.SRVSTATUS_NO_IMPL_HINT,
            UiText.SRVSTATUS_PLAYERS_UNKNOWN, UiText.SRVSTATUS_MOTD_EMPTY, UiText.SRVSTATUS_CANCELLED,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
            assertEquals(zh[key], zh[key].trim(), key.name + " 在 zh_cn 下带了首尾空白")
            assertEquals(en[key], en[key].trim(), key.name + " 在 en_us 下带了首尾空白")
        }
    }

    @Test
    fun 日志过滤与已装组件与服务端控制台与新闻页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 日志区标题：行数跟在后面，英文走单复数。
        assertEquals("日志 · 12 行", zh.logHeaderTotal(12))
        assertEquals("Log · 1 line", en.logHeaderTotal(1))
        assertEquals("Log · 12 lines", en.logHeaderTotal(12))
        assertEquals("日志 · 显示 3 / 12 行 · WARN 以上", zh.logHeaderFiltered(3, 12, zh.logDescMinLevel("WARN")))
        assertTrue(en.logHeaderFiltered(3, 12, "WARN and above").contains("showing 3 of 12 lines"))
        // 空态两句：没筛时讲的是 stdout/stderr，筛了要把条件念回去。
        assertEquals("启动后游戏的 stdout/stderr 会实时出现在这里。", zh.logEmptyIdle())
        assertEquals(
            "当前条件（含「mod」）下没有匹配的行。把条件放宽一点，或者点「清空条件」。",
            zh.logEmptyFiltered(zh.logDescKeyword("mod")),
        )
        assertTrue(en.logEmptyFiltered("contains \"mod\"").contains("Clear filters"))
        // 条件描述四种形态，串起来就是标题里那一段。
        assertEquals("没设条件", zh.logDescNone())
        assertEquals("no filter set", en.logDescNone())
        assertEquals("WARN 以上", zh.logDescMinLevel("WARN"))
        assertEquals("WARN and above", en.logDescMinLevel("WARN"))
        assertEquals("来源 服务器", zh.logDescSource("服务器"))
        assertEquals("source Server", en.logDescSource("Server"))
        assertEquals("含「mod」", zh.logDescKeyword("mod"))
        assertEquals("contains \"mod\"", en.logDescKeyword("mod"))
        // 来源按钮：空表示不限来源，非空把来源名接在后面。
        assertEquals("来源：全部", zh.logSourceButton(""))
        assertEquals("来源：服务器", zh.logSourceButton("服务器"))
        assertEquals("Source: all", en.logSourceButton(""))
        assertEquals("Source: Server", en.logSourceButton("Server"))
        // 导出提示：带不带筛选是两种句子，行数要单复数。
        assertEquals("已导出 3 行到 D:/logs/a.log", zh.logExported(3, "D:/logs/a.log"))
        assertEquals("Exported 1 line to D:/logs/a.log", en.logExported(1, "D:/logs/a.log"))
        assertEquals(
            "已导出 3 行到 D:/logs/a.log（只含当前条件：WARN 以上）",
            zh.logExportedFiltered(3, "D:/logs/a.log", zh.logDescMinLevel("WARN")),
        )
        assertTrue(en.logExportedFiltered(3, "D:/logs/a.log", "WARN and above").contains("current filter only"))
        // 无级别的行也计数，不能因为没级别就不报。
        assertEquals("无级别 4", zh.logTallyUnknown(4))
        assertEquals("unlevelled 4", en.logTallyUnknown(4))
        // 组件删除确认框：文件名插在标题里。
        assertEquals("删掉 sodium.jar？", zh.compDeleteTitle("sodium.jar"))
        assertEquals("Delete sodium.jar?", en.compDeleteTitle("sodium.jar"))
        assertEquals("已停用 3 个", zh.compDisabledCount(3))
        assertEquals("1 disabled item", en.compDisabledCount(1))
        assertEquals("3 disabled items", en.compDisabledCount(3))
        // 控制台：退出码、两条通道说明。
        assertEquals("退出码 1", zh.consoleExitCode(1))
        assertEquals("Exit code 1", en.consoleExitCode(1))
        assertEquals(
            "命令通道：标准输入（只有本启动器起的这个服务端收得到）",
            zh.consoleChannel(true),
        )
        assertEquals(
            "命令通道：RCON（服务端开着 RCON，和谁起的进程无关）",
            zh.consoleChannel(false),
        )
        assertTrue(en.consoleChannel(true).contains("stdin"))
        assertTrue(en.consoleChannel(false).contains("RCON"))
        // 新闻页警告行：上游给了警告就接在提示后面。
        assertEquals("· 有 2 条公告解析失败", zh.newsWarning("有 2 条公告解析失败"))
        assertEquals("· 2 announcements failed to parse", en.newsWarning("2 announcements failed to parse"))
        // 报错横幅：一个原因与多个原因是两句，多个要把个数念出来。
        assertEquals("服务端起不来，认出了 3 个原因，按顺序处理：", zh.adviceHeadlineMany(3))
        assertEquals("The server will not start; 1 cause identified, handle them in order:", en.adviceHeadlineMany(1))
        assertEquals("The server will not start; 3 causes identified, handle them in order:", en.adviceHeadlineMany(3))
        // 整族 37 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.LOG_TITLE, UiText.LOG_LEVEL_ANY, UiText.LOG_KEYWORD_LABEL,
            UiText.LOG_CLEAR, UiText.LOG_SOURCE_ALL_OPTION,
            UiText.COMP_HINT_ENABLED, UiText.COMP_HINT_DISABLED, UiText.COMP_DISABLE,
            UiText.COMP_ENABLE, UiText.COMP_DELETE, UiText.COMP_DELETE_BODY,
            UiText.COMP_DELETE_FILE, UiText.COMP_CANCEL, UiText.COMP_COLLAPSE,
            UiText.COMP_EXPAND, UiText.COMP_DISABLED_NOTE,
            UiText.CONSOLE_TITLE_STARTING, UiText.CONSOLE_TITLE_RUNNING,
            UiText.CONSOLE_TITLE_STOPPED, UiText.CONSOLE_STOP, UiText.CONSOLE_NO_OUTPUT,
            UiText.CONSOLE_INPUT_PLACEHOLDER, UiText.CONSOLE_SEND, UiText.CONSOLE_COMMON_HINTS,
            UiText.NEWS_TITLE, UiText.NEWS_REFRESH, UiText.NEWS_INTRO,
            UiText.NEWS_LOADING_ACCESSIBLE, UiText.NEWS_LOADING, UiText.NEWS_FAIL_TITLE,
            UiText.NEWS_FAIL_NOTE, UiText.NEWS_FAIL_RETRY, UiText.NEWS_EMPTY_TITLE,
            UiText.NEWS_EMPTY_NOTE, UiText.NEWS_OPENED, UiText.NEWS_READ_MORE,
            UiText.ADVICE_HEADLINE_ONE,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
            assertEquals(zh[key], zh[key].trim(), key.name + " 在 zh_cn 下带了首尾空白")
            assertEquals(en[key], en[key].trim(), key.name + " 在 en_us 下带了首尾空白")
        }
    }

    @Test
    fun 备份还原与导入与外壳与搜索的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 备份与还原的收尾句：个数与大小都跟着走，英文走单复数。
        assertEquals("备份好了：a.zip（1 个文件，2.0 MB）。", zh.archiveBackupDone("a.zip", 1, "2.0 MB"))
        assertEquals("Backed up a.zip (1 file, 2.0 MB).", en.archiveBackupDone("a.zip", 1, "2.0 MB"))
        assertEquals("Backed up a.zip (3 files, 2.0 MB).", en.archiveBackupDone("a.zip", 3, "2.0 MB"))
        assertTrue(zh.archiveBackupSkipped(2).contains("2 个文件"))
        assertTrue(en.archiveBackupSkipped(1).contains("1 file"))
        assertTrue(en.archiveBackupSkipped(2).contains("2 files"))
        assertEquals("还原好了：1.20.1（1 个文件，2.0 MB）。", zh.archiveRestoreDone("1.20.1", 1, "2.0 MB"))
        assertTrue(en.archiveRestoreDone("1.20.1", 2, "2.0 MB").contains("(2 files, 2.0 MB)"))
        assertTrue(zh.archiveRestoreRenamed("我的世界").contains("我的世界"))
        assertTrue(en.archiveRestoreRenamed("My World").contains("My World"))
        // 备注对话框：标题带实例名，正文把字数上限念出来。
        assertEquals("给「甲」写备注", zh.noteDialogTitle("甲"))
        assertEquals("Note for \"Jia\"", en.noteDialogTitle("Jia"))
        assertTrue(zh.noteDialogBody(200).contains("200"))
        assertTrue(en.noteDialogBody(200).contains("200"))
        // 从别的启动器导入：来源名走 labelOf，VANILLA 这一条要跟着语言走。
        assertEquals("这个系统上常见的 .minecraft", zh[UiText.IMPORT_FROM_SOURCE_VANILLA])
        assertEquals("the usual .minecraft on this system", en[UiText.IMPORT_FROM_SOURCE_VANILLA])
        // 换机迁移：导出那句带路径，导入那条要数出个数。
        assertTrue(zh.settingsExportNote("D:/a.json").contains("D:/a.json"))
        assertTrue(en.settingsExportNote("D:/a.json").contains("D:/a.json"))
        assertEquals("导进来了 2 项：A、B。", zh.settingsImportApplied(2, listOf("A", "B")))
        assertTrue(en.settingsImportApplied(1, listOf("A")).contains("1 item"))
        assertTrue(en.settingsImportApplied(2, listOf("A", "B")).contains("2 items"))
        assertTrue(zh.settingsImportSkipped(1, listOf("X")).contains("没导的有 1 项"))
        // 界面缩放：大、小、一致三种说法都要分得开。
        assertEquals("与系统一致", zh[UiText.UI_SCALE_SAME])
        assertEquals("Same as the system", en[UiText.UI_SCALE_SAME])
        assertEquals("比系统大 15%", zh.uiScaleBigger(15))
        assertEquals("比系统小 10%", zh.uiScaleSmaller(10))
        assertTrue(en.uiScaleBigger(15).contains("15%"))
        assertTrue(zh[UiText.UI_SCALE_NOTE_SAME].contains("系统本来的大小"))
        assertTrue(en.uiScaleNoteSmaller(10).contains("100%"))
        // 系统外壳与文件选择器：动作名进句子，缺后端那句两种语言都带动作名。
        assertEquals("打开文件夹", zh[UiText.SHELL_ACTION_OPEN_DIR])
        assertEquals("open the folder", en[UiText.SHELL_ACTION_OPEN_DIR])
        assertTrue(zh.shellUnavailable(zh[UiText.SHELL_ACTION_OPEN_DIR]).contains("打开文件夹"))
        assertTrue(en.shellUnavailable(en[UiText.SHELL_ACTION_OPEN_DIR]).contains("open the folder"))
        assertTrue(zh.pickUnavailable(zh[UiText.PICK_ACTION_DIR]).contains("选目录"))
        assertTrue(en.pickUnavailable(en[UiText.PICK_ACTION_DIR]).contains("pick a folder"))
        assertEquals("已取消。", zh[UiText.SHELL_CANCELLED])
        assertEquals("Cancelled.", en[UiText.SHELL_CANCELLED])
        // 内存滑条：两句话都跟着走，上限那句要把格式化后的内存念出来。
        assertTrue(zh.memorySliderNote("32.0 GB").contains("32.0 GB"))
        assertTrue(en.memorySliderNote("32.0 GB").contains("32.0 GB"))
        assertEquals("内存 2048 MB（2 GB）", zh.memorySliderLabel(2048, "2 GB"))
        assertTrue(en.memorySliderLabel(2048, "2 GB").contains("2048 MB"))
        assertTrue(zh.memoryPressureHint("30.0 GB", "32.0 GB").contains("30.0 GB"))
        assertTrue(en.memoryPressureHint("30.0 GB", "32.0 GB").contains("30.0 GB"))
        // 全局搜索：分类名、结果头、空态两句。
        assertEquals("实例", zh[UiText.SEARCH_KIND_INSTANCE])
        assertEquals("instance", en[UiText.SEARCH_KIND_INSTANCE])
        assertEquals("一级页 · 设置", zh.searchPlaceTopLevel("设置"))
        assertEquals("设置 下的二级项", zh.searchPlaceSub("设置"))
        assertEquals("找到 1 条 · 实例 1", zh.searchResultHeader(1, listOf("实例 1")))
        assertTrue(en.searchResultHeader(1, listOf("instance 1")).contains("1 result"))
        assertTrue(en.searchResultHeader(2, listOf("instance 2")).contains("2 results"))
        assertTrue(zh.searchEmptyMiss("abc").contains("abc"))
        assertTrue(en.searchEmptyMiss("abc").contains("abc"))
        // 首次运行选模式：正文要把默认模式名念进去。
        assertTrue(zh.uiModeChooserBody("完整").contains("完整"))
        assertTrue(en.uiModeChooserBody("Full").contains("Full"))
        // 整族 41 个键：两种语言都不许空，也不许两边是同一句。
        val keys = listOf(
            UiText.ARCHIVE_RESTORE_REGISTERED,
            UiText.IMPORT_FROM_TITLE, UiText.IMPORT_FROM_SCANNING,
            UiText.IMPORT_DIRECTORY_NONE, UiText.IMPORT_DIRECTORY_FOUND_NOTE,
            UiText.IMPORT_FROM_USE, UiText.IMPORT_FROM_CLOSE,
            UiText.IMPORT_FROM_SOURCE_VANILLA, UiText.SETTINGS_XFER_NOTHING,
            UiText.UI_SCALE_SAME, UiText.UI_SCALE_NOTE_SAME,
            UiText.SHELL_ACTION_OPEN_DIR, UiText.SHELL_ACTION_OPEN_FILE, UiText.SHELL_ACTION_OPEN_URL,
            UiText.SHELL_ACTION_COPY_TEXT, UiText.SHELL_UNAVAILABLE_HINT, UiText.SHELL_CANCELLED,
            UiText.PICK_ACTION_DIR, UiText.PICK_ACTION_FILE, UiText.PICK_ACTION_SAVE,
            UiText.PICK_UNAVAILABLE_HINT, UiText.MEMORY_SLIDER_NOTE,
            UiText.SEARCH_KIND_INSTANCE, UiText.SEARCH_KIND_MOD, UiText.SEARCH_KIND_PLACE,
            UiText.SEARCH_DLG_EMPTY_HINT, UiText.SEARCH_DLG_TITLE, UiText.SEARCH_DLG_PLACEHOLDER,
            UiText.SEARCH_DLG_LOADING, UiText.SEARCH_DLG_CLOSE,
            UiText.UI_MODE_CHOOSER_TITLE, UiText.UI_MODE_CHOOSER_USE, UiText.UI_MODE_CHOOSER_LATER,
            UiText.VERSION_SCOPE_LABEL, UiText.VERSION_SCOPE_SNAPSHOT, UiText.VERSION_SCOPE_ANCIENT,
            UiText.LOCK_MARK_UNLOCK_TIP, UiText.LOCK_MARK_LOCK_TIP,
            UiText.PIN_MARK_UNPIN_TIP, UiText.PIN_MARK_PIN_TIP, UiText.LOG_RETURN_LATEST,
        )
        keys.forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
            assertEquals(zh[key], zh[key].trim(), key.name + " 在 zh_cn 下带了首尾空白")
            assertEquals(en[key], en[key].trim(), key.name + " 在 en_us 下带了首尾空白")
        }
    }

    @Test
    fun 手机侧栏的导航名按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 手机端自己的一套导航键：桌面把「帮助」「关于」收在「更多」下面、「实例」是启动页里的卡，
        // 两端侧栏不是同一棵树，所以不共用 PAGE_/SUB_。
        val tabs = listOf(
            UiText.ANDROID_TAB_LAUNCH, UiText.ANDROID_TAB_INSTANCE, UiText.ANDROID_TAB_DOWNLOAD,
            UiText.ANDROID_TAB_LINK, UiText.ANDROID_TAB_HELP, UiText.ANDROID_TAB_SETTINGS,
            UiText.ANDROID_TAB_ABOUT,
        )
        assertEquals(7, tabs.size)
        assertEquals("实例", zh[UiText.ANDROID_TAB_INSTANCE])
        assertEquals("Instances", en[UiText.ANDROID_TAB_INSTANCE])
        assertEquals("联机", zh[UiText.ANDROID_TAB_LINK])
        assertEquals("Multiplayer", en[UiText.ANDROID_TAB_LINK])

        val subs = listOf(
            UiText.ANDROID_SUB_VANILLA, UiText.ANDROID_SUB_MODS, UiText.ANDROID_SUB_SHADERS,
            UiText.ANDROID_SUB_SERVER, UiText.ANDROID_SUB_GENERAL, UiText.ANDROID_SUB_ACCOUNT,
            UiText.ANDROID_SUB_JAVA, UiText.ANDROID_SUB_DIAG, UiText.ANDROID_SUB_TOOLBOX,
        )
        assertEquals(9, subs.size)
        assertEquals("原版与加载器", zh[UiText.ANDROID_SUB_VANILLA])
        assertEquals("光影资源包", zh[UiText.ANDROID_SUB_SHADERS])
        assertEquals("Shaders & Resource Packs", en[UiText.ANDROID_SUB_SHADERS])
        assertEquals("百宝箱", zh[UiText.ANDROID_SUB_TOOLBOX])
        assertEquals("Toolbox", en[UiText.ANDROID_SUB_TOOLBOX])

        (tabs + subs).forEach { key ->
            assertTrue(zh[key].isNotBlank(), "zh_cn 的 " + key.name + " 是空的")
            assertTrue(en[key].isNotBlank(), "en_us 的 " + key.name + " 是空的")
            assertEquals(zh[key], zh[key].trim(), key.name + " 在 zh_cn 下带了首尾空白")
            assertEquals(en[key], en[key].trim(), key.name + " 在 en_us 下带了首尾空白")
            // Java 是专有名词，两种语言本来就该写成同一个词，跳过这一条。
            if (key != UiText.ANDROID_SUB_JAVA) {
                assertNotEquals(zh[key], en[key], key.name + " 两种语言是同一句，是不是漏翻了")
            }
        }
        // 两端各自一套：桌面的 PAGE_HELP 与手机的 ANDROID_TAB_HELP 是两条独立的键，
        // 以后改一端的措辞不该牵动另一端。
        assertEquals("Help", en[UiText.ANDROID_TAB_HELP])
        assertEquals("帮助", zh[UiText.ANDROID_TAB_HELP])
    }

    @Test
    fun 联机页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        assertEquals("扫描局域网", zh.androidLinkScan)
        assertEquals("Scan the network", en.androidLinkScan)
        assertEquals("局域网里的世界", zh.androidLinkWorldsTitle)
        assertEquals("Worlds on this network", en.androidLinkWorldsTitle)
        assertEquals("让朋友连到你", zh.androidLinkHostTitle)
        assertEquals("Let a friend reach you", en.androidLinkHostTitle)
        assertEquals("同一 Wi-Fi/局域网，朋友直接用这个", zh.androidLinkKindLan)
        assertEquals("Public IPv6; works across networks when the other side has it too", en.androidLinkKindIpv6)

        val sentences = listOf(            zh.androidLinkIntro, zh.androidLinkScan, zh.androidLinkScanning, zh.androidLinkWorldsTitle,
            zh.androidLinkIdleHint, zh.androidLinkErrorTitle, zh.androidLinkNoWorld, zh.androidLinkManualTitle,
            zh.androidLinkManualIntro, zh.androidLinkAddrLabel, zh.androidLinkAddrInvalid, zh.androidLinkHostTitle,
            zh.androidLinkHostNote, zh.androidLinkPortLabel, zh.androidLinkReload, zh.androidLinkNoAddr,
            zh.androidLinkKindLan, zh.androidLinkKindIpv6, zh.androidLinkKindOther, zh.androidLinkWhyTitle,
            zh.androidLinkWhyBody, zh.androidLinkWhyCross,
            zh.androidLinkScanningHint(5), zh.androidLinkScannedHint("5.0", 3),
        )
        val others = listOf(            en.androidLinkIntro, en.androidLinkScan, en.androidLinkScanning, en.androidLinkWorldsTitle,
            en.androidLinkIdleHint, en.androidLinkErrorTitle, en.androidLinkNoWorld, en.androidLinkManualTitle,
            en.androidLinkManualIntro, en.androidLinkAddrLabel, en.androidLinkAddrInvalid, en.androidLinkHostTitle,
            en.androidLinkHostNote, en.androidLinkPortLabel, en.androidLinkReload, en.androidLinkNoAddr,
            en.androidLinkKindLan, en.androidLinkKindIpv6, en.androidLinkKindOther, en.androidLinkWhyTitle,
            en.androidLinkWhyBody, en.androidLinkWhyCross,
            en.androidLinkScanningHint(5), en.androidLinkScannedHint("5.0", 3),
        )
        assertEquals(24, sentences.size)
        sentences.forEach { assertTrue(it.isNotBlank()) }
        others.forEach { assertTrue(it.isNotBlank()) }
        sentences.indices.forEach { assertNotEquals(sentences[it], others[it]) }

        // 带参的两句要真的把参数拼进去。
        assertTrue(zh.androidLinkScanningHint(5).contains("5"))
        assertTrue(zh.androidLinkScannedHint("5.0", 3).contains("3"))
        assertTrue(en.androidLinkScannedHint("5.0", 1).contains("1 world"))
        assertTrue(en.androidLinkScannedHint("5.0", 2).contains("2 worlds"))
    }


    @Test
    fun 手机检查更新卡的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        assertTrue(zh.androidUpdateInstallNote.contains("apk"))
        assertTrue(en.androidUpdateInstallNote.contains("apk"))
        assertEquals("这一版没挂 apk 安装包，去发布页看看。", zh.androidUpdateNoApk)

        val sentences = listOf(
            zh.androidUpdateInstallNote, zh.androidUpdateNoApk, zh.androidUpdateSelfReplaceNote,
            zh.updateDownloadApk("12.3 MB"),
        )
        val others = listOf(
            en.androidUpdateInstallNote, en.androidUpdateNoApk, en.androidUpdateSelfReplaceNote,
            en.updateDownloadApk("12.3 MB"),
        )
        assertEquals(4, sentences.size)
        sentences.forEach { assertTrue(it.isNotBlank()) }
        others.forEach { assertTrue(it.isNotBlank()) }
        sentences.indices.forEach { assertNotEquals(sentences[it], others[it]) }

        // 体积要真的拼进去。
        assertTrue(zh.updateDownloadApk("12.3 MB").contains("12.3 MB"))
        assertTrue(en.updateDownloadApk("12.3 MB").contains("12.3 MB"))
    }

    @Test
    fun 手机Java页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        assertEquals("删掉 Java 17？", zh.androidJavaRemoveTitle("Java 17"))
        assertEquals("Delete Java 17?", en.androidJavaRemoveTitle("Java 17"))
        assertEquals("留着", zh.androidJavaRemoveKeep)
        assertEquals("Keep it", en.androidJavaRemoveKeep)
        assertEquals("装在这里：/data/java", zh.androidJavaInstallDir("/data/java"))
        assertEquals("Installed here: /data/java", en.androidJavaInstallDir("/data/java"))
        assertEquals("约 40 MB · arm64-v8a", zh.androidJavaSizeLine("40 MB", "arm64-v8a"))
        assertEquals("About 40 MB · arm64-v8a", en.androidJavaSizeLine("40 MB", "arm64-v8a"))
        assertEquals("32 位", zh.androidJavaBits(32))
        assertEquals("32-bit", en.androidJavaBits(32))

        // 架构串跟语种走顿号还是逗号，所以传的是表不是拼好的串。
        assertTrue(zh.androidJavaUnsupportedAbi(listOf("mips", "riscv64")).contains("mips、riscv64"))
        assertTrue(en.androidJavaUnsupportedAbi(listOf("mips", "riscv64")).contains("mips, riscv64"))

        // 一行摘要：有架构有位数、缺一个、两个都缺三种形状都要拼得出来。
        assertEquals("Java 17，aarch64 64 位", zh.androidJavaRuntimeLabel(17, "aarch64", 64))
        assertEquals("Java 17, aarch64 64-bit", en.androidJavaRuntimeLabel(17, "aarch64", 64))
        assertEquals("Java 21，arm64", zh.androidJavaRuntimeLabel(21, "arm64", null))
        assertEquals("Java 8 32-bit", en.androidJavaRuntimeLabel(8, null, 32))
        assertEquals("Java 8", zh.androidJavaRuntimeLabel(8, null, null))

        val sentences = listOf(
            zh.androidJavaIntro, zh.androidJavaIntro2,
            zh.androidJavaDetectedLine(listOf("Java 17", "Java 21")),
            zh.androidJavaNeedNote,
            zh.androidJavaUnsupportedAbi(listOf("x86")),
            zh.androidJavaDownloadingLabel,
            zh.androidJavaInstallDir("/data/java"),
            zh.androidJavaRemoveTitle("Java 17"),
            zh.androidJavaRemoveBody("/data/java/jre17"),
            zh.androidJavaRemoveConfirm,
            zh.androidJavaRemoveKeep,
            zh.androidJavaOwnedLine(listOf("A", "B"), 5),
            zh.androidJavaSizeLine("40 MB", "x86_64"),
            zh.androidJavaInstalledAt("/data/java/jre17"),
            zh.androidJavaBits(64),
            zh.androidJavaRuntimeLabel(17, "aarch64", 64),
        )
        val others = listOf(
            en.androidJavaIntro, en.androidJavaIntro2,
            en.androidJavaDetectedLine(listOf("Java 17", "Java 21")),
            en.androidJavaNeedNote,
            en.androidJavaUnsupportedAbi(listOf("x86")),
            en.androidJavaDownloadingLabel,
            en.androidJavaInstallDir("/data/java"),
            en.androidJavaRemoveTitle("Java 17"),
            en.androidJavaRemoveBody("/data/java/jre17"),
            en.androidJavaRemoveConfirm,
            en.androidJavaRemoveKeep,
            en.androidJavaOwnedLine(listOf("A", "B"), 5),
            en.androidJavaSizeLine("40 MB", "x86_64"),
            en.androidJavaInstalledAt("/data/java/jre17"),
            en.androidJavaBits(64),
            en.androidJavaRuntimeLabel(17, "aarch64", 64),
        )
        assertEquals(16, sentences.size)
        sentences.forEach { assertTrue(it.isNotBlank(), it) }
        sentences.zip(others).forEach { (a, b) -> assertNotEquals(a, b) }

        // 「等 N 个」只在真的多出来时才出现。
        assertTrue(zh.androidJavaOwnedLine(listOf("A", "B"), 5).contains("5"))
        assertEquals("A、B", zh.androidJavaOwnedLine(listOf("A", "B"), 2))
        assertEquals("A, B", en.androidJavaOwnedLine(listOf("A", "B"), 2))
    }

    @Test
    fun 安卓系统外壳的失败话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        assertEquals("没有网址可打开。", zh.androidShellNoUrl)
        assertEquals("There is no address to open.", en.androidShellNoUrl)
        assertEquals("手动复制到浏览器里。", zh.androidShellSchemeHint)
        assertEquals("这台设备没有剪贴板服务。", zh.androidShellNoClipboard)
        assertEquals("把路径复制出来，在手机的文件管理器里自己找。", zh.androidShellCopyPathHint)

        // 带参的那几条：参数必须真的拼进去，不能只是「两种语言不一样」。
        assertTrue(zh.androidShellSchemeBlocked("ftp://x").contains("ftp://x"))
        assertTrue(en.androidShellSchemeBlocked("ftp://x").contains("ftp://x"))
        assertTrue(zh.androidShellCopyUrlHint("https://a.b").contains("https://a.b"))
        assertTrue(en.androidShellBrowserFailed("boom").contains("boom"))
        assertTrue(zh.androidShellNoFileManager("打开文件夹", "/sdcard/x").contains("打开文件夹"))
        assertTrue(zh.androidShellNoFileManager("打开文件夹", "/sdcard/x").contains("/sdcard/x"))

        val sentences = listOf(
            zh.androidShellNoUrl,
            zh.androidShellSchemeBlocked("u"),
            zh.androidShellSchemeHint,
            zh.androidShellNoBrowser,
            zh.androidShellCopyUrlHint("u"),
            zh.androidShellBrowserFailed("r"),
            zh.androidShellNoClipboard,
            zh.androidShellSelectAndCopyHint,
            zh.androidShellClipboardFailed,
            zh.androidShellNoFileManager("w", "p"),
            zh.androidShellCopyPathHint,
        )
        val others = listOf(
            en.androidShellNoUrl,
            en.androidShellSchemeBlocked("u"),
            en.androidShellSchemeHint,
            en.androidShellNoBrowser,
            en.androidShellCopyUrlHint("u"),
            en.androidShellBrowserFailed("r"),
            en.androidShellNoClipboard,
            en.androidShellSelectAndCopyHint,
            en.androidShellClipboardFailed,
            en.androidShellNoFileManager("w", "p"),
            en.androidShellCopyPathHint,
        )
        assertEquals(11, sentences.size)
        assertTrue(zh.androidCopiedChars(42).contains("42"))
        assertTrue(en.androidCopiedChars(42).contains("42"))
        assertNotEquals(zh.androidCopiedChars(42), en.androidCopiedChars(42))
        assertEquals(sentences.size, others.size)
        sentences.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trim(), it) }
        others.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trim(), it) }
        sentences.indices.forEach { assertNotEquals(sentences[it], others[it]) }
    }
    @Test
    fun 手机安装任务的提示按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        assertEquals("已取消", zh.androidInstallCancelledWord)
        assertEquals("Cancelled", en.androidInstallCancelledWord)
        assertEquals("前置", zh.androidInstallDepsTitle)
        assertEquals("Dependencies", en.androidInstallDepsTitle)
        assertEquals("服务端装好了", zh.androidServerInstallDoneTitle)
        assertEquals("Server installed", en.androidServerInstallDoneTitle)
        assertEquals("装 Sodium 失败：校验没过", zh.androidInstallFailed("Sodium", "校验没过"))
        assertEquals("Could not install Sodium: check failed", en.androidInstallFailed("Sodium", "check failed"))

        // 空表不该拼出「还有 0 个没装上」。
        assertEquals("", zh.androidInstallDepsFailedList(emptyList()))
        assertEquals("", en.androidInstallDepsFailedList(emptyList()))
        assertTrue(
            zh.androidInstallDepsFailedList(listOf("a" to "b", "c" to "d"))
                .contains("a（b）；c（d）"),
        )
        assertTrue(
            en.androidInstallDepsFailedList(listOf("a" to "b"))
                .contains("a (b)"),
        )

        // 单复数只在英文侧分：1 个 mod 不加 s。
        assertTrue(en.androidInstallNeedDeps(1).contains("1 dependency"))
        assertTrue(en.androidInstallNeedDeps(3).contains("3 dependencies"))
        assertTrue(en.androidInstallDepsInstalled(listOf("Sodium")).contains("1 mod"))
        assertTrue(en.androidInstallDepsInstalled(listOf("Sodium", "Iris")).contains("2 mods"))

        val sentences = listOf(
            zh.androidInstallCancelledWord,
            zh.androidInstallFailed("t", "w"),
            zh.androidInstallDoneTitle("t"),
            zh.androidInstallDoneBody("i", "s", "e"),
            zh.androidInstallDoneMessage("i", "t", "v", "s", "e"),
            zh.androidInstallCancelNote("t"),
            zh.androidInstallCancelNote(""),
            zh.androidInstallNothingExtra,
            zh.androidInstallNeedRequired(2),
            zh.androidInstallNeedDeps(2),
            zh.androidInstallBlocking(2),
            zh.androidInstallOptional(2),
            zh.androidInstallEmbedded(2),
            zh.androidInstallDepsTitle,
            zh.androidInstallDepsInstalled(listOf("a", "b")),
            zh.androidInstallDepsFailedList(listOf("a" to "b")),
            zh.androidInstallDepsAllDone,
            zh.androidInstallDepsDoneTitle,
            zh.androidInstallDepsPartialTitle,
            zh.androidInstallDepsMessage("i", "x"),
            zh.androidInstallDepsCancelled,
            zh.androidInstallDepsFailed("w"),
            zh.androidPackInstallDoneBody("i", "s"),
            zh.androidPackInstallDoneMessage("i", "f", "v", "s"),
            zh.androidServerInstallPreparing("Paper", "1.20.1"),
            zh.androidServerInstallDoneTitle,
            zh.androidServerInstallFailed("w"),
            zh.androidServerInstallCancelled,
        )
        val others = listOf(
            en.androidInstallCancelledWord,
            en.androidInstallFailed("t", "w"),
            en.androidInstallDoneTitle("t"),
            en.androidInstallDoneBody("i", "s", "e"),
            en.androidInstallDoneMessage("i", "t", "v", "s", "e"),
            en.androidInstallCancelNote("t"),
            en.androidInstallCancelNote(""),
            en.androidInstallNothingExtra,
            en.androidInstallNeedRequired(2),
            en.androidInstallNeedDeps(2),
            en.androidInstallBlocking(2),
            en.androidInstallOptional(2),
            en.androidInstallEmbedded(2),
            en.androidInstallDepsTitle,
            en.androidInstallDepsInstalled(listOf("a", "b")),
            en.androidInstallDepsFailedList(listOf("a" to "b")),
            en.androidInstallDepsAllDone,
            en.androidInstallDepsDoneTitle,
            en.androidInstallDepsPartialTitle,
            en.androidInstallDepsMessage("i", "x"),
            en.androidInstallDepsCancelled,
            en.androidInstallDepsFailed("w"),
            en.androidPackInstallDoneBody("i", "s"),
            en.androidPackInstallDoneMessage("i", "f", "v", "s"),
            en.androidServerInstallPreparing("Paper", "1.20.1"),
            en.androidServerInstallDoneTitle,
            en.androidServerInstallFailed("w"),
            en.androidServerInstallCancelled,
        )
        assertEquals(sentences.size, others.size)
        sentences.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trim(), it) }
        others.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trim(), it) }
        sentences.indices.forEach { assertNotEquals(sentences[it], others[it]) }
    }


    @Test
    fun 手机诊断页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        assertEquals("是", zh.androidDiagYes)
        assertEquals("Yes", en.androidDiagYes)
        assertEquals("应用", zh.androidDiagSectionApp)
        assertEquals("App", en.androidDiagSectionApp)
        assertEquals("鸭嘴兽启动器 · 诊断信息", zh.androidDiagExportHeadline(false))
        assertTrue(en.androidDiagExportHeadline(false).endsWith(" · diagnostics"))
        assertEquals("(null)", zh.androidDiagNull)
        assertEquals("(null)", en.androidDiagNull)
        assertEquals("、", zh.androidDiagListSeparator)
        assertEquals(", ", en.androidDiagListSeparator)
        assertEquals("14（SDK 34）", zh.androidDiagAndroidVersionValue("14", 34))
        assertEquals("14 (SDK 34)", en.androidDiagAndroidVersionValue("14", 34))
        assertTrue(zh.androidDiagHttpLine(200, 120L, 2048L, zh.androidDiagExpect200).contains("200"))
        assertTrue(en.androidDiagHttpLine(200, 120L, 2048L, en.androidDiagExpect200).contains("200"))
        assertTrue(zh.androidDiagNoInstance("/sdcard").contains("/sdcard"))
        assertTrue(en.androidDiagNoInstance("/sdcard").contains("/sdcard"))
        val sentences = listOf(
            zh.androidDiagIntro,
            zh.androidDiagRedetect,
            zh.androidDiagRunning,
            zh.androidDiagProgress,
            zh.androidDiagExportTime,
            zh.androidDiagExportThread,
            zh.androidDiagEmptyMessage,
            zh.androidDiagSectionApp,
            zh.androidDiagSectionSystem,
            zh.androidDiagSectionStorage,
            zh.androidDiagSectionMemory,
            zh.androidDiagSectionNetwork,
            zh.androidDiagSectionGraphics,
            zh.androidDiagSectionLaunch,
            zh.androidDiagSectionGameDirs,
            zh.androidDiagYes,
            zh.androidDiagNo,
            zh.androidDiagGranted,
            zh.androidDiagNotGranted,
            zh.androidDiagEmpty,
            zh.androidDiagLabelPackageInfo,
            zh.androidDiagPackageInfoNull,
            zh.androidDiagLabelBrand,
            zh.androidDiagLabelChannel,
            zh.androidDiagLabelDataDir,
            zh.androidDiagLabelVendorModel,
            zh.androidDiagLabelDevice,
            zh.androidDiagLabelAndroidVersion,
            zh.androidDiagLabelBuild,
            zh.androidDiagLabelKernel,
            zh.androidDiagLabelAbis,
            zh.androidDiagLabelPrimaryAbi,
            zh.androidDiagLabelCpuCores,
            zh.androidDiagLabelLocale,
            zh.androidDiagLabelScreen,
            zh.androidDiagChannelPreview,
            zh.androidDiagChannelStable,
            zh.androidDiagLabelAllFiles,
            zh.androidDiagLabelStorageRoot,
            zh.androidDiagLabelRootExists,
            zh.androidDiagLabelRootReadable,
            zh.androidDiagLabelRootWritable,
            zh.androidDiagLabelTopCount,
            zh.androidDiagLabelTopTen,
            zh.androidDiagLabelFreeSpace,
            zh.androidDiagListNull,
            zh.androidDiagLabelWriteProbe,
            zh.androidDiagWriteProbeOk,
            zh.androidDiagLabelTotalMem,
            zh.androidDiagLabelAvailMem,
            zh.androidDiagLabelLowMem,
            zh.androidDiagLabelLowMemThreshold,
            zh.androidDiagLabelSystemMem,
            zh.androidDiagLabelHeapMax,
            zh.androidDiagLabelHeapAllocated,
            zh.androidDiagLabelHeapFree,
            zh.androidDiagLabelBigHeap,
            zh.androidDiagLowMemYes,
            zh.androidDiagLabelManifest,
            zh.androidDiagExpect200,
            zh.androidDiagLabelResources,
            zh.androidDiagExpectResource,
            zh.androidDiagLabelEglVersion,
            zh.androidDiagEglNoDisplay,
            zh.androidDiagEglNoConfig,
            zh.androidDiagLabelKeyExtensions,
            zh.androidDiagNoExtension,
            zh.androidDiagLabelExtensionCount,
            zh.androidDiagLabelGraphicsError,
            zh.androidDiagLabelMainAbi,
            zh.androidDiagLabelSystemVersion,
            zh.androidDiagLabelJni,
            zh.androidDiagJniLoaded,
            zh.androidDiagLabelWritableNative,
            zh.androidDiagWritableNativeNote,
            zh.androidDiagLabelRuntimes,
            zh.androidDiagNoRuntime,
            zh.androidDiagLabelUsableInstances,
            zh.androidDiagLabelLaunchPrep,
            zh.androidDiagLaunchMissing,
            zh.androidDiagLabelSelfCheckTarget,
            zh.androidDiagPassed,
            zh.androidDiagLabelArgCount,
            zh.androidDiagLabelSelfCheckError,
            zh.androidDiagLabelVerdict,
            zh.androidDiagLabelDefaultGameRoot,
            zh.androidDiagRootUnreadable,
            zh.androidDiagListSeparator,
            zh.androidDiagBrandName(false),
            zh.androidDiagExportHeadline(false),
            zh.androidDiagAndroidVersionValue("14", 34),
            zh.androidDiagFreeOfTotal("1 GB", "2 GB"),
            zh.androidDiagWriteProbeMismatch("x"),
            zh.androidDiagHttpLine(200, 120L, 2048L, zh.androidDiagExpect200),
            zh.androidDiagGiveUp(8000L),
            zh.androidDiagEglError("3001"),
            zh.androidDiagEglNoContext("3001"),
            zh.androidDiagUnknownAbi("arm64-v8a"),
            zh.androidDiagJniFailed("boom"),
            zh.androidDiagNoInstance("/sdcard"),
        ).map { it.trimEnd() }
        val others = listOf(
            en.androidDiagIntro,
            en.androidDiagRedetect,
            en.androidDiagRunning,
            en.androidDiagProgress,
            en.androidDiagExportTime,
            en.androidDiagExportThread,
            en.androidDiagEmptyMessage,
            en.androidDiagSectionApp,
            en.androidDiagSectionSystem,
            en.androidDiagSectionStorage,
            en.androidDiagSectionMemory,
            en.androidDiagSectionNetwork,
            en.androidDiagSectionGraphics,
            en.androidDiagSectionLaunch,
            en.androidDiagSectionGameDirs,
            en.androidDiagYes,
            en.androidDiagNo,
            en.androidDiagGranted,
            en.androidDiagNotGranted,
            en.androidDiagEmpty,
            en.androidDiagLabelPackageInfo,
            en.androidDiagPackageInfoNull,
            en.androidDiagLabelBrand,
            en.androidDiagLabelChannel,
            en.androidDiagLabelDataDir,
            en.androidDiagLabelVendorModel,
            en.androidDiagLabelDevice,
            en.androidDiagLabelAndroidVersion,
            en.androidDiagLabelBuild,
            en.androidDiagLabelKernel,
            en.androidDiagLabelAbis,
            en.androidDiagLabelPrimaryAbi,
            en.androidDiagLabelCpuCores,
            en.androidDiagLabelLocale,
            en.androidDiagLabelScreen,
            en.androidDiagChannelPreview,
            en.androidDiagChannelStable,
            en.androidDiagLabelAllFiles,
            en.androidDiagLabelStorageRoot,
            en.androidDiagLabelRootExists,
            en.androidDiagLabelRootReadable,
            en.androidDiagLabelRootWritable,
            en.androidDiagLabelTopCount,
            en.androidDiagLabelTopTen,
            en.androidDiagLabelFreeSpace,
            en.androidDiagListNull,
            en.androidDiagLabelWriteProbe,
            en.androidDiagWriteProbeOk,
            en.androidDiagLabelTotalMem,
            en.androidDiagLabelAvailMem,
            en.androidDiagLabelLowMem,
            en.androidDiagLabelLowMemThreshold,
            en.androidDiagLabelSystemMem,
            en.androidDiagLabelHeapMax,
            en.androidDiagLabelHeapAllocated,
            en.androidDiagLabelHeapFree,
            en.androidDiagLabelBigHeap,
            en.androidDiagLowMemYes,
            en.androidDiagLabelManifest,
            en.androidDiagExpect200,
            en.androidDiagLabelResources,
            en.androidDiagExpectResource,
            en.androidDiagLabelEglVersion,
            en.androidDiagEglNoDisplay,
            en.androidDiagEglNoConfig,
            en.androidDiagLabelKeyExtensions,
            en.androidDiagNoExtension,
            en.androidDiagLabelExtensionCount,
            en.androidDiagLabelGraphicsError,
            en.androidDiagLabelMainAbi,
            en.androidDiagLabelSystemVersion,
            en.androidDiagLabelJni,
            en.androidDiagJniLoaded,
            en.androidDiagLabelWritableNative,
            en.androidDiagWritableNativeNote,
            en.androidDiagLabelRuntimes,
            en.androidDiagNoRuntime,
            en.androidDiagLabelUsableInstances,
            en.androidDiagLabelLaunchPrep,
            en.androidDiagLaunchMissing,
            en.androidDiagLabelSelfCheckTarget,
            en.androidDiagPassed,
            en.androidDiagLabelArgCount,
            en.androidDiagLabelSelfCheckError,
            en.androidDiagLabelVerdict,
            en.androidDiagLabelDefaultGameRoot,
            en.androidDiagRootUnreadable,
            en.androidDiagListSeparator,
            en.androidDiagBrandName(false),
            en.androidDiagExportHeadline(false),
            en.androidDiagAndroidVersionValue("14", 34),
            en.androidDiagFreeOfTotal("1 GB", "2 GB"),
            en.androidDiagWriteProbeMismatch("x"),
            en.androidDiagHttpLine(200, 120L, 2048L, en.androidDiagExpect200),
            en.androidDiagGiveUp(8000L),
            en.androidDiagEglError("3001"),
            en.androidDiagEglNoContext("3001"),
            en.androidDiagUnknownAbi("arm64-v8a"),
            en.androidDiagJniFailed("boom"),
            en.androidDiagNoInstance("/sdcard"),
        ).map { it.trimEnd() }
        assertEquals(sentences.size, others.size)
        sentences.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trim(), it) }
        // 英文有以空格开头、直接拼在前一句后面的片段（如 androidDiagGiveUp），只查尾随空白。
        others.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trimEnd(), it) }
        sentences.indices.forEach { assertNotEquals(sentences[it], others[it]) }
    }

    @Test
    fun 手机模组页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        assertEquals("模组", zh[UiText.MODS_TITLE])
        assertEquals("Mods", en[UiText.MODS_TITLE])
        assertEquals("不限", zh[UiText.MODS_LOADER_ANY])
        assertEquals("Any", en[UiText.MODS_LOADER_ANY])
        assertEquals("a、b", zh.modsNameList(listOf("a", "b")))
        assertEquals("a, b", en.modsNameList(listOf("a", "b")))
        assertEquals("这个实例已装 3 个（启用 2 · 停用 1）", zh.androidModsInstalledCount(3, 2, 1))
        assertEquals("This instance has 3 installed (2 enabled · 1 disabled)", en.androidModsInstalledCount(3, 2, 1))
        assertEquals("前置依赖 · 2 个（按这个顺序装）：", zh.androidModsDepsRequiredTitle(2))
        assertEquals("Required · 2 to install in this order:", en.androidModsDepsRequiredTitle(2))
        assertTrue(zh.androidModsDeleteBody("sodium.jar").contains("sodium.jar"))
        assertTrue(en.androidModsDeleteBody("sodium.jar").contains("sodium.jar"))
        assertTrue(zh.androidModsPickFailed("a.jar", "boom").contains("a.jar"))
        assertTrue(en.androidModsPickFailed("a.jar", "boom").contains("a.jar"))
        assertEquals("已启用 sodium", zh.androidModsToggled("sodium", true))
        assertEquals("Disabled sodium", en.androidModsToggled("sodium", false))
        val sentences = listOf(
            zh.androidModsPageHint,
            zh.androidModsNoPermissionTitle,
            zh.androidModsNoPermissionBody,
            zh.androidModsGrant,
            zh.androidModsGameDirLabel,
            zh.androidModsScanning,
            zh.androidModsCopying,
            zh.androidModsLocalInstall,
            zh.androidModsNoInstances,
            zh.androidModsSearchLabel,
            zh.androidModsGameVersionLabel,
            zh.androidModsSearchResultsTitle,
            zh.androidModsPickInstanceFirst,
            zh.androidModsNoModsDir,
            zh.androidModsNoJarsToCheck,
            zh.androidModsNoConflicts,
            zh.androidModsDisabledBadge,
            zh.androidModsDeleteTitle,
            zh.androidModsDepsTitle,
            zh.androidModsDepsIntro,
            zh.androidModsLocalNoDepsHint,
            zh.androidModsUpdateNeedVersion,
            zh.androidModsLegacyNote,
            zh.androidModsPickFailed("a.jar", "boom"),
            zh.androidModsToggled("sodium", true),
            zh.androidModsDeleted("sodium.jar"),
            zh.androidModsFileGone("sodium.jar"),
            zh.androidModsUpdateFailed("boom"),
            zh.androidModsInstalledCount(3, 2, 1),
            zh.androidModsDepsRequiredTitle(2),
            zh.androidModsOptionalTitle(2),
            zh.androidModsDeleteBody("sodium.jar"),
            zh.androidModsDownloadCount("1.2k"),
        )
        val others = listOf(
            en.androidModsPageHint,
            en.androidModsNoPermissionTitle,
            en.androidModsNoPermissionBody,
            en.androidModsGrant,
            en.androidModsGameDirLabel,
            en.androidModsScanning,
            en.androidModsCopying,
            en.androidModsLocalInstall,
            en.androidModsNoInstances,
            en.androidModsSearchLabel,
            en.androidModsGameVersionLabel,
            en.androidModsSearchResultsTitle,
            en.androidModsPickInstanceFirst,
            en.androidModsNoModsDir,
            en.androidModsNoJarsToCheck,
            en.androidModsNoConflicts,
            en.androidModsDisabledBadge,
            en.androidModsDeleteTitle,
            en.androidModsDepsTitle,
            en.androidModsDepsIntro,
            en.androidModsLocalNoDepsHint,
            en.androidModsUpdateNeedVersion,
            en.androidModsLegacyNote,
            en.androidModsPickFailed("a.jar", "boom"),
            en.androidModsToggled("sodium", true),
            en.androidModsDeleted("sodium.jar"),
            en.androidModsFileGone("sodium.jar"),
            en.androidModsUpdateFailed("boom"),
            en.androidModsInstalledCount(3, 2, 1),
            en.androidModsDepsRequiredTitle(2),
            en.androidModsOptionalTitle(2),
            en.androidModsDeleteBody("sodium.jar"),
            en.androidModsDownloadCount("1.2k"),
            // 英文有以空格开头、直接拼在前一句后面的片段，只查尾随空白。
            en.androidModsDisabledNote,
            en.androidModsDepSuggestedBy("iris"),
        )
        val zhTail = listOf(zh.androidModsDisabledNote, zh.androidModsDepSuggestedBy("iris"))
        assertEquals(sentences.size + zhTail.size, others.size)
        sentences.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trim(), it) }
        others.forEach { assertTrue(it.isNotBlank()); assertEquals(it.trimEnd(), it) }
        (sentences + zhTail).indices.forEach { assertNotEquals((sentences + zhTail)[it], others[it]) }
    }

    @Test
    fun 手机帮助页的章节按语种变() {
        val zh = UiStringsZhCn.androidHelpChapters()
        val en = UiStringsEnUs.androidHelpChapters()

        // 章节数与顺序是界面左栏目录的骨架，两份必须一致，否则切语言时选中项会跳走。
        assertEquals(8, zh.size)
        assertEquals(zh.map { it.id }, en.map { it.id })
        assertEquals(listOf("start", "account", "install", "launch", "link", "server", "problem", "about"), zh.map { it.id })

        // 章节标题与导语逐章都要有内容，且两份不能同文。
        zh.indices.forEach { i ->
            assertTrue(zh[i].label.isNotBlank(), "第 " + i + " 章的目录名空着")
            assertTrue(zh[i].title.isNotBlank(), "第 " + i + " 章的标题空着")
            assertTrue(zh[i].intro.isNotBlank(), "第 " + i + " 章的导语空着")
            assertTrue(en[i].label.isNotBlank())
            assertTrue(en[i].title.isNotBlank())
            assertTrue(en[i].intro.isNotBlank())
            assertNotEquals(zh[i].label, en[i].label)
            assertNotEquals(zh[i].title, en[i].title)
            assertNotEquals(zh[i].intro, en[i].intro)
        }

        // 定点抽查两句，防止两份文件被整段复制粘贴之后只改了标题。
        assertEquals("开始使用", zh.first().label)
        assertEquals("Getting started", en.first().label)
        assertTrue(zh.last().intro.contains("鸭嘴兽启动器"))
        assertTrue(en.last().intro.contains("Platypus Launcher"))

        // 每节的小标题与正文都不能空，节数两份相同。
        assertEquals(21, zh.sumOf { it.sections.size })
        assertEquals(21, en.sumOf { it.sections.size })
        zh.indices.forEach { i ->
            assertEquals(zh[i].sections.size, en[i].sections.size)
            zh[i].sections.indices.forEach { j ->
                assertTrue(zh[i].sections[j].heading.isNotBlank())
                assertTrue(en[i].sections[j].heading.isNotBlank())
                assertTrue(zh[i].sections[j].lines.isNotEmpty())
                assertTrue(en[i].sections[j].lines.isNotEmpty())
                assertEquals(zh[i].sections[j].lines.size, en[i].sections[j].lines.size)
                assertNotEquals(zh[i].sections[j].heading, en[i].sections[j].heading)
            }
        }

        // 章末提示不是每章都有；有两端都空、也有一端有的，但正文里非空的章数两份相同。
        assertEquals(6, zh.count { it.note.isNotBlank() })
        assertEquals(6, en.count { it.note.isNotBlank() })
        assertTrue(zh.all { it.note.isBlank() || it.note.isNotBlank() })

        // 手机手册与桌面手册不是同一棵树：章节 id 有重合，顺序与正文都不同。
        val desktop = zh.let { UiStringsZhCn.helpChapters() }
        assertNotEquals(desktop.map { it.id }, zh.map { it.id })
        assertNotEquals(desktop.first().title, zh.first().title)
    }

    @Test
    fun 手机实例详情页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidDetailSharedDirNote to en.androidDetailSharedDirNote,
            zh.androidDetailCopyInstancePath to en.androidDetailCopyInstancePath,
            zh.androidDetailCopyRootPath to en.androidDetailCopyRootPath,
            zh.androidDetailJavaNotSet to en.androidDetailJavaNotSet,
            zh.androidDetailJavaPathLabel to en.androidDetailJavaPathLabel,
            zh.androidDetailJavaNoRuntimeNote to en.androidDetailJavaNoRuntimeNote,
            zh.androidDetailJvmArgsLabel to en.androidDetailJvmArgsLabel,
            zh.androidDetailMemoryDesktopOnlyNote to en.androidDetailMemoryDesktopOnlyNote,
            zh.androidDetailSavesHint to en.androidDetailSavesHint,
            zh.androidDetailOpenSaves to en.androidDetailOpenSaves,
            zh.androidDetailDeleteCardTitle to en.androidDetailDeleteCardTitle,
            zh.androidDetailDeleteButton to en.androidDetailDeleteButton,
            zh.androidDetailDeleteTitle to en.androidDetailDeleteTitle,
            zh.androidDetailDeleteSavesToo to en.androidDetailDeleteSavesToo,
            zh.androidDetailDeleteWarning to en.androidDetailDeleteWarning,
            zh.androidDetailGameLine("1.20.1", "forge-47.2.0", true) to
                en.androidDetailGameLine("1.20.1", "forge-47.2.0", true),
            zh.androidDetailGameLine("1.20.1", null, false) to
                en.androidDetailGameLine("1.20.1", null, false),
            zh.androidDetailMemoryMaxLabel(512, 32768) to en.androidDetailMemoryMaxLabel(512, 32768),
            zh.androidDetailMemoryFollowNote(4096) to en.androidDetailMemoryFollowNote(4096),
            zh.androidDetailDiskTotal("1.2 GB") to en.androidDetailDiskTotal("1.2 GB"),
            zh.androidDetailDeleteNote("/sdcard/.minecraft/versions/1.20.1") to
                en.androidDetailDeleteNote("/sdcard/.minecraft/versions/1.20.1"),
            zh.androidDetailFileCount(37) to en.androidDetailFileCount(37),
            zh.instanceBadMemory to en.instanceBadMemory,
            zh.instanceLocked to en.instanceLocked,
            zh.instanceSavedLine(2048, 1, 2) to en.instanceSavedLine(2048, 1, 2),
        )

        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertEquals(z.trim(), z)
            assertEquals(e.trim(), e)
            assertNotEquals(z, e)
        }

        // 参数必须真的进了句子，否则调用点传错也不会被发现。
        assertTrue(zh.androidDetailMemoryMaxLabel(512, 32768).contains("32768"))
        assertTrue(en.androidDetailMemoryMaxLabel(512, 32768).contains("32768"))
        assertTrue(zh.androidDetailGameLine("1.20.1", null, false).contains("1.20.1"))
        assertTrue(en.androidDetailGameLine("1.20.1", null, false).contains("1.20.1"))
        assertTrue(zh.instanceSavedLine(2048, 1, 2).contains("2048"))
        assertTrue(en.instanceSavedLine(2048, 1, 2).contains("2048"))

        // 没填参数时不该留下尾巴。
        assertTrue(!zh.instanceSavedLine(2048, 0, 0).contains("参数"))
        assertTrue(!en.instanceSavedLine(2048, 0, 0).contains("arg"))

        // 手机详情页的删除标题与桌面不同句，两边各持一份。
        assertEquals("删除实例文件？", zh.androidDetailDeleteTitle)
        assertNotEquals(zh[UiText.DETAIL_DELETE_INSTANCE_TITLE], zh.androidDetailDeleteTitle)
    }

    @Test
    fun 手机启动页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidLaunchHeaderNote to en.androidLaunchHeaderNote,
            zh.androidLaunchNoInstancesScanned to en.androidLaunchNoInstancesScanned,
            zh.androidLaunchPickInstanceFirst to en.androidLaunchPickInstanceFirst,
            zh.androidLaunchNoJavaAbi(listOf("arm64-v8a", "armeabi-v7a")) to
                en.androidLaunchNoJavaAbi(listOf("arm64-v8a", "armeabi-v7a")),
            zh.androidLaunchNeedRuntime to en.androidLaunchNeedRuntime,
            zh.androidLaunchIdentityFailed("microsoft", "timeout") to
                en.androidLaunchIdentityFailed("microsoft", "timeout"),
            zh.androidLaunchIdentityFailed("", "timeout") to en.androidLaunchIdentityFailed("", "timeout"),
            zh.androidLaunchSelfCheckError("boom") to en.androidLaunchSelfCheckError("boom"),
            zh.androidLaunchSelfCheckFirst to en.androidLaunchSelfCheckFirst,
            zh.androidLaunchExtracted(3, "/sdcard/natives", listOf("a 跳过")) to
                en.androidLaunchExtracted(3, "/sdcard/natives", listOf("a 跳过")),
            zh.androidLaunchExtracted(1, "/sdcard/natives", emptyList()) to
                en.androidLaunchExtracted(1, "/sdcard/natives", emptyList()),
            zh.androidLaunchExtractFailed("boom") to en.androidLaunchExtractFailed("boom"),
            zh.androidLaunchNothingToExport to en.androidLaunchNothingToExport,
            zh.androidLaunchWriteFailedPrefix to en.androidLaunchWriteFailedPrefix,
            zh.androidLaunchWriteFailed("boom") to en.androidLaunchWriteFailed("boom"),
            zh.androidLaunchWriteFailedNoLogDir to en.androidLaunchWriteFailedNoLogDir,
            zh.androidLaunchArgsExportedTo("/sdcard/args.txt") to en.androidLaunchArgsExportedTo("/sdcard/args.txt"),
            zh.androidLaunchSelfCheckNotPassed to en.androidLaunchSelfCheckNotPassed,
            zh.androidLaunchLangAlready("zh_cn") to en.androidLaunchLangAlready("zh_cn"),
            zh.androidLaunchLangWritten("en_us") to en.androidLaunchLangWritten("en_us"),
            zh.androidLaunchLangFailed("en_us", "/sdcard/options.txt") to
                en.androidLaunchLangFailed("en_us", "/sdcard/options.txt"),
            zh.androidLaunchStartThrew("boom") to en.androidLaunchStartThrew("boom"),
            zh.androidLaunchGameExited to en.androidLaunchGameExited,
            zh.androidLaunchNoInputStream to en.androidLaunchNoInputStream,
            zh.androidLaunchWriteIntoFailed("boom") to en.androidLaunchWriteIntoFailed("boom"),
            zh.androidLaunchLibraryCopied("/sdcard/lib.so", 4096L) to
                en.androidLaunchLibraryCopied("/sdcard/lib.so", 4096L),
            zh.androidLaunchCopyFailed("boom") to en.androidLaunchCopyFailed("boom"),
            zh.androidLaunchGfxCopied(8, "/sdcard/natives") to en.androidLaunchGfxCopied(8, "/sdcard/natives"),
            zh.androidLaunchNoInstancesYet to en.androidLaunchNoInstancesYet,
            zh.androidLaunchFoundInstances(2) to en.androidLaunchFoundInstances(2),
            zh.androidLaunchNoSelectableInstance to en.androidLaunchNoSelectableInstance,
            zh.androidLaunchInstanceLine("Forge", "1.20.1", 17) to
                en.androidLaunchInstanceLine("Forge", "1.20.1", 17),
            zh.androidLaunchNoRuntimeInstalled to en.androidLaunchNoRuntimeInstalled,
            zh.androidLaunchGfxTitle to en.androidLaunchGfxTitle,
            zh.androidLaunchNoGfxAbi(listOf("x86_64"), listOf("arm64-v8a", "armeabi-v7a")) to
                en.androidLaunchNoGfxAbi(listOf("x86_64"), listOf("arm64-v8a", "armeabi-v7a")),
            zh.androidLaunchGfxUpstreamMissing to en.androidLaunchGfxUpstreamMissing,
            zh.androidLaunchGfxReady to en.androidLaunchGfxReady,
            zh.androidLaunchGfxNeedDownload("33 MB") to en.androidLaunchGfxNeedDownload("33 MB"),
            zh.androidLaunchGfxTargetDir("/sdcard/natives") to en.androidLaunchGfxTargetDir("/sdcard/natives"),
            zh.androidLaunchGfxInstallingAccessible to en.androidLaunchGfxInstallingAccessible,
            zh.androidLaunchGfxCancel to en.androidLaunchGfxCancel,
            zh.androidLaunchGfxDownload("33 MB") to en.androidLaunchGfxDownload("33 MB"),
            zh.androidLaunchGfxManual("libltw.so") to en.androidLaunchGfxManual("libltw.so"),
            zh.androidLaunchGfxRemoved(4, "/sdcard/natives") to en.androidLaunchGfxRemoved(4, "/sdcard/natives"),
            zh.androidLaunchGfxRemove to en.androidLaunchGfxRemove,
            zh.androidLaunchExtractNatives to en.androidLaunchExtractNatives,
            zh.androidLaunchGfxNote to en.androidLaunchGfxNote,
            zh.androidLaunchIdentityTitle to en.androidLaunchIdentityTitle,
            zh.androidLaunchOfflineTitle to en.androidLaunchOfflineTitle,
            zh.androidLaunchOfflineDetail to en.androidLaunchOfflineDetail,
            zh.androidLaunchMsTitle to en.androidLaunchMsTitle,
            zh.androidLaunchNoAccounts to en.androidLaunchNoAccounts,
            zh.androidLaunchNoSelfCheckIdentity to en.androidLaunchNoSelfCheckIdentity,
            zh.androidLaunchUsingIdentity("Steve") to en.androidLaunchUsingIdentity("Steve"),
            zh.androidLaunchIdentityChangedNote to en.androidLaunchIdentityChangedNote,
            zh.androidLaunchSelfCheckRunning to en.androidLaunchSelfCheckRunning,
            zh.androidLaunchSelfCheckButton to en.androidLaunchSelfCheckButton,
            zh.androidLaunchExportArgs to en.androidLaunchExportArgs,
            zh.androidLaunchGameRunning to en.androidLaunchGameRunning,
            zh.androidLaunchJniReady to en.androidLaunchJniReady,
            zh.androidLaunchJniMissing("no so") to en.androidLaunchJniMissing("no so"),
            zh.androidLaunchSelfCheckOk to en.androidLaunchSelfCheckOk,
            zh.androidLaunchSelfCheckFailedTitle to en.androidLaunchSelfCheckFailedTitle,
            zh.androidLaunchArgsTitle(12) to en.androidLaunchArgsTitle(12),
            zh.androidLaunchArgsWrittenTo("/sdcard/args.txt") to en.androidLaunchArgsWrittenTo("/sdcard/args.txt"),
            zh.androidLaunchNativeNote to en.androidLaunchNativeNote,
            zh.androidLaunchSelected to en.androidLaunchSelected,
            zh.androidLaunchSelect to en.androidLaunchSelect,
        )

        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertEquals(z.trim(), z)
            assertEquals(e.trim(), e)
            assertNotEquals(z, e)
        }

        // 英文单复数：一条用单数、多条用复数。
        assertEquals("Found 1 instance", en.androidLaunchFoundInstances(1))
        assertEquals("Found 2 instances", en.androidLaunchFoundInstances(2))
        assertTrue(en.androidLaunchExtracted(1, "/a", emptyList()).startsWith("Extracted 1 file to "))
        assertTrue(en.androidLaunchExtracted(2, "/a", emptyList()).startsWith("Extracted 2 files to "))
        assertTrue(!en.androidLaunchExtracted(2, "/a", emptyList()).contains("files to /a;"))
        assertEquals("Launch arguments (1 entry)", en.androidLaunchArgsTitle(1))
        assertEquals("Launch arguments (3 entries)", en.androidLaunchArgsTitle(3))

        // 页面拿这几句做 startsWith 判断，值必须真的以它开头。
        assertTrue(en.androidLaunchCopyFailed("x").startsWith(en.androidLaunchCopyFailed("")))
        assertTrue(en.androidLaunchExtractFailed("x").startsWith(en.androidLaunchExtractFailed("")))
        assertTrue(en.androidLaunchSelfCheckError("x").startsWith(en.androidLaunchSelfCheckError("")))
        assertTrue(zh.androidLaunchCopyFailed("x").startsWith(zh.androidLaunchCopyFailed("")))
        assertTrue(en.androidLaunchWriteFailed("x").startsWith(en.androidLaunchWriteFailedPrefix))
        assertTrue(zh.androidLaunchWriteFailed("x").startsWith(zh.androidLaunchWriteFailedPrefix))
        assertTrue(en.androidLaunchIdentityFailed("s", "x").startsWith("(s) "))
    }

    @Test
    fun 手机账号页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidAccountHeaderNote to en.androidAccountHeaderNote,
            zh.androidAccountCurrentTitle to en.androidAccountCurrentTitle,
            zh.androidAccountCurrentHint to en.androidAccountCurrentHint,
            zh.androidAccountGameRootHint to en.androidAccountGameRootHint,
            zh.androidAccountPathLabel to en.androidAccountPathLabel,
            zh.androidAccountReload to en.androidAccountReload,
            zh.androidAccountClientIdTitle to en.androidAccountClientIdTitle,
            zh.androidAccountPackagedIdHint to en.androidAccountPackagedIdHint,
            zh.androidAccountIdStepHint to en.androidAccountIdStepHint,
            zh.androidAccountIdSteps to en.androidAccountIdSteps,
            zh.androidAccountClientIdLabel to en.androidAccountClientIdLabel,
            zh.androidAccountRevertSaved to en.androidAccountRevertSaved,
            zh.androidAccountLoginTitle to en.androidAccountLoginTitle,
            zh.androidAccountLoginHint to en.androidAccountLoginHint,
            zh.androidAccountEnterCode to en.androidAccountEnterCode,
            zh.androidAccountListTitle to en.androidAccountListTitle,
            zh.androidAccountListHint to en.androidAccountListHint,
            zh.androidAccountReading to en.androidAccountReading,
            zh.androidAccountNoAccounts to en.androidAccountNoAccounts,
            zh.androidAccountExternalHint to en.androidAccountExternalHint,
            zh.androidAccountServerLabel to en.androidAccountServerLabel,
            zh.androidAccountUserLabel to en.androidAccountUserLabel,
            zh.androidAccountFileTitle to en.androidAccountFileTitle,
            zh.androidAccountSwitchedOffline to en.androidAccountSwitchedOffline,
            zh.androidAccountSwitchedTo to en.androidAccountSwitchedTo,
            zh.androidAccountClientIdSaved to en.androidAccountClientIdSaved,
            zh.androidAccountSwitchFailed("timeout") to en.androidAccountSwitchFailed("timeout"),
            zh.androidAccountClientIdSaveFailed("timeout") to en.androidAccountClientIdSaveFailed("timeout"),
            zh.androidAccountPackagedIdNote("abcdef12") to en.androidAccountPackagedIdNote("abcdef12"),
            zh.androidAccountSavedIdLine("abcdef12") to en.androidAccountSavedIdLine("abcdef12"),
            zh.androidAccountCodeRemaining(90) to en.androidAccountCodeRemaining(90),
        )

        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertEquals(z.trim(), z)
            assertEquals(e.trim(), e)
            assertNotEquals(z, e)
        }

        // 参数必须真的进了句子。
        assertTrue(zh.androidAccountPackagedIdNote("abcdef12").contains("abcdef12"))
        assertTrue(en.androidAccountPackagedIdNote("abcdef12").contains("abcdef12"))
        assertTrue(zh.androidAccountSavedIdLine("abcdef12").contains("abcdef12"))
        assertTrue(en.androidAccountSavedIdLine("abcdef12").contains("abcdef12"))
        assertTrue(zh.androidAccountCodeRemaining(90).contains("90"))
        assertTrue(en.androidAccountCodeRemaining(90).contains("90"))

        // 英文单复数：一秒与多秒。
        assertEquals("1 second left", en.androidAccountCodeRemaining(1))
        assertEquals("5 seconds left", en.androidAccountCodeRemaining(5))

        // 「第一步」复用桌面键，「第二步」手机上多一句「微软账号」，两边各持一份。
        assertEquals(zh[UiText.ACCOUNT_ID_STEP_TITLE], "第一步：填一个自己的应用 ID")
        assertNotEquals(zh[UiText.ACCOUNT_LOGIN_TITLE], zh.androidAccountLoginTitle)
    }
    @Test
    fun 手机实例页与关于页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidInstanceNoticeNoChangeTitle to en.androidInstanceNoticeNoChangeTitle,
            zh.androidInstanceNoticeGroupSavedTitle to en.androidInstanceNoticeGroupSavedTitle,
            zh.androidInstanceNoticeGroupFailedTitle to en.androidInstanceNoticeGroupFailedTitle,
            zh.androidInstanceNoticeUnchangedBody to en.androidInstanceNoticeUnchangedBody,
            zh.androidInstanceHeaderNote to en.androidInstanceHeaderNote,
            zh.androidInstanceNoFileAccessTitle to en.androidInstanceNoFileAccessTitle,
            zh.androidInstanceNoFileAccessBody to en.androidInstanceNoFileAccessBody,
            zh.androidInstanceGrantAction to en.androidInstanceGrantAction,
            zh.androidInstanceFillDirHint to en.androidInstanceFillDirHint,
            zh.androidInstanceNotGameDir to en.androidInstanceNotGameDir,
            zh.androidInstanceNoVersions to en.androidInstanceNoVersions,
            zh.androidInstanceSearchLabel to en.androidInstanceSearchLabel,
            zh.androidInstanceBatchHint to en.androidInstanceBatchHint,
            zh.androidAboutDownloadIntro to en.androidAboutDownloadIntro,
            zh.aboutCreditsIntro to en.aboutCreditsIntro,
            zh.androidInstanceNoticeSaveFailedTitle(2) to en.androidInstanceNoticeSaveFailedTitle(2),
            zh.androidInstanceNoticePartialBody("x", 3) to en.androidInstanceNoticePartialBody("x", 3),
            zh.androidInstanceNoticeGroupNotSavedBody("g") to en.androidInstanceNoticeGroupNotSavedBody("g"),
            zh.androidInstanceFound(2) to en.androidInstanceFound(2),
            zh.androidInstanceGroupCount(3, false) to en.androidInstanceGroupCount(3, false),
            zh.androidInstanceGroupCount(3, true) to en.androidInstanceGroupCount(3, true),
            zh.androidInstanceNoMatch("q") to en.androidInstanceNoMatch("q"),
            zh.androidInstanceGroupLine("g") to en.androidInstanceGroupLine("g"),
        )

        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertEquals(z.trim(), z)
            assertEquals(e.trim(), e)
            assertNotEquals(z, e)
        }

        // 参数必须真的进了句子。
        assertTrue(zh.androidInstanceNoticePartialBody("boom", 3).contains("boom"))
        assertTrue(en.androidInstanceNoticePartialBody("boom", 3).contains("boom"))
        assertTrue(zh.androidInstanceNoMatch("q").contains("q"))
        assertTrue(en.androidInstanceNoMatch("q").contains("q"))
        assertTrue(en.androidInstanceNoMatch("q").contains("\"" + "q" + "\""))

        // 英文单复数。
        assertEquals("Found 1 instance", en.androidInstanceFound(1))
        assertEquals("Found 2 instances", en.androidInstanceFound(2))
        assertEquals("1 instance could not be saved", en.androidInstanceNoticeSaveFailedTitle(1))
        assertEquals("2 instances could not be saved", en.androidInstanceNoticeSaveFailedTitle(2))

        // 过滤与不过滤是两句不同的话。
        assertNotEquals(en.androidInstanceGroupCount(3, false), en.androidInstanceGroupCount(3, true))

        // 致谢引言按语种取 core 里的原文，不是写死中文。
        assertEquals(Credits.INTRO_ZH, zh.aboutCreditsIntro)
        assertEquals(Credits.INTRO_EN, en.aboutCreditsIntro)
    }

    @Test
    fun 手机存档页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidSavesBusyImportPack to en.androidSavesBusyImportPack,
            zh.androidSavesImportStage to en.androidSavesImportStage,
            zh.androidSavesImportNoStream to en.androidSavesImportNoStream,
            zh.androidSavesImportNoStreamHint to en.androidSavesImportNoStreamHint,
            zh.androidSavesCopySavesPath to en.androidSavesCopySavesPath,
            zh.androidSavesCopyBackupPath to en.androidSavesCopyBackupPath,
            zh.androidSavesImportHint to en.androidSavesImportHint,
            zh.androidSavesAutoBackupOn to en.androidSavesAutoBackupOn,
            zh.androidSavesSavePolicy to en.androidSavesSavePolicy,
            zh.androidSavesPolicySharedNote to en.androidSavesPolicySharedNote,
            zh.androidSavesPolicyOff to en.androidSavesPolicyOff,
            zh.androidSavesPolicySaved(6, 3) to en.androidSavesPolicySaved(6, 3),
            zh.androidSavesScopeLine("/saves", true, "/backup") to
                en.androidSavesScopeLine("/saves", true, "/backup"),
            zh.androidSavesScopeLine("/saves", false, "/backup") to
                en.androidSavesScopeLine("/saves", false, "/backup"),
            zh.androidSavesDeleteBody("w", "/backup", "1.2 MB") to
                en.androidSavesDeleteBody("w", "/backup", "1.2 MB"),
        )

        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertEquals(z.trim(), z)
            assertEquals(e.trim(), e)
            assertNotEquals(z, e)
        }

        // 参数必须真的进了句子。
        listOf(zh, en).forEach { t ->
            assertTrue(t.androidSavesPolicySaved(6, 3).contains("6"))
            assertTrue(t.androidSavesPolicySaved(6, 3).contains("3"))
            assertTrue(t.androidSavesScopeLine("/saves", true, "/backup").contains("/saves"))
            assertTrue(t.androidSavesScopeLine("/saves", true, "/backup").contains("/backup"))
            assertTrue(t.androidSavesDeleteBody("w", "/backup", "1.2 MB").contains("w"))
            assertTrue(t.androidSavesDeleteBody("w", "/backup", "1.2 MB").contains("/backup"))
            assertTrue(t.androidSavesDeleteBody("w", "/backup", "1.2 MB").contains("1.2 MB"))
        }

        // 隔离与否是两句不同的话。
        assertNotEquals(
            zh.androidSavesScopeLine("/saves", true, "/backup"),
            zh.androidSavesScopeLine("/saves", false, "/backup"),
        )
        assertNotEquals(
            en.androidSavesScopeLine("/saves", true, "/backup"),
            en.androidSavesScopeLine("/saves", false, "/backup"),
        )

        // 英文单复数。
        assertTrue(en.androidSavesPolicySaved(1, 1).contains("1 hour"))
        assertTrue(en.androidSavesPolicySaved(1, 1).contains("1 copy"))
        assertTrue(en.androidSavesPolicySaved(2, 3).contains("2 hours"))
        assertTrue(en.androidSavesPolicySaved(2, 3).contains("3 copies"))
    }

    @Test
    fun 手机下载页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidDownloadSearchLabel to en.androidDownloadSearchLabel,
            zh.androidDownloadShowSnapshots to en.androidDownloadShowSnapshots,
            zh.androidDownloadReadingManifestText to en.androidDownloadReadingManifestText,
            zh.androidDownloadReadManifestFailed to en.androidDownloadReadManifestFailed,
            zh.androidDownloadNetworkHint to en.androidDownloadNetworkHint,
            zh.androidDownloadTargetDir to en.androidDownloadTargetDir,
            zh.androidDownloadGameDirLabel to en.androidDownloadGameDirLabel,
            zh.androidDownloadGranted to en.androidDownloadGranted,
            zh.androidDownloadGrantAction to en.androidDownloadGrantAction,
            zh.androidDownloadNoFileAccessTitle to en.androidDownloadNoFileAccessTitle,
            zh.androidDownloadNoFileAccessBody to en.androidDownloadNoFileAccessBody,
            zh.androidDownloadPickVersionHint to en.androidDownloadPickVersionHint,
            zh.androidDownloadNeedsFiles to en.androidDownloadNeedsFiles,
            zh.androidDownloadInProgress to en.androidDownloadInProgress,
            zh.androidDownloadVanilla to en.androidDownloadVanilla,
            zh.androidDownloadClearNotice to en.androidDownloadClearNotice,
            zh.androidDownloadLoaderTitle to en.androidDownloadLoaderTitle,
            zh.androidDownloadLoaderNote to en.androidDownloadLoaderNote,
            zh.androidDownloadVanillaOnlyNote to en.androidDownloadVanillaOnlyNote,
            zh.androidDownloadNoLoaderVersions to en.androidDownloadNoLoaderVersions,
            zh.androidDownloadLatestStable to en.androidDownloadLatestStable,
            zh.androidDownloadDownloadHint to en.androidDownloadDownloadHint,
            zh.androidDownloadCancelled to en.androidDownloadCancelled,
            zh.androidDownloadDoneVanillaNote to en.androidDownloadDoneVanillaNote,
            zh.androidDownloadCopied to en.androidDownloadCopied,
            zh.androidDownloadCopyFailedInfo to en.androidDownloadCopyFailedInfo,
            zh.androidDownloadFailureDumpStage to en.androidDownloadFailureDumpStage,
            zh.androidDownloadFetchInfo to en.androidDownloadFetchInfo,
            zh.androidDownloadVersionJsonNotWritten to en.androidDownloadVersionJsonNotWritten,
            zh.androidDownloadAssetIndexDownloading to en.androidDownloadAssetIndexDownloading,
            zh.androidDownloadNoDownloadableFiles to en.androidDownloadNoDownloadableFiles,
            zh.androidDownloadPreparingAccessible to en.androidDownloadPreparingAccessible,
            zh.androidDownloadDownloadingAccessible to en.androidDownloadDownloadingAccessible,
            zh.androidDownloadReadingManifestAccessible to en.androidDownloadReadingManifestAccessible,
            zh.androidDownloadLoaderRetryHint to en.androidDownloadLoaderRetryHint,
            zh.androidDownloadLoaderFetchFailed("Fabric", "超时") to
                en.androidDownloadLoaderFetchFailed("Fabric", "timed out"),
            zh.androidDownloadVersionCount(12, 300) to en.androidDownloadVersionCount(12, 300),
            zh.androidDownloadLoaderCount(4, "0.16.14") to en.androidDownloadLoaderCount(4, "0.16.14"),
            zh.androidDownloadWithLoader("1.21.1", "Fabric") to
                en.androidDownloadWithLoader("1.21.1", "Fabric"),
            zh.androidDownloadTypeAndDate("release", "2024-08-08") to
                en.androidDownloadTypeAndDate("release", "2024-08-08"),
            zh.androidDownloadReadingLoader("Quilt") to en.androidDownloadReadingLoader("Quilt"),
            zh.androidDownloadLoaderInstallingAccessible("Fabric 0.16.14") to
                en.androidDownloadLoaderInstallingAccessible("Fabric 0.16.14"),
            zh.androidDownloadProgressLine(3, 9, "1.2 MB", "5.0 MB", 24) to
                en.androidDownloadProgressLine(3, 9, "1.2 MB", "5.0 MB", 24),
            zh.androidDownloadDone(9, "5.0 MB") to en.androidDownloadDone(9, "5.0 MB"),
            zh.androidDownloadLoaderDone("Fabric 0.16.14") to en.androidDownloadLoaderDone("Fabric 0.16.14"),
            zh.androidDownloadLoaderLine("Fabric 0.16.14", "拉 profile") to
                en.androidDownloadLoaderLine("Fabric 0.16.14", "fetching the profile"),
            zh.androidDownloadPreparingLoader("最新稳定版") to en.androidDownloadPreparingLoader("the newest stable"),
            zh.androidDownloadLoaderFailedBody("Fabric", "拉 profile ", "404") to
                en.androidDownloadLoaderFailedBody("Fabric", "fetching the profile ", "404"),
            zh.androidDownloadLoaderCancelled("Fabric") to en.androidDownloadLoaderCancelled("Fabric"),
            zh.androidDownloadAssetIndexFailed("19.json") to en.androidDownloadAssetIndexFailed("19.json"),
            zh.androidDownloadHttpError(404, "https://example.invalid/a.json") to
                en.androidDownloadHttpError(404, "https://example.invalid/a.json"),
            zh.androidDownloadFailureDumpHeadline(false) to en.androidDownloadFailureDumpHeadline(false),
            zh.androidDownloadFailureDumpHeadline(true) to en.androidDownloadFailureDumpHeadline(true),
        )

        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertEquals(z.trim(), z)
            assertEquals(e.trim(), e)
            assertNotEquals(z, e)
        }

        // 参数必须真的进了句子。
        listOf(zh, en).forEach { t ->
            assertTrue(t.androidDownloadLoaderFetchFailed("Fabric", "boom").contains("Fabric"))
            assertTrue(t.androidDownloadLoaderFetchFailed("Fabric", "boom").contains("boom"))
            assertTrue(t.androidDownloadVersionCount(12, 300).contains("12"))
            assertTrue(t.androidDownloadVersionCount(12, 300).contains("300"))
            assertTrue(t.androidDownloadLoaderCount(4, "0.16.14").contains("4"))
            assertTrue(t.androidDownloadLoaderCount(4, "0.16.14").contains("0.16.14"))
            assertTrue(t.androidDownloadWithLoader("1.21.1", "Fabric").contains("1.21.1"))
            assertTrue(t.androidDownloadWithLoader("1.21.1", "Fabric").contains("Fabric"))
            assertTrue(t.androidDownloadTypeAndDate("release", "2024-08-08").contains("release"))
            assertTrue(t.androidDownloadTypeAndDate("release", "2024-08-08").contains("2024-08-08"))
            assertTrue(t.androidDownloadReadingLoader("Quilt").contains("Quilt"))
            assertTrue(t.androidDownloadLoaderInstallingAccessible("Fabric 0.16.14").contains("Fabric 0.16.14"))
            assertTrue(t.androidDownloadProgressLine(3, 9, "1.2 MB", "5.0 MB", 24).contains("3/9"))
            assertTrue(t.androidDownloadProgressLine(3, 9, "1.2 MB", "5.0 MB", 24).contains("1.2 MB"))
            assertTrue(t.androidDownloadProgressLine(3, 9, "1.2 MB", "5.0 MB", 24).contains("5.0 MB"))
            assertTrue(t.androidDownloadProgressLine(3, 9, "1.2 MB", "5.0 MB", 24).contains("24"))
            assertTrue(t.androidDownloadDone(9, "5.0 MB").contains("9"))
            assertTrue(t.androidDownloadDone(9, "5.0 MB").contains("5.0 MB"))
            assertTrue(t.androidDownloadLoaderDone("Fabric 0.16.14").contains("Fabric 0.16.14"))
            assertTrue(t.androidDownloadLoaderLine("Fabric", "拉 profile").contains("Fabric"))
            assertTrue(t.androidDownloadLoaderLine("Fabric", "拉 profile").contains("拉 profile"))
            assertTrue(t.androidDownloadPreparingLoader("最新稳定版").contains("最新稳定版"))
            assertTrue(t.androidDownloadLoaderFailedBody("Fabric", "拉 ", "404").contains("Fabric"))
            assertTrue(t.androidDownloadLoaderFailedBody("Fabric", "拉 ", "404").contains("404"))
            assertTrue(t.androidDownloadLoaderCancelled("Fabric").contains("Fabric"))
            assertTrue(t.androidDownloadAssetIndexFailed("19.json").contains("19.json"))
            assertTrue(t.androidDownloadHttpError(404, "https://a/b.json").contains("404"))
            assertTrue(t.androidDownloadHttpError(404, "https://a/b.json").contains("https://a/b.json"))
        }

        // 没有具体哪一步时不能留下一个空槽。
        listOf(zh, en).forEach { t ->
            val noStep = t.androidDownloadLoaderFailedBody("Fabric", "", "磁盘满了")
            assertTrue(noStep.contains("Fabric"))
            assertTrue(noStep.contains("磁盘满了") || noStep.contains("disk is full"))
            assertFalse(noStep.contains("：失败：") || noStep.contains(":  failed:"))
        }

        // 复制出去的「结果：」「详情：」要自带分隔，调用处直接拼内容。
        assertTrue(en.androidDownloadFailureDumpResult.endsWith(" "))
        assertTrue(en.androidDownloadFailureDumpDetail.endsWith(" "))
        assertFalse(zh.androidDownloadFailureDumpResult.contains(" "))

        // 品牌名按预览与否换，不复制进键表。
        assertTrue(zh.androidDownloadFailureDumpHeadline(false).startsWith(Brand.NAME_ZH))
        assertTrue(zh.androidDownloadFailureDumpHeadline(true).startsWith(Brand.PREVIEW_NAME_ZH))
        assertTrue(en.androidDownloadFailureDumpHeadline(false).startsWith(Brand.NAME_EN))
        assertTrue(en.androidDownloadFailureDumpHeadline(true).startsWith(Brand.PREVIEW_NAME_EN))

        // 英文单复数。
        assertTrue(en.androidDownloadVersionCount(1, 1).contains("1 version"))
        assertTrue(en.androidDownloadVersionCount(1, 3).contains("3 versions"))
        assertTrue(en.androidDownloadDone(1, "2.0 MB").contains("1 file"))
        assertTrue(en.androidDownloadDone(4, "2.0 MB").contains("4 files"))
    }
    @Test
    fun 手机光影与资源包页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidPacksIntroShader to en.androidPacksIntroShader,
            zh.androidPacksIntroResource to en.androidPacksIntroResource,
            zh.androidPacksIntroDatapack to en.androidPacksIntroDatapack,
            zh.androidPacksNotGameDir to en.androidPacksNotGameDir,
            zh.androidPacksSearchButton to en.androidPacksSearchButton,
            zh.androidPacksSearchErrorPrefix to en.androidPacksSearchErrorPrefix,
            zh.androidPacksLowestPriority to en.androidPacksLowestPriority,
            zh.androidPacksDeleteTitle to en.androidPacksDeleteTitle,
            zh.androidPacksFolderSuffix to en.androidPacksFolderSuffix,
            zh.androidPacksInstanceFallback to en.androidPacksInstanceFallback,
        )
        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertNotEquals(z, e)
        }

        // 三类包的说明各写一份：共用一句会让「数据包对所有存档生效」这类差别消失。
        assertEquals(3, setOf(zh.androidPacksIntroShader, zh.androidPacksIntroResource, zh.androidPacksIntroDatapack).size)

        // 前缀键带分隔符，调用处直接拼详情；中文用全角冒号，英文用半角加空格。
        assertEquals("Modrinth：", zh.androidPacksSearchErrorPrefix)
        assertTrue(en.androidPacksSearchErrorPrefix.endsWith(" "))
        assertFalse(zh.androidPacksSearchErrorPrefix.contains(" "))

        // 列表分隔符跟着语种走，别把顿号带进英文界面。
        assertTrue(zh.androidPacksSearchLabel("光影", "bsl").contains("bsl"))
        assertFalse(en.androidPacksSearchLabel("shader pack", "bsl").contains("、"))
        assertTrue(en.androidPacksSearchLabel("shader pack", "bsl").contains("shader pack"))

        // 包要装进实例自己的 X/，目录名由调用处给。
        listOf(zh, en).forEach { t ->
            val line = t.androidPacksInstallNeedInstance("shaderpacks")
            assertTrue(line.contains("shaderpacks/"))
            assertFalse(line.contains("：/") || line.contains(":/"))
        }

        // 位置行：最低优先级只在第一位时加。
        assertEquals("第 1 位（优先级最低）", zh.androidPacksPosition(1, true))
        assertEquals("第 2 位", zh.androidPacksPosition(2, false))
        assertTrue(en.androidPacksPosition(1, true).contains("1"))
        assertTrue(en.androidPacksPosition(1, true).endsWith(en.androidPacksLowestPriority))
        assertFalse(en.androidPacksPosition(3, false).contains("lowest"))

        // 错误行 = 前缀 + 详情，不重复冒号。
        assertTrue(zh.androidPacksSearchError("超时").startsWith("Modrinth："))
        assertTrue(en.androidPacksSearchError("timed out").startsWith("Modrinth: "))
        assertFalse(zh.androidPacksSearchError("超时").contains("：："))
        assertFalse(en.androidPacksSearchError("timed out").contains(":  "))
    }
    @Test
    fun 手机设置页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            zh.androidSettingsIntro to en.androidSettingsIntro,
            zh.androidSettingsBadMemory to en.androidSettingsBadMemory,
            zh.androidSettingsThemeTitle to en.androidSettingsThemeTitle,
            zh.androidSettingsThemeHint to en.androidSettingsThemeHint,
            zh.androidSettingsMotionTitle to en.androidSettingsMotionTitle,
            zh.androidSettingsMotionHint to en.androidSettingsMotionHint,
            zh.androidSettingsMotionSwitch to en.androidSettingsMotionSwitch,
            zh.androidSettingsMotionOn to en.androidSettingsMotionOn,
            zh.androidSettingsMotionOff to en.androidSettingsMotionOff,
            zh.androidSettingsMotionOnNotice to en.androidSettingsMotionOnNotice,
            zh.androidSettingsMotionOffNotice to en.androidSettingsMotionOffNotice,
            zh.androidSettingsMotionSaveFailed to en.androidSettingsMotionSaveFailed,
            zh.androidSettingsUsernameTitle to en.androidSettingsUsernameTitle,
            zh.androidSettingsUsernameHint to en.androidSettingsUsernameHint,
            zh.androidSettingsGameRootTitle to en.androidSettingsGameRootTitle,
            zh.androidSettingsGameRootHint to en.androidSettingsGameRootHint,
            zh.androidSettingsRootExists to en.androidSettingsRootExists,
            zh.androidSettingsRootMissing to en.androidSettingsRootMissing,
            zh.androidSettingsCopying to en.androidSettingsCopying,
            zh.androidSettingsCopyKeepNote to en.androidSettingsCopyKeepNote,
            zh.androidSettingsMemoryTitle to en.androidSettingsMemoryTitle,
            zh.androidSettingsMemoryHint to en.androidSettingsMemoryHint,
            zh.androidSettingsMemoryAutoValue to en.androidSettingsMemoryAutoValue,
            zh.androidSettingsIsolationHint to en.androidSettingsIsolationHint,
            zh.androidSettingsIsolationOnNote to en.androidSettingsIsolationOnNote,
            zh.androidSettingsIsolationOffNote to en.androidSettingsIsolationOffNote,
            zh.androidSettingsLanguageHint to en.androidSettingsLanguageHint,
            zh.androidSettingsConnAutoHint to en.androidSettingsConnAutoHint,
            zh.androidSettingsFileWhere to en.androidSettingsFileWhere,
        )
        pairs.forEach { (z, e) ->
            assertTrue(z.isNotBlank())
            assertTrue(e.isNotBlank())
            assertNotEquals(z, e)
        }

        // 单位两边都是 MB，不进上面那组「必须不同」。
        assertEquals("MB", zh.androidSettingsMemoryUnit)
        assertEquals("MB", en.androidSettingsMemoryUnit)

        // 存成功那行：没毛病时不带括号，有毛病时括号里写原因，两种语种都不留空括号。
        assertEquals("已保存到 /a/settings.json", zh.androidSettingsSavedTo("/a/settings.json", null))
        assertEquals("已保存到 /a/settings.json（注意：名字太短）", zh.androidSettingsSavedTo("/a/settings.json", "名字太短"))
        assertFalse(zh.androidSettingsSavedTo("/a/settings.json", null).contains("注意"))
        assertFalse(en.androidSettingsSavedTo("/a/settings.json", null).contains("note:"))
        assertTrue(en.androidSettingsSavedTo("/a/settings.json", "too short").contains("too short"))
        listOf(zh, en).forEach { t ->
            assertTrue(t.androidSettingsSavedTo("/a/settings.json", null).contains("/a/settings.json"))
        }

        // 复制那一组：路径与大小由调用处拼好，语种只管句子；跳过的数量要带单复数。
        assertTrue(zh.androidSettingsCopyingTo("新目录").contains("新目录"))
        assertTrue(en.androidSettingsCopyingTo("new").endsWith("new"))
        assertTrue(zh.androidSettingsCopied(3, "1.2 MB").contains("3"))
        assertTrue(zh.androidSettingsCopyDone(3, "1.2 MB", 0).endsWith("1.2 MB"))
        assertFalse(zh.androidSettingsCopyDone(3, "1.2 MB", 0).contains("跳过"))
        assertTrue(zh.androidSettingsCopyDone(3, "1.2 MB", 2).contains("跳过 2 个同名文件"))
        assertTrue(en.androidSettingsCopyDone(3, "1.2 MB", 2).contains("2 files"))
        assertTrue(en.androidSettingsCopyDone(3, "1.2 MB", 1).contains("1 file of the same name"))
        assertFalse(en.androidSettingsCopyDone(3, "1.2 MB", 1).contains("1 files"))

        // 失败清单的分隔符跟着语种走，别把全角分号带进英文界面。
        assertEquals("；", zh.androidSettingsListSeparator)
        assertEquals("; ", en.androidSettingsListSeparator)
        assertEquals("复制没全成：2 个文件失败（a；b）", zh.androidSettingsCopyFailed(2, "a；b"))
        assertFalse(en.androidSettingsCopyFailed(2, "a; b").contains("；"))

        // 内存那两行：自动模式下多一句「关掉开关才能手填」，允许范围两端都要出现。
        assertEquals("允许范围 512–8192 MB。", zh.androidSettingsMemoryRange(512, 8192))
        assertEquals("关掉上面那个开关才能手填。允许范围 512–8192 MB。", zh.androidSettingsMemoryRangeLocked(512, 8192))
        listOf(zh, en).forEach { t ->
            val line = t.androidSettingsMemoryRange(512, 8192)
            assertTrue(line.contains("512"))
            assertTrue(line.contains("8192"))
            assertTrue(line.contains("MB"))
        }
        assertTrue(zh.androidSettingsMemoryAutoNote("16 GB", 6144, 40).contains("6144"))
        assertTrue(zh.androidSettingsMemoryAutoNote("16 GB", 6144, 40).contains("40%"))

        // 游戏语言那两行：代码原样带出来，别翻译成语言名。
        assertEquals("现在跟随系统语言：这台手机映射成「简体中文」（zh_CN）。", zh.androidSettingsLanguageFollowing("简体中文", "zh_CN"))
        assertEquals("现在固定用「English」（en_US）。", zh.androidSettingsLanguageFixed("English", "en_US"))
        listOf(zh, en).forEach { t ->
            assertTrue(t.androidSettingsLanguageFollowing("简体中文", "zh_CN").contains("zh_CN"))
            assertTrue(t.androidSettingsLanguageFixed("English", "en_US").contains("en_US"))
        }

        // 同时下几个文件：自动与非自动是两句话，上限由调用处给。
        assertTrue(zh.androidSettingsConnAutoValue(4).contains("4"))
        assertTrue(zh.androidSettingsConnNowAuto(4).contains("4"))
        assertTrue(zh.androidSettingsConnNow(6).contains("6"))
        assertNotEquals(zh.androidSettingsConnNowAuto(4), zh.androidSettingsConnNow(4))
        assertTrue(zh.androidSettingsConnHint(8).contains("8"))
        assertTrue(en.androidSettingsConnHint(8).contains("8"))

        // 新目录提示与配色提示都要把调用处给的名字原样带回去。
        assertTrue(zh.androidSettingsRootNewDefault("/storage/x").contains("/storage/x"))
        assertTrue(zh.androidSettingsThemePicked("深潭青").contains("深潭青"))
    }

    @Test
    fun 手机百宝箱页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        listOf(
            zh[UiText.TOOLBOX_TITLE] to en[UiText.TOOLBOX_TITLE],
            zh[UiText.TOOLBOX_INTRO] to en[UiText.TOOLBOX_INTRO],
            zh[UiText.TOOLBOX_JUNK_TITLE] to en[UiText.TOOLBOX_JUNK_TITLE],
            zh[UiText.TOOLBOX_JUNK_HINT] to en[UiText.TOOLBOX_JUNK_HINT],
            zh[UiText.TOOLBOX_JUNK_NO_INSTANCE] to en[UiText.TOOLBOX_JUNK_NO_INSTANCE],
            zh[UiText.TOOLBOX_JUNK_SCANNING] to en[UiText.TOOLBOX_JUNK_SCANNING],
            zh[UiText.TOOLBOX_JUNK_NOT_SCANNED] to en[UiText.TOOLBOX_JUNK_NOT_SCANNED],
            zh[UiText.TOOLBOX_JUNK_EMPTY] to en[UiText.TOOLBOX_JUNK_EMPTY],
            zh[UiText.TOOLBOX_JUNK_SCANNING_SHORT] to en[UiText.TOOLBOX_JUNK_SCANNING_SHORT],
            zh[UiText.TOOLBOX_JUNK_RESCAN] to en[UiText.TOOLBOX_JUNK_RESCAN],
            zh[UiText.TOOLBOX_JUNK_CLEANING] to en[UiText.TOOLBOX_JUNK_CLEANING],
            zh[UiText.TOOLBOX_JUNK_CLEAN] to en[UiText.TOOLBOX_JUNK_CLEAN],
            zh[UiText.TOOLBOX_JUNK_KEEP_NOTE] to en[UiText.TOOLBOX_JUNK_KEEP_NOTE],
            zh[UiText.TOOLBOX_JUNK_CANCELLED] to en[UiText.TOOLBOX_JUNK_CANCELLED],
            zh[UiText.TOOLBOX_JUNK_TARGET_MISSING] to en[UiText.TOOLBOX_JUNK_TARGET_MISSING],
            zh[UiText.TOOLBOX_JUNK_TARGET_EMPTY] to en[UiText.TOOLBOX_JUNK_TARGET_EMPTY],
            zh[UiText.TOOLBOX_SPACE_TITLE] to en[UiText.TOOLBOX_SPACE_TITLE],
            zh[UiText.TOOLBOX_SPACE_HINT] to en[UiText.TOOLBOX_SPACE_HINT],
            zh[UiText.TOOLBOX_SPACE_ANALYZING] to en[UiText.TOOLBOX_SPACE_ANALYZING],
            zh[UiText.TOOLBOX_SPACE_NOT_ANALYZED] to en[UiText.TOOLBOX_SPACE_NOT_ANALYZED],
            zh[UiText.TOOLBOX_SPACE_EMPTY] to en[UiText.TOOLBOX_SPACE_EMPTY],
            zh[UiText.TOOLBOX_SPACE_ANALYZING_SHORT] to en[UiText.TOOLBOX_SPACE_ANALYZING_SHORT],
            zh[UiText.TOOLBOX_SPACE_REANALYZE] to en[UiText.TOOLBOX_SPACE_REANALYZE],
            zh[UiText.TOOLBOX_CONFIRM_TITLE] to en[UiText.TOOLBOX_CONFIRM_TITLE],
            zh[UiText.TOOLBOX_CONFIRM_BODY] to en[UiText.TOOLBOX_CONFIRM_BODY],
            zh[UiText.TOOLBOX_CONFIRM_DELETE] to en[UiText.TOOLBOX_CONFIRM_DELETE],
            zh[UiText.TOOLBOX_CONFIRM_CANCEL] to en[UiText.TOOLBOX_CONFIRM_CANCEL],
            zh[UiText.TOOLBOX_PICKER_PLACEHOLDER] to en[UiText.TOOLBOX_PICKER_PLACEHOLDER],
            zh[UiText.TOOLBOX_LAYOUT_ISOLATED] to en[UiText.TOOLBOX_LAYOUT_ISOLATED],
            zh[UiText.TOOLBOX_LAYOUT_SHARED] to en[UiText.TOOLBOX_LAYOUT_SHARED],
            zh.androidToolboxSpaceFootnote to en.androidToolboxSpaceFootnote,
        ).forEach { (a, b) ->
            assertTrue(a.isNotBlank())
            assertTrue(b.isNotBlank())
            assertNotEquals(a, b)
        }

        // 合计那几行：数字与体积由调用处给，语种只管句式。
        listOf(zh, en).forEach { t ->
            assertTrue(t.junkLine(12, "3.2 MB", false).contains("3.2 MB"))
            assertTrue(t.junkLine(12, "3.2 MB", false).contains("12"))
            assertTrue(t.junkSummary(12, "3.2 MB", false).contains("12"))
            assertTrue(t.spaceSummary("3.2 MB", false).contains("3.2 MB"))
            assertTrue(t.spaceHidden(3).contains("3"))
            assertTrue(t.confirmBody(12, "3.2 MB").contains("12"))
            assertTrue(t.confirmBody(12, "3.2 MB").contains("3.2 MB"))
            assertTrue(t.rootPath("/storage/emulated/0/games").contains("/storage/emulated/0/games"))
        }
        assertEquals("12 个文件 · 3.2 MB", zh.junkLine(12, "3.2 MB", false))
        assertEquals("12 files · 3.2 MB", en.junkLine(12, "3.2 MB", false))
        assertNotEquals(zh.junkSummary(12, "3.2 MB", true), zh.junkSummary(12, "3.2 MB", false))
        assertNotEquals(zh.spaceSummary("3.2 MB", true), zh.spaceSummary("3.2 MB", false))

        // 清理结果三种分支：中文那句「一个都没删成」不会从界面走到，但分支要留着。
        assertEquals(zh[UiText.TOOLBOX_CLEAN_NOTHING], zh.cleanResult(0, "0 B", 3))
        assertEquals("已清理 12 个文件，释放 3.2 MB。", zh.cleanResult(12, "3.2 MB", 0))
        assertEquals(
            "已清理 12 个文件，释放 3.2 MB；还有 2 个被占着没删成，关掉游戏再试一次。",
            zh.cleanResult(12, "3.2 MB", 2),
        )
        assertTrue(en.cleanResult(12, "3.2 MB", 2).contains("3.2 MB"))
        assertNotEquals(zh.cleanResult(12, "3.2 MB", 2), en.cleanResult(12, "3.2 MB", 2))
    }

    @Test
    fun 手机服务端页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        listOf(
            zh[UiText.SERVER_TITLE] to en[UiText.SERVER_TITLE],
            zh[UiText.SERVER_SUBTITLE] to en[UiText.SERVER_SUBTITLE],
            zh[UiText.SERVER_CANCEL] to en[UiText.SERVER_CANCEL],
            zh[UiText.SERVER_DOWNLOADING] to en[UiText.SERVER_DOWNLOADING],
            zh[UiText.SERVER_START_DOWNLOAD] to en[UiText.SERVER_START_DOWNLOAD],
            zh[UiText.SERVER_LOADER_LABEL] to en[UiText.SERVER_LOADER_LABEL],
            zh[UiText.SERVER_VERSION_LABEL] to en[UiText.SERVER_VERSION_LABEL],
            zh[UiText.SERVER_MEMORY_LABEL] to en[UiText.SERVER_MEMORY_LABEL],
            zh[UiText.SERVER_DIR_LABEL] to en[UiText.SERVER_DIR_LABEL],
            zh[UiText.SERVER_FILTER_LABEL] to en[UiText.SERVER_FILTER_LABEL],
            zh[UiText.SERVER_HINT_NO_VERSION] to en[UiText.SERVER_HINT_NO_VERSION],
            zh[UiText.SERVER_HINT_BAD_MEMORY] to en[UiText.SERVER_HINT_BAD_MEMORY],
            zh[UiText.SERVER_HINT_PAPER] to en[UiText.SERVER_HINT_PAPER],
            zh[UiText.SERVER_HINT_FABRIC] to en[UiText.SERVER_HINT_FABRIC],
            zh[UiText.SERVER_EULA_NOTE] to en[UiText.SERVER_EULA_NOTE],
            zh[UiText.SERVER_STATUS_RUNNING] to en[UiText.SERVER_STATUS_RUNNING],
            zh[UiText.SERVER_STATUS_FAILED] to en[UiText.SERVER_STATUS_FAILED],
            zh[UiText.SERVER_PROGRESS_LABEL] to en[UiText.SERVER_PROGRESS_LABEL],
            zh.androidServerSubtitle to en.androidServerSubtitle,
            zh.androidServerVersionPlaceholder to en.androidServerVersionPlaceholder,
            zh.androidServerCopyPath to en.androidServerCopyPath,
            zh.androidServerCopyDir to en.androidServerCopyDir,
            zh.androidServerRemoveShort to en.androidServerRemoveShort,
            zh.androidServerRemoveNote to en.androidServerRemoveNote,
            zh.androidServerNoHostHint to en.androidServerNoHostHint,
            zh.androidServerHintNoDir to en.androidServerHintNoDir,
            zh.androidDownloadShowSnapshots to en.androidDownloadShowSnapshots,
            zh.androidDownloadGranted to en.androidDownloadGranted,
            zh.androidDownloadGrantAction to en.androidDownloadGrantAction,
            zh.androidDownloadNoFileAccessTitle to en.androidDownloadNoFileAccessTitle,
            zh.androidDownloadNoFileAccessBody to en.androidDownloadNoFileAccessBody,
            zh.androidDownloadReadingManifestText to en.androidDownloadReadingManifestText,
            zh.androidDownloadReadingManifestAccessible to en.androidDownloadReadingManifestAccessible,
        ).forEach { (a, b) ->
            assertTrue(a.isNotBlank())
            assertTrue(b.isNotBlank())
            assertNotEquals(a, b)
        }

        // 手机的页头只讲三种核心，不能是桌面那句讲十一种的。
        assertTrue(zh.androidServerSubtitle.contains("Paper"))
        assertTrue(zh.androidServerSubtitle.contains("Fabric"))
        assertFalse(zh.androidServerSubtitle == zh[UiText.SERVER_SUBTITLE])
        assertNotEquals(zh.androidServerSubtitle, en.androidServerSubtitle)

        // 手机路径写的是 /storage/emulated/0，与桌面的 D:/mc-server 不是同一句。
        assertTrue(zh.androidServerHintNoDir.contains("/storage/emulated/0"))
        assertNotEquals(zh.androidServerHintNoDir, zh[UiText.SERVER_HINT_NO_DIR])

        // 带参的那几句：调用处给的值都要原样回到句子里。
        listOf(zh, en).forEach { t ->
            assertTrue(t.androidServerManifestFailed("timeout").contains("timeout"))
            assertTrue(t.androidServerStartScriptLine("start.sh").contains("start.sh"))
            assertTrue(t.serverLoaderVersionLabel("Paper").contains("Paper"))
            assertTrue(t.serverDirLine("/storage/emulated/0/mc-server").contains("/storage/emulated/0/mc-server"))
            assertTrue(t.serverRegistryTitle(2).contains("2"))
            assertTrue(t.serverFilterEmpty("1.20", 8).contains("1.20"))
            assertTrue(t.serverFilterEmpty("1.20", 8).contains("8"))
            assertTrue(t.serverForgotten("Paper 1.20.1").contains("Paper 1.20.1"))
            assertTrue(t.serverRegistryReadFailed("denied").contains("denied"))
        }
        assertEquals("启动脚本：start.sh", zh.androidServerStartScriptLine("start.sh"))
        assertEquals("Start script: start.sh", en.androidServerStartScriptLine("start.sh"))

        // 登记失败带不带 hint 是两条不同的句子，括号随语种。
        assertEquals(
            "装好了，但写不进服务端登记：磁盘满了",
            zh.androidServerRegistrySaveFailed("磁盘满了", null),
        )
        assertEquals(
            "装好了，但写不进服务端登记：磁盘满了（换个目录）",
            zh.androidServerRegistrySaveFailed("磁盘满了", "换个目录"),
        )
        assertEquals("删登记失败：找不到", zh.androidServerForgetFailed("找不到", null))
        assertEquals("删登记失败：找不到（先刷新）", zh.androidServerForgetFailed("找不到", "先刷新"))
        assertTrue(en.androidServerRegistrySaveFailed("disk full", "try elsewhere").contains("(try elsewhere)"))
        assertNotEquals(
            zh.androidServerRegistrySaveFailed("x", "y"),
            en.androidServerRegistrySaveFailed("x", "y"),
        )
    }

    @Test
    fun 手机引导页的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        listOf(
            zh.androidGuideTitle to en.androidGuideTitle,
            zh.androidGuideItemJava to en.androidGuideItemJava,
            zh.androidGuideItemGraphics to en.androidGuideItemGraphics,
            zh.androidGuideItemUpdate to en.androidGuideItemUpdate,
            zh.androidGuideHeadlineFirstRun to en.androidGuideHeadlineFirstRun,
            zh.androidGuideHeadlineAllReady to en.androidGuideHeadlineAllReady,
            zh.androidGuideStart to en.androidGuideStart,
            zh.androidGuideSkipIn to en.androidGuideSkipIn,
            zh.androidGuideListSeparator to en.androidGuideListSeparator,
            zh.androidGuideJavaIntro to en.androidGuideJavaIntro,
            zh.androidGuideJavaReady to en.androidGuideJavaReady,
            zh.androidGuideNoJavaPackage to en.androidGuideNoJavaPackage,
            zh.androidGuideDownloading to en.androidGuideDownloading,
            zh.androidGuideJavaInstallingAccessible to en.androidGuideJavaInstallingAccessible,
            zh.androidGuideGfxIntro to en.androidGuideGfxIntro,
            zh.androidGuideGfxUpstreamMissing to en.androidGuideGfxUpstreamMissing,
            zh.androidGuideGfxReady to en.androidGuideGfxReady,
            zh.androidGuideUpdateIntro to en.androidGuideUpdateIntro,
            zh.androidGuideChecking to en.androidGuideChecking,
            zh.androidGuideSkipNote to en.androidGuideSkipNote,
            zh.androidGuideReady to en.androidGuideReady,
            zh.androidGuideGfxInstallingAccessible to en.androidGuideGfxInstallingAccessible,
        ).forEach { (a, b) ->
            assertTrue(a.isNotBlank())
            assertTrue(b.isNotBlank())
            assertNotEquals(a, b)
        }

        // 带参的句子：调用处给的值要原样回到句子里，分隔符随语种。
        listOf(zh, en).forEach { t ->
            assertTrue(t.androidGuideDownload("Java 17", "48 MB").contains("Java 17"))
            assertTrue(t.androidGuideDownload("Java 17", "48 MB").contains("48 MB"))
            assertTrue(t.androidGuideGfxSize("42 MB").contains("42 MB"))
            assertTrue(t.androidGuideGfxInstalledAt("/data/natives").contains("/data/natives"))
            assertTrue(t.androidGuideUpdateAvailable("0.8.1").contains("0.8.1"))
            assertTrue(t.androidGuideUpToDate("0.8.0").contains("0.8.0"))
            assertTrue(t.androidGuideCheckFailed("timeout").contains("timeout"))
            assertTrue(t.androidGuideUnsupportedAbi(listOf("x86", "x86_64")).contains("x86"))
            assertTrue(t.androidGuideUnsupportedAbi(listOf("x86", "x86_64")).contains("x86_64"))
        }
        assertEquals("下载 Java 17（约 48 MB）", zh.androidGuideDownload("Java 17", "48 MB"))
        assertEquals("Download Java 17 (about 48 MB)", en.androidGuideDownload("Java 17", "48 MB"))

        // 分隔符：中文「、」、英文 ", "，架构列表按语种拼。
        assertTrue(zh.androidGuideUnsupportedAbi(listOf("arm64-v8a", "armeabi-v7a")).contains("arm64-v8a、armeabi-v7a"))
        assertTrue(en.androidGuideUnsupportedAbi(listOf("arm64-v8a", "armeabi-v7a")).contains("arm64-v8a, armeabi-v7a"))

        // 还剩几件：件名由调用处给，分隔符与单复数由实现管。
        val remainingZh = zh.androidGuideHeadlineRemaining(2, listOf(zh.androidGuideItemGraphics, zh.androidGuideItemUpdate))
        assertTrue(remainingZh.contains("2"))
        assertTrue(remainingZh.contains("图形后端、检查更新"))
        val remainingEn = en.androidGuideHeadlineRemaining(2, listOf("Graphics backend", "Check for updates"))
        assertTrue(remainingEn.contains("2 items"))
        assertTrue(remainingEn.contains("Graphics backend, Check for updates"))
        assertTrue(en.androidGuideHeadlineRemaining(1, listOf("Graphics backend")).contains("1 item "))

        // 「已就绪」与「这一套已经装好了」是两句话，不能合成一个键。
        assertNotEquals(zh.androidGuideReady, zh.androidGuideGfxReady)
        assertNotEquals(en.androidGuideReady, en.androidGuideGfxReady)
    }

    @Test
    fun 手机导入与图形后端与JVM桥的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            "androidImportNoneFound" to (zh.androidImportNoneFound to en.androidImportNoneFound),
            "androidImportFoundNote" to (zh.androidImportFoundNote to en.androidImportFoundNote),
            "androidGfxCancelled" to (zh.androidGfxCancelled to en.androidGfxCancelled),
            "androidUriNoStream" to (zh.androidUriNoStream to en.androidUriNoStream),
            "androidPinUnpin" to (zh.androidPinUnpin to en.androidPinUnpin),
            "androidPinPin" to (zh.androidPinPin to en.androidPinPin),
            "androidJvmUnknownReason" to (zh.androidJvmUnknownReason to en.androidJvmUnknownReason),
            "androidJvmPlanUnreadable" to (zh.androidJvmPlanUnreadable to en.androidJvmPlanUnreadable),
            "androidJvmExitOk" to (zh.androidJvmExitOk to en.androidJvmExitOk),
            "androidJvmArgs" to (zh.androidJvmArgs to en.androidJvmArgs),
            "androidJvmDlopenBlocked" to (zh.androidJvmDlopenBlocked to en.androidJvmDlopenBlocked),
            "androidJvmNoEntry" to (zh.androidJvmNoEntry to en.androidJvmNoEntry),
            "androidJvmCreateFailed" to (zh.androidJvmCreateFailed to en.androidJvmCreateFailed),
            "androidJvmNoMainClass" to (zh.androidJvmNoMainClass to en.androidJvmNoMainClass),
            "androidJvmNoMainMethod" to (zh.androidJvmNoMainMethod to en.androidJvmNoMainMethod),
            "androidJvmMainThrew" to (zh.androidJvmMainThrew to en.androidJvmMainThrew),
            "androidJvmNoMemory" to (zh.androidJvmNoMemory to en.androidJvmNoMemory),
        )
        for ((name, values) in pairs) {
            assertTrue(values.first.isNotBlank(), name + " 中文不能空")
            assertTrue(values.second.isNotBlank(), name + " 英文不能空")
            assertNotEquals(values.first, values.second, name + " 中英不能一样")
        }

        // 手机那两句与桌面不是同一段话：手机只看 .minecraft / minecraft / PojavLauncher。
        assertNotEquals(zh.androidImportNoneFound, zh[UiText.IMPORT_DIRECTORY_NONE])
        assertNotEquals(zh.androidImportFoundNote, zh[UiText.IMPORT_DIRECTORY_FOUND_NOTE])
        assertTrue(zh.androidImportNoneFound.contains("PojavLauncher"))
        assertTrue(en.androidImportNoneFound.contains("PojavLauncher"))

        // 收藏星：桌面用全角括号，手机用逗号，两句话不是同一个键。
        assertNotEquals(zh.androidPinPin, zh[UiText.PIN_MARK_PIN_TIP])
        assertEquals(zh.androidPinUnpin, zh[UiText.PIN_MARK_UNPIN_TIP])

        // 图形后端：括号按语种换全角半角。
        assertEquals("GL4ES（arm64-v8a）", zh.androidGfxBundleLabel("GL4ES", "arm64-v8a"))
        assertEquals("GL4ES (arm64-v8a)", en.androidGfxBundleLabel("GL4ES", "arm64-v8a"))

        // 缺文件清单：分隔符按语种拼。
        assertTrue(zh.androidGfxIncomplete("GL4ES（arm64-v8a）", listOf("libGL.so", "libEGL.so")).contains("libGL.so、libEGL.so"))
        assertTrue(en.androidGfxIncomplete("GL4ES (arm64-v8a)", listOf("libGL.so", "libEGL.so")).contains("libGL.so, libEGL.so"))

        // 启动准备没通过：每项「哪一项：为什么」，分隔符按语种。
        val blockedZh = zh.androidJvmPrepBlocked(listOf("Java" to "没装", "图形" to "没装"))
        assertTrue(blockedZh.contains("Java：没装；图形：没装"))
        val blockedEn = en.androidJvmPrepBlocked(listOf("Java" to "missing", "Graphics" to "missing"))
        assertTrue(blockedEn.contains("Java: missing; Graphics: missing"))

        // 带参方法：参数必须进句。
        assertTrue(zh.androidGfxDownloading("GL4ES（arm64-v8a）", "42 MB").contains("GL4ES（arm64-v8a）"))
        assertTrue(zh.androidGfxDownloading("GL4ES（arm64-v8a）", "42 MB").contains("42 MB"))
        assertTrue(zh.androidGfxInstalled("GL4ES（arm64-v8a）", "/data/natives").contains("/data/natives"))
        assertTrue(zh.androidGfxFailed("GL4ES（arm64-v8a）", "timeout").contains("timeout"))
        assertTrue(zh.androidUriCopyFailed("io").contains("io"))
        assertTrue(zh.androidJvmNoNativeLayer("UnsatisfiedLinkError").contains("UnsatisfiedLinkError"))
        assertTrue(zh.androidJvmNoLibjvm("/data/java/lib").contains("/data/java/lib"))
        assertTrue(zh.androidJvmFailedWithDetail("启动结束了。", "sig 11").contains("sig 11"))
        assertTrue(zh.androidJvmUnknownCode(-99).contains("-99"))
        assertTrue(en.androidJvmUnknownCode(-99).contains("-99"))

        // 详情拼接：中文「详情：」、英文 "Details: "。
        assertTrue(zh.androidJvmFailedWithDetail("启动结束了。", "sig 11").contains("详情：sig 11"))
        assertTrue(en.androidJvmFailedWithDetail("The launch ended.", "sig 11").contains("Details: sig 11"))
    }

    @Test
    fun 服务端报错横幅与空列表引导卡的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        // 十三类短标签：横幅左侧那一列，两语必须不一样，且都不能空着。
        val kindKeys = listOf(
            UiText.ADVICE_KIND_EULA,
            UiText.ADVICE_KIND_PORT_IN_USE,
            UiText.ADVICE_KIND_JAVA_VERSION,
            UiText.ADVICE_KIND_MISSING_DEPENDENCY,
            UiText.ADVICE_KIND_CLIENT_MOD_ON_SERVER,
            UiText.ADVICE_KIND_BROKEN_MOD_FILE,
            UiText.ADVICE_KIND_LOADER_LIBRARIES,
            UiText.ADVICE_KIND_MAIN_CLASS,
            UiText.ADVICE_KIND_WORLD_VERSION,
            UiText.ADVICE_KIND_WORLD_CORRUPT,
            UiText.ADVICE_KIND_PROPERTIES,
            UiText.ADVICE_KIND_OUT_OF_MEMORY,
            UiText.ADVICE_KIND_DISK,
        )
        assertEquals(ServerAdvice.Kind.entries.size, kindKeys.size)
        kindKeys.forEach {
            assertTrue(zh[it].isNotBlank(), it.name)
            assertTrue(en[it].isNotBlank(), it.name)
            assertNotEquals(zh[it], en[it], it.name)
        }

        // 每条规则的「说明」与「下一步」：26 条，同样逐对核。
        val ruleKeys = listOf(
            UiText.ADVICE_RULE_EULA_DETAIL, UiText.ADVICE_RULE_EULA_ACTION,
            UiText.ADVICE_RULE_PORT_IN_USE_DETAIL, UiText.ADVICE_RULE_PORT_IN_USE_ACTION,
            UiText.ADVICE_RULE_JAVA_VERSION_DETAIL, UiText.ADVICE_RULE_JAVA_VERSION_ACTION,
            UiText.ADVICE_RULE_MISSING_DEPENDENCY_DETAIL, UiText.ADVICE_RULE_MISSING_DEPENDENCY_ACTION,
            UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_DETAIL, UiText.ADVICE_RULE_CLIENT_MOD_ON_SERVER_ACTION,
            UiText.ADVICE_RULE_BROKEN_MOD_FILE_DETAIL, UiText.ADVICE_RULE_BROKEN_MOD_FILE_ACTION,
            UiText.ADVICE_RULE_LOADER_LIBRARIES_DETAIL, UiText.ADVICE_RULE_LOADER_LIBRARIES_ACTION,
            UiText.ADVICE_RULE_MAIN_CLASS_DETAIL, UiText.ADVICE_RULE_MAIN_CLASS_ACTION,
            UiText.ADVICE_RULE_WORLD_VERSION_DETAIL, UiText.ADVICE_RULE_WORLD_VERSION_ACTION,
            UiText.ADVICE_RULE_WORLD_CORRUPT_DETAIL, UiText.ADVICE_RULE_WORLD_CORRUPT_ACTION,
            UiText.ADVICE_RULE_PROPERTIES_DETAIL, UiText.ADVICE_RULE_PROPERTIES_ACTION,
            UiText.ADVICE_RULE_OUT_OF_MEMORY_DETAIL, UiText.ADVICE_RULE_OUT_OF_MEMORY_ACTION,
            UiText.ADVICE_RULE_DISK_DETAIL, UiText.ADVICE_RULE_DISK_ACTION,
        )
        ruleKeys.forEach {
            assertTrue(zh[it].isNotBlank(), it.name)
            assertTrue(en[it].isNotBlank(), it.name)
            assertNotEquals(zh[it], en[it], it.name)
        }

        // 引导卡那 31 条：标题、原因、步骤、按钮各一条。
        val guideKeys = listOf(
            UiText.GUIDE_TITLE_NOT_SCANNED, UiText.GUIDE_DETAIL_NOT_SCANNED,
            UiText.GUIDE_STEP_CONFIRM_MINECRAFT, UiText.GUIDE_STEP_CLICK_SCAN, UiText.GUIDE_ACTION_SCAN,
            UiText.GUIDE_TITLE_NOT_GAME_DIR, UiText.GUIDE_DETAIL_NOT_GAME_DIR,
            UiText.GUIDE_STEP_PICK_AGAIN, UiText.GUIDE_STEP_IMPORT_FROM_OTHER, UiText.GUIDE_ACTION_PICK_DIR,
            UiText.GUIDE_TITLE_NO_VERSIONS, UiText.GUIDE_DETAIL_NO_VERSIONS,
            UiText.GUIDE_STEP_CREATE_INSTANCE, UiText.GUIDE_STEP_REINSTALL, UiText.GUIDE_ACTION_CREATE,
            UiText.GUIDE_TITLE_LOADING, UiText.GUIDE_DETAIL_LOADING_FIRST, UiText.GUIDE_DETAIL_LOADING,
            UiText.GUIDE_TITLE_LOAD_FAILED, UiText.GUIDE_DETAIL_LOAD_FAILED,
            UiText.GUIDE_STEP_RETRY, UiText.GUIDE_STEP_TYPE_VERSION, UiText.GUIDE_ACTION_RETRY,
            UiText.GUIDE_TITLE_NO_ENTRIES, UiText.GUIDE_DETAIL_NO_ENTRIES,
            UiText.GUIDE_STEP_SWITCH_CHANNEL, UiText.GUIDE_STEP_TYPE_VERSION_SHORT,
            UiText.GUIDE_STEP_TYPE_PARTIAL, UiText.GUIDE_ACTION_CLEAR_SEARCH,
            UiText.GUIDE_STEP_TYPE_DIRECTLY, UiText.GUIDE_ACTION_CLEAR_FILTER,
            UiText.GUIDE_TITLE_LAUNCHER_FOLDER, UiText.GUIDE_DETAIL_LAUNCHER_FOLDER,
            UiText.GUIDE_ACTION_DOWNLOAD,
        )
        assertEquals(34, guideKeys.size)
        guideKeys.forEach {
            assertTrue(zh[it].isNotBlank(), it.name)
            assertTrue(en[it].isNotBlank(), it.name)
            assertNotEquals(zh[it], en[it], it.name)
        }

        // 筛空那五句带参：参数要进句，量词按语种。
        assertTrue(zh.guideFilteredTitle(" 1.7 ").contains("「1.7」"))
        assertTrue(en.guideFilteredTitle(" 1.7 ").contains("\"1.7\""))
        assertTrue(zh.guideFilteredDetailInstance(5).contains("5 个版本"))
        assertTrue(en.guideFilteredDetailInstance(5).contains("5 versions"))
        assertTrue(zh.guideFilteredDetailDownload(1).contains("1 个版本"))
        assertTrue(en.guideFilteredDetailDownload(1).contains("1 version"))
        assertTrue(zh.guideFilteredStepInstance(5).contains("5 个"))
        assertTrue(en.guideFilteredStepInstance(5).contains("all 5"))

        // 真跑一遍：横幅整行与引导卡整张都跟着 strings 走。
        val lines = listOf("You need to agree to the EULA")
        val zhAdvice = ServerAdvice.inspect(lines, strings = zh).single()
        val enAdvice = ServerAdvice.inspect(lines, strings = en).single()
        assertEquals("EULA 没同意", zhAdvice.title(zh))
        assertEquals("EULA not accepted", enAdvice.title(en))
        assertTrue(zhAdvice.detail.contains("最终用户许可协议"))
        assertTrue(enAdvice.detail.contains("end user licence agreement"))

        val zhCard = EmptyGuide.forInstance(scanned = false, isGameDirectory = true, total = 0, shown = 0, query = "", strings = zh)!!
        val enCard = EmptyGuide.forInstance(scanned = false, isGameDirectory = true, total = 0, shown = 0, query = "", strings = en)!!
        assertEquals(zh[UiText.GUIDE_ACTION_SCAN], zhCard.actionLabel)
        assertEquals(en[UiText.GUIDE_ACTION_SCAN], enCard.actionLabel)
        assertEquals(2, enCard.steps.size)
    }

    @Test
    fun 服务端安装的进度与失败话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        // 九种阶段名：装服务端时它们既是进度行的抬头，也是失败结果的 stage。
        val stepPairs = listOf(
            Triple("serverStepPrepareDir", zh.serverStepPrepareDir, en.serverStepPrepareDir),
            Triple("serverStepResolveVersion", zh.serverStepResolveVersion, en.serverStepResolveVersion),
            Triple("serverStepCheckFiles", zh.serverStepCheckFiles, en.serverStepCheckFiles),
            Triple("serverStepDownloadServer", zh.serverStepDownloadServer, en.serverStepDownloadServer),
            Triple("serverStepDownloadInstaller", zh.serverStepDownloadInstaller, en.serverStepDownloadInstaller),
            Triple("serverStepRunInstaller", zh.serverStepRunInstaller, en.serverStepRunInstaller),
            Triple("serverStepWriteEula", zh.serverStepWriteEula, en.serverStepWriteEula),
            Triple("serverStepWriteScript", zh.serverStepWriteScript, en.serverStepWriteScript),
            Triple("serverStepDone", zh.serverStepDone, en.serverStepDone),
        )
        for ((name, zhText, enText) in stepPairs) {
            assertTrue(zhText.isNotBlank(), name + " 中文不能为空")
            assertTrue(enText.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(zhText, enText, name + " 两种语种不该一样")
        }

        // 失败话术：成对的「原因 + 建议」。
        val failPairs = listOf(
            Triple("serverFailUnknown", zh.serverFailUnknown, en.serverFailUnknown),
            Triple("serverFailNetworkHint", zh.serverFailNetworkHint, en.serverFailNetworkHint),
            Triple("serverFailEmptyVersion", zh.serverFailEmptyVersion, en.serverFailEmptyVersion),
            Triple("serverFailEmptyVersionHint", zh.serverFailEmptyVersionHint, en.serverFailEmptyVersionHint),
            Triple("serverFailMakeDirHint", zh.serverFailMakeDirHint, en.serverFailMakeDirHint),
            Triple("serverFailNoVanillaServerHint", zh.serverFailNoVanillaServerHint, en.serverFailNoVanillaServerHint),
            Triple("serverFailEmptyServerUrlHint", zh.serverFailEmptyServerUrlHint, en.serverFailEmptyServerUrlHint),
            Triple("serverFailNotFillHint", zh.serverFailNotFillHint, en.serverFailNotFillHint),
            Triple("serverFailNoBuildProxyHint", zh.serverFailNoBuildProxyHint, en.serverFailNoBuildProxyHint),
            Triple("serverFailNoBuildHint", zh.serverFailNoBuildHint, en.serverFailNoBuildHint),
            Triple("serverFailChecksumHint", zh.serverFailChecksumHint, en.serverFailChecksumHint),
            Triple("serverFailNoPurpurBuildHint", zh.serverFailNoPurpurBuildHint, en.serverFailNoPurpurBuildHint),
            Triple("serverFailNoLeavesBuildHint", zh.serverFailNoLeavesBuildHint, en.serverFailNoLeavesBuildHint),
            Triple("serverFailNoMohistBuildHint", zh.serverFailNoMohistBuildHint, en.serverFailNoMohistBuildHint),
            Triple("serverFailNoSuchBuildHint", zh.serverFailNoSuchBuildHint, en.serverFailNoSuchBuildHint),
            Triple("serverFailFabricInstallerList", zh.serverFailFabricInstallerList, en.serverFailFabricInstallerList),
            Triple("serverFailFabricInstallerListHint", zh.serverFailFabricInstallerListHint, en.serverFailFabricInstallerListHint),
            Triple("serverFailNeedJavaHint", zh.serverFailNeedJavaHint, en.serverFailNeedJavaHint),
            Triple("serverFailInstallerExitHint", zh.serverFailInstallerExitHint, en.serverFailInstallerExitHint),
            Triple("serverFailInstallerNoOutputHint", zh.serverFailInstallerNoOutputHint, en.serverFailInstallerNoOutputHint),
            Triple("serverFailDownloadHint", zh.serverFailDownloadHint, en.serverFailDownloadHint),
        )
        for ((name, zhText, enText) in failPairs) {
            assertTrue(zhText.isNotBlank(), name + " 中文不能为空")
            assertTrue(enText.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(zhText, enText, name + " 两种语种不该一样")
        }

        // 进度行：三句不带参的。
        assertNotEquals(zh.serverProgressQueryInstallerVersions, en.serverProgressQueryInstallerVersions)
        assertNotEquals(zh.serverProgressEula, en.serverProgressEula)
        assertNotEquals(zh.serverProgressStartScript, en.serverProgressStartScript)
        assertNotEquals(zh.serverProgressDone, en.serverProgressDone)
        assertTrue(zh.serverProgressDone.contains("就绪"))
        assertTrue(en.serverProgressDone.contains("ready"))

        // 带参的：参数要真的进句子，语序各自成立。
        assertTrue(zh.serverFailMakeDir("/srv/mc").contains("/srv/mc"))
        assertTrue(en.serverFailMakeDir("/srv/mc").contains("/srv/mc"))
        assertTrue(zh.serverFailNoVanillaServer("1.2.4").contains("1.2.4"))
        assertTrue(en.serverFailNoVanillaServer("1.2.4").contains("1.2.4"))
        assertTrue(zh.serverFailEmptyServerUrl("1.20.1").contains("1.20.1"))
        assertTrue(en.serverFailEmptyServerUrl("1.20.1").contains("1.20.1"))
        assertTrue(zh.serverFailNotFill("Paper").contains("Paper"))
        assertTrue(en.serverFailNotFill("Paper").contains("Paper"))
        assertTrue(zh.serverFailNoBuild("Paper", "1.20.1").contains("1.20.1"))
        assertTrue(en.serverFailNoBuild("Paper", "1.20.1").contains("1.20.1"))
        assertTrue(zh.serverFailChecksum("Paper", "sha256", "https://e/x.jar").contains("https://e/x.jar"))
        assertTrue(en.serverFailChecksum("Paper", "sha256", "https://e/x.jar").contains("https://e/x.jar"))
        assertTrue(zh.serverFailNoPurpurBuild("1.20.1").contains("1.20.1"))
        assertTrue(en.serverFailNoPurpurBuild("1.20.1").contains("1.20.1"))
        assertTrue(zh.serverFailNoLeavesBuild("1.20.1").contains("1.20.1"))
        assertTrue(en.serverFailNoLeavesBuild("1.20.1").contains("1.20.1"))
        assertTrue(zh.serverFailNoMohistBuild("1.20.1").contains("1.20.1"))
        assertTrue(en.serverFailNoMohistBuild("1.20.1").contains("1.20.1"))
        assertTrue(zh.serverFailNoSuchBuild("Paper", "1.20.1", "512", "530").contains("530"))
        assertTrue(en.serverFailNoSuchBuild("Paper", "1.20.1", "512", "530").contains("530"))
        assertTrue(zh.serverFailNeedJava("Forge").contains("Forge"))
        assertTrue(en.serverFailNeedJava("Forge").contains("Forge"))
        assertTrue(zh.serverFailInstallerExit("Forge", 1, "install.log").contains("install.log"))
        assertTrue(en.serverFailInstallerExit("Forge", 1, "install.log").contains("install.log"))
        assertTrue(zh.serverFailInstallerNoOutput("install.log").contains("install.log"))
        assertTrue(en.serverFailInstallerNoOutput("install.log").contains("install.log"))
        assertTrue(zh.serverFailDownload("下载服务端", "连不上").contains("下载服务端"))
        assertTrue(en.serverFailDownload("Downloading the server", "timed out").contains("Downloading the server"))

        assertTrue(zh.serverProgressPrepare("/srv/mc").contains("/srv/mc"))
        assertTrue(en.serverProgressPrepare("/srv/mc").contains("/srv/mc"))
        assertTrue(zh.serverProgressQueryVersionMeta("1.20.1").contains("1.20.1"))
        assertTrue(en.serverProgressQueryVersionMeta("1.20.1").contains("1.20.1"))
        assertTrue(zh.serverProgressAlreadyPresent("server.jar").contains("server.jar"))
        assertTrue(en.serverProgressAlreadyPresent("server.jar").contains("server.jar"))
        assertTrue(zh.serverProgressDownloading("server.jar").contains("server.jar"))
        assertTrue(en.serverProgressDownloading("server.jar").contains("server.jar"))
        assertTrue(zh.serverProgressQueryBuilds("Paper", "1.20.1").contains("Paper"))
        assertTrue(en.serverProgressQueryBuilds("Paper", "1.20.1").contains("Paper"))
        assertTrue(zh.serverProgressQueryFabricLoaders("1.20.1").contains("1.20.1"))
        assertTrue(en.serverProgressQueryFabricLoaders("1.20.1").contains("1.20.1"))
        assertTrue(zh.serverProgressDownloadFabricServer("0.16.14").contains("0.16.14"))
        assertTrue(en.serverProgressDownloadFabricServer("0.16.14").contains("0.16.14"))
        assertTrue(zh.serverProgressQueryLoaderVersions("Forge").contains("Forge"))
        assertTrue(en.serverProgressQueryLoaderVersions("Forge").contains("Forge"))
        assertTrue(zh.serverProgressRunningInstaller("Forge", "install.log").contains("install.log"))
        assertTrue(en.serverProgressRunningInstaller("Forge", "install.log").contains("install.log"))
        assertTrue(zh.serverProgressInstallerLine("装完了").contains("装完了"))
        assertTrue(en.serverProgressInstallerLine("finished").contains("finished"))

        // 两条收尾说明：Fabric 那条与安装器那条。
        assertTrue(zh.serverNoteFabricReady("0.16.14", "1.20.1").contains("0.16.14"))
        assertTrue(en.serverNoteFabricReady("0.16.14", "1.20.1").contains("0.16.14"))
        assertTrue(zh.serverNoteInstallerScript("Forge", "47.2.0", "1.20.1", "run.bat").contains("run.bat"))
        assertTrue(en.serverNoteInstallerScript("Forge", "47.2.0", "1.20.1", "run.bat").contains("run.bat"))
    }

    @Test
    fun 存档备份与整实例备份的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val stagePairs = listOf(
            Triple("savesStageBackup", zh.savesStageBackup, en.savesStageBackup),
            Triple("savesStageRestore", zh.savesStageRestore, en.savesStageRestore),
            Triple("savesStageDelete", zh.savesStageDelete, en.savesStageDelete),
            Triple("instanceStageBackup", zh.instanceStageBackup, en.instanceStageBackup),
            Triple("instanceStageRestore", zh.instanceStageRestore, en.instanceStageRestore),
        )
        val hintPairs = listOf(
            Triple("savesFailNoFilesHint", zh.savesFailNoFilesHint, en.savesFailNoFilesHint),
            Triple("savesFailTooManyFilesHint", zh.savesFailTooManyFilesHint, en.savesFailTooManyFilesHint),
            Triple("savesFailCannotWriteHint", zh.savesFailCannotWriteHint, en.savesFailCannotWriteHint),
            Triple("savesFailWriteBackupHint", zh.savesFailWriteBackupHint, en.savesFailWriteBackupHint),
            Triple("savesFailNoBackupFileHint", zh.savesFailNoBackupFileHint, en.savesFailNoBackupFileHint),
            Triple("savesFailNoWorldName", zh.savesFailNoWorldName, en.savesFailNoWorldName),
            Triple("savesFailNoWorldNameHint", zh.savesFailNoWorldNameHint, en.savesFailNoWorldNameHint),
            Triple("savesFailBadWorldNameHint", zh.savesFailBadWorldNameHint, en.savesFailBadWorldNameHint),
            Triple("savesFailWorldExistsHint", zh.savesFailWorldExistsHint, en.savesFailWorldExistsHint),
            Triple("savesErrNotZip", zh.savesErrNotZip, en.savesErrNotZip),
            Triple("savesFailZipUnreadableHint", zh.savesFailZipUnreadableHint, en.savesFailZipUnreadableHint),
            Triple("savesFailZipEmpty", zh.savesFailZipEmpty, en.savesFailZipEmpty),
            Triple("savesFailZipEmptyHint", zh.savesFailZipEmptyHint, en.savesFailZipEmptyHint),
            Triple("savesFailRestoreHint", zh.savesFailRestoreHint, en.savesFailRestoreHint),
            Triple("savesFailDeleteDirtyHint", zh.savesFailDeleteDirtyHint, en.savesFailDeleteDirtyHint),
            Triple("savesAutoCancelled", zh.savesAutoCancelled, en.savesAutoCancelled),
            Triple("instanceFailNoVersionDirHint", zh.instanceFailNoVersionDirHint, en.instanceFailNoVersionDirHint),
            Triple("instanceFailNoFilesHint", zh.instanceFailNoFilesHint, en.instanceFailNoFilesHint),
            Triple("instanceFailTooManyFilesHint", zh.instanceFailTooManyFilesHint, en.instanceFailTooManyFilesHint),
            Triple("instanceFailWriteBackupHint", zh.instanceFailWriteBackupHint, en.instanceFailWriteBackupHint),
            Triple("instanceFailNoBackupFileHint", zh.instanceFailNoBackupFileHint, en.instanceFailNoBackupFileHint),
            Triple("instanceFailNewerFormatHint", zh.instanceFailNewerFormatHint, en.instanceFailNewerFormatHint),
            Triple("instanceFailZipEmpty", zh.instanceFailZipEmpty, en.instanceFailZipEmpty),
            Triple("instanceFailZipEmptyHint", zh.instanceFailZipEmptyHint, en.instanceFailZipEmptyHint),
            Triple("instanceFailNoInstanceDirHint", zh.instanceFailNoInstanceDirHint, en.instanceFailNoInstanceDirHint),
            Triple("instanceFailRestoreHint", zh.instanceFailRestoreHint, en.instanceFailRestoreHint),
            Triple("instanceFailManifestUnreadableHint", zh.instanceFailManifestUnreadableHint, en.instanceFailManifestUnreadableHint),
        )
        for ((name, zhText, enText) in stagePairs + hintPairs) {
            assertTrue(zhText.isNotBlank(), name + " 中文不能为空")
            assertTrue(enText.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(zhText, enText, name + " 两种语种不该一样")
        }

        // 汇总里三段之间的分隔符与句末标点。
        assertEquals("，", zh.savesAutoSummarySeparator)
        assertEquals("; ", en.savesAutoSummarySeparator)
        assertEquals("。", zh.savesAutoSummaryEnd)
        assertEquals(".", en.savesAutoSummaryEnd)

        // 带参的：参数要真的进句子，语序各自成立。
        assertTrue(zh.savesWarnUnreadable("world1", "权限不足").contains("world1"))
        assertTrue(en.savesWarnUnreadable("world1", "denied").contains("world1"))
        assertTrue(zh.savesFailNoFiles("/saves/w").contains("/saves/w"))
        assertTrue(en.savesFailNoFiles("/saves/w").contains("/saves/w"))
        assertTrue(zh.savesFailTooManyFiles(12000, 10000).contains("12000"))
        assertTrue(en.savesFailTooManyFiles(12000, 10000).contains("12000"))
        assertTrue(zh.savesFailNoBackupDir("permission denied").contains("permission denied"))
        assertTrue(en.savesFailNoBackupDir("permission denied").contains("permission denied"))
        assertTrue(zh.savesErrNoBackupFile("/b/tmp.zip").contains("/b/tmp.zip"))
        assertTrue(en.savesErrNoBackupFile("/b/tmp.zip").contains("/b/tmp.zip"))
        assertTrue(zh.savesFailWriteBackup("no space").contains("no space"))
        assertTrue(en.savesFailWriteBackup("no space").contains("no space"))
        assertTrue(zh.savesFailNoBackupFile("/b/x.zip").contains("/b/x.zip"))
        assertTrue(en.savesFailNoBackupFile("/b/x.zip").contains("/b/x.zip"))
        assertTrue(zh.savesFailNoSavesDir("read only").contains("read only"))
        assertTrue(en.savesFailNoSavesDir("read only").contains("read only"))
        assertTrue(zh.savesFailBadWorldName("a/b").contains("a/b"))
        assertTrue(en.savesFailBadWorldName("a/b").contains("a/b"))
        assertTrue(zh.savesFailWorldExists("world1").contains("world1"))
        assertTrue(en.savesFailWorldExists("world1").contains("world1"))
        assertTrue(zh.savesFailZipUnreadable("bad header").contains("bad header"))
        assertTrue(en.savesFailZipUnreadable("bad header").contains("bad header"))
        assertTrue(zh.savesErrOldBusy("world1").contains("world1"))
        assertTrue(en.savesErrOldBusy("world1").contains("world1"))
        assertTrue(zh.savesErrNewNotPlaced("world1").contains("world1"))
        assertTrue(en.savesErrNewNotPlaced("world1").contains("world1"))
        assertTrue(zh.savesErrNotPlaced("/saves/w").contains("/saves/w"))
        assertTrue(en.savesErrNotPlaced("/saves/w").contains("/saves/w"))
        assertTrue(zh.savesFailRestore("disk full").contains("disk full"))
        assertTrue(en.savesFailRestore("disk full").contains("disk full"))
        assertTrue(zh.savesFailDeleteDirty("/saves/w").contains("/saves/w"))
        assertTrue(en.savesFailDeleteDirty("/saves/w").contains("/saves/w"))
        assertTrue(zh.instanceFailNoVersionDir("/g/versions/1.20.1").contains("/g/versions/1.20.1"))
        assertTrue(en.instanceFailNoVersionDir("/g/versions/1.20.1").contains("/g/versions/1.20.1"))
        assertTrue(zh.instanceFailNoFiles("/g/versions/1.20.1").contains("/g/versions/1.20.1"))
        assertTrue(en.instanceFailNoFiles("/g/versions/1.20.1").contains("/g/versions/1.20.1"))
        assertTrue(zh.instanceFailTooManyFiles(12000, 10000).contains("12000"))
        assertTrue(en.instanceFailTooManyFiles(12000, 10000).contains("12000"))
        assertTrue(zh.instanceErrNoBackupFile("/g/tmp.zip").contains("/g/tmp.zip"))
        assertTrue(en.instanceErrNoBackupFile("/g/tmp.zip").contains("/g/tmp.zip"))
        assertTrue(zh.instanceErrUnreadable("options.txt").contains("options.txt"))
        assertTrue(en.instanceErrUnreadable("options.txt").contains("options.txt"))
        assertTrue(zh.instanceFailWriteBackup("no space").contains("no space"))
        assertTrue(en.instanceFailWriteBackup("no space").contains("no space"))
        assertTrue(zh.instanceFailNoBackupFile("/g/x.zip").contains("/g/x.zip"))
        assertTrue(en.instanceFailNoBackupFile("/g/x.zip").contains("/g/x.zip"))
        assertTrue(zh.instanceFailNotInstance("platypus-saves").contains("platypus-saves"))
        assertTrue(en.instanceFailNotInstance("platypus-saves").contains("platypus-saves"))
        assertTrue(zh.instanceFailNotInstanceHint("archive.json").contains("archive.json"))
        assertTrue(en.instanceFailNotInstanceHint("archive.json").contains("archive.json"))
        assertTrue(zh.instanceFailNewerFormat(3).contains("3"))
        assertTrue(en.instanceFailNewerFormat(3).contains("3"))
        assertTrue(zh.instanceFailNoInstanceDir("read only").contains("read only"))
        assertTrue(en.instanceFailNoInstanceDir("read only").contains("read only"))
        assertTrue(zh.instanceFailRestore("disk full").contains("disk full"))
        assertTrue(en.instanceFailRestore("disk full").contains("disk full"))
        assertTrue(zh.instanceFailManifestUnreadable("bad json").contains("bad json"))
        assertTrue(en.instanceFailManifestUnreadable("bad json").contains("bad json"))
        assertTrue(zh.instanceFailMissingManifest("archive.json").contains("archive.json"))
        assertTrue(en.instanceFailMissingManifest("archive.json").contains("archive.json"))

        // 自动备份的汇总：三段按语种拼，英文名词跟着数变。
        assertEquals("备份了 2 个世界", zh.savesAutoBackedUp(2))
        assertEquals("Backed up 2 worlds", en.savesAutoBackedUp(2))
        assertEquals("Backed up 1 world", en.savesAutoBackedUp(1))
        assertEquals("清理了 1 份旧备份", zh.savesAutoRemoved(1))
        assertEquals("Cleaned up 2 old backups", en.savesAutoRemoved(2))
        assertEquals("1 个备份失败", zh.savesAutoFailed(1))
        assertEquals("2 backups failed", en.savesAutoFailed(2))
    }

    @Test
    fun 改世界设置与账号失败的处置建议按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        // 阶段名
        assertEquals("改世界设置", zh.savesEditStageWrite)
        assertEquals("Changing world settings", en.savesEditStageWrite)
        assertNotEquals(zh.savesEditStageWrite, en.savesEditStageWrite)

        // 八对失败文案逐个非空且两语不同
        val pairs = listOf(
            "savesEditNothing" to (zh.savesEditNothing to en.savesEditNothing),
            "savesEditNothingHint" to (zh.savesEditNothingHint to en.savesEditNothingHint),
            "savesEditLauncherBugHint" to (zh.savesEditLauncherBugHint to en.savesEditLauncherBugHint),
            "savesEditReadFailedHint" to (zh.savesEditReadFailedHint to en.savesEditReadFailedHint),
            "savesEditNoData" to (zh.savesEditNoData to en.savesEditNoData),
            "savesEditNoDataHint" to (zh.savesEditNoDataHint to en.savesEditNoDataHint),
            "savesEditSelfUnreadable" to (zh.savesEditSelfUnreadable to en.savesEditSelfUnreadable),
            "savesEditSelfUnreadableHint" to (zh.savesEditSelfUnreadableHint to en.savesEditSelfUnreadableHint),
            "savesEditKeepBackupFailedHint" to (zh.savesEditKeepBackupFailedHint to en.savesEditKeepBackupFailedHint),
        )
        for ((name, both) in pairs) {
            assertTrue(both.first.isNotBlank(), name + " 的中文是空的")
            assertTrue(both.second.isNotBlank(), name + " 的英文是空的")
            assertNotEquals(both.first, both.second, name + " 两语一样")
        }

        // 带参方法：参数要进句子
        assertTrue(zh.savesEditBadGameType("0/1/2/3", 9).contains("0/1/2/3"))
        assertTrue(zh.savesEditBadGameType("0/1/2/3", 9).contains("9"))
        assertTrue(en.savesEditBadGameType("0/1/2/3", 9).contains("9"))
        assertTrue(zh.savesEditBadDifficulty("0/1/2/3", 5).contains("5"))
        assertTrue(en.savesEditBadDifficulty("0/1/2/3", 5).contains("5"))
        assertTrue(zh.savesEditReadFailed("/g/saves/w/level.dat").contains("/g/saves/w/level.dat"))
        assertTrue(en.savesEditReadFailed("/g/saves/w/level.dat").contains("/g/saves/w/level.dat"))
        assertTrue(zh.savesEditKeepBackupFailed("read only").contains("read only"))
        assertTrue(en.savesEditKeepBackupFailed("read only").contains("read only"))
        assertTrue(zh.savesEditWriteFailed("no space").contains("no space"))
        assertTrue(en.savesEditWriteFailed("no space").contains("no space"))
        assertTrue(zh.savesEditWriteFailedHint("level.dat.bak").contains("level.dat.bak"))
        assertTrue(en.savesEditWriteFailedHint("level.dat.bak").contains("level.dat.bak"))

        // 十一类账号处置建议
        val advices = listOf(
            "authAdviceNetwork" to (zh.authAdviceNetwork to en.authAdviceNetwork),
            "authAdviceCredentialExpired" to (zh.authAdviceCredentialExpired to en.authAdviceCredentialExpired),
            "authAdviceLoginTimeout" to (zh.authAdviceLoginTimeout to en.authAdviceLoginTimeout),
            "authAdviceClientConfig" to (zh.authAdviceClientConfig to en.authAdviceClientConfig),
            "authAdviceNotOwned" to (zh.authAdviceNotOwned to en.authAdviceNotOwned),
            "authAdviceBanned" to (zh.authAdviceBanned to en.authAdviceBanned),
            "authAdviceNoXbox" to (zh.authAdviceNoXbox to en.authAdviceNoXbox),
            "authAdviceRegion" to (zh.authAdviceRegion to en.authAdviceRegion),
            "authAdviceMinor" to (zh.authAdviceMinor to en.authAdviceMinor),
            "authAdviceTooFrequent" to (zh.authAdviceTooFrequent to en.authAdviceTooFrequent),
            "authAdviceUnknown" to (zh.authAdviceUnknown to en.authAdviceUnknown),
        )
        for ((name, both) in advices) {
            assertTrue(both.first.isNotBlank(), name + " 的中文是空的")
            assertTrue(both.second.isNotBlank(), name + " 的英文是空的")
            assertNotEquals(both.first, both.second, name + " 两语一样")
        }

        // 每条建议都只说一种动作，不能互相抄。
        assertEquals(advices.map { it.second.first }.toSet().size, advices.size)
    }

    @Test
    fun 加载器预检与RCON通道的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        // 四条拦下的预检文案：标题、原因、建议各说各的。
        val pairs = listOf(
            "preflightFabricTitle" to (zh.preflightFabricTitle to en.preflightFabricTitle),
            "preflightLegacyTitle" to (zh.preflightLegacyTitle to en.preflightLegacyTitle),
            "preflightQuiltTitle" to (zh.preflightQuiltTitle to en.preflightQuiltTitle),
            "preflightNeoForgeTitle" to (zh.preflightNeoForgeTitle to en.preflightNeoForgeTitle),
            "preflightLegacyAdvice" to (zh.preflightLegacyAdvice to en.preflightLegacyAdvice),
            "preflightQuiltAdvice" to (zh.preflightQuiltAdvice to en.preflightQuiltAdvice),
            "preflightNeoForgeAdvice" to (zh.preflightNeoForgeAdvice to en.preflightNeoForgeAdvice),
            "rconSettingsDisabled" to (zh.rconSettingsDisabled to en.rconSettingsDisabled),
            "rconSettingsNoPassword" to (zh.rconSettingsNoPassword to en.rconSettingsNoPassword),
            "rconWrongPassword" to (zh.rconWrongPassword to en.rconWrongPassword),
            "rconNotConnected" to (zh.rconNotConnected to en.rconNotConnected),
            "rconPeerClosed" to (zh.rconPeerClosed to en.rconPeerClosed),
            "rconPeerClosedHalf" to (zh.rconPeerClosedHalf to en.rconPeerClosedHalf),
            "rconPeerClosedPartial" to (zh.rconPeerClosedPartial to en.rconPeerClosedPartial),
            "rconReasonTimeout" to (zh.rconReasonTimeout to en.rconReasonTimeout),
            "rconReasonNetwork" to (zh.rconReasonNetwork to en.rconReasonNetwork),
        )
        for ((name, both) in pairs) {
            assertTrue(both.first.isNotBlank(), name + " 的中文是空的")
            assertTrue(both.second.isNotBlank(), name + " 的英文是空的")
            assertNotEquals(both.first, both.second, name + " 两语一样")
        }

        // 四条预检的原因里必须带上边界版本号，英文那边也不例外。
        assertTrue(zh.preflightFabricReason("1.14", "1.13.2").contains("1.14"))
        assertTrue(zh.preflightFabricReason("1.14", "1.13.2").contains("1.13.2"))
        assertTrue(en.preflightFabricReason("1.14", "1.13.2").contains("1.14"))
        assertTrue(en.preflightFabricReason("1.14", "1.13.2").contains("1.13.2"))
        assertTrue(zh.preflightLegacyReason("1.13.2", "1.14", "1.14.1").contains("1.13.2"))
        assertTrue(en.preflightLegacyReason("1.13.2", "1.14", "1.14.1").contains("1.13.2"))
        assertTrue(zh.preflightQuiltReason("1.14.4", "1.14.3").contains("1.14.4"))
        assertTrue(en.preflightQuiltReason("1.14.4", "1.14.3").contains("1.14.4"))
        assertTrue(zh.preflightNeoForgeReason("1.20.2", "1.20.1").contains("1.20.2"))
        assertTrue(en.preflightNeoForgeReason("1.20.2", "1.20.1").contains("1.20.2"))
        assertTrue(zh.preflightFabricAdvice("1.14").contains("1.14"))
        assertTrue(en.preflightFabricAdvice("1.14").contains("1.14"))

        // RCON 那些带参的：参数要真的进句子。
        assertTrue(zh.rconSettingsBadPort(70000).contains("70000"))
        assertTrue(en.rconSettingsBadPort(70000).contains("70000"))
        assertTrue(zh.rconConnectFailed("127.0.0.1", 25575, "连接超时").contains("25575"))
        assertTrue(zh.rconConnectFailed("127.0.0.1", 25575, "连接超时").contains("连接超时"))
        assertTrue(en.rconConnectFailed("127.0.0.1", 25575, "timed out").contains("127.0.0.1:25575"))
        assertTrue(zh.rconLoginBroken("对端重置").contains("对端重置"))
        assertTrue(en.rconLoginBroken("reset by peer").contains("reset by peer"))
        assertTrue(zh.rconNotAuthReply(7).contains("7"))
        assertTrue(en.rconNotAuthReply(7).contains("7"))
        assertTrue(zh.rconReplyTimeout(5000).contains("5000"))
        assertTrue(en.rconReplyTimeout(5000).contains("5000"))
        assertTrue(zh.rconCommandBroken("断线").contains("断线"))
        assertTrue(en.rconCommandBroken("broken pipe").contains("broken pipe"))
        assertTrue(zh.rconUnexpectedPacket(3).contains("3"))
        assertTrue(en.rconUnexpectedPacket(3).contains("3"))
        assertTrue(zh.rconPayloadTooLarge(70000, 65536).contains("70000"))
        assertTrue(zh.rconPayloadTooLarge(70000, 65536).contains("65536"))
        assertTrue(en.rconPayloadTooLarge(70000, 65536).contains("65536"))
        assertTrue(zh.rconBadLength(3).contains("3"))
        assertTrue(en.rconBadLength(3).contains("3"))

        // 「包读到一半」的两种说法不能写成同一句。
        assertNotEquals(zh.rconPeerClosedHalf, zh.rconPeerClosedPartial)
        assertNotEquals(en.rconPeerClosedHalf, en.rconPeerClosedPartial)
    }

    @Test
    fun 设置导入导出的句子按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = linkedMapOf(
            "settingsStageExport" to (zh.settingsStageExport to en.settingsStageExport),
            "settingsStageImport" to (zh.settingsStageImport to en.settingsStageImport),
            "settingsFailEmpty" to (zh.settingsFailEmpty to en.settingsFailEmpty),
            "settingsFailEmptyHint" to (zh.settingsFailEmptyHint to en.settingsFailEmptyHint),
            "settingsFailBadJsonHint" to (zh.settingsFailBadJsonHint to en.settingsFailBadJsonHint),
            "settingsFailNotObject" to (zh.settingsFailNotObject to en.settingsFailNotObject),
            "settingsFailNotObjectHint" to (zh.settingsFailNotObjectHint to en.settingsFailNotObjectHint),
            "settingsFailUnreadableHint" to (zh.settingsFailUnreadableHint to en.settingsFailUnreadableHint),
            "settingsFailNoDirHint" to (zh.settingsFailNoDirHint to en.settingsFailNoDirHint),
            "settingsFailWriteHint" to (zh.settingsFailWriteHint to en.settingsFailWriteHint),
            "settingsFailMissingHint" to (zh.settingsFailMissingHint to en.settingsFailMissingHint),
            "settingsFailReadHint" to (zh.settingsFailReadHint to en.settingsFailReadHint),
        )
        for ((name, both) in pairs) {
            assertTrue(both.first.isNotBlank(), name + " 的中文是空的")
            assertTrue(both.second.isNotBlank(), name + " 的英文是空的")
            assertNotEquals(both.first, both.second, name + " 两语一样")
        }

        // 阶段名不能跟界面别处的说法混起来。
        assertNotEquals(zh.settingsStageExport, zh.settingsStageImport)
        assertNotEquals(en.settingsStageExport, en.settingsStageImport)

        // 能带走的字段要给人看得懂的名字，两语都得认这两个键。
        assertEquals("默认内存", zh.settingsPortableName("defaultMemoryMb"))
        assertEquals("配色", zh.settingsPortableName("theme"))
        assertEquals("Default memory", en.settingsPortableName("defaultMemoryMb"))
        assertEquals("Colour scheme", en.settingsPortableName("theme"))
        // 不认识的字段原样退回，别造一个空名字。
        assertEquals("somethingNew", zh.settingsPortableName("somethingNew"))
        assertEquals("somethingNew", en.settingsPortableName("somethingNew"))

        // 不带走的理由同理。
        assertEquals("游戏目录是本机路径", zh.settingsExcludedReason("defaultGameRoot"))
        assertEquals("属于凭据", zh.settingsExcludedReason("curseForgeApiKey"))
        assertTrue(en.settingsExcludedReason("defaultGameRoot").contains("this machine"))
        assertEquals("it is a credential", en.settingsExcludedReason("curseForgeApiKey"))
        assertEquals("somethingNew", zh.settingsExcludedReason("somethingNew"))
        assertEquals("somethingNew", en.settingsExcludedReason("somethingNew"))

        // 带参的：参数要真的进句子。
        assertTrue(zh.settingsFailBadJson("第 3 行多一个逗号").contains("第 3 行多一个逗号"))
        assertTrue(en.settingsFailBadJson("unexpected comma on line 3").contains("unexpected comma on line 3"))
        assertTrue(zh.settingsFailUnreadable("defaultMemoryMb 应该是数字").contains("defaultMemoryMb"))
        assertTrue(en.settingsFailUnreadable("defaultMemoryMb should be a number").contains("defaultMemoryMb"))
        assertTrue(zh.settingsFailForeignFormat("other-tool").contains("other-tool"))
        assertTrue(en.settingsFailForeignFormat("other-tool").contains("other-tool"))
        assertTrue(zh.settingsFailForeignFormatHint("platypus-settings").contains("platypus-settings"))
        assertTrue(en.settingsFailForeignFormatHint("platypus-settings").contains("platypus-settings"))
        assertTrue(zh.settingsFailNoDir("/tmp/nowhere").contains("/tmp/nowhere"))
        assertTrue(en.settingsFailNoDir("/tmp/nowhere").contains("/tmp/nowhere"))
        assertTrue(zh.settingsFailWrite("/tmp/a.json", "只读").contains("/tmp/a.json"))
        assertTrue(zh.settingsFailWrite("/tmp/a.json", "只读").contains("只读"))
        assertTrue(en.settingsFailWrite("/tmp/a.json", "read-only").contains("/tmp/a.json"))
        assertTrue(en.settingsFailWrite("/tmp/a.json", "read-only").contains("read-only"))
        assertTrue(zh.settingsFailMissing("/tmp/a.json").contains("/tmp/a.json"))
        assertTrue(en.settingsFailMissing("/tmp/a.json").contains("/tmp/a.json"))
        assertTrue(zh.settingsFailRead("/tmp/a.json", "占着").contains("/tmp/a.json"))
        assertTrue(zh.settingsFailRead("/tmp/a.json", "占着").contains("占着"))
        assertTrue(en.settingsFailRead("/tmp/a.json", "in use").contains("/tmp/a.json"))
        assertTrue(en.settingsFailRead("/tmp/a.json", "in use").contains("in use"))
    }

    @Test
    fun `首次启动引导的话术按语种变`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs = listOf(
            "firstRunIdGap" to (zh.firstRunIdGap to en.firstRunIdGap),
            "firstRunTitleNotOwned" to (zh.firstRunTitleNotOwned to en.firstRunTitleNotOwned),
            "firstRunTitleNeedSignIn" to (zh.firstRunTitleNeedSignIn to en.firstRunTitleNeedSignIn),
            "firstRunBodyNotOwned" to (zh.firstRunBodyNotOwned to en.firstRunBodyNotOwned),
            "firstRunBodyShell" to (zh.firstRunBodyShell to en.firstRunBodyShell),
            "firstRunBodyPreview" to (zh.firstRunBodyPreview to en.firstRunBodyPreview),
            "firstRunPrimaryStart" to (zh.firstRunPrimaryStart to en.firstRunPrimaryStart),
            "firstRunPrimarySignIn" to (zh.firstRunPrimarySignIn to en.firstRunPrimarySignIn),
            "firstRunPrimaryOk" to (zh.firstRunPrimaryOk to en.firstRunPrimaryOk),
            "firstRunSecondaryLater" to (zh.firstRunSecondaryLater to en.firstRunSecondaryLater),
            "firstRunSecondarySkip" to (zh.firstRunSecondarySkip to en.firstRunSecondarySkip),
        )
        for ((name, both) in pairs) {
            assertTrue(both.first.isNotBlank(), name + " 的中文是空的")
            assertTrue(both.second.isNotBlank(), name + " 的英文是空的")
            assertNotEquals(both.first, both.second, name + " 两语一样")
        }

        // 标题里的产品名跟 Brand 走，不在这里另抄一份。
        assertEquals("欢迎使用" + Brand.NAME_ZH, zh.firstRunTitleWelcome(preview = false))
        assertEquals("欢迎使用" + Brand.PREVIEW_NAME_ZH, zh.firstRunTitleWelcome(preview = true))
        assertEquals("Welcome to " + Brand.NAME_EN, en.firstRunTitleWelcome(preview = false))
        assertEquals("Welcome to " + Brand.PREVIEW_NAME_EN, en.firstRunTitleWelcome(preview = true))

        // 缺应用 ID 时补的那句要原样接在正文后面。
        assertTrue(zh.firstRunBodyNeedSignIn(zh.firstRunIdGap).endsWith(zh.firstRunIdGap))
        assertTrue(en.firstRunBodyNeedSignIn(en.firstRunIdGap).endsWith(en.firstRunIdGap))
        assertEquals(zh.firstRunBodyFormalPreview(zh.firstRunIdGap), zh.firstRunBodyFormalPreview("") + zh.firstRunIdGap)
        assertEquals(en.firstRunBodyFormalPreview(en.firstRunIdGap), en.firstRunBodyFormalPreview("") + en.firstRunIdGap)
        assertFalse(zh.firstRunBodyFormalPreview("").contains(zh.firstRunIdGap))

        // 空壳包讲的是服务地址，正文里不能再冒出「持有记录」那种正版话术。
        assertTrue(zh.firstRunBodyShell.contains("服务地址"))
        assertFalse(zh.firstRunBodyShell.contains("持有记录"))
        assertTrue(en.firstRunBodyShell.contains("service address"))
        assertFalse(en.firstRunBodyShell.contains("ownership record"))
    }

    @Test
    fun `外置登录与账号装配的话术按语种变`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        // 三种会话标签：拼的是同一个人名，两语不能撞车。
        assertEquals("离线（阿强）", zh.accountOfflineLabel("阿强"))
        assertEquals("Offline (阿强)", en.accountOfflineLabel("阿强"))
        assertTrue(zh.accountYggdrasilLabel("阿强").endsWith("阿强"))
        assertTrue(en.accountYggdrasilLabel("阿强").endsWith("阿强"))
        assertTrue(zh.accountMicrosoftLabel("阿强").endsWith("阿强"))
        assertTrue(en.accountMicrosoftLabel("阿强").endsWith("阿强"))

        val pairs = listOf(
            "yggStageConfirmServer" to (zh.yggStageConfirmServer to en.yggStageConfirmServer),
            "yggStageLogin" to (zh.yggStageLogin to en.yggStageLogin),
            "yggStageLoginDone" to (zh.yggStageLoginDone to en.yggStageLoginDone),
            "yggStageMounted" to (zh.yggStageMounted to en.yggStageMounted),
            "yggErrNotYggdrasil" to (zh.yggErrNotYggdrasil to en.yggErrNotYggdrasil),
            "yggErrNoServer" to (zh.yggErrNoServer to en.yggErrNoServer),
            "yggErrNeedUsername" to (zh.yggErrNeedUsername to en.yggErrNeedUsername),
            "yggErrNeedPassword" to (zh.yggErrNeedPassword to en.yggErrNeedPassword),
            "yggEmptyTokenLogin" to (zh.yggEmptyTokenLogin to en.yggEmptyTokenLogin),
            "yggEmptyTokenRefresh" to (zh.yggEmptyTokenRefresh to en.yggEmptyTokenRefresh),
            "yggEmptyTokenDefault" to (zh.yggEmptyTokenDefault to en.yggEmptyTokenDefault),
            "yggErrNoRefreshToken" to (zh.yggErrNoRefreshToken to en.yggErrNoRefreshToken),
            "yggErrTokenExpired" to (zh.yggErrTokenExpired to en.yggErrTokenExpired),
            "yggCancelled" to (zh.yggCancelled to en.yggCancelled),
            "yggErrNoProfile" to (zh.yggErrNoProfile to en.yggErrNoProfile),
            "yggErrNeedAddress" to (zh.yggErrNeedAddress to en.yggErrNeedAddress),
            "yggErrNeedScheme" to (zh.yggErrNeedScheme to en.yggErrNeedScheme),
            "yggActionMetadata" to (zh.yggActionMetadata to en.yggActionMetadata),
            "yggActionRefresh" to (zh.yggActionRefresh to en.yggActionRefresh),
            "yggActionValidate" to (zh.yggActionValidate to en.yggActionValidate),
            "yggActionInvalidate" to (zh.yggActionInvalidate to en.yggActionInvalidate),
            "yggLoginNoService" to (zh.yggLoginNoService to en.yggLoginNoService),
            "yggLoginTooFast" to (zh.yggLoginTooFast to en.yggLoginTooFast),
        )
        for ((name, both) in pairs) {
            assertTrue(both.first.isNotBlank(), name + " 的中文是空的")
            assertTrue(both.second.isNotBlank(), name + " 的英文是空的")
            assertNotEquals(both.first, both.second, name + " 两语一样")
        }

        // 服务端自己那句说明是可选的：没有就什么都不加，有就包在括号里。
        assertEquals("", zh.yggServerDetail(""))
        assertEquals("", en.yggServerDetail(""))
        assertTrue(zh.yggServerDetail("密码错").contains("密码错"))
        assertTrue(en.yggServerDetail("bad password").contains("bad password"))

        // 带参的几句：参数必须原样进句。
        assertTrue(zh.yggStageLoginTo("小服").contains("小服"))
        assertTrue(en.yggStageLoginTo("small server").contains("small server"))
        assertTrue(zh.yggErrNoArgs("/srv/auth").contains("/srv/auth"))
        assertTrue(en.yggErrNoArgs("/srv/auth").contains("/srv/auth"))
        assertTrue(zh.yggErrNetwork("超时").contains("超时"))
        assertTrue(en.yggErrNetwork("timed out").contains("timed out"))
        assertTrue(zh.yggErrNotJson("{oops").contains("{oops"))
        assertTrue(en.yggErrNotJson("{oops").contains("{oops"))
        assertTrue(zh.yggErrNoHost("???").contains("???"))
        assertTrue(en.yggErrNoHost("???").contains("???"))
        assertTrue(zh.yggLoginServerError(503).contains("503"))
        assertTrue(en.yggLoginServerError(503).contains("503"))

        // 「动作 + 失败」那几句要把动作名和状态码都带上。
        for (text in listOf(
            zh.yggStatusAuth(zh.yggActionRefresh, 401, ""),
            en.yggStatusAuth(en.yggActionRefresh, 401, ""),
        )) {
            assertTrue(text.contains("401"), "缺状态码：" + text)
        }
        assertTrue(zh.yggStatusAuth(zh.yggActionRefresh, 401, "").startsWith(zh.yggActionRefresh))
        assertTrue(en.yggStatusAuth(en.yggActionRefresh, 401, "").contains(en.yggActionRefresh))
        assertTrue(zh.yggStatusNoService(zh.yggActionValidate).contains(zh.yggActionValidate))
        assertTrue(en.yggStatusNoService(en.yggActionValidate).contains(en.yggActionValidate))
        assertTrue(zh.yggStatusTooFast(zh.yggActionInvalidate).contains(zh.yggActionInvalidate))
        assertTrue(en.yggStatusTooFast(en.yggActionInvalidate).contains(en.yggActionInvalidate))
        assertTrue(zh.yggStatusServerError(zh.yggActionMetadata, 500).contains("500"))
        assertTrue(en.yggStatusServerError(en.yggActionMetadata, 500).contains("500"))
        assertTrue(zh.yggStatusOther(zh.yggActionMetadata, 418, "").contains("418"))
        assertTrue(en.yggStatusOther(en.yggActionMetadata, 418, "").contains("418"))

        // 登录失败四种状态码各有各的说法，不能退化成同一句。
        val loginFailures = listOf(
            zh.yggLoginRejected(""), zh.yggLoginAuth(""), zh.yggLoginNoService,
            zh.yggLoginTooFast, zh.yggLoginServerError(500), zh.yggLoginOther(418, ""),
        )
        assertEquals(loginFailures.size, loginFailures.toSet().size)
    }

    @Test
    fun 整合包解析与导入的话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        // 第六十七批新增的 50 条键：两种语言都得有话说，且不能是同一句。
        val pairs: List<Pair<String, Pair<String, String>>> = listOf(
            "modpackUnnamed" to (zh.modpackUnnamed to en.modpackUnnamed),
            "modpackParseFailed" to (zh.modpackParseFailed to en.modpackParseFailed),
            "modpackNoMinecraftDep" to (zh.modpackNoMinecraftDep to en.modpackNoMinecraftDep),
            "modpackBadPackmeta" to (zh.modpackBadPackmeta to en.modpackBadPackmeta),
            "modpackBadManifest" to (zh.modpackBadManifest to en.modpackBadManifest),
            "modpackNoMetaFile" to (zh.modpackNoMetaFile to en.modpackNoMetaFile),
            "modpackNoGameVersion" to (zh.modpackNoGameVersion to en.modpackNoGameVersion),
            "modpackManifestOnly" to (zh.modpackManifestOnly to en.modpackManifestOnly),
            "modpackCurseManifest" to (zh.modpackCurseManifest to en.modpackCurseManifest),
            "modpackZipOpenFailedHint" to (zh.modpackZipOpenFailedHint to en.modpackZipOpenFailedHint),
            "modpackUnknownError" to (zh.modpackUnknownError to en.modpackUnknownError),
            "modpackCanceledInstallingGame" to (zh.modpackCanceledInstallingGame to en.modpackCanceledInstallingGame),
            "modpackInstanceDirFailedHint" to (zh.modpackInstanceDirFailedHint to en.modpackInstanceDirFailedHint),
            "modpackDownloadInterruptedHint" to (zh.modpackDownloadInterruptedHint to en.modpackDownloadInterruptedHint),
            "modpackWritingSettings" to (zh.modpackWritingSettings to en.modpackWritingSettings),
            "modpackReadyToLaunch" to (zh.modpackReadyToLaunch to en.modpackReadyToLaunch),
            "modpackModsEmpty" to (zh.modpackModsEmpty to en.modpackModsEmpty),
            "modpackBadJson" to (zh.modpackBadJson("a.json", "oops") to en.modpackBadJson("a.json", "oops")),
            "modpackNotMinecraft" to (zh.modpackNotMinecraft("terraria") to en.modpackNotMinecraft("terraria")),
            "modpackUnknownFormatVersion" to (
                zh.modpackUnknownFormatVersion(2, 1) to en.modpackUnknownFormatVersion(2, 1)
                ),
            "modpackUnknownLoader" to (zh.modpackUnknownLoader("k") to en.modpackUnknownLoader("k")),
            "modpackSkipEscapedPath" to (zh.modpackSkipEscapedPath("../p") to en.modpackSkipEscapedPath("../p")),
            "modpackSkipNoUrl" to (zh.modpackSkipNoUrl("mods/a.jar") to en.modpackSkipNoUrl("mods/a.jar")),
            "modpackSkippedClientFiles" to (zh.modpackSkippedClientFiles(3) to en.modpackSkippedClientFiles(3)),
            "modpackMissingSha1" to (zh.modpackMissingSha1(3) to en.modpackMissingSha1(3)),
            "modpackDroppedEscapedFiles" to (zh.modpackDroppedEscapedFiles(3) to en.modpackDroppedEscapedFiles(3)),
            "modpackOptifineIgnored" to (zh.modpackOptifineIgnored("1.2") to en.modpackOptifineIgnored("1.2")),
            "modpackUnknownAddon" to (zh.modpackUnknownAddon("x") to en.modpackUnknownAddon("x")),
            "modpackArchiveMissing" to (zh.modpackArchiveMissing("/a.zip") to en.modpackArchiveMissing("/a.zip")),
            "modpackArchiveEmpty" to (zh.modpackArchiveEmpty("a.zip") to en.modpackArchiveEmpty("a.zip")),
            "modpackZipNoEntries" to (zh.modpackZipNoEntries("a.zip") to en.modpackZipNoEntries("a.zip")),
            "modpackMetaFileMissing" to (
                zh.modpackMetaFileMissing("modrinth.index.json") to en.modpackMetaFileMissing("modrinth.index.json")
                ),
            "modpackUnknownFormat" to (
                zh.modpackUnknownFormat("i", "m") to en.modpackUnknownFormat("i", "m")
                ),
            "modpackZipOpenFailed" to (zh.modpackZipOpenFailed("r") to en.modpackZipOpenFailed("r")),
            "modpackReadingArchive" to (zh.modpackReadingArchive("a.zip") to en.modpackReadingArchive("a.zip")),
            "modpackPreparingInstall" to (zh.modpackPreparingInstall("s") to en.modpackPreparingInstall("s")),
            "modpackInstanceDirFailed" to (zh.modpackInstanceDirFailed("/i") to en.modpackInstanceDirFailed("/i")),
            "modpackFileCount" to (zh.modpackFileCount(5) to en.modpackFileCount(5)),
            "modpackDownloadedProgress" to (zh.modpackDownloadedProgress(1, 2) to en.modpackDownloadedProgress(1, 2)),
            "modpackDownloadInterrupted" to (
                zh.modpackDownloadInterrupted("r") to en.modpackDownloadInterrupted("r")
                ),
            "modpackDownloadFailed" to (zh.modpackDownloadFailed(2, "d") to en.modpackDownloadFailed(2, "d")),
            "modpackExtracting" to (
                zh.modpackExtracting(listOf("overrides", "client-overrides")) to
                    en.modpackExtracting(listOf("overrides", "client-overrides"))
                ),
            "modpackWriteArgsFailed" to (zh.modpackWriteArgsFailed("r") to en.modpackWriteArgsFailed("r")),
            "modpackVerifying" to (zh.modpackVerifying(4) to en.modpackVerifying(4)),
            "modpackVerifiedProgress" to (zh.modpackVerifiedProgress(1, 2) to en.modpackVerifiedProgress(1, 2)),
            "modpackWriteFileFailed" to (zh.modpackWriteFileFailed("/a") to en.modpackWriteFileFailed("/a")),
            "modpackExtractFileFailed" to (zh.modpackExtractFileFailed("/a", "r") to en.modpackExtractFileFailed("/a", "r")),
            "modpackOverridesSkippedUserData" to (
                zh.modpackOverridesSkippedUserData(2) to en.modpackOverridesSkippedUserData(2)
                ),
            "modpackOverridesSkippedEscape" to (
                zh.modpackOverridesSkippedEscape(2) to en.modpackOverridesSkippedEscape(2)
                ),
            "modpackOverridesEmpty" to (
                zh.modpackOverridesEmpty(listOf("overrides")) to en.modpackOverridesEmpty(listOf("overrides"))
                ),
        )
        assertEquals(50, pairs.size)
        for ((name, pair) in pairs) {
            assertTrue(pair.first.isNotBlank(), "zh 的 " + name + " 是空的")
            assertTrue(pair.second.isNotBlank(), "en 的 " + name + " 是空的")
            assertNotEquals(pair.first, pair.second, name + " 两种语言一模一样")
        }

        // 并列与路径拼接跟着语种：解压用箭头，overrides 目录用斜杠，两种语言一样。
        assertTrue(zh.modpackExtracting(listOf("a", "b")).contains("a → b"))
        assertTrue(en.modpackExtracting(listOf("a", "b")).contains("a → b"))
        assertTrue(zh.modpackOverridesEmpty(listOf("overrides", "client-overrides")).contains("overrides/client-overrides/"))
        assertTrue(en.modpackOverridesEmpty(listOf("overrides", "client-overrides")).contains("overrides/client-overrides/"))

        // 入参要进句子，不许吞掉。
        assertTrue(zh.modpackArchiveMissing("/tmp/a.zip").contains("/tmp/a.zip"))
        assertTrue(en.modpackArchiveMissing("/tmp/a.zip").contains("/tmp/a.zip"))
        assertTrue(zh.modpackBadJson("modrinth.index.json", "oops").contains("modrinth.index.json"))
        assertTrue(en.modpackBadJson("modrinth.index.json", "oops").contains("oops"))

        // 解析器本身按传入的语种出句子，不靠调用方事后翻译。
        val zhFail = ModpackMeta.parseMrpack("not json")
        assertTrue((zhFail as ModpackParse.Failure).reason.contains("不是合法 JSON"))
        val enFail = ModpackMeta.parseMrpack("not json", strings = UiStringsEnUs)
        assertTrue((enFail as ModpackParse.Failure).reason.contains("is not valid JSON"))

        val minimal = """{"formatVersion":1,"dependencies":{"minecraft":"1.20.1"},"files":[]}"""
        assertEquals("未命名整合包", (ModpackMeta.parseMrpack(minimal) as ModpackParse.Ok).value.name)
        assertEquals(
            "Unnamed modpack",
            (ModpackMeta.parseMrpack(minimal, strings = UiStringsEnUs) as ModpackParse.Ok).value.name,
        )
        // 有文件名就用文件名，两种语言都一样。
        assertEquals("cobblemon.mrpack", (ModpackMeta.parseMrpack(minimal, "cobblemon.mrpack") as ModpackParse.Ok).value.name)
        assertEquals(
            "cobblemon.mrpack",
            (ModpackMeta.parseMrpack(minimal, "cobblemon.mrpack", UiStringsEnUs) as ModpackParse.Ok).value.name,
        )

        // 警告也走语种。
        val withLoader = """{"formatVersion":1,"dependencies":{"minecraft":"1.20.1","foo-loader":"1"},"files":[]}"""
        val zhWarn = (ModpackMeta.parseMrpack(withLoader) as ModpackParse.Ok).value.warnings.joinToString(" | ")
        assertTrue(zhWarn.contains("foo-loader"))
        val enWarn = (ModpackMeta.parseMrpack(withLoader, strings = UiStringsEnUs) as ModpackParse.Ok)
            .value.warnings.joinToString(" | ")
        assertTrue(enWarn.contains("foo-loader"))
        assertNotEquals(zhWarn, enWarn)
    }
    @Test
    fun Forge与NeoForge安装链的话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs: List<Pair<String, Pair<String, String>>> = listOf(
            "installerLookupVersions" to (zh.installerLookupVersions("Forge", "1.20.1") to en.installerLookupVersions("Forge", "1.20.1")),
            "installerAlreadyInstalled" to (zh.installerAlreadyInstalled("1.20.1-forge-47.2.0") to en.installerAlreadyInstalled("1.20.1-forge-47.2.0")),
            "installerReuse" to (zh.installerReuse("forge-47.2.0-installer.jar") to en.installerReuse("forge-47.2.0-installer.jar")),
            "installerDownload" to (zh.installerDownload("forge-47.2.0-installer.jar") to en.installerDownload("forge-47.2.0-installer.jar")),
            "installerDownloadProgress" to (zh.installerDownloadProgress(1, 3) to en.installerDownloadProgress(1, 3)),
            "installerDownloadFailed" to (zh.installerDownloadFailed("Forge", "连接超时") to en.installerDownloadFailed("Forge", "connection timed out")),
            "installerNotJar" to (zh.installerNotJar("Forge", "a.jar") to en.installerNotJar("Forge", "a.jar")),
            "installerWriteProfiles" to (zh.installerWriteProfiles to en.installerWriteProfiles),
            "installerRunning" to (zh.installerRunning("Forge", "3", "a.log") to en.installerRunning("Forge", "3", "a.log")),
            "installerVerifying" to (zh.installerVerifying to en.installerVerifying),
            "installerExitCode" to (zh.installerExitCode("Forge", 1, "a.log") to en.installerExitCode("Forge", 1, "a.log")),
            "installerNoVersionJson" to (zh.installerNoVersionJson("v1", "a.log") to en.installerNoVersionJson("v1", "a.log")),
            "installerWrongProfile" to (zh.installerWrongProfile("Forge", null, "cpw.mods.bootstraplauncher.BootstrapLauncher", "a.log") to en.installerWrongProfile("Forge", null, "cpw.mods.bootstraplauncher.BootstrapLauncher", "a.log")),
            "installerUnknownError" to (zh.installerUnknownError to en.installerUnknownError),
            "clientJarExists" to (zh.clientJarExists(12L) to en.clientJarExists(12L)),
            "clientJarMissingVanilla" to (zh.clientJarMissingVanilla("Forge", "1.20.1", "x/1.20.1.jar") to en.clientJarMissingVanilla("Forge", "1.20.1", "x/1.20.1.jar")),
            "clientJarCopy" to (zh.clientJarCopy("1.20.1.jar", "1.20.1-forge.jar") to en.clientJarCopy("1.20.1.jar", "1.20.1-forge.jar")),
            "clientJarCopyCanceled" to (zh.clientJarCopyCanceled to en.clientJarCopyCanceled),
            "forgeNoVersions" to (zh.forgeNoVersions("1.20.1") to en.forgeNoVersions("1.20.1")),
            "neoforgeNoRelease" to (zh.neoforgeNoRelease("1.20.1") to en.neoforgeNoRelease("1.20.1")),
            "neoforgeCannotPick" to (zh.neoforgeCannotPick("1.20.1") to en.neoforgeCannotPick("1.20.1")),
            "neoforgeNoInstallerProfile" to (zh.neoforgeNoInstallerProfile to en.neoforgeNoInstallerProfile),
            "neoforgeTargetMismatch" to (zh.neoforgeTargetMismatch("20.4.1", "1.20.4", "1.20.1") to en.neoforgeTargetMismatch("20.4.1", "1.20.4", "1.20.1")),
            "neoforgeTargetConfirmed" to (zh.neoforgeTargetConfirmed("20.4.1", "1.20.4") to en.neoforgeTargetConfirmed("20.4.1", "1.20.4")),
            "neoforgeNoLibraryList" to (zh.neoforgeNoLibraryList to en.neoforgeNoLibraryList),
            "neoforgeLibrariesPresent" to (zh.neoforgeLibrariesPresent(12) to en.neoforgeLibrariesPresent(12)),
            "neoforgePreparingLibraries" to (zh.neoforgePreparingLibraries(8, 0) to en.neoforgePreparingLibraries(8, 0)),
            "neoforgePreparingLibrariesProgress" to (zh.neoforgePreparingLibrariesProgress(2, 8) to en.neoforgePreparingLibrariesProgress(2, 8)),
            "neoforgeLibrariesFailed" to (zh.neoforgeLibrariesFailed(2, "detail") to en.neoforgeLibrariesFailed(2, "detail")),
        )

        for ((name, pair) in pairs) {
            assertTrue(pair.first.isNotBlank(), name + " 中文不能为空")
            assertTrue(pair.second.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(pair.first, pair.second, name + " 两语应当不同")
        }
        assertEquals(29, pairs.size)

        // 加载器名当参数，两语都原样进句。
        assertTrue(zh.installerLookupVersions("NeoForge", "1.20.1").contains("NeoForge"))
        assertTrue(en.installerLookupVersions("NeoForge", "1.20.1").contains("NeoForge"))
        assertTrue(zh.installerRunning("NeoForge", "2-5", "neoforge.log").contains("2-5"))
        assertTrue(en.installerRunning("NeoForge", "2-5", "neoforge.log").contains("neoforge.log"))

        // skipped 为 0 时不带括号注脚，为 2 时两语都带上数字。
        assertFalse(zh.neoforgePreparingLibraries(8, 0).contains("0 个"))
        assertFalse(en.neoforgePreparingLibraries(8, 0).contains("0 already"))
        assertTrue(zh.neoforgePreparingLibraries(8, 2).contains("2"))
        assertTrue(en.neoforgePreparingLibraries(8, 2).contains("2"))

        // inheritsFrom 可空，空值也要能成句。
        assertTrue(zh.installerWrongProfile("Forge", null, "Main", "a.log").contains("inheritsFrom="))
        assertTrue(en.installerWrongProfile("Forge", null, "Main", "a.log").contains("inheritsFrom="))
    }

    @Test
    fun 下载失败的说法按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs: List<Pair<String, Pair<String, String>>> = listOf(
            "downloadKindContent" to (zh.downloadKindContent to en.downloadKindContent),
            "downloadKindNetwork" to (zh.downloadKindNetwork to en.downloadKindNetwork),
            "downloadKindServer" to (zh.downloadKindServer to en.downloadKindServer),
            "downloadKindDisk" to (zh.downloadKindDisk to en.downloadKindDisk),
            "downloadKindMixed" to (zh.downloadKindMixed to en.downloadKindMixed),
            "downloadHintContent" to (zh.downloadHintContent to en.downloadHintContent),
            "downloadHintNetwork" to (zh.downloadHintNetwork to en.downloadHintNetwork),
            "downloadHintServer" to (zh.downloadHintServer to en.downloadHintServer),
            "downloadHintDisk" to (zh.downloadHintDisk to en.downloadHintDisk),
            "downloadHintMixed" to (zh.downloadHintMixed to en.downloadHintMixed),
            "downloadHeadline" to (zh.downloadHeadline(3, "kind") to en.downloadHeadline(3, "kind")),
            "downloadLine" to (zh.downloadLine("a.jar", "reason") to en.downloadLine("a.jar", "reason")),
            "downloadMore" to (zh.downloadMore(2) to en.downloadMore(2)),
            "modpackRepairStillMissing" to (zh.modpackRepairStillMissing(2, "detail") to en.modpackRepairStillMissing(2, "detail")),
            "modpackRepairMismatch" to (zh.modpackRepairMismatch("summary") to en.modpackRepairMismatch("summary")),
        )

        for ((name, pair) in pairs) {
            assertTrue(pair.first.isNotBlank(), name + " 中文不能为空")
            assertTrue(pair.second.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(pair.first, pair.second, name + " 两语应当不同")
        }
        assertEquals(15, pairs.size)

        // 文件数与性质都原样进句。
        assertTrue(zh.downloadHeadline(7, zh.downloadKindNetwork).contains("7"))
        assertTrue(en.downloadHeadline(7, en.downloadKindNetwork).contains("7"))
        assertTrue(zh.downloadHeadline(7, "XYZ").contains("XYZ"))
        assertTrue(zh.downloadLine("a.jar", "reason").contains("a.jar"))
        assertTrue(zh.downloadLine("a.jar", "reason").contains("reason"))
        assertTrue(en.downloadLine("a.jar", "reason").contains(": "))
        assertTrue(zh.downloadMore(4).contains("4"))
        assertTrue(en.downloadMore(4).contains("4"))

        // 英文按单复数分支，中文不分。
        assertTrue(en.downloadHeadline(1, "k").startsWith("1 file"))
        assertTrue(en.downloadHeadline(2, "k").startsWith("2 files"))
        assertTrue(en.downloadMore(1).startsWith("1 more"))
        assertTrue(en.downloadMore(2).startsWith("2 more"))
        assertTrue(en.modpackRepairStillMissing(1, "d").startsWith("1 file"))
        assertTrue(en.modpackRepairStillMissing(2, "d").startsWith("2 files"))

        // 真跑一遍下载失败汇总，中文默认参不变、英文能换。
        val item = DownloadItem(url = "https://example.invalid/a.jar", target = "/tmp/a.jar")
        val failures = listOf(
            DownloadFailure(item, "连接断了", DownloadFailureKind.NETWORK),
        )
        val zhText = DownloadFailureText.describe(failures)
        val enText = DownloadFailureText.describe(failures, strings = en)
        assertTrue(zhText.contains("还有 1 个文件没下下来"), zhText)
        assertTrue(zhText.contains("a.jar"), zhText)
        assertNotEquals(zhText, enText)
        assertTrue(enText.contains("1 file could not be downloaded"), enText)
        assertTrue(DownloadFailureText.hintFor(failures) != DownloadFailureText.hintFor(failures, en))
        assertTrue(DownloadFailureText.headline(emptyList()).isEmpty())
        assertTrue(DownloadFailureText.more(failures, DownloadFailureText.MAX_LISTED).isEmpty())
    }
    @Test
    fun 服务端运行期日志与端口提示按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs: List<Pair<String, Pair<String, String>>> = listOf(
            "serverNoticeNoHost" to (zh.serverNoticeNoHost to en.serverNoticeNoHost),
            "serverNoticeNoScript" to (zh.serverNoticeNoScript to en.serverNoticeNoScript),
            "serverNoticeStartCanceled" to (zh.serverNoticeStartCanceled to en.serverNoticeStartCanceled),
            "serverLogScheduledRestartGaveUp" to (zh.serverLogScheduledRestartGaveUp to en.serverLogScheduledRestartGaveUp),
            "serverCommandEmpty" to (zh.serverCommandEmpty to en.serverCommandEmpty),
            "serverLogStdinClosed" to (zh.serverLogStdinClosed to en.serverLogStdinClosed),
            "serverCommandStdinClosed" to (zh.serverCommandStdinClosed to en.serverCommandStdinClosed),
            "serverLogStopRequested" to (zh.serverLogStopRequested to en.serverLogStopRequested),
            "serverLogForceKilled" to (zh.serverLogForceKilled to en.serverLogForceKilled),
            "portOwnerUnknown" to (zh.portOwnerUnknown to en.portOwnerUnknown),
            "serverNoticeNoDir" to (zh.serverNoticeNoDir("/srv/a") to en.serverNoticeNoDir("/srv/a")),
            "serverNoticeEula" to (zh.serverNoticeEula("https://eula.invalid", "eula.txt") to en.serverNoticeEula("https://eula.invalid", "eula.txt")),
            "serverLogStart" to (zh.serverLogStart("start.bat") to en.serverLogStart("start.bat")),
            "serverNoticeStartFailed" to (zh.serverNoticeStartFailed("port busy") to en.serverNoticeStartFailed("port busy")),
            "serverLogScheduledRestart" to (zh.serverLogScheduledRestart("08:00") to en.serverLogScheduledRestart("08:00")),
            "serverLogScheduledRun" to (zh.serverLogScheduledRun("08:00", "say hi") to en.serverLogScheduledRun("08:00", "say hi")),
            "serverLogScheduledSendFailed" to (zh.serverLogScheduledSendFailed("stdin closed") to en.serverLogScheduledSendFailed("stdin closed")),
            "serverLogRconAttached" to (zh.serverLogRconAttached(25575) to en.serverLogRconAttached(25575)),
            "serverLogRconUnreachable" to (zh.serverLogRconUnreachable(25575) to en.serverLogRconUnreachable(25575)),
            "serverLogExit" to (zh.serverLogExit(3) to en.serverLogExit(3)),
            "serverLogCrashGaveUp" to (zh.serverLogCrashGaveUp(4) to en.serverLogCrashGaveUp(4)),
            "serverLogCrashRetry" to (zh.serverLogCrashRetry(2, 30) to en.serverLogCrashRetry(2, 30)),
            "serverLogLocalCommand" to (zh.serverLogLocalCommand("stop") to en.serverLogLocalCommand("stop")),
            "serverLogRconSendFailed" to (zh.serverLogRconSendFailed("timeout") to en.serverLogRconSendFailed("timeout")),
            "portOccupiedBy" to (zh.portOccupiedBy(listOf("java.exe (pid 1)", "javaw.exe (pid 2)")) to en.portOccupiedBy(listOf("java.exe (pid 1)", "javaw.exe (pid 2)"))),
            "portOwner" to (zh.portOwner("java.exe", 4321) to en.portOwner("java.exe", 4321)),
            "portOccupied" to (zh.portOccupied(25565, "", "/srv/server.properties") to en.portOccupied(25565, "", "/srv/server.properties")),
            "portBindFailure" to (zh.portBindFailure(25565, "/srv/server.properties") to en.portBindFailure(25565, "/srv/server.properties")),
        )
        assertEquals(28, pairs.size)
        pairs.forEach { (name, pair) ->
            assertTrue(pair.first.isNotBlank(), name + " 的中文是空的")
            assertTrue(pair.second.isNotBlank(), name + " 的英文是空的")
            assertNotEquals(pair.first, pair.second, name + " 中英一样")
        }

        // 方括号前缀是日志分类标记，两种语言各自成词，不是同一个符号。
        assertTrue(zh.serverLogStart("start.bat").startsWith("[启动]"), zh.serverLogStart("start.bat"))
        assertTrue(en.serverLogStart("start.bat").startsWith("[start]"), en.serverLogStart("start.bat"))
        assertTrue(zh.serverLogExit(0).startsWith("[退出]"), zh.serverLogExit(0))
        assertTrue(en.serverLogExit(0).startsWith("[exit]"), en.serverLogExit(0))
        assertTrue(zh.serverLogRconReply("x").startsWith("[RCON]"), zh.serverLogRconReply("x"))
        assertTrue(en.serverLogRconReply("x").startsWith("[RCON]"), en.serverLogRconReply("x"))
        assertTrue(zh.serverLogRconReply("raw").contains("raw"), zh.serverLogRconReply("raw"))
        assertTrue(en.serverLogRconReply("raw").contains("raw"), en.serverLogRconReply("raw"))

        // 分隔符由实现拼：中文「、」，英文 ", "。
        val people = listOf("A", "B")
        assertTrue(zh.portOccupiedBy(people).contains("A、B"), zh.portOccupiedBy(people))
        assertTrue(en.portOccupiedBy(people).contains("A, B"), en.portOccupiedBy(people))
        assertTrue(zh.portOwner("java.exe", 12).contains("（pid 12）"), zh.portOwner("java.exe", 12))
        assertTrue(en.portOwner("java.exe", 12).contains(" (pid 12)"), en.portOwner("java.exe", 12))

        // 参数必须进句，否则界面上只剩半句。
        listOf(
            zh.serverNoticeNoDir("/srv/a"),
            zh.serverLogRconAttached(25575),
            zh.serverLogRconUnreachable(25575),
            zh.serverLogExit(7),
            zh.serverLogCrashGaveUp(5),
            zh.serverLogCrashRetry(5, 30),
            zh.serverLogScheduledRun("08:00", "say hi"),
            zh.serverLogRconSendFailed("timeout"),
            zh.portOccupied(25565, "", "/srv/server.properties"),
            zh.portBindFailure(25565, "/srv/server.properties"),
        ).forEach { assertTrue(it.isNotBlank()) }
        assertTrue(zh.serverLogExit(7).contains("7"), zh.serverLogExit(7))
        assertTrue(en.serverLogExit(7).contains("7"), en.serverLogExit(7))
        assertTrue(zh.serverLogCrashRetry(5, 30).contains("30"), zh.serverLogCrashRetry(5, 30))
        assertTrue(zh.serverLogScheduledRun("08:00", "say hi").contains("say hi"), zh.serverLogScheduledRun("08:00", "say hi"))
        assertTrue(zh.serverLogRconAttached(25575).contains("25575"), zh.serverLogRconAttached(25575))
        assertTrue(zh.portOccupied(25565, "", "/srv/server.properties").contains("/srv/server.properties"), "路径没进句")
        assertTrue(zh.portBindFailure(25565, "/srv/server.properties").contains("25565"), "端口没进句")
    }
    @Test
    fun 诊断包的话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs

        val pairs: List<Pair<String, Pair<String, String>>> = listOf(
            "diagBundleTitle" to (zh.diagBundleTitle to en.diagBundleTitle),
            "diagBundleGeneratedAt" to (zh.diagBundleGeneratedAt("t") to en.diagBundleGeneratedAt("t")),
            "diagBundleVersion" to (zh.diagBundleVersion("v") to en.diagBundleVersion("v")),
            "diagBundleContents" to (zh.diagBundleContents to en.diagBundleContents),
            "diagBundleEntryDiagnosis" to (zh.diagBundleEntryDiagnosis to en.diagBundleEntryDiagnosis),
            "diagBundleEntrySystem" to (zh.diagBundleEntrySystem to en.diagBundleEntrySystem),
            "diagBundleEntrySettings" to (zh.diagBundleEntrySettings to en.diagBundleEntrySettings),
            "diagBundleEntryInstances" to (zh.diagBundleEntryInstances to en.diagBundleEntryInstances),
            "diagBundleEntryLogs" to (zh.diagBundleEntryLogs to en.diagBundleEntryLogs),
            "diagBundleEntryCrashes" to (zh.diagBundleEntryCrashes to en.diagBundleEntryCrashes),
            "diagBundleEntryInstance" to (zh.diagBundleEntryInstance to en.diagBundleEntryInstance),
            "diagBundleDeleted" to (zh.diagBundleDeleted to en.diagBundleDeleted),
            "diagBundleScanFirst" to (zh.diagBundleScanFirst to en.diagBundleScanFirst),
            "diagSysLauncher" to (zh.diagSysLauncher("v") to en.diagSysLauncher("v")),
            "diagSysSystem" to (zh.diagSysSystem("v") to en.diagSysSystem("v")),
            "diagSysOsVersion" to (zh.diagSysOsVersion("v") to en.diagSysOsVersion("v")),
            "diagSysBundledJava" to (zh.diagSysBundledJava("v") to en.diagSysBundledJava("v")),
            "diagSysCores" to (zh.diagSysCores(8) to en.diagSysCores(8)),
            "diagSysMemory" to (zh.diagSysMemory(1024L) to en.diagSysMemory(1024L)),
            "diagSysGameRoot" to (zh.diagSysGameRoot("p") to en.diagSysGameRoot("p")),
            "diagSysInstance" to (zh.diagSysInstance("p") to en.diagSysInstance("p")),
            "diagSysNoInstance" to (zh.diagSysNoInstance to en.diagSysNoInstance),
            "diagSysJavaFound" to (zh.diagSysJavaFound to en.diagSysJavaFound),
            "diagSysJavaNone" to (zh.diagSysJavaNone to en.diagSysJavaNone),
            "diagSysJavaManaged" to (zh.diagSysJavaManaged to en.diagSysJavaManaged),
            "diagSysJavaRow" to (
                zh.diagSysJavaRow(21, "C:/jdk", "Temurin", true) to
                    en.diagSysJavaRow(21, "C:/jdk", "Temurin", true)
                ),
            "diagSysPreview" to (zh.diagSysPreview to en.diagSysPreview),
            "diagTailOmitted" to (zh.diagTailOmitted(12L) to en.diagTailOmitted(12L)),
            "diagBundleWriteFailed" to (zh.diagBundleWriteFailed("p") to en.diagBundleWriteFailed("p")),
        )

        for ((name, pair) in pairs) {
            assertTrue(pair.first.isNotBlank(), name + " 中文不能为空")
            assertTrue(pair.second.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(pair.first, pair.second, name + " 两语应当不同")
        }
        assertEquals(29, pairs.size)

        // 数值与路径原样进句。
        assertTrue(zh.diagSysCores(8).contains("8"))
        assertTrue(en.diagSysMemory(1024L).contains("1024"))
        assertTrue(zh.diagTailOmitted(12L).contains("12"))
        assertTrue(zh.diagBundleWriteFailed("C:/x.txt").contains("C:/x.txt"))
        assertTrue(zh.diagBundleGeneratedAt("2026-12-12 10:00:00").contains("2026-12-12 10:00:00"))

        // 一行 Java 明细：厂商可有可无、托管标记可有可无，四份各不相同。
        val full = zh.diagSysJavaRow(21, "C:/jdk", "Temurin", true)
        assertTrue(full.contains("21") && full.contains("C:/jdk") && full.contains("Temurin"), full)
        assertTrue(full.contains(zh.diagSysJavaManaged), full)
        assertFalse(zh.diagSysJavaRow(21, "C:/jdk", null, false).contains(zh.diagSysJavaManaged))
        assertNotEquals(full, en.diagSysJavaRow(21, "C:/jdk", "Temurin", true))

        // 孵化版标记跟在版本号后面，两语都带前导分隔。
        assertTrue(zh.diagSysLauncher("1.0" + zh.diagSysPreview).contains("1.0"))
        assertTrue(en.diagSysPreview.startsWith(" "))
    }


    @Test
    fun 陶瓦安装的话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            "terracottaInstallFailed" to (zh.terracottaInstallFailed to en.terracottaInstallFailed),
            "terracottaCheckingLatest" to (zh.terracottaCheckingLatest to en.terracottaCheckingLatest),
            "terracottaUpToDate" to (zh.terracottaUpToDate("0.5.2") to en.terracottaUpToDate("0.5.2")),
            "terracottaUpdating" to (
                zh.terracottaUpdating("0.5.1", "0.5.2") to en.terracottaUpdating("0.5.1", "0.5.2")
                ),
            "terracottaVersionUnknown" to (zh.terracottaVersionUnknown to en.terracottaVersionUnknown),
            "terracottaVerifying" to (zh.terracottaVerifying to en.terracottaVerifying),
            "terracottaExtracting" to (zh.terracottaExtracting to en.terracottaExtracting),
            "terracottaInstalled" to (zh.terracottaInstalled("0.5.2") to en.terracottaInstalled("0.5.2")),
            "terracottaLatestUnavailable" to (
                zh.terracottaLatestUnavailable("超时", "0.5.2") to en.terracottaLatestUnavailable("timeout", "0.5.2")
                ),
            "terracottaNoSha256" to (zh.terracottaNoSha256 to en.terracottaNoSha256),
            "terracottaDownloading" to (zh.terracottaDownloading("github.com") to en.terracottaDownloading("github.com")),
            "terracottaEmptyDownload" to (zh.terracottaEmptyDownload to en.terracottaEmptyDownload),
            "terracottaSourceFailure" to (
                zh.terracottaSourceFailure("github.com", "超时") to en.terracottaSourceFailure("github.com", "timeout")
                ),
            "terracottaAllSourcesFailed" to (
                zh.terracottaAllSourcesFailed(listOf("a", "b")) to en.terracottaAllSourcesFailed(listOf("a", "b"))
                ),
            "terracottaManualHint" to (
                zh.terracottaManualHint("terracotta.tar.gz", "D:/mc") to
                    en.terracottaManualHint("terracotta.tar.gz", "D:/mc")
                ),
            "terracottaDirPlaceholder" to (zh.terracottaDirPlaceholder to en.terracottaDirPlaceholder),
            "terracottaUnzipFailed" to (zh.terracottaUnzipFailed("a.tar.gz") to en.terracottaUnzipFailed("a.tar.gz")),
            "terracottaDirUnwritable" to (
                zh.terracottaDirUnwritable("D:/mc") to en.terracottaDirUnwritable("D:/mc")
                ),
            "terracottaDirUnwritableHint" to (zh.terracottaDirUnwritableHint to en.terracottaDirUnwritableHint),
            "terracottaNoExe" to (zh.terracottaNoExe("D:/mc") to en.terracottaNoExe("D:/mc")),
            "terracottaNoExeHint" to (zh.terracottaNoExeHint to en.terracottaNoExeHint),
            "terracottaChecksumMismatch" to (zh.terracottaChecksumMismatch to en.terracottaChecksumMismatch),
            "terracottaChecksumMismatchHint" to (
                zh.terracottaChecksumMismatchHint to en.terracottaChecksumMismatchHint
                ),
        )

        for ((name, pair) in pairs) {
            assertTrue(pair.first.isNotBlank(), name + " 中文不能为空")
            assertTrue(pair.second.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(pair.first, pair.second, name + " 两语应当不同")
        }
        assertEquals(23, pairs.size)

        // 版本号、主机名、路径原样进句。
        assertTrue(zh.terracottaUpToDate("0.5.2").contains("0.5.2"))
        assertTrue(zh.terracottaUpdating("0.5.1", "0.5.2").contains("0.5.1"))
        assertTrue(zh.terracottaUpdating("0.5.1", "0.5.2").contains("0.5.2"))
        assertTrue(zh.terracottaDownloading("github.com").contains("github.com"))
        assertTrue(zh.terracottaUnzipFailed("D:/a.tar.gz").contains("D:/a.tar.gz"))
        assertTrue(zh.terracottaManualHint("pkg.tar.gz", "D:/mc").contains("pkg.tar.gz"))
        assertTrue(zh.terracottaManualHint("pkg.tar.gz", "D:/mc").contains("D:/mc"))

        // 源失败的列表分隔符按语种拼。
        assertTrue(zh.terracottaAllSourcesFailed(listOf("a", "b")).contains("a；b"))
        assertTrue(en.terracottaAllSourcesFailed(listOf("a", "b")).contains("a; b"))
    }
    @Test
    fun 安卓启动的话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            "androidRendererGl4esLabel" to (zh.androidRendererGl4esLabel to en.androidRendererGl4esLabel),
            "androidRendererGl4esNote" to (zh.androidRendererGl4esNote to en.androidRendererGl4esNote),
            "androidRendererZinkLabel" to (zh.androidRendererZinkLabel to en.androidRendererZinkLabel),
            "androidRendererZinkNote" to (zh.androidRendererZinkNote to en.androidRendererZinkNote),
            "androidRendererLtwLabel" to (zh.androidRendererLtwLabel to en.androidRendererLtwLabel),
            "androidRendererLtwNote" to (zh.androidRendererLtwNote to en.androidRendererLtwNote),
            "androidDropMemory" to (zh.androidDropMemory to en.androidDropMemory),
            "androidDropBits" to (zh.androidDropBits to en.androidDropBits),
            "androidDropXint" to (zh.androidDropXint to en.androidDropXint),
            "androidDropUnsupported" to (zh.androidDropUnsupported to en.androidDropUnsupported),
            "androidCheckGameDir" to (zh.androidCheckGameDir to en.androidCheckGameDir),
            "androidCheckJavaRuntime" to (zh.androidCheckJavaRuntime to en.androidCheckJavaRuntime),
            "androidCheckRenderer" to (zh.androidCheckRenderer to en.androidCheckRenderer),
            "androidCheckRendererLib" to (zh.androidCheckRendererLib to en.androidCheckRendererLib),
            "androidCheckTmpDir" to (zh.androidCheckTmpDir to en.androidCheckTmpDir),
            "androidCheckNativeDir" to (zh.androidCheckNativeDir to en.androidCheckNativeDir),
            "androidCheckMissing" to (zh.androidCheckMissing("D:/mc") to en.androidCheckMissing("D:/mc")),
            "androidCheckJavaMissing" to (
                zh.androidCheckJavaMissing("D:/jre") to en.androidCheckJavaMissing("D:/jre")
                ),
            "androidCheckJavaNoRelease" to (
                zh.androidCheckJavaNoRelease("D:/jre") to en.androidCheckJavaNoRelease("D:/jre")
                ),
            "androidCheckJavaNoLibjvm" to (
                zh.androidCheckJavaNoLibjvm("D:/jre") to en.androidCheckJavaNoLibjvm("D:/jre")
                ),
            "androidCheckRendererOnAbi" to (
                zh.androidCheckRendererOnAbi("GL4ES", "arm64-v8a") to
                    en.androidCheckRendererOnAbi("GL4ES", "arm64-v8a")
                ),
            "androidCheckRendererNotOnAbi" to (
                zh.androidCheckRendererNotOnAbi("Zink", "armeabi-v7a") to
                    en.androidCheckRendererNotOnAbi("Zink", "armeabi-v7a")
                ),
            "androidCheckNotExtracted" to (
                zh.androidCheckNotExtracted("D:/mc/lib") to en.androidCheckNotExtracted("D:/mc/lib")
                ),
            "androidCheckTmpMissing" to (
                zh.androidCheckTmpMissing("D:/tmp") to en.androidCheckTmpMissing("D:/tmp")
                ),
            "androidCheckLine" to (
                zh.androidCheckLine("游戏目录", "不存在") to en.androidCheckLine("Game directory", "missing")
                ),
            "androidCheckBlocked" to (
                zh.androidCheckBlocked(listOf("a", "b")) to en.androidCheckBlocked(listOf("a", "b"))
                ),
            "androidPrepVersionUnreadable" to (
                zh.androidPrepVersionUnreadable to en.androidPrepVersionUnreadable
                ),
            "androidPrepReady" to (
                zh.androidPrepReady("net.minecraft.Main", 12) to en.androidPrepReady("net.minecraft.Main", 12)
                ),
            "androidPrepDroppedArg" to (
                zh.androidPrepDroppedArg("-Xmx2G", "内存由实例设置") to
                    en.androidPrepDroppedArg("-Xmx2G", "set by the instance")
                ),
            "androidPrepVersionFile" to (
                zh.androidPrepVersionFile("1.20.1") to en.androidPrepVersionFile("1.20.1")
                ),
            "androidGfxSummary" to (
                zh.androidGfxSummary("GL4ES", "arm64-v8a", 8, "33 MB") to
                    en.androidGfxSummary("GL4ES", "arm64-v8a", 8, "33 MB")
                ),
            "androidGfxUnknown" to (zh.androidGfxUnknown to en.androidGfxUnknown),
            "androidGfxStepReady" to (zh.androidGfxStepReady to en.androidGfxStepReady),
            "androidGfxStepDownload" to (zh.androidGfxStepDownload to en.androidGfxStepDownload),
            "androidGfxStepVerify" to (zh.androidGfxStepVerify to en.androidGfxStepVerify),
            "androidGfxStepDone" to (zh.androidGfxStepDone to en.androidGfxStepDone),
            "androidGfxVerifyDetail" to (zh.androidGfxVerifyDetail to en.androidGfxVerifyDetail),
            "androidGfxProgressDetail" to (
                zh.androidGfxProgressDetail(3, 8) to en.androidGfxProgressDetail(3, 8)
                ),
            "androidGfxDownloadFailed" to (
                zh.androidGfxDownloadFailed("超时", "D:/mc") to en.androidGfxDownloadFailed("timeout", "D:/mc")
                ),
            "androidGfxDirUnwritable" to (
                zh.androidGfxDirUnwritable("D:/mc/lib") to en.androidGfxDirUnwritable("D:/mc/lib")
                ),
        )

        for ((name, pair) in pairs) {
            assertTrue(pair.first.isNotBlank(), name + " 中文不能为空")
            assertTrue(pair.second.isNotBlank(), name + " 英文不能为空")
            assertNotEquals(pair.first, pair.second, name + " 两语应当不同")
        }
        assertEquals(40, pairs.size)

        // 参数原样进句。
        assertTrue(zh.androidCheckMissing("D:/mc").contains("D:/mc"))
        assertTrue(zh.androidCheckRendererOnAbi("GL4ES", "arm64-v8a").contains("arm64-v8a"))
        assertTrue(zh.androidPrepReady("net.minecraft.Main", 12).contains("net.minecraft.Main"))
        assertTrue(zh.androidPrepReady("net.minecraft.Main", 12).contains("12"))
        assertTrue(zh.androidPrepDroppedArg("-Xmx2G", "内存由实例设置").contains("-Xmx2G"))
        assertTrue(zh.androidPrepVersionFile("1.20.1").contains("1.20.1.json"))
        assertTrue(zh.androidGfxSummary("GL4ES", "arm64-v8a", 8, "33 MB").contains("arm64-v8a"))
        assertTrue(zh.androidGfxSummary("GL4ES", "arm64-v8a", 8, "33 MB").contains("33 MB"))
        assertTrue(zh.androidGfxProgressDetail(3, 8).contains("3/8"))

        // 列表与条目分隔符按语种拼。
        assertTrue(zh.androidCheckBlocked(listOf("a", "b")).contains("a；b"))
        assertTrue(en.androidCheckBlocked(listOf("a", "b")).contains("a; b"))
        assertTrue(zh.androidCheckLine("游戏目录", "不存在").contains("："))
        assertTrue(en.androidCheckLine("Game directory", "missing").contains(": "))
    }

    @Test
    fun 一键装与本地文件的话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            "oneClickParsingMeta" to (zh.oneClickParsingMeta("1.20.1") to en.oneClickParsingMeta("1.20.1")),
            "oneClickMetaFailed" to (zh.oneClickMetaFailed("超时") to en.oneClickMetaFailed("timeout")),
            "oneClickPlanFiles" to (zh.oneClickPlanFiles(42) to en.oneClickPlanFiles(42)),
            "oneClickResumed" to (zh.oneClickResumed(7, 12L) to en.oneClickResumed(7, 12L)),
            "oneClickDownloadProgress" to (zh.oneClickDownloadProgress(3, 9) to en.oneClickDownloadProgress(3, 9)),
            "oneClickDownloadInterrupted" to (zh.oneClickDownloadInterrupted("断了") to en.oneClickDownloadInterrupted("cut off")),
            "oneClickDownloadInterruptedHint" to (zh.oneClickDownloadInterruptedHint to en.oneClickDownloadInterruptedHint),
            "oneClickDownloadFailures" to (zh.oneClickDownloadFailures(2, "a") to en.oneClickDownloadFailures(2, "a")),
            "oneClickJavaNeeded" to (zh.oneClickJavaNeeded(21) to en.oneClickJavaNeeded(21)),
            "oneClickJavaProbeFailed" to (zh.oneClickJavaProbeFailed("没有") to en.oneClickJavaProbeFailed("none")),
            "oneClickJavaMissing" to (zh.oneClickJavaMissing(17, "temurin") to en.oneClickJavaMissing(17, "temurin")),
            "oneClickJavaDownloading" to (zh.oneClickJavaDownloading(8) to en.oneClickJavaDownloading(8)),
            "oneClickCancelled" to (zh.oneClickCancelled("Fabric") to en.oneClickCancelled("Fabric")),
            "oneClickDuplicateCopying" to (zh.oneClickDuplicateCopying to en.oneClickDuplicateCopying),
            "oneClickCopyFailed" to (zh.oneClickCopyFailed("占用") to en.oneClickCopyFailed("busy")),
            "oneClickCopiedFrom" to (zh.oneClickCopiedFrom("a", "b") to en.oneClickCopiedFrom("a", "b")),
            "oneClickRegistering" to (zh.oneClickRegistering to en.oneClickRegistering),
            "oneClickRegisterFailed" to (zh.oneClickRegisterFailed("满了") to en.oneClickRegisterFailed("full")),
            "oneClickRegisterFailedHint" to (zh.oneClickRegisterFailedHint to en.oneClickRegisterFailedHint),
            "oneClickDone" to (zh.oneClickDone to en.oneClickDone),
            "localKindMod" to (zh.localKindMod to en.localKindMod),
            "localKindShader" to (zh.localKindShader to en.localKindShader),
            "localKindResourcePack" to (zh.localKindResourcePack to en.localKindResourcePack),
            "localKindDatapack" to (zh.localKindDatapack to en.localKindDatapack),
            "localNoFiles" to (zh.localNoFiles to en.localNoFiles),
            "localPlaced" to (zh.localPlaced("mods", "a.jar") to en.localPlaced("mods", "a.jar")),
            "localAlreadyThere" to (zh.localAlreadyThere("a.jar") to en.localAlreadyThere("a.jar")),
            "localRejected" to (zh.localRejected("a", "b", "c") to en.localRejected("a", "b", "c")),
            "localNamesMore" to (zh.localNamesMore("a", "b", 5) to en.localNamesMore("a", "b", 5)),
            "localNameList" to (zh.localNameList(listOf("a", "b")) to en.localNameList(listOf("a", "b"))),
            "localKindUnknown" to (zh.localKindUnknown to en.localKindUnknown),
            "localKindUnknownHint" to (zh.localKindUnknownHint to en.localKindUnknownHint),
            "localWrongSuffix" to (zh.localWrongSuffix("模组", ".jar") to en.localWrongSuffix("Mods", ".jar")),
            "localWrongSuffixHint" to (zh.localWrongSuffixHint to en.localWrongSuffixHint),
            "localNameConflict" to (zh.localNameConflict("模组") to en.localNameConflict("Mods")),
            "localNameConflictHint" to (zh.localNameConflictHint("mods", "a.jar") to en.localNameConflictHint("mods", "a.jar")),
            "localCopyHint" to (zh.localCopyHint to en.localCopyHint),
            "localCopyCancelled" to (zh.localCopyCancelled to en.localCopyCancelled),
            "localCopyCancelledHint" to (zh.localCopyCancelledHint to en.localCopyCancelledHint),
            "localPickAgainHint" to (zh.localPickAgainHint to en.localPickAgainHint),
            "localDirNotCreatable" to (zh.localDirNotCreatable("D:/x") to en.localDirNotCreatable("D:/x")),
            "localDirNotCreatableHint" to (zh.localDirNotCreatableHint to en.localDirNotCreatableHint),
            "localRejectedSeparator" to (zh.localRejectedSeparator to en.localRejectedSeparator),
            "localSentenceSeparator" to (zh.localSentenceSeparator to en.localSentenceSeparator),
            "localSentenceEnd" to (zh.localSentenceEnd to en.localSentenceEnd),
        )
        assertEquals(45, pairs.size)
        for ((name, both) in pairs) {
            val (a, b) = both
            assertTrue(a.isNotBlank(), name + " 的中文是空的")
            assertTrue(b.isNotBlank(), name + " 的英文是空的")
            assertTrue(a != b, name + " 两种语种一模一样：" + a)
        }
        assertTrue(zh.oneClickParsingMeta("1.20.1").contains("1.20.1"))
        assertTrue(en.oneClickParsingMeta("1.20.1").contains("1.20.1"))
        assertTrue(zh.oneClickPlanFiles(42).contains("42"))
        assertTrue(en.oneClickPlanFiles(42).contains("42"))
        assertTrue(zh.oneClickResumed(7, 12L).contains("7") && zh.oneClickResumed(7, 12L).contains("12"))
        assertTrue(en.oneClickResumed(7, 12L).contains("7") && en.oneClickResumed(7, 12L).contains("12"))
        assertTrue(zh.oneClickJavaMissing(17, "temurin").contains("temurin"))
        assertTrue(!zh.oneClickJavaMissing(17, null).contains("temurin"))
        assertTrue(zh.localPlaced("mods", "a.jar").contains("mods") && zh.localPlaced("mods", "a.jar").contains("a.jar"))
        assertTrue(zh.localNameList(listOf("a", "b")).contains("、"))
        assertTrue(en.localNameList(listOf("a", "b")).contains(", "))
        assertTrue(zh.localNamesMore("a", "b", 5).contains("5"))
        assertTrue(zh.localRejectedSeparator == "；" && en.localRejectedSeparator == "; ")
        assertTrue(zh.localSentenceSeparator == "。" && en.localSentenceSeparator == ". ")
        assertTrue(zh.localSentenceEnd == "。")
    }

    @Test
    fun 依赖解析与服务器状态的话术按语种变() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            "modsDepTooManyShown" to (zh.modsDepTooManyShown(64, 60) to en.modsDepTooManyShown(64, 60)),
            "modsDepTooManyRest" to (zh.modsDepTooManyRest(64) to en.modsDepTooManyRest(64)),
            "modsDepCycle" to (zh.modsDepCycle() to en.modsDepCycle()),
            "modsDepParsingRequired" to (zh.modsDepParsingRequired(3) to en.modsDepParsingRequired(3)),
            "modsDepCheckingBlocking" to (zh.modsDepCheckingBlocking(3) to en.modsDepCheckingBlocking(3)),
            "modsDepParsingOptional" to (zh.modsDepParsingOptional(3) to en.modsDepParsingOptional(3)),
            "modsDepCheckingEmbedded" to (zh.modsDepCheckingEmbedded(3) to en.modsDepCheckingEmbedded(3)),
            "modsDepQueryingMods" to (zh.modsDepQueryingMods(3) to en.modsDepQueryingMods(3)),
            "modsDepInstalling" to (zh.modsDepInstalling("Sodium", 1, 4) to en.modsDepInstalling("Sodium", 1, 4)),
            "modsDepAlreadyInstalled" to (zh.modsDepAlreadyInstalled() to en.modsDepAlreadyInstalled()),
            "modsDepTooDeep" to (zh.modsDepTooDeep("Sodium", 8) to en.modsDepTooDeep("Sodium", 8)),
            "modsDepVersionLookupFailed" to (zh.modsDepVersionLookupFailed("超时") to en.modsDepVersionLookupFailed("timed out")),
            "modsDepNoMatchingFile" to (zh.modsDepNoMatchingFile() to en.modsDepNoMatchingFile()),
            "modsDepUnknownReason" to (zh.modsDepUnknownReason() to en.modsDepUnknownReason()),
            "modsDepNetworkError" to (zh.modsDepNetworkError() to en.modsDepNetworkError()),
            "serverStatusBadJson" to (zh.serverStatusBadJson("EOF") to en.serverStatusBadJson("EOF")),
            "serverStatusBadJsonHint" to (zh.serverStatusBadJsonHint() to en.serverStatusBadJsonHint()),
            "serverStatusNotObject" to (zh.serverStatusNotObject() to en.serverStatusNotObject()),
            "serverStatusNotObjectHint" to (zh.serverStatusNotObjectHint() to en.serverStatusNotObjectHint()),
        )
        assertEquals(19, pairs.size)
        for ((name, both) in pairs) {
            val (a, b) = both
            assertTrue(a.isNotBlank(), name + " 的中文是空的")
            assertTrue(b.isNotBlank(), name + " 的英文是空的")
            assertTrue(a != b, name + " 两种语种一模一样：" + a)
        }
        assertTrue(zh.modsDepTooManyShown(64, 60).contains("64") && zh.modsDepTooManyShown(64, 60).contains("60"))
        assertTrue(en.modsDepTooManyShown(64, 60).contains("64") && en.modsDepTooManyShown(64, 60).contains("60"))
        assertTrue(zh.modsDepInstalling("Sodium", 1, 4).contains("Sodium"))
        assertTrue(zh.modsDepInstalling("Sodium", 1, 4).contains("1") && zh.modsDepInstalling("Sodium", 1, 4).contains("4"))
        assertTrue(zh.modsDepTooDeep("Sodium", 8).contains("Sodium") && zh.modsDepTooDeep("Sodium", 8).contains("8"))
        assertTrue(zh.modsDepVersionLookupFailed("超时").contains("超时"))
        assertTrue(en.modsDepVersionLookupFailed("timed out").contains("timed out"))
        assertTrue(zh.serverStatusBadJson("EOF").contains("EOF"))
    }

    @Test
    fun `第七十六批 整合包 服务端接管 下载器文案`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            "packsHintNetwork" to (zh.packsHintNetwork to en.packsHintNetwork),
            "packsFetchFailed" to (zh.packsFetchFailed to en.packsFetchFailed),
            "packsSearchParseFailed" to (zh.packsSearchParseFailed("EOF") to en.packsSearchParseFailed("EOF")),
            "packsBadResponse" to (zh.packsBadResponse to en.packsBadResponse),
            "packsVersionsParseFailed" to (zh.packsVersionsParseFailed("EOF") to en.packsVersionsParseFailed("EOF")),
            "packsQueryingVersions" to (zh.packsQueryingVersions("sodium") to en.packsQueryingVersions("sodium")),
            "packsNoMatchingFile" to (zh.packsNoMatchingFile("sodium", "1.20.1") to en.packsNoMatchingFile("sodium", "1.20.1")),
            "packsAnyVersion" to (zh.packsAnyVersion to en.packsAnyVersion),
            "packsNoMatchingFileHint" to (zh.packsNoMatchingFileHint to en.packsNoMatchingFileHint),
            "packsDirUncreatable" to (zh.packsDirUncreatable("mods", "D:/x") to en.packsDirUncreatable("mods", "D:/x")),
            "packsDirUncreatableHint" to (zh.packsDirUncreatableHint to en.packsDirUncreatableHint),
            "packsFileNameUnusable" to (zh.packsFileNameUnusable("a b.jar") to en.packsFileNameUnusable("a b.jar")),
            "packsFileNameUnusableHint" to (zh.packsFileNameUnusableHint to en.packsFileNameUnusableHint),
            "packsDownloading" to (zh.packsDownloading("a.jar") to en.packsDownloading("a.jar")),
            "packsVerifying" to (zh.packsVerifying("a.jar") to en.packsVerifying("a.jar")),
            "packsDownloadFailed" to (zh.packsDownloadFailed("a.jar", "timeout") to en.packsDownloadFailed("a.jar", "timeout")),
            "packsStageVersions" to (zh.packsStageVersions to en.packsStageVersions),
            "packsStageDownload" to (zh.packsStageDownload to en.packsStageDownload),
            "packsStageVerify" to (zh.packsStageVerify to en.packsStageVerify),
            "adoptNotDirectory" to (zh.adoptNotDirectory("D:/x") to en.adoptNotDirectory("D:/x")),
            "adoptNotDirectoryHint" to (zh.adoptNotDirectoryHint to en.adoptNotDirectoryHint),
            "adoptNoScriptOrJar" to (zh.adoptNoScriptOrJar("D:/x") to en.adoptNoScriptOrJar("D:/x")),
            "adoptNoScriptOrJarHint" to (zh.adoptNoScriptOrJarHint to en.adoptNoScriptOrJarHint),
            "adoptEvidenceNeoForgeLib" to (zh.adoptEvidenceNeoForgeLib to en.adoptEvidenceNeoForgeLib),
            "adoptEvidenceNeoForgeJar" to (zh.adoptEvidenceNeoForgeJar to en.adoptEvidenceNeoForgeJar),
            "adoptEvidenceForgeLib" to (zh.adoptEvidenceForgeLib to en.adoptEvidenceForgeLib),
            "adoptEvidenceForgeJar" to (zh.adoptEvidenceForgeJar to en.adoptEvidenceForgeJar),
            "adoptEvidenceMohist" to (zh.adoptEvidenceMohist to en.adoptEvidenceMohist),
            "adoptEvidencePurpur" to (zh.adoptEvidencePurpur to en.adoptEvidencePurpur),
            "adoptEvidenceFolia" to (zh.adoptEvidenceFolia to en.adoptEvidenceFolia),
            "adoptEvidenceLeaves" to (zh.adoptEvidenceLeaves to en.adoptEvidenceLeaves),
            "adoptEvidenceVelocity" to (zh.adoptEvidenceVelocity to en.adoptEvidenceVelocity),
            "adoptEvidenceWaterfall" to (zh.adoptEvidenceWaterfall to en.adoptEvidenceWaterfall),
            "adoptEvidencePaper" to (zh.adoptEvidencePaper to en.adoptEvidencePaper),
            "adoptEvidenceFabric" to (zh.adoptEvidenceFabric to en.adoptEvidenceFabric),
            "adoptEvidenceVanilla" to (zh.adoptEvidenceVanilla to en.adoptEvidenceVanilla),
            "adoptEvidenceScriptOnly" to (zh.adoptEvidenceScriptOnly to en.adoptEvidenceScriptOnly),
            "adoptBackupFailed" to (zh.adoptBackupFailed("denied") to en.adoptBackupFailed("denied")),
            "adoptBackupFailedHint" to (zh.adoptBackupFailedHint to en.adoptBackupFailedHint),
            "httpDownloadCancelledMakeDir" to (zh.httpDownloadCancelledMakeDir to en.httpDownloadCancelledMakeDir),
            "httpDownloadNoUrl" to (zh.httpDownloadNoUrl to en.httpDownloadNoUrl),
            "httpDownloadFailed" to (zh.httpDownloadFailed to en.httpDownloadFailed),
            "httpDownloadRetrying" to (zh.httpDownloadRetrying("timeout") to en.httpDownloadRetrying("timeout")),
            "httpDownloadRangeRejected" to (zh.httpDownloadRangeRejected to en.httpDownloadRangeRejected),
            "httpDownloadResumeMismatch" to (zh.httpDownloadResumeMismatch(1024L, 2048L) to en.httpDownloadResumeMismatch(1024L, 2048L)),
            "httpDownloadPartShort" to (zh.httpDownloadPartShort(1024L, 512L) to en.httpDownloadPartShort(1024L, 512L)),
            "httpDownloadNotReady" to (zh.httpDownloadNotReady("D:/x") to en.httpDownloadNotReady("D:/x")),
            "httpDownloadCancelled" to (zh.httpDownloadCancelled to en.httpDownloadCancelled),
            "httpDownloadInterrupted" to (zh.httpDownloadInterrupted(10L, 20L) to en.httpDownloadInterrupted(10L, 20L)),
            "httpDownloadSizeMismatch" to (zh.httpDownloadSizeMismatch(20L, 10L) to en.httpDownloadSizeMismatch(20L, 10L)),
            "httpDownloadSha1Mismatch" to (zh.httpDownloadSha1Mismatch("abc", "def") to en.httpDownloadSha1Mismatch("abc", "def")),
            "httpDownloadFailedWith" to (zh.httpDownloadFailedWith("timeout") to en.httpDownloadFailedWith("timeout")),
            "httpDownloadProbeCancelled" to (zh.httpDownloadProbeCancelled to en.httpDownloadProbeCancelled),
            "httpDownloadNoPartial" to (zh.httpDownloadNoPartial(404) to en.httpDownloadNoPartial(404)),
            "httpDownloadSegmentNotReady" to (zh.httpDownloadSegmentNotReady("D:/x") to en.httpDownloadSegmentNotReady("D:/x")),
            "httpDownloadSegmentCancelled" to (zh.httpDownloadSegmentCancelled to en.httpDownloadSegmentCancelled),
            "httpDownloadSegmentShort" to (zh.httpDownloadSegmentShort(10L, 20L) to en.httpDownloadSegmentShort(10L, 20L)),
            "httpDownloadPromoteCancelled" to (zh.httpDownloadPromoteCancelled to en.httpDownloadPromoteCancelled),
        )
        assertEquals(58, pairs.size)
        for ((name, both) in pairs) {
            val (a, b) = both
            assertTrue(a.isNotBlank(), name + " 的中文是空的")
            assertTrue(b.isNotBlank(), name + " 的英文是空的")
            assertTrue(a != b, name + " 两种语种一模一样：" + a)
        }
        assertTrue(zh.packsQueryingVersions("sodium").contains("sodium"))
        assertTrue(zh.httpDownloadInterrupted(10L, 20L).contains("10") && zh.httpDownloadInterrupted(10L, 20L).contains("20"))
        assertTrue(zh.httpDownloadNoPartial(404).contains("404"))
        assertTrue(zh.adoptEvidencePaper.contains("paper"))
        assertTrue(en.adoptEvidencePaper.contains("paper"))
        assertTrue(zh.adoptEvidenceFabric.contains("fabric-server"))
    }

    @Test
    fun `第七十七批 三个远程整合包来源的文案`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            "modpackBrowserFileNameNotMrpack" to (zh.modpackBrowserFileNameNotMrpack("a.zip") to en.modpackBrowserFileNameNotMrpack("a.zip")),
            "modpackBrowserFileNameNotMrpackHint" to (zh.modpackBrowserFileNameNotMrpackHint to en.modpackBrowserFileNameNotMrpackHint),
            "modpackBrowserCacheDirUncreatable" to (zh.modpackBrowserCacheDirUncreatable("D:/x") to en.modpackBrowserCacheDirUncreatable("D:/x")),
            "modpackBrowserCacheDirUncreatableHint" to (zh.modpackBrowserCacheDirUncreatableHint to en.modpackBrowserCacheDirUncreatableHint),
            "modpackBrowserDownloadFailed" to (zh.modpackBrowserDownloadFailed("timeout") to en.modpackBrowserDownloadFailed("timeout")),
            "modpackBrowserStageDownload" to (zh.modpackBrowserStageDownload to en.modpackBrowserStageDownload),
            "modpackTryAnotherPack" to (zh.modpackTryAnotherPack to en.modpackTryAnotherPack),
            "modpackTryAnotherVersion" to (zh.modpackTryAnotherVersion to en.modpackTryAnotherVersion),
            "modpackManifestUnreadable" to (zh.modpackManifestUnreadable to en.modpackManifestUnreadable),
            "modpackManifestEmpty" to (zh.modpackManifestEmpty to en.modpackManifestEmpty),
            "modpackWarnNoGameVersion" to (zh.modpackWarnNoGameVersion to en.modpackWarnNoGameVersion),
            "modpackNoVersions" to (zh.modpackNoVersions("Sky") to en.modpackNoVersions("Sky")),
            "modpackFetchHttpStatus" to (zh.modpackFetchHttpStatus(404, "D:/x") to en.modpackFetchHttpStatus(404, "D:/x")),
            "modpackFetchHintNetwork" to (zh.modpackFetchHintNetwork to en.modpackFetchHintNetwork),
            "technicEmptyList" to (zh.technicEmptyList to en.technicEmptyList),
            "technicVersionsUnreadable" to (zh.technicVersionsUnreadable to en.technicVersionsUnreadable),
            "technicVersionsUnreadableHint" to (zh.technicVersionsUnreadableHint to en.technicVersionsUnreadableHint),
            "technicWarnMd5Only" to (zh.technicWarnMd5Only to en.technicWarnMd5Only),
            "technicWarnNoUrl" to (zh.technicWarnNoUrl(3) to en.technicWarnNoUrl(3)),
            "ftbNoDetail" to (zh.ftbNoDetail to en.ftbNoDetail),
            "ftbEmptyList" to (zh.ftbEmptyList to en.ftbEmptyList),
            "ftbVersionsFailed" to (zh.ftbVersionsFailed to en.ftbVersionsFailed),
            "ftbManifestUnreadableHint" to (zh.ftbManifestUnreadableHint to en.ftbManifestUnreadableHint),
            "ftbWarnServerOnly" to (zh.ftbWarnServerOnly(2) to en.ftbWarnServerOnly(2)),
        )
        assertEquals(24, pairs.size)
        for ((name, both) in pairs) {
            val (a, b) = both
            assertTrue(a.isNotBlank(), name + " 的中文是空的")
            assertTrue(b.isNotBlank(), name + " 的英文是空的")
            assertTrue(a != b, name + " 两种语种一模一样：" + a)
        }
        assertTrue(zh.modpackNoVersions("Sky").contains("Sky"))
        assertTrue(en.modpackNoVersions("Sky").contains("Sky"))
        assertTrue(zh.modpackFetchHttpStatus(404, "D:/x").contains("404"))
        assertTrue(zh.technicWarnNoUrl(3).contains("3"))
        assertTrue(zh.ftbWarnServerOnly(2).contains("2"))
    }

    @Test
    fun `第七十八批 实例删除 详情 完整性检查的文案`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            "instanceDeleteRenamed" to (zh.instanceDeleteRenamed("1.20.1", "1.20.1.deleting") to en.instanceDeleteRenamed("1.20.1", "1.20.1.deleting")),
            "instanceDeleteDone" to (zh.instanceDeleteDone("1.20.1", 12, "3.4 MB") to en.instanceDeleteDone("1.20.1", 12, "3.4 MB")),
            "instanceDeleteFailedRolledBack" to (zh.instanceDeleteFailedRolledBack("busy") to en.instanceDeleteFailedRolledBack("busy")),
            "instanceDeleteFailedKept" to (zh.instanceDeleteFailedKept("busy", "D:/x") to en.instanceDeleteFailedKept("busy", "D:/x")),
            "instanceDeleteOutsideRoot" to (zh.instanceDeleteOutsideRoot("D:/g", "D:/y") to en.instanceDeleteOutsideRoot("D:/g", "D:/y")),
            "instanceDeleteLocked" to (zh.instanceDeleteLocked() to en.instanceDeleteLocked()),
            "instanceDeleteDirMissing" to (zh.instanceDeleteDirMissing("D:/x") to en.instanceDeleteDirMissing("D:/x")),
            "instanceDeleteShared" to (zh.instanceDeleteShared(2, listOf("a", "b")) to en.instanceDeleteShared(2, listOf("a", "b"))),
            "instanceDeleteSavesMoveFailed" to (zh.instanceDeleteSavesMoveFailed() to en.instanceDeleteSavesMoveFailed()),
            "instanceDeleteRenameFailed" to (zh.instanceDeleteRenameFailed() to en.instanceDeleteRenameFailed()),
            "instanceDeleteDirStillThere" to (zh.instanceDeleteDirStillThere() to en.instanceDeleteDirStillThere()),
            "instanceDeleteDenied" to (zh.instanceDeleteDenied() to en.instanceDeleteDenied()),
            "instanceDeleteFileGone" to (zh.instanceDeleteFileGone() to en.instanceDeleteFileGone()),
            "instanceDeleteUnknownError" to (zh.instanceDeleteUnknownError() to en.instanceDeleteUnknownError()),
            "instanceDirLabel" to (zh.instanceDirLabel("mods") to en.instanceDirLabel("mods")),
            "instanceDetailsJsonReadFailed" to (zh.instanceDetailsJsonReadFailed("boom") to en.instanceDetailsJsonReadFailed("boom")),
            "instanceDetailsJsonUnparsable" to (zh.instanceDetailsJsonUnparsable("1.20.1") to en.instanceDetailsJsonUnparsable("1.20.1")),
            "instanceDetailsVersionFileMissing" to (zh.instanceDetailsVersionFileMissing("D:/x") to en.instanceDetailsVersionFileMissing("D:/x")),
            "integritySummaryNoManifest" to (zh.integritySummaryNoManifest() to en.integritySummaryNoManifest()),
            "integritySummaryHealthy" to (zh.integritySummaryHealthy(7) to en.integritySummaryHealthy(7)),
            "integritySummaryProblems" to (zh.integritySummaryProblems(7, 4, 2, 1) to en.integritySummaryProblems(7, 4, 2, 1)),
            "integrityVersionJsonMissing" to (zh.integrityVersionJsonMissing("1.20.1") to en.integrityVersionJsonMissing("1.20.1")),
            "integrityAssetIndexUnreadable" to (zh.integrityAssetIndexUnreadable("D:/x") to en.integrityAssetIndexUnreadable("D:/x")),
            "integrityAssetIndexMissing" to (zh.integrityAssetIndexMissing() to en.integrityAssetIndexMissing()),
            "integrityNoEntries" to (zh.integrityNoEntries() to en.integrityNoEntries()),
        )
        assertEquals(25, pairs.size)
        for ((name, both) in pairs) {
            val (a, b) = both
            assertTrue(a.isNotBlank(), name + " 的中文是空的")
            assertTrue(b.isNotBlank(), name + " 的英文是空的")
            assertTrue(a != b, name + " 两种语种一模一样：" + a)
        }
        assertTrue(zh.instanceDeleteShared(2, listOf("a", "b")).contains("2"))
        assertTrue(zh.instanceDeleteShared(2, listOf("a", "b")).contains("；"))
        assertTrue(en.instanceDeleteShared(2, listOf("a", "b")).contains("; "))
        assertTrue(zh.instanceDeleteDone("1.20.1", 12, "3.4 MB").contains("12"))
        assertTrue(zh.instanceDirLabel("crash-reports").contains("崩溃"))
        assertEquals("mystery", zh.instanceDirLabel("mystery"))
        assertTrue(zh.integritySummaryProblems(7, 4, 2, 1).contains("2"))
        assertTrue(en.integritySummaryHealthy(7).contains("7"))
    }

    @Test
    fun `第七十九批 加载器元数据的文案`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.loaderMetaEmpty("Fabric") to en.loaderMetaEmpty("Fabric"),
            zh.loaderListParseFailed("Quilt", "boom") to en.loaderListParseFailed("Quilt", "boom"),
            zh.loaderNoVersions("Legacy Fabric") to en.loaderNoVersions("Legacy Fabric"),
            zh.loaderNoUsableVersions("Fabric") to en.loaderNoUsableVersions("Fabric"),
            zh.loaderProfileEmpty("Fabric") to en.loaderProfileEmpty("Fabric"),
            zh.loaderProfileParseFailed("Quilt", "boom") to en.loaderProfileParseFailed("Quilt", "boom"),
            zh.loaderProfileNoLibraries("Fabric") to en.loaderProfileNoLibraries("Fabric"),
            zh.loaderProfileNoMainClass("Fabric") to en.loaderProfileNoMainClass("Fabric"),
            zh.loaderProfileNotBrand("Quilt", "a.b.C") to en.loaderProfileNotBrand("Quilt", "a.b.C"),
            zh.loaderWriteProfileCancelled() to en.loaderWriteProfileCancelled(),
            zh.loaderUnknownVersion() to en.loaderUnknownVersion(),
            zh.loaderUnknownError() to en.loaderUnknownError(),
            zh.loaderRecommended() to en.loaderRecommended(),
            zh.loaderLatest() to en.loaderLatest(),
            zh.loaderStable() to en.loaderStable(),
            zh.loaderPrerelease() to en.loaderPrerelease(),
            zh.forgeListEmpty() to en.forgeListEmpty(),
            zh.forgeListParseFailed("boom") to en.forgeListParseFailed("boom"),
            zh.forgeNoPromosField() to en.forgeNoPromosField(),
            zh.forgeNoVersionForGame("1.20.1") to en.forgeNoVersionForGame("1.20.1"),
            zh.forgeNoVersionInMaven("1.20.1", "1.20.1-") to en.forgeNoVersionInMaven("1.20.1", "1.20.1-"),
            zh.neoForgeListEmpty() to en.neoForgeListEmpty(),
            zh.neoForgeNotMaven("<html>") to en.neoForgeNotMaven("<html>"),
            zh.neoForgeNoMinecraftVersion() to en.neoForgeNoMinecraftVersion(),
        )
        assertEquals(24, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文是空的：" + zhText)
            assertTrue(enText.isNotBlank(), "英文是空的：" + enText)
            assertTrue(zhText != enText, "中英文一样：" + zhText)
        }
        assertTrue(zh.loaderMetaEmpty("Fabric").contains("Fabric"))
        assertTrue(en.loaderProfileNotBrand("Quilt", "x.Y").contains("Quilt"))
        assertTrue(zh.forgeNoVersionForGame("1.19.2").contains("1.19.2"))
        assertTrue(en.neoForgeNotMaven("<html>").contains("<html>"))
    }

    @Test
    fun `第八十批 安卓 Java 运行时的下载与解包文案`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.androidJavaVersionLabel("Java 17", "arm64-v8a") to en.androidJavaVersionLabel("Java 17", "arm64-v8a"),
            zh.androidJavaStepInstalled to en.androidJavaStepInstalled,
            zh.androidJavaStepDownloading to en.androidJavaStepDownloading,
            zh.androidJavaStepExtracting to en.androidJavaStepExtracting,
            zh.androidJavaStepVerifying to en.androidJavaStepVerifying,
            zh.androidJavaStepDone to en.androidJavaStepDone,
            zh.androidJavaExtractUniversalDetail to en.androidJavaExtractUniversalDetail,
            zh.androidJavaExtractBinDetail to en.androidJavaExtractBinDetail,
            zh.androidJavaVerifyDetail to en.androidJavaVerifyDetail,
            zh.androidJavaArchiveCount(1, 2) to en.androidJavaArchiveCount(1, 2),
            zh.androidJavaPackageDownloadFailed("Java 17", "超时", "D:/c") to en.androidJavaPackageDownloadFailed("Java 17", "timeout", "D:/c"),
            zh.androidJavaPackageIncomplete("D:/w", "D:/c") to en.androidJavaPackageIncomplete("D:/w", "D:/c"),
            zh.androidJavaEntryOutsideRoot("../x") to en.androidJavaEntryOutsideRoot("../x"),
            zh.androidJavaEntryTooLarge(999L) to en.androidJavaEntryTooLarge(999L),
            zh.androidJavaArchiveTruncated(12L) to en.androidJavaArchiveTruncated(12L),
            zh.androidJavaNoRuntimeForAbi(listOf("arm64-v8a", "x86")) to en.androidJavaNoRuntimeForAbi(listOf("arm64-v8a", "x86")),
            zh.androidJavaNoRuntimeForAbiHint to en.androidJavaNoRuntimeForAbiHint,
            zh.androidJavaNoPackageForMajor(25, "x86", listOf(8, 17, 21)) to en.androidJavaNoPackageForMajor(25, "x86", listOf(8, 17, 21)),
            zh.androidJavaNoPackageForMajorHint to en.androidJavaNoPackageForMajorHint,
            zh.androidJavaDownloadFailedFor(17, "连不上") to en.androidJavaDownloadFailedFor(17, "unreachable"),
            zh.androidJavaDownloadFailedHint to en.androidJavaDownloadFailedHint,
            zh.androidJavaReleaseUnreadable("D:/j") to en.androidJavaReleaseUnreadable("D:/j"),
            zh.androidJavaReleaseUnreadableHint to en.androidJavaReleaseUnreadableHint,
        )
        assertEquals(23, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
        }
        assertEquals("Java 17（arm64-v8a）", zh.androidJavaVersionLabel("Java 17", "arm64-v8a"))
        assertTrue(zh.androidJavaNoRuntimeForAbi(listOf("arm64-v8a", "x86")).contains("arm64-v8a"))
        assertTrue(zh.androidJavaNoPackageForMajor(25, "x86", listOf(8, 17)).contains("25"))
        assertTrue(en.androidJavaArchiveCount(1, 2).contains("1"))
    }

    @Test
    fun `第八十一批 启动归因、崩溃建议与多人列表文案`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.launchRuleMainClass to en.launchRuleMainClass,
            zh.launchRuleJavaTooOld to en.launchRuleJavaTooOld,
            zh.launchRuleOutOfMemory to en.launchRuleOutOfMemory,
            zh.launchRuleModConflict to en.launchRuleModConflict,
            zh.launchRuleBrokenMod to en.launchRuleBrokenMod,
            zh.launchRuleLoaderLibraries to en.launchRuleLoaderLibraries,
            zh.launchRuleNatives to en.launchRuleNatives,
            zh.launchRuleJavaModules to en.launchRuleJavaModules,
            zh.launchRuleCredentials to en.launchRuleCredentials,
            zh.launchRuleGraphicsDriver to en.launchRuleGraphicsDriver,
            zh.launchExitedAfterMenu(1) to en.launchExitedAfterMenu(1),
            zh.launchExitedUnknown(3) to en.launchExitedUnknown(3),
            zh.crashDescRenderingScreen to en.crashDescRenderingScreen,
            zh.crashDescRenderingLevel to en.crashDescRenderingLevel,
            zh.crashDescRenderingEntity to en.crashDescRenderingEntity,
            zh.crashDescRenderingParticle to en.crashDescRenderingParticle,
            zh.crashDescTickingBlockEntity to en.crashDescTickingBlockEntity,
            zh.crashDescTickingConnection to en.crashDescTickingConnection,
            zh.crashDescEntityNbt to en.crashDescEntityNbt,
            zh.crashDescServerTick to en.crashDescServerTick,
            zh.crashDescInitializing to en.crashDescInitializing,
            zh.crashAdviceFallback to en.crashAdviceFallback,
            zh.serverListReadFailed("D:/g/servers.dat", "拒绝访问") to en.serverListReadFailed("D:/g/servers.dat", "denied"),
            zh.serverListReadFailedHint to en.serverListReadFailedHint,
            zh.serverListNotReadable("D:/g/servers.dat") to en.serverListNotReadable("D:/g/servers.dat"),
            zh.serverListNotReadableHint to en.serverListNotReadableHint,
            zh.serverListGameDirMissing("D:/g") to en.serverListGameDirMissing("D:/g"),
            zh.serverListGameDirMissingHint to en.serverListGameDirMissingHint,
            zh.serverListBackupFailed("D:/g/servers.dat", "拒绝访问") to en.serverListBackupFailed("D:/g/servers.dat", "denied"),
            zh.serverListBackupFailedHint to en.serverListBackupFailedHint,
            zh.serverListBackupMissing("D:/g/servers.dat") to en.serverListBackupMissing("D:/g/servers.dat"),
            zh.serverListBackupMissingHint to en.serverListBackupMissingHint,
            zh.serverListWriteFailed("D:/g/servers.dat", "拒绝访问") to en.serverListWriteFailed("D:/g/servers.dat", "denied"),
            zh.serverListWriteFailedHint("servers.dat.bak") to en.serverListWriteFailedHint("servers.dat.bak"),
        )
        assertEquals(34, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
        }
        assertTrue(zh.launchExitedAfterMenu(1).contains("1"))
        assertTrue(zh.serverListReadFailed("D:/g/servers.dat", "拒绝访问").contains("D:/g/servers.dat"))
        assertTrue(en.serverListWriteFailedHint("servers.dat.bak").contains("servers.dat.bak"))
    }

    @Test
    fun `第八十二批 启停改名删除、已装组件、服务端备份、authlib 与 Modrinth 解析文案`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.fileOpsMissing("D:/g/mods/a.jar") to en.fileOpsMissing("D:/g/mods/a.jar"),
            zh.fileOpsMissingHint to en.fileOpsMissingHint,
            zh.fileOpsFolderNotSupported to en.fileOpsFolderNotSupported,
            zh.fileOpsFolderNotSupportedHint("resourcepacks") to en.fileOpsFolderNotSupportedHint("resourcepacks"),
            zh.fileOpsTargetExists("a.jar") to en.fileOpsTargetExists("a.jar"),
            zh.fileOpsTargetExistsHint("a.jar") to en.fileOpsTargetExistsHint("a.jar"),
            zh.fileOpsRenameFailed("a.jar", "a.jar.disabled") to en.fileOpsRenameFailed("a.jar", "a.jar.disabled"),
            zh.fileOpsDeleteFailed("D:/g/mods/a.jar") to en.fileOpsDeleteFailed("D:/g/mods/a.jar"),
            zh.fileOpsBusyHint to en.fileOpsBusyHint,
            zh.componentKindResourcePack to en.componentKindResourcePack,
            zh.componentKindShader to en.componentKindShader,
            zh.componentKindDatapack to en.componentKindDatapack,
            zh.componentVersionLine("1.2.3") to en.componentVersionLine("1.2.3"),
            zh.componentDisabledNote to en.componentDisabledNote,
            zh.componentFolder to en.componentFolder,
            zh.componentNoParentDir("D:/g/mods/a.jar") to en.componentNoParentDir("D:/g/mods/a.jar"),
            zh.componentNoParentDirHint to en.componentNoParentDirHint,
            zh.serverBackupDirMissing("D:/srv") to en.serverBackupDirMissing("D:/srv"),
            zh.serverBackupDirMissingHint to en.serverBackupDirMissingHint,
            zh.serverBackupEmptyDir("D:/srv") to en.serverBackupEmptyDir("D:/srv"),
            zh.serverBackupEmptyDirHint to en.serverBackupEmptyDirHint,
            zh.serverBackupTooManyFiles(20000, 15000) to en.serverBackupTooManyFiles(20000, 15000),
            zh.serverBackupTooManyFilesHint to en.serverBackupTooManyFilesHint,
            zh.serverBackupMkdirFailed("拒绝访问") to en.serverBackupMkdirFailed("denied"),
            zh.serverBackupMkdirFailedHint to en.serverBackupMkdirFailedHint,
            zh.serverBackupWriteFailed("磁盘满") to en.serverBackupWriteFailed("disk full"),
            zh.serverBackupWriteFailedHint to en.serverBackupWriteFailedHint,
            zh.serverBackupTempFailed("D:/srv/a.zip.tmp") to en.serverBackupTempFailed("D:/srv/a.zip.tmp"),
            zh.serverBackupSummary(5, "1.2", 1, "a.zip") to en.serverBackupSummary(5, "1.2", 1, "a.zip"),
            zh.authlibNotJson("not-json") to en.authlibNotJson("not-json"),
            zh.authlibNoDownloadUrl to en.authlibNoDownloadUrl,
            zh.authlibFetchFailed("超时") to en.authlibFetchFailed("timed out"),
            zh.authlibAlreadyThere to en.authlibAlreadyThere,
            zh.authlibCheckingVersion to en.authlibCheckingVersion,
            zh.authlibVersionThere("3.0.1") to en.authlibVersionThere("3.0.1"),
            zh.authlibDownloading("3.0.1") to en.authlibDownloading("3.0.1"),
            zh.authlibDownloadPercent(42) to en.authlibDownloadPercent(42),
            zh.authlibReady to en.authlibReady,
            zh.authlibOldDeleteFailed("D:/g/authlib.jar") to en.authlibOldDeleteFailed("D:/g/authlib.jar"),
            zh.authlibMkdirFailed("D:/g") to en.authlibMkdirFailed("D:/g"),
            zh.authlibDownloadFailed("超时") to en.authlibDownloadFailed("timed out"),
            zh.authlibVerifyFailed to en.authlibVerifyFailed,
            zh.authlibFetchCancelled to en.authlibFetchCancelled,
            zh.authlibUnknownReason to en.authlibUnknownReason,
            zh.modrinthSearchEmpty to en.modrinthSearchEmpty,
            zh.modrinthSearchNotJson to en.modrinthSearchNotJson,
            zh.modrinthSearchNoHits to en.modrinthSearchNoHits,
            zh.modrinthVersionsEmpty to en.modrinthVersionsEmpty,
            zh.modrinthVersionsNotJson to en.modrinthVersionsNotJson,
            zh.modrinthLookupEmpty to en.modrinthLookupEmpty,
            zh.modrinthLookupNotJson to en.modrinthLookupNotJson,
            zh.modrinthProjectsEmpty to en.modrinthProjectsEmpty,
            zh.modrinthProjectsNotJson to en.modrinthProjectsNotJson,
        )
        assertEquals(53, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
        }
        // Mod 是通用词，两语同形是有意的
        assertEquals("Mod", zh.componentKindMod)
        assertEquals("Mod", en.componentKindMod)
        assertTrue(zh.serverBackupSummary(5, "1.2", 1, "a.zip").contains("5"))
        assertTrue(en.serverBackupSummary(5, "1.2", 0, "a.zip").contains("a.zip"))
        assertEquals("2.5 亿", zh.downloadCountLabel(250402653))
        assertEquals("250.4M", en.downloadCountLabel(250402653))
    }


    @Test
    fun `第八十三批：无障碍名与模组安装与包校验都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.a11ySearch to en.a11ySearch,
            zh.a11yLabelCollapse to en.a11yLabelCollapse,
            zh.a11yLabelExpand to en.a11yLabelExpand,
            zh.a11yLockLocked to en.a11yLockLocked,
            zh.a11yLockUnlocked to en.a11yLockUnlocked,
            zh.a11yPinPinned to en.a11yPinPinned,
            zh.a11yPinUnpinned to en.a11yPinUnpinned,
            zh.a11yRefresh("存档") to en.a11yRefresh("Saves"),
            zh.a11yRunningGames(2) to en.a11yRunningGames(2),
            zh.a11yRunningTasks(3) to en.a11yRunningTasks(3),
            zh.a11yBrandCollapse to en.a11yBrandCollapse,
            zh.a11yBrandExpand to en.a11yBrandExpand,
            zh.a11yVersionCollapse to en.a11yVersionCollapse,
            zh.a11yVersionExpand to en.a11yVersionExpand,
            zh.a11yIdentity("Steve", "外置登录") to en.a11yIdentity("Steve", "authlib-injector"),
            zh.a11yNotice("装好了", "3 个文件") to en.a11yNotice("Installed", "3 files"),
            zh.a11yProgress("读存档") to en.a11yProgress("Reading saves"),
            zh.modrinthSourceSearchParseFailed("x") to en.modrinthSourceSearchParseFailed("x"),
            zh.modrinthSourceVersionsParseFailed("x") to en.modrinthSourceVersionsParseFailed("x"),
            zh.modrinthSourceProjectsParseFailed("x") to en.modrinthSourceProjectsParseFailed("x"),
            zh.modrinthSourceBadResponse to en.modrinthSourceBadResponse,
            zh.modrinthSourceNoSlug to en.modrinthSourceNoSlug,
            zh.modrinthSourceNoEndpoint to en.modrinthSourceNoEndpoint,
            zh.modrinthSourceNoNetwork to en.modrinthSourceNoNetwork,
            zh.modrinthSourceNetworkHint to en.modrinthSourceNetworkHint,
            zh.modInstallModsDirFailed to en.modInstallModsDirFailed,
            zh.modInstallModsDirHint to en.modInstallModsDirHint,
            zh.modInstallModsDirHintShort to en.modInstallModsDirHintShort,
            zh.modInstallModsDirUncreatable("D:/g") to en.modInstallModsDirUncreatable("D:/g"),
            zh.modInstallNoFileName to en.modInstallNoFileName,
            zh.modInstallNotJar to en.modInstallNotJar,
            zh.modInstallDownloading(1, 3, "sodium.jar") to en.modInstallDownloading(1, 3, "sodium.jar"),
            zh.modInstallDownloadFailed to en.modInstallDownloadFailed,
            zh.modInstallDownloadMissing("D:/g/a.jar") to en.modInstallDownloadMissing("D:/g/a.jar"),
            zh.modInstallPlacing("sodium.jar") to en.modInstallPlacing("sodium.jar"),
            zh.modStageDownload to en.modStageDownload,
            zh.modStageVerify to en.modStageVerify,
            zh.modStagePlace to en.modStagePlace,
            zh.modpackVerifyHalfDone("51.6 MB", "140.0 MB") to en.modpackVerifyHalfDone("51.6 MB", "140.0 MB"),
            zh.modpackVerifyMissing to en.modpackVerifyMissing,
            zh.modpackVerifySizeMismatch("123 B", "5 B") to en.modpackVerifySizeMismatch("123 B", "5 B"),
            zh.modpackVerifyUnreadable to en.modpackVerifyUnreadable,
            zh.modpackVerifySha1Mismatch("aa", "bb") to en.modpackVerifySha1Mismatch("aa", "bb"),
            zh.modpackVerifyHead(1) to en.modpackVerifyHead(1),
            zh.modpackVerifyListSeparator to en.modpackVerifyListSeparator,
            zh.modpackVerifyEntry("a.jar", "x") to en.modpackVerifyEntry("a.jar", "x"),
            zh.modpackVerifyRest(8) to en.modpackVerifyRest(8),
            zh.modpackVerifyPartialTail to en.modpackVerifyPartialTail,
            zh.modpackVerifySizeUnknown to en.modpackVerifySizeUnknown,
            zh.modpackVerifyBytesUnknown to en.modpackVerifyBytesUnknown,
        )
        assertEquals(50, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
        }
        // 单复数：1 与 2 的英文不能同形
        assertNotEquals(en.a11yRunningGames(1), en.a11yRunningGames(2))
        assertNotEquals(en.modpackVerifyHead(1), en.modpackVerifyHead(2))
        // 列表分隔符按语种给
        assertEquals("、", zh.modpackVerifyListSeparator)
        assertEquals(", ", en.modpackVerifyListSeparator)
    }

    @Test
    fun `第八十四批：三个加载器安装器的进度与失败都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.loaderQueryingVersions() to en.loaderQueryingVersions(),
            zh.loaderFetchingProfile("Fabric", "0.16.14") to en.loaderFetchingProfile("Fabric", "0.16.14"),
            zh.loaderFetchingProfile("Legacy Fabric", "0.16.14") to en.loaderFetchingProfile("Legacy Fabric", "0.16.14"),
            zh.loaderFetchingProfile("Quilt", "0.24.0") to en.loaderFetchingProfile("Quilt", "0.24.0"),
            zh.loaderWritingJson("1.20.1-fabric0.16.14") to en.loaderWritingJson("1.20.1-fabric0.16.14"),
            zh.loaderLibrariesDetail("Fabric", 8) to en.loaderLibrariesDetail("Fabric", 8),
            zh.loaderLibrariesDetail("Quilt", 14) to en.loaderLibrariesDetail("Quilt", 14),
            zh.loaderLibrariesDetail("Legacy Fabric", 3) to en.loaderLibrariesDetail("Legacy Fabric", 3),
            zh.loaderLibrariesDetailFilled("Fabric", 8, 2) to en.loaderLibrariesDetailFilled("Fabric", 8, 2),
            zh.loaderLibrariesDetailFilled("Quilt", 14, 14) to en.loaderLibrariesDetailFilled("Quilt", 14, 14),
            zh.loaderLibraryProgress("0.16.14", 3, 8) to en.loaderLibraryProgress("0.16.14", 3, 8),
            zh.loaderLibraryProgress("0.24.0", 14, 14) to en.loaderLibraryProgress("0.24.0", 14, 14),
            zh.loaderLibrariesFailed("Fabric", 2) to en.loaderLibrariesFailed("Fabric", 2),
            zh.loaderLibrariesFailed("Quilt", 1) to en.loaderLibrariesFailed("Quilt", 1),
            zh.loaderLibrariesFailed("Legacy Fabric", 5) to en.loaderLibrariesFailed("Legacy Fabric", 5),
            zh.loaderNoVersionForGame("Quilt", "1.20.1") to en.loaderNoVersionForGame("Quilt", "1.20.1"),
        )
        assertEquals(16, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
        }
        // 英文单复数：1 个库与 2 个库不能同形
        assertTrue(en.loaderLibrariesDetail("Fabric", 1).contains("1 Fabric library"))
        assertTrue(en.loaderLibrariesDetail("Fabric", 2).contains("2 Fabric libraries"))
        assertTrue(en.loaderLibrariesFailed("Fabric", 1).contains("1 Fabric library"))
        assertTrue(en.loaderLibrariesFailed("Fabric", 3).contains("3 Fabric libraries"))
        // 中文侧不带英文单词 library/libraries
        assertFalse(zh.loaderLibrariesDetail("Fabric", 2).contains("librar"))
        // 品牌名逐字保留
        assertTrue(en.loaderFetchingProfile("Legacy Fabric", "0.16.14").contains("Legacy Fabric 0.16.14"))
        assertTrue(zh.loaderLibrariesFailed("Quilt", 1).contains("Quilt"))
    }

    @Test
    fun `第八十五批：配色名、CurseForge 反查与新闻拉取都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.themeAuto to en.themeAuto,
            zh.themeNatural to en.themeNatural,
            zh.themePerry to en.themePerry,
            zh.themeMoss to en.themeMoss,
            zh.themeGlacier to en.themeGlacier,
            zh.themeNoteAuto("特工蓝橙") to en.themeNoteAuto("Perry"),
            zh.themeNoteNatural to en.themeNoteNatural,
            zh.themeNotePerry to en.themeNotePerry,
            zh.themeNoteMoss to en.themeNoteMoss,
            zh.themeNoteGlacier to en.themeNoteGlacier,
            zh.curseNoKey to en.curseNoKey,
            zh.curseUnreachable("连接超时") to en.curseUnreachable("connection timed out"),
            zh.curseReasonMissing to en.curseReasonMissing,
            zh.curseKeyTooShort to en.curseKeyTooShort,
            zh.curseKeyHasSpace to en.curseKeyHasSpace,
            zh.curseCancelled to en.curseCancelled,
            zh.curseForbidden to en.curseForbidden,
            zh.curseRateLimited to en.curseRateLimited,
            zh.curseServerError(503) to en.curseServerError(503),
            zh.curseBadResponse(400, "bad request") to en.curseBadResponse(400, "bad request"),
            zh.newsNoServiceAddress to en.newsNoServiceAddress,
            zh.newsGoneMessage to en.newsGoneMessage,
            zh.newsGoneHint to en.newsGoneHint,
            zh.newsBlockedMessage(429) to en.newsBlockedMessage(429),
            zh.newsRetryHint to en.newsRetryHint,
            zh.newsServerErrorMessage(500) to en.newsServerErrorMessage(500),
            zh.newsNotOurFaultHint to en.newsNotOurFaultHint,
            zh.newsUnexpectedStatusMessage(418) to en.newsUnexpectedStatusMessage(418),
            zh.newsIgnoreHint to en.newsIgnoreHint,
        )
        assertEquals(29, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        // 状态码与原因都要真的进了句子，不能只留个空壳
        assertTrue(en.curseServerError(503).contains("503"))
        assertTrue(zh.curseServerError(503).contains("503"))
        assertTrue(en.curseUnreachable("timeout").contains("timeout"))
        assertTrue(en.newsBlockedMessage(429).contains("429"))
        assertTrue(en.newsUnexpectedStatusMessage(418).contains("418"))
        assertTrue(zh.newsUnexpectedStatusMessage(418).contains("418"))
        assertTrue(en.curseBadResponse(400, "boom").contains("boom"))
    }

    @Test
    fun `第九十七批：下载源选项与版本类型徽标与截图清单都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.downloadSourceAutoLabel to en.downloadSourceAutoLabel,
            zh.downloadSourceAutoNote to en.downloadSourceAutoNote,
            zh.downloadSourceMirrorLabel to en.downloadSourceMirrorLabel,
            zh.downloadSourceMirrorNote to en.downloadSourceMirrorNote,
            zh.versionTypeSnapshot to en.versionTypeSnapshot,
            zh.versionTypeOldBeta to en.versionTypeOldBeta,
            zh.versionTypeOldAlpha to en.versionTypeOldAlpha,
            zh.screenshotsDirUnreadable("拒绝访问") to en.screenshotsDirUnreadable("access denied"),
            zh.screenshotsTooMany(2000) to en.screenshotsTooMany(2000),
        )
        assertEquals(9, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        // 参数要真的进了句子，不能只留个空壳
        assertTrue(zh.screenshotsDirUnreadable("拒绝访问").contains("拒绝访问"))
        assertTrue(en.screenshotsDirUnreadable("access denied").contains("access denied"))
        assertTrue(zh.screenshotsTooMany(2000).contains("2000"))
        assertTrue(en.screenshotsTooMany(2000).contains("2000"))
    }

    @Test
    fun `第九十八批：模组扫描与版本解析与安装器进度与游戏目录都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.modScannerNotJar("说明.txt") to en.modScannerNotJar("readme.txt"),
            zh.modScannerUnreadableMeta to en.modScannerUnreadableMeta,
            zh.versionResolverParentMissing("1.20.1") to en.versionResolverParentMissing("1.20.1"),
            zh.versionResolverInheritedJar("1.20.1") to en.versionResolverInheritedJar("1.20.1"),
            zh.versionResolverNoClientJar("1.20.1") to en.versionResolverNoClientJar("1.20.1"),
            zh.installerRunElapsed(1, 0) to en.installerRunElapsed(1, 0),
            zh.installerRunElapsedWithLine(29777, 116, "Loading patches") to
                en.installerRunElapsedWithLine(29777, 116, "Loading patches"),
            zh.gameDirVersions(3) to en.gameDirVersions(3),
            zh.gameDirAbsent to en.gameDirAbsent,
        )
        assertEquals(9, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        // 文件名、版本号、行数秒数都要真的进了句子
        assertTrue(zh.modScannerNotJar("说明.txt").contains("说明.txt"))
        assertTrue(en.modScannerNotJar("readme.txt").contains("readme.txt"))
        assertTrue(zh.versionResolverParentMissing("1.20.1").contains("1.20.1"))
        assertTrue(en.versionResolverNoClientJar("1.21").contains("1.21"))
        assertTrue(zh.installerRunElapsed(29777, 116).contains("29777"))
        assertTrue(en.installerRunElapsed(29777, 116).contains("116"))
        assertTrue(zh.gameDirVersions(3).contains("3"))
        assertTrue(en.installerRunElapsedWithLine(5, 1, "boom").contains("boom"))
    }

    @Test
    fun `第九十九批：离线用户名与搬迁步骤与空间分析那两行都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.usernameEmpty to en.usernameEmpty,
            zh.usernameLength(3, 16, 2) to en.usernameLength(3, 16, 2),
            zh.usernameBadChar("玩家") to en.usernameBadChar("player"),
            zh.relocateStagePlan to en.relocateStagePlan,
            zh.relocateStageCopy to en.relocateStageCopy,
            zh.relocateStageVerify to en.relocateStageVerify,
            zh.spaceLooseFiles to en.spaceLooseFiles,
            zh.spaceLauncherData to en.spaceLauncherData,
        )
        assertEquals(8, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        // 区间、当前长度、非法字符都要真的进了句子
        assertTrue(zh.usernameLength(3, 16, 2).contains("16"))
        assertTrue(zh.usernameLength(3, 16, 2).contains("2 个"))
        assertTrue(en.usernameLength(3, 16, 2).contains("16"))
        assertTrue(zh.usernameBadChar("玩家").contains("玩家"))
        assertTrue(en.usernameBadChar("player").contains("player"))
    }

    @Test
    fun `第一百批：两段式确认与目录不见了与清环境变量与读不了崩溃报告都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.confirmArmArmed to en.confirmArmArmed,
            zh.versionNamesMissingNotice(2, listOf("1.20.1", "1.20.1-forge")) to
                en.versionNamesMissingNotice(2, listOf("1.20.1", "1.20.1-forge")),
            zh.gameEnvironmentStripped(listOf("JAVA_TOOL_OPTIONS", "JAVA_HOME")) to
                en.gameEnvironmentStripped(listOf("JAVA_TOOL_OPTIONS", "JAVA_HOME")),
            zh.crashReportUnreadable("/tmp/crash.txt") to en.crashReportUnreadable("/tmp/crash.txt"),
        )
        assertEquals(4, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        // 条数、实例名、变量名、路径都要真的进了句子
        assertTrue(zh.versionNamesMissingNotice(2, listOf("1.20.1", "1.20.1-forge")).contains("2"))
        assertTrue(zh.versionNamesMissingNotice(2, listOf("1.20.1", "1.20.1-forge")).contains("1.20.1-forge"))
        assertTrue(en.versionNamesMissingNotice(2, listOf("a", "b")).contains("b"))
        assertTrue(zh.gameEnvironmentStripped(listOf("JAVA_HOME")).contains("JAVA_HOME"))
        assertTrue(en.gameEnvironmentStripped(listOf("JAVA_HOME")).contains("JAVA_HOME"))
        assertTrue(zh.crashReportUnreadable("/tmp/crash.txt").contains("/tmp/crash.txt"))
        assertTrue(en.crashReportUnreadable("/tmp/crash.txt").contains("/tmp/crash.txt"))
    }

    @Test
    fun `第一百零一批：NBT 读坏与实例登记的两条 require 都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.nbtUnknownTagType("99") to en.nbtUnknownTagType("99"),
            zh.nbtBadLength(-1) to en.nbtBadLength(-1),
            zh.instanceSaveRequiresId() to en.instanceSaveRequiresId(),
            zh.instanceSaveRequiresDirectory() to en.instanceSaveRequiresDirectory(),
        )
        assertEquals(4, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        // 类型号与长度值要真的进了句子
        assertTrue(zh.nbtUnknownTagType("99").contains("99"))
        assertTrue(en.nbtUnknownTagType("99").contains("99"))
        assertTrue(zh.nbtBadLength(-1).contains("-1"))
        assertTrue(en.nbtBadLength(-1).contains("-1"))
    }

    @Test
    fun `第一百零二批：桌面端 Java 运行时与托盘的文案都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.javaEnsureNoLauncher(17) to en.javaEnsureNoLauncher(17),
            zh.javaEnsureNoLauncherHint to en.javaEnsureNoLauncherHint,
            zh.javaDetectedNone to en.javaDetectedNone,
            zh.javaDetectedAvailable("Java 17") to en.javaDetectedAvailable("Java 17"),
            zh.javaAutoDownloadFailed(17, "timeout", "x") to en.javaAutoDownloadFailed(17, "timeout", "x"),
            zh.javaEnsureFailedHint(17) to en.javaEnsureFailedHint(17),
            zh.javaCatalogNoRoot to en.javaCatalogNoRoot,
            zh.javaDownloadNoRoot to en.javaDownloadNoRoot,
            zh.javaDownloadFailed(17, "timeout") to en.javaDownloadFailed(17, "timeout"),
            zh.javaRemoveNotManaged to en.javaRemoveNotManaged,
            zh.javaRemoveOutsideRoot to en.javaRemoveOutsideRoot,
            zh.javaRemoveFileInUse to en.javaRemoveFileInUse,
            zh.javaRemoveCancelled to en.javaRemoveCancelled,
            zh.javaRemoveFailed("denied") to en.javaRemoveFailed("denied"),
            zh.javaMajorList(listOf(8, 17)) to en.javaMajorList(listOf(8, 17)),
            zh.javaNoOfficialRuntime(17) to en.javaNoOfficialRuntime(17),
            zh.javaRuntimeIndexFetchFailed("boom") to en.javaRuntimeIndexFetchFailed("boom"),
            zh.javaRuntimeIndexMissing("windows-x64", "java-runtime-gamma", 17) to
                en.javaRuntimeIndexMissing("windows-x64", "java-runtime-gamma", 17),
            zh.javaRuntimeManifestFetchFailed("java-runtime-gamma", "boom") to
                en.javaRuntimeManifestFetchFailed("java-runtime-gamma", "boom"),
            zh.javaRuntimeDownloadIncomplete("java-runtime-gamma", 2, "x") to
                en.javaRuntimeDownloadIncomplete("java-runtime-gamma", 2, "x"),
            zh.javaRuntimeHttpError(404, "http://x") to en.javaRuntimeHttpError(404, "http://x"),
            zh.trayMenuOpen to en.trayMenuOpen,
            zh.trayMenuExit to en.trayMenuExit,
            zh.trayHintHiddenWithGames(2) to en.trayHintHiddenWithGames(2),
            zh.trayHintHiddenIdle to en.trayHintHiddenIdle,
            zh.launcherBrandName(false) to en.launcherBrandName(false),
            zh.launcherBrandName(true) to en.launcherBrandName(true),
        )
        assertEquals(27, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        assertTrue(zh.javaAutoDownloadFailed(17, "timeout", "x").contains("17"))
        assertTrue(en.javaAutoDownloadFailed(17, "timeout", "x").contains("timeout"))
        assertTrue(zh.javaRuntimeHttpError(404, "http://x").contains("http://x"))
        assertTrue(en.javaRuntimeHttpError(404, "http://x").contains("404"))
        assertTrue(zh.trayHintHiddenWithGames(2).contains("2"))
        assertTrue(en.trayHintHiddenWithGames(2).contains("2"))
        assertEquals("鸭嘴兽启动器", zh.launcherBrandName(false))
        assertEquals("Platypus Launcher", en.launcherBrandName(false))
        // 组件前缀 + 问题原文是纯拼接，两语本来就一样
        assertEquals("java-runtime-gamma x", zh.javaRuntimeJavaProblem("java-runtime-gamma", "x"))
        assertEquals("java-runtime-gamma x", en.javaRuntimeJavaProblem("java-runtime-gamma", "x"))
    }

    @Test
    fun `第一百零三批：模组兼容性、更新与回滚文案都说得出两种语言`() {
        val zh = UiStringsZhCn
        val en = UiStringsEnUs
        val pairs = listOf(
            zh.modCompatibilityTitle(3) to en.modCompatibilityTitle(3),
            zh.modCompatibilityMissing("Iris", "sodium") to en.modCompatibilityMissing("Iris", "sodium"),
            zh.modCompatibilityVersionMismatch("Iris", "sodium", "<0.6.0", "0.6.0") to
                en.modCompatibilityVersionMismatch("Iris", "sodium", "<0.6.0", "0.6.0"),
            zh.modCompatibilityCandidate("Iris", "sodium", "<0.6.0", "0.7.0") to
                en.modCompatibilityCandidate("Iris", "sodium", "<0.6.0", "0.7.0"),
            zh.modLaunchCheckFailed("boom") to en.modLaunchCheckFailed("boom"),
            zh.modUpdateCompatibilityTitle to en.modUpdateCompatibilityTitle,
            zh.modUpdateCompatibilityBody to en.modUpdateCompatibilityBody,
            zh.modUpdateAnyway to en.modUpdateAnyway,
            zh.modLaunchCompatibilityTitle to en.modLaunchCompatibilityTitle,
            zh.modLaunchCompatibilityBody to en.modLaunchCompatibilityBody,
            zh.modLaunchAnyway to en.modLaunchAnyway,
            zh.modRollbackButton to en.modRollbackButton,
            zh.modRollingBack to en.modRollingBack,
            zh.modRollbackAlreadyDone to en.modRollbackAlreadyDone,
            zh.modRollbackNewerUpdate to en.modRollbackNewerUpdate,
            zh.modRollbackOldMissing("a.jar.disabled") to en.modRollbackOldMissing("a.jar.disabled"),
            zh.modRollbackDone("Sodium", "0.5.13") to en.modRollbackDone("Sodium", "0.5.13"),
            zh.modRollbackFailed("boom") to en.modRollbackFailed("boom"),
            zh.modHistoryTitle to en.modHistoryTitle,
            zh.modHistoryLoadFailed("boom") to en.modHistoryLoadFailed("boom"),
            zh.modHistoryRolledBack to en.modHistoryRolledBack,
            zh.modHistoryEntry("Sodium", "0.5.13", "0.6.0", "2026-12-17 12:00") to
                en.modHistoryEntry("Sodium", "0.5.13", "0.6.0", "2026-12-17 12:00"),
            zh.modOperationUpdating("Sodium") to en.modOperationUpdating("Sodium"),
            zh.modOperationBatch(1, 3) to en.modOperationBatch(1, 3),
            zh.modOperationPredicting to en.modOperationPredicting,
            zh.modOperationRollingBack("Sodium") to en.modOperationRollingBack("Sodium"),
        )
        // 本轮实际新增 26 个键（删去不再使用的 modRollbackNewMissing）；另有被改写的 modOldDisabled 单独断言。
        assertEquals(26, pairs.size)
        pairs.forEach { (zhText, enText) ->
            assertTrue(zhText.isNotBlank(), "中文不能为空")
            assertTrue(enText.isNotBlank(), "英文不能为空")
            assertNotEquals(zhText, enText, "两语不能一样：" + zhText)
            assertEquals(zhText.trim(), zhText, "中文首尾不能有空白：" + zhText)
            assertEquals(enText.trim(), enText, "英文首尾不能有空白：" + enText)
        }
        // 参数要真的进了句子，不能只留模板。
        assertTrue(zh.modCompatibilityTitle(3).contains("3"))
        assertTrue(en.modCompatibilityTitle(3).contains("3"))
        listOf("Iris", "sodium").forEach {
            assertTrue(zh.modCompatibilityMissing("Iris", "sodium").contains(it), "中文缺前置文案缺参数 $it")
            assertTrue(en.modCompatibilityMissing("Iris", "sodium").contains(it), "英文缺前置文案缺参数 $it")
        }
        val zhMismatch = zh.modCompatibilityVersionMismatch("Iris", "sodium", "<0.6.0", "0.6.0")
        val enMismatch = en.modCompatibilityVersionMismatch("Iris", "sodium", "<0.6.0", "0.6.0")
        listOf("Iris", "sodium", "<0.6.0", "0.6.0").forEach {
            assertTrue(zhMismatch.contains(it), "中文版本不匹配文案缺参数 $it：$zhMismatch")
            assertTrue(enMismatch.contains(it), "英文版本不匹配文案缺参数 $it：$enMismatch")
        }
        val zhCandidate = zh.modCompatibilityCandidate("Iris", "sodium", "<0.6.0", "0.7.0")
        val enCandidate = en.modCompatibilityCandidate("Iris", "sodium", "<0.6.0", "0.7.0")
        listOf("Iris", "sodium", "<0.6.0", "0.7.0").forEach {
            assertTrue(zhCandidate.contains(it), "中文候选文案缺参数 $it：$zhCandidate")
            assertTrue(enCandidate.contains(it), "英文候选文案缺参数 $it：$enCandidate")
        }
        assertTrue(zh.modHistoryLoadFailed("boom").contains("boom"))
        assertTrue(en.modHistoryLoadFailed("boom").contains("boom"))
        assertTrue(zh.modLaunchCheckFailed("boom").contains("boom"))
        assertTrue(en.modLaunchCheckFailed("boom").contains("boom"))
        assertTrue(zh.modRollbackOldMissing("sodium-0.5.13.jar.disabled").contains("sodium-0.5.13.jar.disabled"))
        assertTrue(en.modRollbackOldMissing("sodium-0.5.13.jar.disabled").contains("sodium-0.5.13.jar.disabled"))
        listOf("Sodium", "0.5.13").forEach {
            assertTrue(zh.modRollbackDone("Sodium", "0.5.13").contains(it), "中文回滚完成文案缺 $it")
            assertTrue(en.modRollbackDone("Sodium", "0.5.13").contains(it), "英文回滚完成文案缺 $it")
        }
        assertTrue(zh.modRollbackFailed("boom").contains("boom"))
        assertTrue(en.modRollbackFailed("boom").contains("boom"))
        listOf(zh.modOperationUpdating("Sodium"), zh.modOperationRollingBack("Sodium")).forEach {
            assertTrue(it.contains("Sodium"), "更新与回滚进度应显示模组名：$it")
        }
        listOf(en.modOperationUpdating("Sodium"), en.modOperationRollingBack("Sodium")).forEach {
            assertTrue(it.contains("Sodium"), "英文进度应显示模组名：$it")
        }
        listOf("1", "3").forEach {
            assertTrue(zh.modOperationBatch(1, 3).contains(it), "中文批量进度缺数字 $it")
            assertTrue(en.modOperationBatch(1, 3).contains(it), "英文批量进度缺数字 $it")
        }
        val zhEntry = zh.modHistoryEntry("Sodium", "0.5.13", "0.6.0", "2026-12-17 12:00")
        val enEntry = en.modHistoryEntry("Sodium", "0.5.13", "0.6.0", "2026-12-17 12:00")
        listOf("Sodium", "0.5.13", "0.6.0", "2026-12-17 12:00", "→").forEach {
            assertTrue(zhEntry.contains(it), "中文历史条目缺 $it：$zhEntry")
            assertTrue(enEntry.contains(it), "英文历史条目缺 $it：$enEntry")
        }
        // modOldDisabled 是本轮改写的旧键：新文案应指向更新记录回滚，并带上改名后的文件名。
        val zhOld = zh.modOldDisabled("sodium-0.5.13.jar.disabled")
        val enOld = en.modOldDisabled("sodium-0.5.13.jar.disabled")
        assertTrue(zhOld.contains("sodium-0.5.13.jar.disabled"))
        assertTrue(enOld.contains("sodium-0.5.13.jar.disabled"))
        assertTrue(zhOld.contains("回滚"), "中文应提到回滚：" + zhOld)
        assertTrue(enOld.contains("roll", ignoreCase = true), "英文应提到 roll back：" + enOld)
        assertNotEquals(zhOld, enOld)
        assertEquals(zhOld.trim(), zhOld)
        assertEquals(enOld.trim(), enOld)
    }

    @Test
    fun `后台任务标题中英各一句`() {
        assertEquals("后台任务", UiStringsZhCn.taskBackstageTitle)
        assertEquals("Background task", UiStringsEnUs.taskBackstageTitle)
    }
}
