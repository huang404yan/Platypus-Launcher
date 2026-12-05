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

    /** 设置页 · 保存结果一句话：成功，加上被夹回允许区间的几项，末尾可能跟一句提醒。 */
    fun savedNote(
        memoryClamped: Triple<Int, Int, Int>?,
        hoursClamped: Triple<Int, Int, Int>?,
        keepClamped: Triple<Int, Int, Int>?,
        problem: String?,
    ): String

    /** 设置页 · 导入解析成功但写盘失败：要把「文件不对」与「盘写不进去」分开说。 */
    fun importSaveFailed(reason: String): String

    /** 设置页 · CurseForge 的 Key 存好了，只露出前几位。 */
    fun curseKeySaved(prefix: String): String

    /** 设置页 · 服务地址存好了。 */
    fun serverBaseSaved(base: String): String

    /** 设置页 · 其他：上次保存的时刻。 */
    fun lastSavedAt(stamp: String): String

    /** 设置 · 启动：自动内存那一行，说明本机物理内存算出来是多少。 */
    fun memoryAutoLine(totalGb: Int, autoMb: Int, preset: String, percent: Int): String

    /** 设置 · 启动：读不到物理内存时那一行。 */
    fun memoryNoTotalLine(autoMb: Int): String

    /** 设置 · 启动：手动模式下范围那一段。 */
    fun memoryManualHint(minMb: Int, maxMb: Int): String

    /** 设置 · 启动：游戏语言跟着系统时那一句。 */
    fun gameLanguageFollowLine(code: String, label: String): String

    /** 设置 · 启动：游戏语言固定成某种时那一句。 */
    fun gameLanguageFixedLine(code: String, label: String): String

    /** 设置 · 下载：同时下几个文件那张卡的说明，末尾带上限。 */
    fun connectionsHint(max: Int): String

    /** 设置 · 下载：自动档那一行的标题。 */
    fun connectionsAutoTitle(default: Int): String

    /** 设置 · 下载：现在到底开几条。 */
    fun connectionsNowLine(auto: Boolean, default: Int, current: Int): String

    /** 设置 · 下载：测速之后建议改哪条源。 */
    fun probeSuggestion(label: String): String

    /** 设置 · 下载：长任务并发那张卡的说明，末尾带默认值。 */
    fun parallelHint(default: Int): String

    /** 设置 · 下载：现在到底能同时跑几个。 */
    fun parallelNowLine(count: Int): String

    /** 设置 · 存档：备份间隔的说明，带区间与默认值。 */
    fun savesIntervalHint(minHours: Int, maxHours: Int, defaultHours: Int): String

    /** 设置 · 存档：保留份数的说明，带默认值。 */
    fun savesKeepHint(defaultKeep: Int): String

    /** 设置 · 其他：便携模式关着时怎么打开，顺带把启动器目录念出来。 */
    fun portableOffHowto(launcherDir: String): String

    /** 设置 · 失败提示：前缀与具体原因拼接，中文冒号后直接接，英文要补一个空格。 */
    fun failureLine(prefix: String, detail: String): String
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

        UiText.SETTINGS_SAVED -> "已保存。"
        UiText.SETTINGS_LAUNCH_LANGUAGE_HINT ->
            "游戏里的语言。进游戏之前写进 options.txt，第一次进世界就是中文（或者你选的那个）；" +
                "游戏里自己改过之后以你改的为准。跟随系统的话，这里显示的就是系统会写成的那个代码。"

        UiText.SETTINGS_TITLE -> "设置"
        UiText.SETTINGS_NO_BACKEND -> "后端未装配：设置页需要桌面端注入设置存储实现。"
        UiText.SETTINGS_NO_STORE -> "当前后端没有提供设置存储，设置项不可用。"
        UiText.SETTINGS_INTRO ->
            "这里的改动会存成一份 JSON，下次打开程序还在。" +
            "某一版要单独设内存，去那张卡片的「版本设置」改。"
        UiText.SETTINGS_INT_MEMORY -> "默认内存要填整数，单位 MB。"
        UiText.SETTINGS_INT_HOURS -> "自动备份的间隔要填整数，单位小时。"
        UiText.SETTINGS_INT_KEEP -> "自动备份的保留份数要填整数。"
        UiText.SETTINGS_SAVE_FAILED -> "保存失败："
        UiText.SETTINGS_OFFLINE_SWITCHED -> "已改用离线模式。"
        UiText.SETTINGS_ACCOUNT_ACTIVE -> "启动游戏时会用这个账号。"
        UiText.SETTINGS_FAIL_ACCOUNT -> "账号选择没能存下来："
        UiText.SETTINGS_FAIL_CLIENT_ID -> "Client ID 没能存下来："
        UiText.SETTINGS_FAIL_THEME -> "配色没能存下来："
        UiText.SETTINGS_FAIL_UI_MODE -> "界面模式没能存下来："
        UiText.SETTINGS_FAIL_LANGUAGE -> "界面语言没能存下来："
        UiText.SETTINGS_FAIL_UI_SCALE -> "界面缩放没能存下来："
        UiText.SETTINGS_FAIL_CONNECTIONS -> "下载连接数没能存下来："
        UiText.SETTINGS_FAIL_PARALLEL -> "长任务并发数没能存下来："
        UiText.SETTINGS_FAIL_TRAY -> "托盘开关没能存下来："
        UiText.SETTINGS_TRAY_ON_NOTICE ->
            "以后点「×」会收进通知区，游戏与下载照常跑；" +
            "想彻底退出就在托盘图标上右键选「退出」。"
        UiText.SETTINGS_TRAY_OFF_NOTICE -> "以后点「×」就是直接退出，托盘图标已经卸掉。"
        UiText.SETTINGS_RESET_FILLED -> "已填回默认值，点「保存」才生效。"
        UiText.SETTINGS_EXPORT_TITLE -> "导出设置到"
        UiText.SETTINGS_EXPORT_FAILED -> "没导成："
        UiText.SETTINGS_EXPORT_CANCELLED -> "导出被取消了，没有写任何文件。"
        UiText.SETTINGS_IMPORT_TITLE -> "选一份设置文件"
        UiText.SETTINGS_IMPORT_FAILED -> "没导进来："
        UiText.SETTINGS_IMPORT_CANCELLED -> "导入被取消了，设置没动。"
        UiText.SETTINGS_CURSE_CLEARED -> "已清空 CurseForge 的 Key。导出 CurseForge 包时不再查文件归属，文件全部打进包里。"
        UiText.SETTINGS_SERVER_BAD -> "这个地址不认：要写成 http:// 或 https:// 开头的完整地址，例如 https://你的镜像/。"
        UiText.SETTINGS_SERVER_CLEARED -> "已清空服务地址。下载与搜索都停用，界面照旧能看，只是没有内容。"
        UiText.SETTINGS_FAIL_SERVER -> "服务地址没能存下来："
        UiText.SETTINGS_FAIL_SOURCE -> "下载源没能存下来："
        UiText.SETTINGS_SAVE -> "保存"
        UiText.SETTINGS_RESET -> "填回默认值"
        UiText.SETTINGS_LAUNCH_ROOT_TITLE -> "默认游戏目录"
        UiText.SETTINGS_LAUNCH_ROOT_HINT ->
            "启动页与版本选择会用它做初值；下载页也默认往这里装。" +
            "留空表示每次按系统默认位置猜。"
        UiText.SETTINGS_LAUNCH_ROOT_LABEL -> "游戏目录（.minecraft）"
        UiText.SETTINGS_LAUNCH_ROOT_PLACEHOLDER -> "例如 C:\\Users\\你\\.minecraft"
        UiText.SETTINGS_LAUNCH_ROOT_PICK_TITLE -> "选择游戏目录"
        UiText.SETTINGS_LAUNCH_PICK -> "选择…"
        UiText.SETTINGS_LAUNCH_MEMORY_TITLE -> "默认内存"
        UiText.SETTINGS_LAUNCH_MEMORY_HINT ->
            "新建实例时用这个数。标着「跟随默认」的实例也跟着它走 —— 在这里改一次，" +
            "那些实例一起变；在版本卡片或「版本设置」里把滑条拖到别的数，就改成单独设了。" +
            "默认按本机物理内存算，不想要就关掉开关自己拖。"
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO -> "自动（按物理内存算）"
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO_HINT ->
            "自动按物理内存的四成算，按 128 MB 取整、最多到物理内存减 1 GB。" +
            "要固定一个数就把上面这个开关关掉，滑条跟着亮起来。"
        UiText.SETTINGS_LAUNCH_ISOLATION_TITLE -> "新建实例默认隔离"
        UiText.SETTINGS_LAUNCH_ISOLATION_HINT ->
            "刚装好的版本按这个来：开着，每一版自己一份 mods/、saves/、options.txt；" +
            "关掉，所有版本共用游戏根目录那一份。单个版本要例外，去它的「版本设置 → 高级 → 版本隔离」" +
            "把「跟随设置里的默认」关掉再改。"
        UiText.SETTINGS_LAUNCH_ISOLATION_ON -> "默认开隔离"
        UiText.SETTINGS_LAUNCH_ISOLATION_ON_NOTE -> "新装的实例默认各管各的。已经装好的不受影响 —— 它们记着自己的值。"
        UiText.SETTINGS_LAUNCH_ISOLATION_OFF_NOTE -> "新装的实例默认共用游戏根目录。整体包（mods/ 平铺在根目录）用这种更省事。"
        UiText.SETTINGS_LAUNCH_LANGUAGE_TITLE -> "游戏语言"
        UiText.SETTINGS_LAUNCH_LANGUAGE_FOLLOW -> "跟随系统语言"
        UiText.SETTINGS_DL_SERVER_TITLE -> "服务地址"
        UiText.SETTINGS_DL_SERVER_HINT -> "这个包不带下载与搜索服务。填一个镜像根地址，版本清单、加载器、模组搜索都从它拼。"
        UiText.SETTINGS_DL_SERVER_LABEL -> "镜像根地址"
        UiText.SETTINGS_DL_SERVER_PLACEHOLDER -> "例如 https://你的镜像/"
        UiText.SETTINGS_DL_SERVER_SAVE -> "保存地址"
        UiText.SETTINGS_DL_SERVER_CLEAR -> "清掉"
        UiText.SETTINGS_DL_SERVER_CONVENTION ->
            "约定：这个根替代所有官方主机，路径照抄 BMCLAPI 的布局。填 https://mirror.example.com，" +
            "版本清单就取 /mc/game/version_manifest_v2.json，资源文件取 /<前两位>/<sha1>。" +
            "也就是说填的人要自备一个能代理这些上游站的镜像，不填就什么都下载不了。"
        UiText.SETTINGS_DL_SERVER_MISSING -> "现在还没填，所以下载页与模组搜索都是空的 —— 这不是坏了。"
        UiText.SETTINGS_DL_SOURCE_TITLE -> "下载源"
        UiText.SETTINGS_DL_SOURCE_HINT ->
            "影响所有下载：游戏本体、模组、整合包、Java、服务端。" +
            "改完立刻生效，下次下载就按新顺序走。"
        UiText.SETTINGS_DL_PROBE_TITLE -> "测一下哪条源快"
        UiText.SETTINGS_DL_PROBE_HINT ->
            "在这台机器、这个时段各取一小段版本清单，看哪条真的快。" +
            "镜像不是永远快：实测过同一台机器上它从 8 秒掉到 200 毫秒，" +
            "这段时间里「优先国内镜像」反而是拖累。只读 256 KB，不会真去下游戏。"
        UiText.SETTINGS_DL_PROBE_START -> "开始测速"
        UiText.SETTINGS_DL_PROBE_RUNNING -> "正在测…"
        UiText.SETTINGS_DL_PROBE_EPHEMERAL -> "刚刚测的，关掉这一页就没了。"
        UiText.SETTINGS_DL_PROBE_NO_CANDIDATE -> "这个包没带现成的下载地址，先把上面那个服务地址填上，再来测。"
        UiText.SETTINGS_DL_PROBE_BOTH_FAILED -> "两条都没测成。可能是这会儿网络不通，也可能镜像暂时对这台机器限速了 —— 隔一会儿再试一次。"
        UiText.SETTINGS_DL_PROBE_APPLY -> "照这个改"
        UiText.SETTINGS_DL_PROBE_ALREADY -> "现在就是这个"
        UiText.SETTINGS_DL_PROBE_FOOTNOTE ->
            "测出来的数只代表刚才那一下：镜像会按 IP 限速，" +
            "不同时段能差十倍。真要判断，隔一会儿再测一次看看是不是同一个结论。"
        UiText.SETTINGS_DL_CONN_TITLE -> "同时下几个文件"
        UiText.SETTINGS_DL_CONN_AUTO_HINT -> "跟着代码里那套默认走。单独调过之后想退回，把上面开关打开就行。"
        UiText.SETTINGS_DL_CONN_SCOPE ->
            "这一项只管「同时下几个文件」。单个文件内部的分段不开放调整：" +
            "实测国内镜像对多段并发很敏感，段数开大反而慢，那个数写在下载器里不让人改。"
        UiText.SETTINGS_DL_PAR_TITLE -> "同时进行几个长任务"
        UiText.SETTINGS_DL_PAR_SCOPE ->
            "更高不开放：这三件事都要解压大量小文件，同时开太多反而互相抢盘。" +
            "真需要同时装很多个，先装完一个再点下一个，中间不用等它跑完。"
        UiText.SETTINGS_DL_MIRROR_TITLE -> "镜像到底是什么"
        UiText.SETTINGS_DL_MIRROR_HINT ->
            "镜像不是另一份内容，是同一批文件的另一台服务器。下载器按文件名与 sha1 校验，" +
            "镜像给的东西对不上就会被判失败并退回官方源，不会装上一个坏文件。"
        UiText.SETTINGS_DL_MIRROR_SHELL ->
            "游戏本体、libraries、assets 都走上面填的那个根。模组与整合包本来就是从 " +
            "Modrinth / CurseForge 直接下，这一项对它们没有影响。"
        UiText.SETTINGS_DL_MIRROR_FULL ->
            "游戏本体、libraries、assets 都走上面选的那条源。" +
            "模组与整合包本来就是从 Modrinth / CurseForge 直接下，没有国内镜像可用，" +
            "这一项对它们没有影响。"
        UiText.SETTINGS_DL_CURSE_TITLE -> "CurseForge API Key（可选）"
        UiText.SETTINGS_DL_CURSE_HINT ->
            "只在导出 CurseForge 格式的整合包时用到：靠它把包里的文件对上「哪个项目的哪个文件」，" +
            "写进 manifest.json 的 files 列表。不填也能导出，只是那份列表空着。"
        UiText.SETTINGS_DL_CURSE_LABEL -> "API Key"
        UiText.SETTINGS_DL_CURSE_PLACEHOLDER -> "粘贴 CurseForge 后台给你的那串字符"
        UiText.SETTINGS_DL_CURSE_SAVE -> "保存 Key"
        UiText.SETTINGS_DL_CURSE_WHY ->
            "为什么不内置一个：这个 Key 会随源码一起公开，轻则被刷爆额度，重则整个应用被封。" +
            "去 CurseForge 开发者后台（docs.curseforge.com 里的「Get an API key」）免费申请一个，填一次就行。" +
            "它只存在本机的设置文件里，不进安装包、不进仓库。"
        UiText.SETTINGS_PROBE_FASTEST -> "最快"
        UiText.SETTINGS_PROBE_MIRROR -> "国内镜像"
        UiText.SETTINGS_PROBE_HOME -> "官网"
        UiText.SETTINGS_PROBE_OFFICIAL -> "官方源"
        UiText.SETTINGS_SAVES_TITLE -> "自动备份存档"
        UiText.SETTINGS_SAVES_HINT ->
            "每次游戏正常退出后，把该备份的世界打成一个 zip 放进 platypus/saves-backup。" +
            "改完点下面的「保存」才生效。"
        UiText.SETTINGS_SAVES_ON -> "开"
        UiText.SETTINGS_SAVES_OFF_NOTE -> "关掉之后一份都不会自动备；手动备份（实例详情 → 存档与备份）不受影响。"
        UiText.SETTINGS_SAVES_INTERVAL_LABEL -> "间隔（小时）"
        UiText.SETTINGS_SAVES_KEEP_LABEL -> "每个世界留几份"
        UiText.SETTINGS_SAVES_WHEN_TITLE -> "什么时候备、备哪些"
        UiText.SETTINGS_SAVES_WHEN_HINT -> "这几条是刻意这么定的，不是漏了。"
        UiText.SETTINGS_SAVES_WHEN_TIME -> "时机"
        UiText.SETTINGS_SAVES_WHEN_TIME_NOTE -> "游戏正常退出之后；崩在启动阶段没进世界的那种不算，那时存档没变"
        UiText.SETTINGS_SAVES_WHEN_RULE -> "判据"
        UiText.SETTINGS_SAVES_WHEN_RULE_NOTE -> "按每个世界各自的「上次备份时间」算，不是全局一次 —— 新开的世界第一次就备"
        UiText.SETTINGS_SAVES_WHEN_SKIP -> "跳过"
        UiText.SETTINGS_SAVES_WHEN_SKIP_NOTE -> "目录里读不出 level.dat 的、文件数为 0 的（空目录）"
        UiText.SETTINGS_SAVES_WHEN_FAIL -> "失败"
        UiText.SETTINGS_SAVES_WHEN_FAIL_NOTE -> "某个世界备份失败只影响它自己，其余照备；失败时不会删它的旧备份"
        UiText.SETTINGS_SAVES_WHEN_RESTORE -> "还原"
        UiText.SETTINGS_SAVES_WHEN_RESTORE_NOTE -> "实例详情 →「存档与备份」里能看到并还原自动备份出来的 zip"
        UiText.SETTINGS_SAVES_TODO_TITLE -> "还没做的"
        UiText.SETTINGS_SAVES_TODO_HINT -> "没做的不摆控件。"
        UiText.SETTINGS_SAVES_TODO_TIMER -> "定时"
        UiText.SETTINGS_SAVES_TODO_TIMER_NOTE -> "只有「退出游戏后」这一个触发点，没有后台定时器 —— 启动器关着的时候不该在背后动文件"
        UiText.SETTINGS_SAVES_TODO_CLOUD -> "云备份"
        UiText.SETTINGS_SAVES_TODO_CLOUD_NOTE -> "只备到本机 platypus/saves-backup，没有上传"
        UiText.SETTINGS_SAVES_TODO_WHOLE -> "整目录"
        UiText.SETTINGS_SAVES_TODO_WHOLE_NOTE -> "一个世界一个 zip，不能把整个 saves/ 一次打包"
        UiText.SETTINGS_UI_THEME_TITLE -> "配色"
        UiText.SETTINGS_UI_THEME_HINT ->
            "「跟随系统」按你系统的深浅色挑：系统是深色走护眼的深色，系统是浅色走亮一点的蓝橙。" +
            "手动选过就记住你的选择，不再看系统。" +
            "改完立刻生效并记下来，这一页没有「保存」按钮。"
        UiText.SETTINGS_UI_THEME_TITLEBAR ->
            "窗口标题栏跟着当前这套配色换深浅：深色配色配深色标题栏，" +
            "浅色配色配浅色，切完立刻跟上。"
        UiText.SETTINGS_UI_MODE_TITLE -> "界面模式"
        UiText.SETTINGS_UI_MODE_HINT ->
            "两档看的是一份东西，只是收起来多少不一样。简洁模式把不常用的二级项收进「更多」，" +
            "启动页与版本设置页里也少几块；切回完整模式原样都在，盘上的实例、存档、模组一个字节不动。" +
            "改完立刻生效并记下来，这一页同样没有「保存」按钮。"
        UiText.SETTINGS_UI_MODE_FULL_NOTE -> "二级项全平铺；启动页能改目录、Java、内存；版本设置里有「高级」与「导出」"
        UiText.SETTINGS_UI_MODE_SIMPLE_NOTE -> "不常用的二级项收进「更多」；启动页只留身份、版本、启动；导出收成总览一行"
        UiText.SETTINGS_UI_SCALE_TITLE -> "界面缩放"
        UiText.SETTINGS_UI_SCALE_HINT ->
            "把整个启动器按比例放大或缩小，小屏幕看不清、大屏幕嫌空都能调。" +
            "系统自己的缩放不受影响，这一格是叠在它上面的：选 100% 就等于完全听系统的。" +
            "改完立刻生效并记下来，这一页没有「保存」按钮。"
        UiText.SETTINGS_UI_SCALE_RESET -> "恢复 100%"
        UiText.SETTINGS_UI_SCALE_SCOPE -> "只改大小，不改布局：简洁模式收起来的那些东西不会因为放大就露出来。"
        UiText.SETTINGS_UI_MOTION_TITLE -> "动效"
        UiText.SETTINGS_UI_MOTION_HINT ->
            "动效跟着上面那档模式走：简洁模式不留过渡（它同时当性能档用），" +
            "完整模式保留换页、副页面入栈那点过渡。原来那格「少动一点」已经去掉 —— " +
            "两个开关叠在一起，勾哪个都看不出差别，还容易以为没生效。改完立刻生效并记下来。"
        UiText.SETTINGS_UI_MOTION_SIMPLE -> "当前：简洁模式，界面切换与提示直接到位，不跑过渡动画。"
        UiText.SETTINGS_UI_MOTION_FULL -> "当前：完整模式，换页与副页面入栈带一点过渡。"
        UiText.SETTINGS_UI_TRAY_TITLE -> "关窗口时"
        UiText.SETTINGS_UI_TRAY_HINT ->
            "默认是「关了就是关了」：点右上角的 ×，进程结束，下载与游戏一并停下。" +
            "勾上这一格才会装上通知区那个图标，× 变成收起 —— 适合挂机下载或者把游戏留在后台的人。" +
            "开关本身也立刻落盘，关掉时托盘图标会当场卸掉，不留一个看不见的进程。"
        UiText.SETTINGS_UI_TRAY_ON -> "收进通知区"
        UiText.SETTINGS_UI_TRAY_ON_NOTE -> "已打开：× 只是把窗口收起来。要连进程一起退，在通知区图标上右键选「退出」。"
        UiText.SETTINGS_UI_TRAY_OFF_NOTE -> "已关闭：× 直接退出，不在通知区留图标。"
        UiText.SETTINGS_UI_KEYS_TITLE -> "键盘"
        UiText.SETTINGS_UI_KEYS_HINT ->
            "不管焦点停在哪，这些组合键都直接生效。表格是从顶栏那五项生成的，" +
            "以后加页面会自动多一行，不会出现「这里还写着旧顺序」的情况。"
        UiText.SETTINGS_UI_TODO_TITLE -> "还没做的"
        UiText.SETTINGS_UI_TODO_HINT -> "没做的不摆控件。"
        UiText.SETTINGS_UI_TODO_FONT -> "字号"
        UiText.SETTINGS_UI_TODO_FONT_NOTE -> "Material 3 默认五档，未提供整体缩放"
        UiText.SETTINGS_UI_TODO_NAV -> "导航"
        UiText.SETTINGS_UI_TODO_NAV_NOTE -> "左侧一级栏 + 选中项的二级项；二级项的选中状态随页面切换保留到本次运行结束"
        UiText.SETTINGS_UI_TODO_I18N -> "翻译范围"
        UiText.SETTINGS_UI_TODO_I18N_NOTE -> "导航、百宝箱与这一页已经是双语的；其余页面的正文仍是中文，一批一批往后搬"
        UiText.SETTINGS_OTHER_FILE_TITLE -> "设置文件"
        UiText.SETTINGS_OTHER_FILE_HINT -> "纯 JSON，可以直接用编辑器改；改坏了删掉它就会回到默认值。"
        UiText.SETTINGS_OTHER_NO_PATH -> "还没读到路径（可能是后端把设置存在别处）。"
        UiText.SETTINGS_OTHER_NEVER_SAVED -> "这次运行还没保存过。"
        UiText.SETTINGS_OTHER_MOVE_TITLE -> "换机迁移"
        UiText.SETTINGS_OTHER_MOVE_HINT ->
            "把这一份设置导成一个 JSON 文件带到别的机器上，或者从别人给的 JSON 里把偏好导过来。" +
            "导的是盘上那一份，这一页还没点保存的改动不跟走；账号、应用 ID、CurseForge Key 不在文件里。"
        UiText.SETTINGS_OTHER_EXPORT -> "导出设置…"
        UiText.SETTINGS_OTHER_IMPORT -> "导入设置…"
        UiText.SETTINGS_OTHER_BUSY -> "正在读写文件…"
        UiText.SETTINGS_OTHER_RESET_TITLE -> "恢复默认值"
        UiText.SETTINGS_OTHER_RESET_HINT -> "只是把输入框填回默认，要点「保存」才写进文件。"
        UiText.SETTINGS_PORTABLE_TITLE -> "便携模式"
        UiText.SETTINGS_PORTABLE_ON_HINT ->
            "这一份启动器不往系统用户目录写东西：设置、账号、实例清单都在下面这个目录里，" +
            "跟着启动器文件夹一起搬走或删掉。"
        UiText.SETTINGS_PORTABLE_DATA_DIR -> "数据目录"
        UiText.SETTINGS_PORTABLE_ON_HOWTO ->
            "想换回常规位置：关掉程序，删掉启动器目录里的 portable.txt（或取消环境变量 " +
            "PLATYPUS_PORTABLE）再打开。已经写在这份目录里的东西不会自己搬回去。"
        UiText.SETTINGS_PORTABLE_OFF_HINT -> "把启动器和它的数据装在一个文件夹里，不往 %APPDATA% 写东西，拷到 U 盘就能带走。"
        UiText.SETTINGS_PORTABLE_OFF_NOW -> "现在没用便携模式：设置、账号、实例清单放在游戏目录下的 platypus/ 里。"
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

    override fun savedNote(
        memoryClamped: Triple<Int, Int, Int>?,
        hoursClamped: Triple<Int, Int, Int>?,
        keepClamped: Triple<Int, Int, Int>?,
        problem: String?,
    ): String = buildString {
        append(get(UiText.SETTINGS_SAVED))
        if (memoryClamped != null) {
            append("默认内存按允许范围（" + memoryClamped.first + "–" + memoryClamped.second +
                " MB）改成了 " + memoryClamped.third + " MB。")
        }
        if (hoursClamped != null) {
            append("备份间隔按允许范围（" + hoursClamped.first + "–" + hoursClamped.second +
                " 小时）改成了 " + hoursClamped.third + " 小时。")
        }
        if (keepClamped != null) {
            append("保留份数按允许范围（" + keepClamped.first + "–" + keepClamped.second +
                "）改成了 " + keepClamped.third + " 份。")
        }
        if (problem != null) append("注意：").append(problem)
    }

    override fun importSaveFailed(reason: String): String =
        "设置读出来了，但没写进去：" + reason + " 这些改动没有生效，可以稍后再点一次导入。"

    override fun curseKeySaved(prefix: String): String =
        "CurseForge 的 Key 已保存（" + prefix + "…）。导出 CurseForge 包时会用它查文件归属。"

    override fun serverBaseSaved(base: String): String =
        "服务地址已保存：" + base + "。下载与搜索从这一刻起走它。"

    override fun lastSavedAt(stamp: String): String = "上次保存：" + stamp

    override fun memoryAutoLine(totalGb: Int, autoMb: Int, preset: String, percent: Int): String =
        "本机物理内存约 " + totalGb + " GB，自动值 " + autoMb + " MB（" + preset + "，" + percent + "%）。"

    override fun memoryNoTotalLine(autoMb: Int): String =
        "读不到本机物理内存，自动值退回 " + autoMb + " MB。"

    override fun memoryManualHint(minMb: Int, maxMb: Int): String =
        "范围 " + minMb + "–" + maxMb + " MB，按 128 MB 一档；" +
            "上限再看本机物理内存收窄（留 1 GB 给系统）。下面那排是常停的几档，点一下就跳过去。"

    override fun gameLanguageFollowLine(code: String, label: String): String =
        "现在跟随系统语言：这台电脑会写成 " + code + "（" + label + "）。" +
            "改这条只在进游戏那一刻生效，游戏里自己再改一次以你改的为准。"

    override fun gameLanguageFixedLine(code: String, label: String): String =
        "现在固定用 " + code + "（" + label + "）。"

    override fun connectionsHint(max: Int): String =
        "一次装多少个文件并发下。调大能压满带宽，但开过头会让镜像把这一批请求当抓取限流 —— " +
            "反而比默认还慢，所以上限只到 " + max + "。"

    override fun connectionsAutoTitle(default: Int): String = "自动（" + default + " 条）"

    override fun connectionsNowLine(auto: Boolean, default: Int, current: Int): String =
        if (auto) "现在是自动：" + default + " 条。" else "现在是 " + current + " 条。"

    override fun probeSuggestion(label: String): String = "按这次的结果，建议用「" + label + "」。"

    override fun parallelHint(default: Int): String =
        "一键安装、整合包导入、服务端安装共用这一个上限。默认 " + default + " 个：" +
            "两三个包一起装时能同时跑，再往上开的意义不大 —— " +
            "它们读的是同一块盘、走的是同一条网，真正卡住的是那两样。"

    override fun parallelNowLine(count: Int): String =
        if (count <= 1) {
            "现在是 " + count + " 个：第二个会被挡住，提示「等它结束再试」。"
        } else {
            "现在是 " + count + " 个：多出来的那件会立刻被挡住并说明原因，不会排队等着。"
        }

    override fun savesIntervalHint(minHours: Int, maxHours: Int, defaultHours: Int): String =
        minHours.toString() + "–" + maxHours + " 小时。默认 " + defaultHours +
            " 小时：一天玩一次的人第二天就会有一份新的。"

    override fun savesKeepHint(defaultKeep: Int): String =
        "按世界分别算，不是所有世界一共几张。超出时从最旧的那份开始删，" +
            "最新那份永远留着。默认 " + defaultKeep + " 份。"

    override fun portableOffHowto(launcherDir: String): String =
        "想开：在启动器目录" + (if (launcherDir.isBlank()) "" else "（" + launcherDir + "）") +
            "里新建一个空的 portable.txt，重开程序。之后设置、账号、实例清单会写到那下面的 data/ 里 —— " +
            "已经写在别处的不搬，所以先用便携模式跑一次确认没问题，再考虑清理旧位置。"

    override fun failureLine(prefix: String, detail: String): String = prefix + detail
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

        UiText.SETTINGS_SAVED -> "Saved."
        UiText.SETTINGS_LAUNCH_LANGUAGE_HINT ->
            "The in-game language, written to options.txt before the game starts, so the first world " +
                "opens in Chinese (or whatever you picked here). Changing it in-game afterwards wins. " +
                "On follow the system, this shows the code the system would produce."

        UiText.SETTINGS_TITLE -> "Settings"
        UiText.SETTINGS_NO_BACKEND -> "No backend: this page needs a settings store injected by the desktop side."
        UiText.SETTINGS_NO_STORE -> "This backend provides no settings store, so nothing here can be changed."
        UiText.SETTINGS_INTRO ->
            "Changes here go into a JSON file and survive a restart. " +
            "For one version's memory, use that version's own settings instead."
        UiText.SETTINGS_INT_MEMORY -> "Default memory must be a whole number of MB."
        UiText.SETTINGS_INT_HOURS -> "The backup interval must be a whole number of hours."
        UiText.SETTINGS_INT_KEEP -> "The number of backups to keep must be a whole number."
        UiText.SETTINGS_SAVE_FAILED -> "Could not save:"
        UiText.SETTINGS_OFFLINE_SWITCHED -> "Switched to the offline identity."
        UiText.SETTINGS_ACCOUNT_ACTIVE -> "The game will launch with this account."
        UiText.SETTINGS_FAIL_ACCOUNT -> "Could not save the account choice:"
        UiText.SETTINGS_FAIL_CLIENT_ID -> "Could not save the Client ID:"
        UiText.SETTINGS_FAIL_THEME -> "Could not save the colour scheme:"
        UiText.SETTINGS_FAIL_UI_MODE -> "Could not save the interface mode:"
        UiText.SETTINGS_FAIL_LANGUAGE -> "Could not save the interface language:"
        UiText.SETTINGS_FAIL_UI_SCALE -> "Could not save the interface scale:"
        UiText.SETTINGS_FAIL_CONNECTIONS -> "Could not save the download connection count:"
        UiText.SETTINGS_FAIL_PARALLEL -> "Could not save the long-task limit:"
        UiText.SETTINGS_FAIL_TRAY -> "Could not save the tray setting:"
        UiText.SETTINGS_TRAY_ON_NOTICE ->
            "From now on × hides the window into the notification area and the game and downloads keep running. " +
            "To quit for real, right-click the tray icon and choose Quit."
        UiText.SETTINGS_TRAY_OFF_NOTICE -> "From now on × quits straight away; the tray icon has been removed."
        UiText.SETTINGS_RESET_FILLED -> "Filled back with the defaults — click Save to apply them."
        UiText.SETTINGS_EXPORT_TITLE -> "Export settings to"
        UiText.SETTINGS_EXPORT_FAILED -> "Export failed:"
        UiText.SETTINGS_EXPORT_CANCELLED -> "Export cancelled — no file was written."
        UiText.SETTINGS_IMPORT_TITLE -> "Choose a settings file"
        UiText.SETTINGS_IMPORT_FAILED -> "Import failed:"
        UiText.SETTINGS_IMPORT_CANCELLED -> "Import cancelled — nothing was changed."
        UiText.SETTINGS_CURSE_CLEARED -> "The CurseForge key has been cleared. Exported CurseForge packs no longer resolve file ownership; every file is bundled as-is."
        UiText.SETTINGS_SERVER_BAD -> "Unrecognised address: use a full URL starting with http:// or https://, for example https://your-mirror/."
        UiText.SETTINGS_SERVER_CLEARED -> "The service address has been cleared. Downloads and search are off; the interface still opens, just without content."
        UiText.SETTINGS_FAIL_SERVER -> "Could not save the service address:"
        UiText.SETTINGS_FAIL_SOURCE -> "Could not save the download source:"
        UiText.SETTINGS_SAVE -> "Save"
        UiText.SETTINGS_RESET -> "Fill defaults"
        UiText.SETTINGS_LAUNCH_ROOT_TITLE -> "Default game folder"
        UiText.SETTINGS_LAUNCH_ROOT_HINT ->
            "The launch page and the version picker start from it, and downloads install here by default. " +
            "Leave it empty to guess the system default every time."
        UiText.SETTINGS_LAUNCH_ROOT_LABEL -> "Game folder (.minecraft)"
        UiText.SETTINGS_LAUNCH_ROOT_PLACEHOLDER -> "for example C:\\Users\\you\\.minecraft"
        UiText.SETTINGS_LAUNCH_ROOT_PICK_TITLE -> "Choose the game folder"
        UiText.SETTINGS_LAUNCH_PICK -> "Choose…"
        UiText.SETTINGS_LAUNCH_MEMORY_TITLE -> "Default memory"
        UiText.SETTINGS_LAUNCH_MEMORY_HINT ->
            "New instances start from this number, and instances marked as following the default move with it — change it once here and they all follow. " +
            "Dragging the slider elsewhere on a version card or in its settings pins that version to its own value. " +
            "The default comes from physical memory; switch it off to drag the slider yourself."
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO -> "Automatic (from physical memory)"
        UiText.SETTINGS_LAUNCH_MEMORY_AUTO_HINT ->
            "Automatic takes 40% of physical memory, rounds down to 128 MB and stops 1 GB below the total. " +
            "To pin an exact number, switch the toggle off and the slider wakes up."
        UiText.SETTINGS_LAUNCH_ISOLATION_TITLE -> "Isolate new instances"
        UiText.SETTINGS_LAUNCH_ISOLATION_HINT ->
            "Applies to freshly installed versions: on means every version keeps its own mods/, saves/ and options.txt; " +
            "off means they all share the one in the game root. To exempt a single version, open its settings, go to Advanced, " +
            "turn off Follow the default, and change it there."
        UiText.SETTINGS_LAUNCH_ISOLATION_ON -> "Isolated by default"
        UiText.SETTINGS_LAUNCH_ISOLATION_ON_NOTE -> "Newly installed versions keep their own files. Existing ones are untouched — each already remembers its own value."
        UiText.SETTINGS_LAUNCH_ISOLATION_OFF_NOTE -> "Newly installed versions share the game root. Whole-pack setups, with mods/ sitting loose in the root, are easier this way."
        UiText.SETTINGS_LAUNCH_LANGUAGE_TITLE -> "Game language"
        UiText.SETTINGS_LAUNCH_LANGUAGE_FOLLOW -> "Follow the system language"
        UiText.SETTINGS_DL_SERVER_TITLE -> "Service address"
        UiText.SETTINGS_DL_SERVER_HINT -> "This build ships without a download and search service. Enter a mirror root; the version manifest, loaders and mod search are all built from it."
        UiText.SETTINGS_DL_SERVER_LABEL -> "Mirror root"
        UiText.SETTINGS_DL_SERVER_PLACEHOLDER -> "for example https://your-mirror/"
        UiText.SETTINGS_DL_SERVER_SAVE -> "Save address"
        UiText.SETTINGS_DL_SERVER_CLEAR -> "Clear"
        UiText.SETTINGS_DL_SERVER_CONVENTION ->
            "The rule: this root replaces every official host and follows the BMCLAPI layout. Given https://mirror.example.com, " +
            "the version manifest comes from /mc/game/version_manifest_v2.json and assets from /<first two chars>/<sha1>. " +
            "In other words you bring your own mirror that proxies those upstreams; leave it empty and nothing can be downloaded."
        UiText.SETTINGS_DL_SERVER_MISSING -> "Nothing is filled in yet, so the download page and mod search are empty — that is expected, not a fault."
        UiText.SETTINGS_DL_SOURCE_TITLE -> "Download source"
        UiText.SETTINGS_DL_SOURCE_HINT ->
            "Applies to every download: the game itself, mods, modpacks, Java, servers. " +
            "Takes effect at once; the next download follows the new order."
        UiText.SETTINGS_DL_PROBE_TITLE -> "Which source is faster"
        UiText.SETTINGS_DL_PROBE_HINT ->
            "Pull a small range of the version manifest from each source, on this machine, right now. " +
            "A mirror is not always fast: on one machine it went from 8 seconds to 200 ms, and in that window preferring the mirror was the slower choice. " +
            "It reads 256 KB and never downloads the game."
        UiText.SETTINGS_DL_PROBE_START -> "Start the test"
        UiText.SETTINGS_DL_PROBE_RUNNING -> "Testing…"
        UiText.SETTINGS_DL_PROBE_EPHEMERAL -> "Just measured — it disappears when you leave this page."
        UiText.SETTINGS_DL_PROBE_NO_CANDIDATE -> "This build carries no ready-made download address. Fill in the service address above first, then test."
        UiText.SETTINGS_DL_PROBE_BOTH_FAILED -> "Neither source answered. The network may be down, or the mirror may be throttling this machine right now — try again in a while."
        UiText.SETTINGS_DL_PROBE_APPLY -> "Use it"
        UiText.SETTINGS_DL_PROBE_ALREADY -> "Already selected"
        UiText.SETTINGS_DL_PROBE_FOOTNOTE ->
            "These numbers describe that one moment: a mirror throttles per IP, and different hours can differ tenfold. " +
            "To be sure, run the test again later and see whether the conclusion holds."
        UiText.SETTINGS_DL_CONN_TITLE -> "Files at once"
        UiText.SETTINGS_DL_CONN_AUTO_HINT -> "Follows the default baked into the code. To go back after tuning by hand, switch the toggle on."
        UiText.SETTINGS_DL_CONN_SCOPE ->
            "This one only covers how many files run at once. Splitting a single file is not adjustable: " +
            "mirrors here turned out to be touchy about parallel ranges, and more ranges made things slower, so that number stays fixed in the downloader."
        UiText.SETTINGS_DL_PAR_TITLE -> "Long tasks at once"
        UiText.SETTINGS_DL_PAR_SCOPE ->
            "Higher is not offered: all three jobs unpack a lot of small files, and too many at once fight over the same disk. " +
            "To install many in a row, start the next one after the previous finishes starting — you do not have to wait for it to finish."
        UiText.SETTINGS_DL_MIRROR_TITLE -> "What a mirror actually is"
        UiText.SETTINGS_DL_MIRROR_HINT ->
            "A mirror is not different content — it is another server holding the same files. The downloader checks names and sha1, " +
            "so anything that does not match is rejected and retried from the official source instead of installing a broken file."
        UiText.SETTINGS_DL_MIRROR_SHELL ->
            "The game itself, libraries and assets all go through the root filled in above. Mods and modpacks already come straight from " +
            "Modrinth / CurseForge, so this does not affect them."
        UiText.SETTINGS_DL_MIRROR_FULL ->
            "The game itself, libraries and assets all go through the source picked above. " +
            "Mods and modpacks already come straight from Modrinth / CurseForge and have no mirror, " +
            "so this does not affect them."
        UiText.SETTINGS_DL_CURSE_TITLE -> "CurseForge API key (optional)"
        UiText.SETTINGS_DL_CURSE_HINT ->
            "Only used when exporting a modpack in CurseForge format: it maps each bundled file to a project and file id " +
            "for the files list in manifest.json. Exporting works without it; that list is just empty."
        UiText.SETTINGS_DL_CURSE_LABEL -> "API key"
        UiText.SETTINGS_DL_CURSE_PLACEHOLDER -> "Paste the string the CurseForge dashboard gave you"
        UiText.SETTINGS_DL_CURSE_SAVE -> "Save key"
        UiText.SETTINGS_DL_CURSE_WHY ->
            "Why no built-in key: it would be published with the source, and the quota would be burned through at best, the whole app blocked at worst. " +
            "Apply for one for free in the CurseForge developer dashboard (Get an API key on docs.curseforge.com) and paste it once. " +
            "It lives only in the settings file on this machine — not in the installer, not in the repository."
        UiText.SETTINGS_PROBE_FASTEST -> "Fastest"
        UiText.SETTINGS_PROBE_MIRROR -> "Mirror"
        UiText.SETTINGS_PROBE_HOME -> "Home site"
        UiText.SETTINGS_PROBE_OFFICIAL -> "Official"
        UiText.SETTINGS_SAVES_TITLE -> "Back up saves automatically"
        UiText.SETTINGS_SAVES_HINT ->
            "After every clean exit, worlds that are due get zipped into platypus/saves-backup. " +
            "Changes apply once you click Save below."
        UiText.SETTINGS_SAVES_ON -> "On"
        UiText.SETTINGS_SAVES_OFF_NOTE -> "Once off, nothing is backed up automatically; manual backups (instance details, Saves and backups) are unaffected."
        UiText.SETTINGS_SAVES_INTERVAL_LABEL -> "Interval (hours)"
        UiText.SETTINGS_SAVES_KEEP_LABEL -> "Copies kept per world"
        UiText.SETTINGS_SAVES_WHEN_TITLE -> "When and what gets backed up"
        UiText.SETTINGS_SAVES_WHEN_HINT -> "These rules are deliberate, not oversights."
        UiText.SETTINGS_SAVES_WHEN_TIME -> "When"
        UiText.SETTINGS_SAVES_WHEN_TIME_NOTE -> "After a clean exit; a crash during startup never reached the world, so there is nothing to back up"
        UiText.SETTINGS_SAVES_WHEN_RULE -> "Rule"
        UiText.SETTINGS_SAVES_WHEN_RULE_NOTE -> "Measured per world against its own last backup, not once globally — a new world is backed up the first time"
        UiText.SETTINGS_SAVES_WHEN_SKIP -> "Skipped"
        UiText.SETTINGS_SAVES_WHEN_SKIP_NOTE -> "Folders with no readable level.dat, and empty ones holding no files"
        UiText.SETTINGS_SAVES_WHEN_FAIL -> "Failure"
        UiText.SETTINGS_SAVES_WHEN_FAIL_NOTE -> "A failed world affects only itself and the rest still run; its older backups are never deleted on failure"
        UiText.SETTINGS_SAVES_WHEN_RESTORE -> "Restore"
        UiText.SETTINGS_SAVES_WHEN_RESTORE_NOTE -> "You can see and restore the automatic zips under instance details, Saves and backups"
        UiText.SETTINGS_SAVES_TODO_TITLE -> "Not built yet"
        UiText.SETTINGS_SAVES_TODO_HINT -> "Nothing is shown for what is not built."
        UiText.SETTINGS_SAVES_TODO_TIMER -> "Timer"
        UiText.SETTINGS_SAVES_TODO_TIMER_NOTE -> "Only the after-exit trigger, no background timer — a closed launcher should not be touching files"
        UiText.SETTINGS_SAVES_TODO_CLOUD -> "Cloud"
        UiText.SETTINGS_SAVES_TODO_CLOUD_NOTE -> "Local platypus/saves-backup only, nothing uploaded"
        UiText.SETTINGS_SAVES_TODO_WHOLE -> "Whole folder"
        UiText.SETTINGS_SAVES_TODO_WHOLE_NOTE -> "One world, one zip; saves/ as a whole cannot be packed in one go"
        UiText.SETTINGS_UI_THEME_TITLE -> "Colour scheme"
        UiText.SETTINGS_UI_THEME_HINT ->
            "Follow system picks by your system's light or dark setting: dark gets the low-glare dark scheme, light gets the brighter blue-and-orange one. " +
            "Once you pick one by hand, that choice sticks regardless of the system. " +
            "Changes apply and are recorded at once — this page has no Save button."
        UiText.SETTINGS_UI_THEME_TITLEBAR ->
            "The window title bar follows the scheme: dark schemes get a dark bar, " +
            "light ones a light bar, and it catches up the moment you switch."
        UiText.SETTINGS_UI_MODE_TITLE -> "Interface mode"
        UiText.SETTINGS_UI_MODE_HINT ->
            "Both modes show the same things, only folded differently. Simple tucks the rarely used sub-pages into More " +
            "and leaves a few blocks out of the launch and version views; switching back restores everything, and not a byte on disk changes. " +
            "Changes apply and are recorded at once — no Save button here either."
        UiText.SETTINGS_UI_MODE_FULL_NOTE -> "Everything is laid out flat; the launch page can change directory, Java and memory; version settings keeps Advanced and Export."
        UiText.SETTINGS_UI_MODE_SIMPLE_NOTE -> "Rarely used sub-tabs fold into More; the launch page keeps only identity, version and launch; export collapses to one summary row."
        UiText.SETTINGS_UI_SCALE_TITLE -> "Interface scale"
        UiText.SETTINGS_UI_SCALE_HINT ->
            "Scales the whole launcher up or down — for text too small on a small screen or too much air on a large one. " +
            "Your system scaling is untouched; this stacks on top of it, so 100% means follow the system exactly. " +
            "Changes apply and are recorded at once — this page has no Save button."
        UiText.SETTINGS_UI_SCALE_RESET -> "Reset to 100%"
        UiText.SETTINGS_UI_SCALE_SCOPE -> "Size only, not layout: what simple mode folds away does not reappear just because things are bigger."
        UiText.SETTINGS_UI_MOTION_TITLE -> "Motion"
        UiText.SETTINGS_UI_MOTION_HINT ->
            "Motion follows the mode above: simple leaves no transitions (it doubles as the performance mode), " +
            "full keeps the short transition on page changes and pushed sub-pages. The old motion toggle is gone — " +
            "stacked on top of the mode it made no visible difference and looked broken. Changes apply at once."
        UiText.SETTINGS_UI_MOTION_SIMPLE -> "Current: simple mode — page changes and notices land immediately, with no transition."
        UiText.SETTINGS_UI_MOTION_FULL -> "Current: full mode — page changes and pushed sub-pages keep a short transition."
        UiText.SETTINGS_UI_TRAY_TITLE -> "When closing the window"
        UiText.SETTINGS_UI_TRAY_HINT ->
            "The default is that closing means closing: × ends the process, and downloads and the game go with it. " +
            "Tick this and the notification-area icon appears and × only hides the window — for people leaving downloads or the game running. " +
            "The toggle is saved at once; turning it off removes the tray icon on the spot, leaving no invisible process behind."
        UiText.SETTINGS_UI_TRAY_ON -> "Hide to the notification area"
        UiText.SETTINGS_UI_TRAY_ON_NOTE -> "On: × only hides the window. To end the process too, right-click the tray icon and choose Quit."
        UiText.SETTINGS_UI_TRAY_OFF_NOTE -> "Off: × quits outright and leaves no icon in the notification area."
        UiText.SETTINGS_UI_KEYS_TITLE -> "Keyboard"
        UiText.SETTINGS_UI_KEYS_HINT ->
            "These combinations work no matter where the focus is. The table is generated from the five top-level pages, " +
            "so adding a page adds a row instead of leaving an outdated list behind."
        UiText.SETTINGS_UI_TODO_TITLE -> "Not built yet"
        UiText.SETTINGS_UI_TODO_HINT -> "Nothing is shown as a control until it exists."
        UiText.SETTINGS_UI_TODO_FONT -> "Type size"
        UiText.SETTINGS_UI_TODO_FONT_NOTE -> "Material 3 offers five sizes; no separate text-only scaling"
        UiText.SETTINGS_UI_TODO_NAV -> "Navigation"
        UiText.SETTINGS_UI_TODO_NAV_NOTE -> "Top-level bar plus the selected page's sub-pages on the left; the sub-page selection lasts until the launcher is closed"
        UiText.SETTINGS_UI_TODO_I18N -> "Translation scope"
        UiText.SETTINGS_UI_TODO_I18N_NOTE -> "Navigation, the toolbox and this page are bilingual now; the rest of the pages are still Chinese and are being moved over page by page"
        UiText.SETTINGS_OTHER_FILE_TITLE -> "Settings file"
        UiText.SETTINGS_OTHER_FILE_HINT -> "Plain JSON, editable by hand; delete it and the defaults come back."
        UiText.SETTINGS_OTHER_NO_PATH -> "No path yet — the backend may keep settings somewhere else."
        UiText.SETTINGS_OTHER_NEVER_SAVED -> "Not saved yet in this run."
        UiText.SETTINGS_OTHER_MOVE_TITLE -> "Moving to another machine"
        UiText.SETTINGS_OTHER_MOVE_HINT ->
            "Export this settings file to carry to another machine, or bring preferences in from a JSON someone shared. " +
            "It exports what is on disk, not unsaved edits on this page; accounts, the app ID and the CurseForge key are not included."
        UiText.SETTINGS_OTHER_EXPORT -> "Export settings…"
        UiText.SETTINGS_OTHER_IMPORT -> "Import settings…"
        UiText.SETTINGS_OTHER_BUSY -> "Reading or writing a file…"
        UiText.SETTINGS_OTHER_RESET_TITLE -> "Restore defaults"
        UiText.SETTINGS_OTHER_RESET_HINT -> "Only fills the fields back in; click Save to write them to the file."
        UiText.SETTINGS_PORTABLE_TITLE -> "Portable mode"
        UiText.SETTINGS_PORTABLE_ON_HINT ->
            "This launcher writes nothing into the system user folder: settings, accounts and the instance list all live in the folder below, " +
            "so they move or disappear together with the launcher folder."
        UiText.SETTINGS_PORTABLE_DATA_DIR -> "Data folder"
        UiText.SETTINGS_PORTABLE_ON_HOWTO ->
            "To go back to the usual location, close the launcher, delete portable.txt from the launcher folder (or unset the " +
            "PLATYPUS_PORTABLE environment variable) and start it again. Whatever is already written here does not move back by itself."
        UiText.SETTINGS_PORTABLE_OFF_HINT -> "Keeps the launcher and its data in one folder, writes nothing to %APPDATA%, and travels on a USB stick."
        UiText.SETTINGS_PORTABLE_OFF_NOW -> "Portable mode is off: settings, accounts and the instance list sit in platypus/ under the game folder."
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

    override fun savedNote(
        memoryClamped: Triple<Int, Int, Int>?,
        hoursClamped: Triple<Int, Int, Int>?,
        keepClamped: Triple<Int, Int, Int>?,
        problem: String?,
    ): String = buildString {
        append(get(UiText.SETTINGS_SAVED))
        if (memoryClamped != null) {
            append("Default memory was outside the allowed range (" + memoryClamped.first + "–" +
                memoryClamped.second + " MB) and was set to " + memoryClamped.third + " MB.")
        }
        if (hoursClamped != null) {
            append("The backup interval was outside the allowed range (" + hoursClamped.first + "–" +
                hoursClamped.second + " hours) and was set to " + hoursClamped.third + " hours.")
        }
        if (keepClamped != null) {
            append("The number of backups kept was outside the allowed range (" + keepClamped.first + "–" +
                keepClamped.second + ") and was set to " + keepClamped.third + ".")
        }
        if (problem != null) append(" Note: ").append(problem)
    }

    override fun importSaveFailed(reason: String): String =
        "The file parsed, but writing it failed: " + reason +
            " None of the changes took effect — you can try importing again later."

    override fun curseKeySaved(prefix: String): String =
        "CurseForge key saved (" + prefix + "…). Exported CurseForge packs will use it to resolve file ownership."

    override fun serverBaseSaved(base: String): String =
        "Service address saved: " + base + ". Downloads and search use it from now on."

    override fun lastSavedAt(stamp: String): String = "Last saved: " + stamp

    override fun memoryAutoLine(totalGb: Int, autoMb: Int, preset: String, percent: Int): String =
        "This machine has about " + totalGb + " GB of RAM, so the automatic value is " + autoMb +
            " MB (" + preset + ", " + percent + "%)."

    override fun memoryNoTotalLine(autoMb: Int): String =
        "Physical memory could not be read, so the automatic value falls back to " + autoMb + " MB."

    override fun memoryManualHint(minMb: Int, maxMb: Int): String =
        "Range " + minMb + "–" + maxMb + " MB in 128 MB steps; the upper end narrows with physical memory " +
            "(1 GB is left for the system). The buttons below jump to the usual stops."

    override fun gameLanguageFollowLine(code: String, label: String): String =
        "Following the system language: this machine writes " + code + " (" + label + "). " +
            "It only applies at the moment the game starts; changing it in-game afterwards wins."

    override fun gameLanguageFixedLine(code: String, label: String): String =
        "Fixed at " + code + " (" + label + ")."

    override fun connectionsHint(max: Int): String =
        "How many files download at once. Raising it can fill the pipe, but too many makes a mirror treat " +
            "the batch as scraping and throttle it — slower than the default — so the ceiling is " + max + "."

    override fun connectionsAutoTitle(default: Int): String =
        "Automatic (" + default + " connection" + (if (default == 1) "" else "s") + ")"

    override fun connectionsNowLine(auto: Boolean, default: Int, current: Int): String =
        if (auto) "Automatic right now: " + default + "." else "Using " + current + " right now."

    override fun probeSuggestion(label: String): String = "Based on this run, " + label + " looks like the one to use."

    override fun parallelHint(default: Int): String =
        "One-click installs, modpack imports and server installs share this limit. The default is " + default +
            " so two or three packs can run together; beyond that there is little to gain — " +
            "they read the same disk and share the same network, and those two are the real bottleneck."

    override fun parallelNowLine(count: Int): String =
        if (count <= 1) {
            "One at a time: the second is refused with \u201Cwait for it to finish\u201D."
        } else {
            "Up to " + count + ": anything beyond that is refused immediately with a reason instead of queuing."
        }

    override fun savesIntervalHint(minHours: Int, maxHours: Int, defaultHours: Int): String =
        minHours.toString() + "–" + maxHours + " hours. The default, " + defaultHours +
            ", means playing once a day gives you a fresh copy the next day."

    override fun savesKeepHint(defaultKeep: Int): String =
        "Counted per world, not across all worlds. When there are too many, the oldest go first and " +
            "the newest is always kept. The default is " + defaultKeep + "."

    override fun portableOffHowto(launcherDir: String): String =
        "To turn it on, create an empty portable.txt in the launcher folder" +
            (if (launcherDir.isBlank()) "" else " (" + launcherDir + ")") +
            " and start the launcher again. Settings, accounts and the instance list then go into data/ under it — " +
            "whatever already lives elsewhere is not moved, so try portable mode for a run before cleaning up the old spot."

    override fun failureLine(prefix: String, detail: String): String = prefix + " " + detail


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
