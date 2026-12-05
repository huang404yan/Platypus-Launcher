package io.github.huang404yan.platypus.core.engine.i18n

/**
 * 一种语言的全部界面文案。
 *
 * 只是一个查表入口，不含任何状态：谁在用哪种语言由界面上那层 CompositionLocal 决定，
 * 这里不记「当前语言」。这样同一个进程里可以同时拿两份（测试要对照两种语言，
 * 关于页以后可能要把界面语言与游戏语言并列展示），也不必为「哪一份是当前的」
 * 造一个进程级变量。
 *
 * ## 为什么有的句子是 get、有的句子是方法
 *
 * 纯句子走 [get]，带数字的句子走方法。分界线是「在外面拼会不会拼错」：
 *
 * - 中文说「12 个文件」，量词是一个固定字，外面拼也不会错；
 * - 英文得在 `1 file` 与 `12 files` 之间变，单复数在实现里，外面拼必然错；
 * - 「合计 … 个文件 · …」这种句子两种语言的语序还不一样（中文先说合计，
 *   英文把 total 放末尾）。
 *
 * 所以凡是「数字 + 量词 + 单位」凑一句的，一律进这一层当方法，与 [goTo] 同一个理由。
 * 数字的格式化（几位小数、KB 还是 MB）不归这一层：调用方算好了再传进来，
 * 这一层只负责把算好的东西排成一句话。这条界线让翻译的人不用懂字节换算，
 * 也让 formatBytes 只有一份实现。
 */
interface UiStrings {
    /** 取这句话。键都在 [UiText] 里穷举过，取不到这种事不存在。 */
    operator fun get(key: UiText): String

    /** 「去「<某页>」」这种带页面名的句子。 */
    fun goTo(where: String): String

    /** 百宝箱 · 某一类垃圾的现状：「12 个文件 · 3.2 MB」，超上限时补一句。 */
    fun junkLine(files: Int, size: String, truncated: Boolean): String

    /** 百宝箱 · 三类垃圾合计：「合计 12 个文件 · 3.2 MB」。 */
    fun junkSummary(files: Int, size: String, truncated: Boolean): String

    /** 百宝箱 · 空间分析合计：「合计 3.2 MB」，条目被截断时说明这是下限。 */
    fun spaceSummary(size: String, truncated: Boolean): String

    /** 百宝箱 · 空间分析里被折叠掉的条目数：「…另有 3 项更小的没列出。」 */
    fun spaceHidden(count: Int): String

    /** 百宝箱 · 确认对话框正文：「将删除 12 个文件，约 3.2 MB。」 */
    fun confirmBody(files: Int, size: String): String

    /**
     * 百宝箱 · 清理结果的一句话，区分「全清了」「删了一些」「一个没删成」三种。
     *
     * 第三种不会从界面上走到（一个都没删成时 JunkCleaner 报的是 Outcome.Failed，
     * 界面直接显示那条失败原因），但函数留着这条分支：以后若改成部分失败也算成功，
     * 这里就是唯一要动的地方。
     */
    fun cleanResult(deleted: Int, freed: String, failed: Int): String

    /** 百宝箱 · 空间分析顶上那行「根目录：C:/…」。 */
    fun rootPath(path: String): String
}

/** 简体中文。 */
object UiStringsZhCn : UiStrings {

    override fun get(key: UiText): String = when (key) {
        UiText.PAGE_LAUNCH -> "启动"
        UiText.PAGE_DOWNLOAD -> "下载"
        UiText.PAGE_LINK -> "联机"
        UiText.PAGE_SETTINGS -> "设置"
        UiText.PAGE_MORE -> "更多"

        UiText.SUB_VANILLA -> "原版游戏"
        // 「Mod」不是中文，但它是这个圈子里的通用写法，译成「模组」反而要多想一步。
        UiText.SUB_MODS -> "Mod"
        UiText.SUB_MODPACK -> "整合包"
        UiText.SUB_DATAPACKS -> "数据包"
        UiText.SUB_RESOURCEPACKS -> "资源包"
        UiText.SUB_SHADERS -> "光影包"
        UiText.SUB_SERVER -> "服务端"

        UiText.SUB_SETTINGS_LAUNCH -> "启动"
        UiText.SUB_SETTINGS_ACCOUNT -> "账号"
        UiText.SUB_SETTINGS_DOWNLOAD -> "下载"
        UiText.SUB_SETTINGS_SAVES -> "存档"
        UiText.SUB_SETTINGS_UI -> "界面"
        UiText.SUB_SETTINGS_OTHER -> "其他"

        UiText.SUB_HELP -> "帮助"
        UiText.SUB_NEWS -> "新闻"
        UiText.SUB_ABOUT -> "关于与鸣谢"
        UiText.SUB_DIAG -> "诊断"
        UiText.SUB_TOOLBOX -> "百宝箱"

        UiText.GROUP_MORE -> "更多"

        UiText.MODE_FULL -> "完整"
        UiText.MODE_SIMPLE -> "简洁"

        UiText.SHORTCUT_CLOSE_TOP -> "关掉压在最上面的那层（版本选择 / 版本设置）"

        UiText.SHORTCUT_SEARCH -> "搜一搜：实例、模组、页面"

        UiText.GO_INSTANCE_SELECT -> "版本选择"

        UiText.LANGUAGE_TITLE -> "语言"
        UiText.LANGUAGE_NOTE ->
            "只改启动器自己的字，不碰游戏里的语言（那个在「启动」那一页，写进实例的 options.txt）。" +
                "切换立刻生效，不用重启，也不用点保存。"
        UiText.LANGUAGE_FOLLOW_SYSTEM -> "跟随系统"

        UiText.TOOLBOX_TITLE -> "百宝箱"
        UiText.TOOLBOX_INTRO -> "两件事：清掉游戏自己写出来的日志垃圾，看清是哪个目录占着盘。"

        UiText.TOOLBOX_JUNK_TITLE -> "清理游戏垃圾"
        UiText.TOOLBOX_JUNK_HINT ->
            "只删游戏日志、崩溃报告和 Mixin 输出 —— 这三样游戏每次启动都会自己重写。" +
                "存档、模组、配置一个都不碰。"
        UiText.TOOLBOX_JUNK_NO_INSTANCE -> "这个游戏目录下还没有版本，没什么可清的。先去「下载」装一个。"
        UiText.TOOLBOX_JUNK_SCANNING -> "正在数…"
        UiText.TOOLBOX_JUNK_NOT_SCANNED -> "还没扫。"
        UiText.TOOLBOX_JUNK_EMPTY -> "没有可清理的垃圾，已经很干净了。"
        UiText.TOOLBOX_JUNK_SCANNING_SHORT -> "数着…"
        UiText.TOOLBOX_JUNK_RESCAN -> "重新扫"
        UiText.TOOLBOX_JUNK_CLEANING -> "清理中…"
        UiText.TOOLBOX_JUNK_CLEAN -> "清理"
        UiText.TOOLBOX_JUNK_KEEP_NOTE ->
            "日志目录本身会留着，游戏下次启动照常往里写。被游戏占着的文件删不掉，" +
                "清理结果里会如实告诉你几个没删成。"
        UiText.TOOLBOX_JUNK_CANCELLED -> "清理被取消了，一个文件都没动。"
        UiText.TOOLBOX_JUNK_TARGET_MISSING -> "没有这个目录"
        UiText.TOOLBOX_JUNK_TARGET_EMPTY -> "空的"

        UiText.TOOLBOX_SPACE_TITLE -> "空间分析"
        UiText.TOOLBOX_SPACE_HINT -> "游戏根目录下每一项各自占多少，只列最大的几项。只读，不会删任何东西。"
        UiText.TOOLBOX_SPACE_ANALYZING -> "正在算…"
        UiText.TOOLBOX_SPACE_NOT_ANALYZED -> "还没算。"
        UiText.TOOLBOX_SPACE_EMPTY -> "这个目录里没有可统计的东西。可能游戏目录还没建好。"
        UiText.TOOLBOX_SPACE_ANALYZING_SHORT -> "算着…"
        UiText.TOOLBOX_SPACE_REANALYZE -> "重新统计"
        UiText.TOOLBOX_SPACE_FOOTNOTE ->
            "日志与崩溃报告可以在上面「清理游戏垃圾」里删掉；其余目录删了游戏就跑不起来，" +
                "要动请从版本详情里确认它是什么。"

        UiText.TOOLBOX_CONFIRM_TITLE -> "要清掉这些吗"
        UiText.TOOLBOX_CONFIRM_BODY ->
            "删的是 logs（游戏日志）、crash-reports（崩溃报告）和 .mixin.out（Mixin 输出）。" +
                "不会动存档、模组和配置文件。要留着日志排查问题的话，先复制走再清。"
        UiText.TOOLBOX_CONFIRM_DELETE -> "删掉"
        UiText.TOOLBOX_CONFIRM_CANCEL -> "先不清"

        UiText.TOOLBOX_PICKER_LABEL -> "给哪个版本清"
        UiText.TOOLBOX_PICKER_PLACEHOLDER -> "选一个版本"
        UiText.TOOLBOX_LAYOUT_ISOLATED -> "隔离"
        UiText.TOOLBOX_LAYOUT_SHARED -> "共用"

        UiText.TOOLBOX_CLEAN_NOTHING -> "没有可清理的垃圾。"
    }

    override fun goTo(where: String): String = "去「" + where + "」"

    override fun junkLine(files: Int, size: String, truncated: Boolean): String =
        files.toString() + " 个文件 · " + size + if (truncated) "（超过上限）" else ""

    override fun junkSummary(files: Int, size: String, truncated: Boolean): String =
        "合计 " + files + " 个文件 · " + size + if (truncated) "（超过上限，实际更多）" else ""

    override fun spaceSummary(size: String, truncated: Boolean): String =
        "合计 " + size + if (truncated) "（有的目录文件太多，是估的下限）" else ""

    override fun spaceHidden(count: Int): String = "…另有 " + count + " 项更小的没列出。"

    override fun confirmBody(files: Int, size: String): String =
        "将删除 " + files + " 个文件，约 " + size + "。"

    override fun cleanResult(deleted: Int, freed: String, failed: Int): String = when {
        deleted == 0 -> get(UiText.TOOLBOX_CLEAN_NOTHING)
        failed == 0 -> "已清理 " + deleted + " 个文件，释放 " + freed + "。"
        else -> "已清理 " + deleted + " 个文件，释放 " + freed + "；还有 " + failed +
            " 个被占着没删成，关掉游戏再试一次。"
    }

    override fun rootPath(path: String): String = "根目录：" + path
}

/** English. */
object UiStringsEnUs : UiStrings {

    override fun get(key: UiText): String = when (key) {
        UiText.PAGE_LAUNCH -> "Launch"
        UiText.PAGE_DOWNLOAD -> "Download"
        UiText.PAGE_LINK -> "Multiplayer"
        UiText.PAGE_SETTINGS -> "Settings"
        UiText.PAGE_MORE -> "More"

        UiText.SUB_VANILLA -> "Vanilla"
        UiText.SUB_MODS -> "Mods"
        UiText.SUB_MODPACK -> "Modpacks"
        UiText.SUB_DATAPACKS -> "Data Packs"
        UiText.SUB_RESOURCEPACKS -> "Resource Packs"
        UiText.SUB_SHADERS -> "Shaders"
        UiText.SUB_SERVER -> "Server"

        UiText.SUB_SETTINGS_LAUNCH -> "Launch"
        UiText.SUB_SETTINGS_ACCOUNT -> "Account"
        UiText.SUB_SETTINGS_DOWNLOAD -> "Download"
        UiText.SUB_SETTINGS_SAVES -> "Saves"
        UiText.SUB_SETTINGS_UI -> "Interface"
        UiText.SUB_SETTINGS_OTHER -> "Other"

        UiText.SUB_HELP -> "Help"
        UiText.SUB_NEWS -> "News"
        UiText.SUB_ABOUT -> "About"
        UiText.SUB_DIAG -> "Diagnostics"
        UiText.SUB_TOOLBOX -> "Toolbox"

        UiText.GROUP_MORE -> "More"

        UiText.MODE_FULL -> "Full"
        UiText.MODE_SIMPLE -> "Simple"

        UiText.SHORTCUT_CLOSE_TOP -> "Close the layer on top (version picker / version settings)"

        UiText.SHORTCUT_SEARCH -> "Search instances, mods and pages"

        UiText.GO_INSTANCE_SELECT -> "Version picker"

        UiText.LANGUAGE_TITLE -> "Language"
        UiText.LANGUAGE_NOTE ->
            "Changes only the launcher's own text, not the in-game language " +
                "(that one is under Launch and goes into the instance's options.txt). " +
                "Switching takes effect immediately — no restart, no save button."
        UiText.LANGUAGE_FOLLOW_SYSTEM -> "Follow system"

        UiText.TOOLBOX_TITLE -> "Toolbox"
        UiText.TOOLBOX_INTRO ->
            "Two jobs: clear out the log litter the game writes itself, and see which folder is eating the disk."

        UiText.TOOLBOX_JUNK_TITLE -> "Clear game junk"
        UiText.TOOLBOX_JUNK_HINT ->
            "Only logs, crash reports and Mixin output — the game rewrites all three on every launch. " +
                "Saves, mods and configs are not touched."
        UiText.TOOLBOX_JUNK_NO_INSTANCE ->
            "No versions under this game folder yet, so there is nothing to clear. Install one from Download first."
        UiText.TOOLBOX_JUNK_SCANNING -> "Counting…"
        UiText.TOOLBOX_JUNK_NOT_SCANNED -> "Not scanned yet."
        UiText.TOOLBOX_JUNK_EMPTY -> "Nothing to clear — already clean."
        UiText.TOOLBOX_JUNK_SCANNING_SHORT -> "Counting…"
        UiText.TOOLBOX_JUNK_RESCAN -> "Scan again"
        UiText.TOOLBOX_JUNK_CLEANING -> "Clearing…"
        UiText.TOOLBOX_JUNK_CLEAN -> "Clear"
        UiText.TOOLBOX_JUNK_KEEP_NOTE ->
            "The log folders stay where they are; the game keeps writing into them. " +
                "Files the game still holds open cannot be deleted — the result says exactly how many were left behind."
        UiText.TOOLBOX_JUNK_CANCELLED -> "Clearing cancelled — no file was touched."
        UiText.TOOLBOX_JUNK_TARGET_MISSING -> "Folder not present"
        UiText.TOOLBOX_JUNK_TARGET_EMPTY -> "Empty"

        UiText.TOOLBOX_SPACE_TITLE -> "Disk usage"
        UiText.TOOLBOX_SPACE_HINT ->
            "How much each item under the game root takes, biggest few only. Read-only — nothing gets deleted."
        UiText.TOOLBOX_SPACE_ANALYZING -> "Measuring…"
        UiText.TOOLBOX_SPACE_NOT_ANALYZED -> "Not measured yet."
        UiText.TOOLBOX_SPACE_EMPTY -> "Nothing to measure here. The game folder may not be set up yet."
        UiText.TOOLBOX_SPACE_ANALYZING_SHORT -> "Measuring…"
        UiText.TOOLBOX_SPACE_REANALYZE -> "Measure again"
        UiText.TOOLBOX_SPACE_FOOTNOTE ->
            "Logs and crash reports can go through Clear game junk above; anything else stops the game " +
                "from starting, so check the version details first to see what it is."

        UiText.TOOLBOX_CONFIRM_TITLE -> "Clear these?"
        UiText.TOOLBOX_CONFIRM_BODY ->
            "This deletes logs, crash-reports and .mixin.out (Mixin output). " +
                "Saves, mods and config files are left alone. " +
                "If you want the logs for troubleshooting, copy them somewhere first."
        UiText.TOOLBOX_CONFIRM_DELETE -> "Delete"
        UiText.TOOLBOX_CONFIRM_CANCEL -> "Keep them"

        UiText.TOOLBOX_PICKER_LABEL -> "Clear for which version"
        UiText.TOOLBOX_PICKER_PLACEHOLDER -> "Pick a version"
        UiText.TOOLBOX_LAYOUT_ISOLATED -> "Isolated"
        UiText.TOOLBOX_LAYOUT_SHARED -> "Shared"

        UiText.TOOLBOX_CLEAN_NOTHING -> "Nothing to clear."
    }

    override fun goTo(where: String): String = "Go to “" + where + "”"

    override fun junkLine(files: Int, size: String, truncated: Boolean): String =
        countOf(files, "file") + " · " + size + if (truncated) " (over the cap)" else ""

    override fun junkSummary(files: Int, size: String, truncated: Boolean): String =
        countOf(files, "file") + " · " + size + " total" +
            if (truncated) " (over the cap, there may be more)" else ""

    override fun spaceSummary(size: String, truncated: Boolean): String =
        size + " total" + if (truncated) " (some folders hold too many files, this is a lower bound)" else ""

    override fun spaceHidden(count: Int): String =
        "…plus " + countOf(count, "smaller item") + " not listed."

    override fun confirmBody(files: Int, size: String): String =
        "This deletes " + countOf(files, "file") + ", about " + size + "."

    override fun cleanResult(deleted: Int, freed: String, failed: Int): String = when {
        deleted == 0 -> get(UiText.TOOLBOX_CLEAN_NOTHING)
        failed == 0 -> "Cleared " + countOf(deleted, "file") + " and freed " + freed + "."
        else -> "Cleared " + countOf(deleted, "file") + " and freed " + freed + "; " +
            countOf(failed, "file") + (if (failed == 1) " was" else " were") +
            " held open by the game and left in place — close it and try again."
    }

    override fun rootPath(path: String): String = "Root: " + path

    /** 「1 file」「12 files」—— 单复数只在这里处理一次。 */
    private fun countOf(count: Int, noun: String): String =
        count.toString() + " " + if (count == 1) noun else pluralOf(noun)

    private fun pluralOf(noun: String): String = when (noun) {
        "file" -> "files"
        "smaller item" -> "smaller items"
        else -> noun + "s"
    }
}

/** 语言 → 该用哪一份文案。加第三种语言时只改这里的 `when`。 */
object UiTexts {
    fun of(language: LauncherLanguage): UiStrings = when (language) {
        LauncherLanguage.ZH_CN -> UiStringsZhCn
        LauncherLanguage.EN_US -> UiStringsEnUs
    }
}
