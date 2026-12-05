package io.github.huang404yan.platypus.core.engine.i18n

/**
 * 一种语言的全部界面文案。
 *
 * 只是一个查表入口，不含任何状态：谁在用哪种语言由界面上那层 CompositionLocal 决定，
 * 这里不记「当前语言」。这样同一个进程里可以同时拿两份（测试要对照两种语言，
 * 关于页以后可能要把界面语言与游戏语言并列展示），也不必为「哪一份是当前的」
 * 造一个进程级变量。
 *
 * [goTo] 是这一层唯一的「带参数」文案：帮助页与快捷键表都要说「去「启动」」，
 * 而两种语言里这句话的结构不一样（中文用书名号包住页面名，英文是 Go to + 引号），
 * 所以不能在外面拼字符串，只能交给实现自己拼。
 */
interface UiStrings {
    /** 取这句话。键都在 [UiText] 里穷举过，取不到这种事不存在。 */
    operator fun get(key: UiText): String

    /** 「去「<某页>」」这种带页面名的句子。 */
    fun goTo(where: String): String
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
    }

    override fun goTo(where: String): String = "去「" + where + "」"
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
    }

    override fun goTo(where: String): String = "Go to “" + where + "”"
}

/** 语言 → 该用哪一份文案。加第三种语言时只改这里的 `when`。 */
object UiTexts {
    fun of(language: LauncherLanguage): UiStrings = when (language) {
        LauncherLanguage.ZH_CN -> UiStringsZhCn
        LauncherLanguage.EN_US -> UiStringsEnUs
    }
}
