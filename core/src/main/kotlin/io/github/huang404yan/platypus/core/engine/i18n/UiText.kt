package io.github.huang404yan.platypus.core.engine.i18n

/**
 * 界面上一句话的编号。
 *
 * 为什么不是「中文当键」：中文一旦成了键，改一个错别字就等于改了一个键，
 * 少一个翻译只有等用户切到英文才知道；而这里每个键都必须在两份实现里各出现一次，
 * 漏一个 `when` 就不穷尽 —— 编译器当场报错，轮不到用户去发现。
 *
 * 键名按「在哪个位置」起，不按「这句话现在写的是什么」起：以后中文改了，
 * 键名不用动，测试、清点、对照表都不会跟着乱。
 *
 * 第一批（2026-12-01）只收导航层的字（一级五项、二级十七项、分组标题、
 * 快捷键说明、帮助页的「去这里」、设置页那张语言卡）。第二批起收页面正文：
 * 先拿百宝箱开刀，因为它是两件事各占一张卡、句子边界清楚、没有弹层与表单的一页。
 * 其余页面仍是硬编码中文，逐页往后迁 —— 每一批都要让「英文模式」比上一批少一点中文，
 * 而不是等一次翻完。
 *
 * 键名以「哪一页」开头（TOOLBOX_…），同一个词在别的页面另立一个键。理由是这些句子
 * 以后各改各的：「清理」在百宝箱是删日志，在别的页面可能是卸载实例，共用一个键
 * 等于把两页改一个字的手续绑在一起。
 */
enum class UiText {
    /** 顶部一级：启动。 */
    PAGE_LAUNCH,
    /** 顶部一级：下载。 */
    PAGE_DOWNLOAD,
    /** 顶部一级：联机。 */
    PAGE_LINK,
    /** 顶部一级：设置。 */
    PAGE_SETTINGS,
    /** 顶部一级：更多。 */
    PAGE_MORE,

    // ---- 手机端侧栏（docs/73 H3 第三十七批）----
    //
    // 手机侧栏七项与桌面顶栏五项不是同一套：桌面把「帮助」「关于」收在「更多」下面，
    // 「实例」是启动页里的一张卡；手机上这三项都是顶层。二级项也不一样（桌面「下载」有
    // 整合包与数据包，手机只有四项）。所以两端各持一套键，措辞以后各改各的，
    // 不为了省几个键把两端的导航绑在一起。

    /** 手机侧栏一级：启动。 */
    ANDROID_TAB_LAUNCH,
    /** 手机侧栏一级：实例。 */
    ANDROID_TAB_INSTANCE,
    /** 手机侧栏一级：下载。 */
    ANDROID_TAB_DOWNLOAD,
    /** 手机侧栏一级：联机。 */
    ANDROID_TAB_LINK,
    /** 手机侧栏一级：帮助。 */
    ANDROID_TAB_HELP,
    /** 手机侧栏一级：设置。 */
    ANDROID_TAB_SETTINGS,
    /** 手机侧栏一级：关于。 */
    ANDROID_TAB_ABOUT,

    /** 手机下载页二级：原版与加载器（桌面把它拆成「原版游戏」一项）。 */
    ANDROID_SUB_VANILLA,
    /** 手机下载页二级：模组。 */
    ANDROID_SUB_MODS,
    /** 手机下载页二级：光影资源包（桌面拆成「光影包」「资源包」两项）。 */
    ANDROID_SUB_SHADERS,
    /** 手机下载页二级：服务端。 */
    ANDROID_SUB_SERVER,
    /** 手机设置页二级：常规。 */
    ANDROID_SUB_GENERAL,
    /** 手机设置页二级：账号。 */
    ANDROID_SUB_ACCOUNT,
    /** 手机设置页二级：Java。专有名词，两种语言写法相同。 */
    ANDROID_SUB_JAVA,
    /** 手机设置页二级：诊断。 */
    ANDROID_SUB_DIAG,
    /** 手机设置页二级：百宝箱。 */
    ANDROID_SUB_TOOLBOX,

    /** 下载页二级：原版游戏。 */
    SUB_VANILLA,
    /** 下载页二级：Mod。专有名词，两种语言写法相同。 */
    SUB_MODS,
    /** 下载页二级：整合包。 */
    SUB_MODPACK,
    /** 下载页二级：数据包。 */
    SUB_DATAPACKS,
    /** 下载页二级：资源包。 */
    SUB_RESOURCEPACKS,
    /** 下载页二级：光影包。 */
    SUB_SHADERS,
    /** 下载页二级：服务端。 */
    SUB_SERVER,

    /** 设置页二级：启动设置（默认游戏目录、内存、隔离与游戏语言）。 */
    SUB_SETTINGS_LAUNCH,
    /** 设置页二级：账号。 */
    SUB_SETTINGS_ACCOUNT,
    /** 设置页二级：下载设置（下载源、服务地址、并发等）。 */
    SUB_SETTINGS_DOWNLOAD,
    /** 设置页二级：存档。 */
    SUB_SETTINGS_SAVES,
    /** 设置页二级：界面。 */
    SUB_SETTINGS_UI,
    /** 设置页二级：其他。 */
    SUB_SETTINGS_OTHER,

    /** 更多页二级：帮助。 */
    SUB_HELP,
    /** 更多页二级：关于与鸣谢。 */
    SUB_ABOUT,
    /** 更多页二级：诊断。 */
    SUB_DIAG,
    /** 更多页二级：百宝箱。 */
    SUB_TOOLBOX,

    /** 快捷键表里的 Esc 那条。 */
    SHORTCUT_CLOSE_TOP,

    /** 快捷键表里的 Ctrl+F 那条。 */
    SHORTCUT_SEARCH,

    /** 「版本选择」这个副页面的名字，只在 [UiStrings.goTo] 里被包一层使用。 */
    GO_INSTANCE_SELECT,

    /** 设置页「界面」里语言那张卡的标题。 */
    LANGUAGE_TITLE,
    /** 语言那张卡的说明。 */
    LANGUAGE_NOTE,
    /** 语言选择器里「跟随系统」那一项。 */
    LANGUAGE_FOLLOW_SYSTEM,

    // ---- 百宝箱：页面正文的第一批 ----
    //
    // 上面那批是「每一页都要用的一两个字」，这一批是「只在这一页出现的一整句」。
    // 分成两组不是为了排版好看：导航层的键被每一个页面共用，改动一次影响全仓；
    // 下面这些键只有一个消费点，可以放心跟着页面一起改。

    /** 百宝箱：页面大标题。 */
    TOOLBOX_TITLE,
    /** 百宝箱：标题下面那句说明。 */
    TOOLBOX_INTRO,

    /** 百宝箱 · 清理游戏垃圾：卡片标题。 */
    TOOLBOX_JUNK_TITLE,
    /** 百宝箱 · 清理游戏垃圾：卡片说明。 */
    TOOLBOX_JUNK_HINT,
    /** 百宝箱 · 清理游戏垃圾：游戏目录里一个版本都没有时的那句。 */
    TOOLBOX_JUNK_NO_INSTANCE,
    /** 百宝箱 · 清理游戏垃圾：正在扫。 */
    TOOLBOX_JUNK_SCANNING,
    /** 百宝箱 · 清理游戏垃圾：还没扫过。 */
    TOOLBOX_JUNK_NOT_SCANNED,
    /** 百宝箱 · 清理游戏垃圾：扫过，一个文件都没有。 */
    TOOLBOX_JUNK_EMPTY,
    /** 百宝箱 · 清理游戏垃圾：「重新扫」按钮按下期间的字。 */
    TOOLBOX_JUNK_SCANNING_SHORT,
    /** 百宝箱 · 清理游戏垃圾：「重新扫」按钮。 */
    TOOLBOX_JUNK_RESCAN,
    /** 百宝箱 · 清理游戏垃圾：正在删（按钮上的字）。 */
    TOOLBOX_JUNK_CLEANING,
    /** 百宝箱 · 清理游戏垃圾：「清理」按钮。 */
    TOOLBOX_JUNK_CLEAN,
    /** 百宝箱 · 清理游戏垃圾：按钮下面那句「日志目录会留着」。 */
    TOOLBOX_JUNK_KEEP_NOTE,
    /** 百宝箱 · 清理游戏垃圾：用户取消了清理。 */
    TOOLBOX_JUNK_CANCELLED,
    /** 百宝箱 · 清理游戏垃圾：某一类垃圾的目录不存在。 */
    TOOLBOX_JUNK_TARGET_MISSING,
    /** 百宝箱 · 清理游戏垃圾：某一类垃圾的目录是空的。 */
    TOOLBOX_JUNK_TARGET_EMPTY,

    /** 百宝箱 · 空间分析：卡片标题。 */
    TOOLBOX_SPACE_TITLE,
    /** 百宝箱 · 空间分析：卡片说明。 */
    TOOLBOX_SPACE_HINT,
    /** 百宝箱 · 空间分析：正在统计。 */
    TOOLBOX_SPACE_ANALYZING,
    /** 百宝箱 · 空间分析：还没统计过。 */
    TOOLBOX_SPACE_NOT_ANALYZED,
    /** 百宝箱 · 空间分析：这个目录里没有可统计的东西。 */
    TOOLBOX_SPACE_EMPTY,
    /** 百宝箱 · 空间分析：「重新统计」按钮按下期间的字。 */
    TOOLBOX_SPACE_ANALYZING_SHORT,
    /** 百宝箱 · 空间分析：「重新统计」按钮。 */
    TOOLBOX_SPACE_REANALYZE,
    /** 百宝箱 · 空间分析：列表下面那句「其余目录别乱删」。 */
    TOOLBOX_SPACE_FOOTNOTE,

    /** 百宝箱 · 确认对话框：标题。 */
    TOOLBOX_CONFIRM_TITLE,
    /** 百宝箱 · 确认对话框：正文，说清删哪三样、不碰什么。 */
    TOOLBOX_CONFIRM_BODY,
    /** 百宝箱 · 确认对话框：确认删除的按钮（红字）。 */
    TOOLBOX_CONFIRM_DELETE,
    /** 百宝箱 · 确认对话框：放弃的按钮。 */
    TOOLBOX_CONFIRM_CANCEL,

    /** 百宝箱 · 选版本：左边那个问句。 */
    TOOLBOX_PICKER_LABEL,
    /** 百宝箱 · 选版本：没选时按钮上的占位字。 */
    TOOLBOX_PICKER_PLACEHOLDER,
    /** 百宝箱 · 选版本：实例是隔离的。 */
    TOOLBOX_LAYOUT_ISOLATED,
    /** 百宝箱 · 选版本：实例是共用的。 */
    TOOLBOX_LAYOUT_SHARED,

    /** 百宝箱 · 清理结果：一个文件都没删成时的兜底句。 */
    TOOLBOX_CLEAN_NOTHING,

    /** 设置页：页面标题。与导航里的「设置」是两个键 —— 那边是栏目名，这边是页头。 */
    SETTINGS_TITLE,
    /** 设置页：桌面端没注入设置存储时那一条。 */
    SETTINGS_NO_BACKEND,
    /** 设置页：后端有存储实现但这一格是空的时候那一条。 */
    SETTINGS_NO_STORE,
    /** 设置页：默认内存填的不是整数。 */
    SETTINGS_INT_MEMORY,
    /** 设置页：备份间隔填的不是整数。 */
    SETTINGS_INT_HOURS,
    /** 设置页：保留份数填的不是整数。 */
    SETTINGS_INT_KEEP,
    /** 设置页：保存成功的第一句，后面可能接几句「被夹到允许区间」。 */
    SETTINGS_SAVED,
    /** 设置页：写盘失败时的前缀，后面接原因。 */
    SETTINGS_SAVE_FAILED,
    /** 设置页：换到离线身份之后的提示。 */
    SETTINGS_OFFLINE_SWITCHED,
    /** 设置页：换到某个在线账号之后的提示。 */
    SETTINGS_ACCOUNT_ACTIVE,
    /** 设置页：账号选择写盘失败的前缀。 */
    SETTINGS_FAIL_ACCOUNT,
    /** 设置页：Client ID 写盘失败的前缀。 */
    SETTINGS_FAIL_CLIENT_ID,
    /** 设置页：配色写盘失败的前缀。 */
    SETTINGS_FAIL_THEME,
    /** 设置页：界面语言写盘失败的前缀。 */
    SETTINGS_FAIL_LANGUAGE,
    /** 设置页：界面缩放写盘失败的前缀。 */
    SETTINGS_FAIL_UI_SCALE,
    /** 设置页：下载连接数写盘失败的前缀。 */
    SETTINGS_FAIL_CONNECTIONS,
    /** 设置页：长任务并发数写盘失败的前缀。 */
    SETTINGS_FAIL_PARALLEL,
    /** 设置页：托盘开关写盘失败的前缀。 */
    SETTINGS_FAIL_TRAY,
    /** 设置页：打开托盘之后的提示，说清怎么才能真退出。 */
    SETTINGS_TRAY_ON_NOTICE,
    /** 设置页：关掉托盘之后的提示。 */
    SETTINGS_TRAY_OFF_NOTICE,
    /** 设置页：导出设置的文件对话框标题。 */
    SETTINGS_EXPORT_TITLE,
    /** 设置页：导出失败的前缀。 */
    SETTINGS_EXPORT_FAILED,
    /** 设置页：导出被取消。 */
    SETTINGS_EXPORT_CANCELLED,
    /** 设置页：选设置文件的对话框标题。 */
    SETTINGS_IMPORT_TITLE,
    /** 设置页：导入失败的前缀。 */
    SETTINGS_IMPORT_FAILED,
    /** 设置页：导入被取消。 */
    SETTINGS_IMPORT_CANCELLED,
    /** 设置页：CurseForge 的 Key 清空之后的提示。 */
    SETTINGS_CURSE_CLEARED,
    /** 设置页：服务地址格式不对。 */
    SETTINGS_SERVER_BAD,
    /** 设置页：服务地址清空之后的提示。 */
    SETTINGS_SERVER_CLEARED,
    /** 设置页：服务地址写盘失败的前缀。 */
    SETTINGS_FAIL_SERVER,
    /** 设置页：下载源写盘失败的前缀。 */
    SETTINGS_FAIL_SOURCE,
    /** 设置页：底部那排保存按钮。 */
    SETTINGS_SAVE,
    /** 设置页：底部那排「填回默认值」按钮。 */
    SETTINGS_RESET,

    /** 设置 · 启动：游戏目录那张卡的标题。 */
    SETTINGS_LAUNCH_ROOT_TITLE,
    /** 设置 · 启动：游戏目录那张卡的说明。 */
    SETTINGS_LAUNCH_ROOT_HINT,
    /** 设置 · 启动：游戏目录输入框的标签。 */
    SETTINGS_LAUNCH_ROOT_LABEL,
    /** 设置 · 启动：游戏目录输入框的占位例子。 */
    SETTINGS_LAUNCH_ROOT_PLACEHOLDER,
    /** 设置 · 启动：选目录对话框的标题。 */
    SETTINGS_LAUNCH_ROOT_PICK_TITLE,
    /** 设置 · 启动：旁边那个「选择…」按钮。 */
    SETTINGS_LAUNCH_PICK,
    /** 设置 · 启动：默认内存那张卡的标题。 */
    SETTINGS_LAUNCH_MEMORY_TITLE,
    /** 设置 · 启动：默认内存那张卡的说明。 */
    SETTINGS_LAUNCH_MEMORY_HINT,
    /** 设置 · 启动：自动内存开关那一行的标题。 */
    SETTINGS_LAUNCH_MEMORY_AUTO,
    /** 设置 · 启动：自动模式下滑条下面那段说明。 */
    SETTINGS_LAUNCH_MEMORY_AUTO_HINT,
    /** 设置 · 启动：新建实例默认隔离那张卡的标题。 */
    SETTINGS_LAUNCH_ISOLATION_TITLE,
    /** 设置 · 启动：新建实例默认隔离那张卡的说明。 */
    SETTINGS_LAUNCH_ISOLATION_HINT,
    /** 设置 · 启动：隔离开关那一行的标题。 */
    SETTINGS_LAUNCH_ISOLATION_ON,
    /** 设置 · 启动：开着隔离时那行小字。 */
    SETTINGS_LAUNCH_ISOLATION_ON_NOTE,
    /** 设置 · 启动：关掉隔离时那行小字。 */
    SETTINGS_LAUNCH_ISOLATION_OFF_NOTE,
    /** 设置 · 启动：游戏语言那张卡的标题。 */
    SETTINGS_LAUNCH_LANGUAGE_TITLE,
    /** 设置 · 启动：游戏语言选项里「跟随系统语言」那一格。 */
    SETTINGS_LAUNCH_LANGUAGE_FOLLOW,
    /** 设置 · 启动：游戏语言那张卡的说明。 */
    SETTINGS_LAUNCH_LANGUAGE_HINT,

    /** 设置 · 下载：服务地址那张卡的标题。 */
    SETTINGS_DL_SERVER_TITLE,
    /** 设置 · 下载：服务地址那张卡的说明。 */
    SETTINGS_DL_SERVER_HINT,
    /** 设置 · 下载：服务地址输入框的标签。 */
    SETTINGS_DL_SERVER_LABEL,
    /** 设置 · 下载：服务地址输入框的占位例子。 */
    SETTINGS_DL_SERVER_PLACEHOLDER,
    /** 设置 · 下载：保存服务地址的按钮。 */
    SETTINGS_DL_SERVER_SAVE,
    /** 设置 · 下载：清空服务地址的按钮。 */
    SETTINGS_DL_SERVER_CLEAR,
    /** 设置 · 下载：镜像布局的约定说明。 */
    SETTINGS_DL_SERVER_CONVENTION,
    /** 设置 · 下载：还没填地址时的红字说明。 */
    SETTINGS_DL_SERVER_MISSING,
    /** 设置 · 下载：镜像根填了明文 http 时的常驻警告。 */
    SETTINGS_DL_SERVER_PLAIN_HTTP,
    /** 设置 · 下载：下载源那张卡的标题。 */
    SETTINGS_DL_SOURCE_TITLE,
    /** 设置 · 下载：下载源那张卡的说明。 */
    SETTINGS_DL_SOURCE_HINT,
    /** 设置 · 下载：测速那张卡的标题。 */
    SETTINGS_DL_PROBE_TITLE,
    /** 设置 · 下载：测速那张卡的说明。 */
    SETTINGS_DL_PROBE_HINT,
    /** 设置 · 下载：开始测速的按钮。 */
    SETTINGS_DL_PROBE_START,
    /** 设置 · 下载：测速进行中按钮上的字。 */
    SETTINGS_DL_PROBE_RUNNING,
    /** 设置 · 下载：刚测完那行的提示。 */
    SETTINGS_DL_PROBE_EPHEMERAL,
    /** 设置 · 下载：没有可测地址时的红字。 */
    SETTINGS_DL_PROBE_NO_CANDIDATE,
    /** 设置 · 下载：两条都没测成时的红字。 */
    SETTINGS_DL_PROBE_BOTH_FAILED,
    /** 设置 · 下载：照建议改的按钮。 */
    SETTINGS_DL_PROBE_APPLY,
    /** 设置 · 下载：建议那条已经是当前选中时按钮上的字。 */
    SETTINGS_DL_PROBE_ALREADY,
    /** 设置 · 下载：测速卡底部那段说明。 */
    SETTINGS_DL_PROBE_FOOTNOTE,
    /** 设置 · 下载：同时下几个文件那张卡的标题。 */
    SETTINGS_DL_CONN_TITLE,
    /** 设置 · 下载：连接数自动档那行小字。 */
    SETTINGS_DL_CONN_AUTO_HINT,
    /** 设置 · 下载：连接数卡底部说明（分段不开放）。 */
    SETTINGS_DL_CONN_SCOPE,
    /** 设置 · 下载：长任务并发那张卡的标题。 */
    SETTINGS_DL_PAR_TITLE,
    /** 设置 · 下载：长任务卡底部说明。 */
    SETTINGS_DL_PAR_SCOPE,
    /** 设置 · 下载：镜像说明那张卡的标题。 */
    SETTINGS_DL_MIRROR_TITLE,
    /** 设置 · 下载：镜像说明那张卡的说明。 */
    SETTINGS_DL_MIRROR_HINT,
    /** 设置 · 下载：空壳包里的镜像说明。 */
    SETTINGS_DL_MIRROR_SHELL,
    /** 设置 · 下载：完整包里的镜像说明。 */
    SETTINGS_DL_MIRROR_FULL,
    /** 设置 · 下载：CurseForge Key 那张卡的标题。 */
    SETTINGS_DL_CURSE_TITLE,
    /** 设置 · 下载：CurseForge Key 那张卡的说明。 */
    SETTINGS_DL_CURSE_HINT,
    /** 设置 · 下载：Key 输入框的标签。 */
    SETTINGS_DL_CURSE_LABEL,
    /** 设置 · 下载：Key 输入框的占位。 */
    SETTINGS_DL_CURSE_PLACEHOLDER,
    /** 设置 · 下载：保存 Key 的按钮。 */
    SETTINGS_DL_CURSE_SAVE,
    /** 设置 · 下载：为什么不内置一个 Key 的说明。 */
    SETTINGS_DL_CURSE_WHY,
    /** 设置 · 下载：测速结果里最快那条的标记。 */
    SETTINGS_PROBE_FASTEST,
    /** 设置 · 下载：测速结果的主机名收敛成「国内镜像」。 */
    SETTINGS_PROBE_MIRROR,
    /** 设置 · 下载：地址解析不出主机时的标签。 */
    SETTINGS_PROBE_HOME,
    /** 设置 · 下载：Mojang 官方源的标签。 */
    SETTINGS_PROBE_OFFICIAL,
    /** 设置 · 存档：自动备份那张卡的标题。 */
    SETTINGS_SAVES_TITLE,
    /** 设置 · 存档：自动备份那张卡的说明。 */
    SETTINGS_SAVES_HINT,
    /** 设置 · 存档：开关那一行的标题。 */
    SETTINGS_SAVES_ON,
    /** 设置 · 存档：关掉自动备份后的说明。 */
    SETTINGS_SAVES_OFF_NOTE,
    /** 设置 · 存档：间隔输入框的标签。 */
    SETTINGS_SAVES_INTERVAL_LABEL,
    /** 设置 · 存档：保留份数输入框的标签。 */
    SETTINGS_SAVES_KEEP_LABEL,
    /** 设置 · 存档：什么时机备的那张卡的标题。 */
    SETTINGS_SAVES_WHEN_TITLE,
    /** 设置 · 存档：什么时机备的那张卡的说明。 */
    SETTINGS_SAVES_WHEN_HINT,
    /** 设置 · 存档：五条里的「时机」。 */
    SETTINGS_SAVES_WHEN_TIME,
    /** 设置 · 存档：五条里的时机说明。 */
    SETTINGS_SAVES_WHEN_TIME_NOTE,
    /** 设置 · 存档：五条里的「判据」。 */
    SETTINGS_SAVES_WHEN_RULE,
    /** 设置 · 存档：五条里的判据说明。 */
    SETTINGS_SAVES_WHEN_RULE_NOTE,
    /** 设置 · 存档：五条里的「跳过」。 */
    SETTINGS_SAVES_WHEN_SKIP,
    /** 设置 · 存档：五条里的跳过说明。 */
    SETTINGS_SAVES_WHEN_SKIP_NOTE,
    /** 设置 · 存档：五条里的「失败」。 */
    SETTINGS_SAVES_WHEN_FAIL,
    /** 设置 · 存档：五条里的失败说明。 */
    SETTINGS_SAVES_WHEN_FAIL_NOTE,
    /** 设置 · 存档：五条里的「还原」。 */
    SETTINGS_SAVES_WHEN_RESTORE,
    /** 设置 · 存档：五条里的还原说明。 */
    SETTINGS_SAVES_WHEN_RESTORE_NOTE,
    /** 设置 · 界面：配色那张卡的标题。 */
    SETTINGS_UI_THEME_TITLE,
    /** 设置 · 界面：配色那张卡的说明。 */
    SETTINGS_UI_THEME_HINT,
    /** 设置 · 界面：标题栏按版本固定的说明。 */
    SETTINGS_UI_THEME_TITLEBAR,

    /** 设置 · 界面：界面缩放那张卡的标题。 */
    SETTINGS_UI_SCALE_TITLE,
    /** 设置 · 界面：界面缩放那张卡的说明。 */
    SETTINGS_UI_SCALE_HINT,
    /** 设置 · 界面：缩放回到 100% 的按钮。 */
    SETTINGS_UI_SCALE_RESET,
    /** 设置 · 界面：缩放只改大小不改布局的那半句。 */
    SETTINGS_UI_SCALE_SCOPE,
    /** 设置 · 界面：界面字体那张卡的标题。 */
    SETTINGS_UI_FONT_TITLE,
    /** 设置 · 界面：界面字体那张卡的说明。 */
    SETTINGS_UI_FONT_HINT,
    /** 设置 · 界面：跟随系统字体这一格。 */
    SETTINGS_UI_FONT_SYSTEM,
    /** 设置 · 界面：跟随系统字体那一格的注。 */
    SETTINGS_UI_FONT_SYSTEM_NOTE,
    /** 设置 · 界面：内置思源黑体这一格。 */
    SETTINGS_UI_FONT_BUILTIN,
    /** 设置 · 界面：内置思源黑体那一格的注。 */
    SETTINGS_UI_FONT_BUILTIN_NOTE,
    /** 设置 · 界面：界面字体落盘失败的前缀。 */
    SETTINGS_FAIL_UI_FONT,
    /** 设置 · 界面：关窗口行为那张卡的标题。 */
    SETTINGS_UI_TRAY_TITLE,
    /** 设置 · 界面：关窗口行为那张卡的说明。 */
    SETTINGS_UI_TRAY_HINT,
    /** 设置 · 界面：托盘开关那一行的标题。 */
    SETTINGS_UI_TRAY_ON,
    /** 设置 · 界面：托盘开着时的说明。 */
    SETTINGS_UI_TRAY_ON_NOTE,
    /** 设置 · 界面：托盘关着时的说明。 */
    SETTINGS_UI_TRAY_OFF_NOTE,
    /** 设置 · 界面：主页新闻那张卡的标题。 */
    SETTINGS_NEWS_TITLE,
    /** 设置 · 界面：主页新闻那张卡的说明。 */
    SETTINGS_NEWS_HINT,
    /** 设置 · 界面：「显示新闻」开关。 */
    SETTINGS_NEWS_SHOW,
    /** 设置 · 界面：显示新闻开着时的说明。 */
    SETTINGS_NEWS_SHOW_ON,
    /** 设置 · 界面：显示新闻关着时的说明。 */
    SETTINGS_NEWS_SHOW_OFF,
    /** 设置 · 界面：「翻译新闻」开关。 */
    SETTINGS_NEWS_TRANSLATE,
    /** 设置 · 界面：翻译会发送公开文本给第三方服务的说明。 */
    SETTINGS_NEWS_TRANSLATE_NOTE,
    /** 设置 · 界面：翻译服务地址输入框。 */
    SETTINGS_NEWS_ENDPOINT,
    /** 设置 · 界面：保存翻译服务地址按钮。 */
    SETTINGS_NEWS_ENDPOINT_SAVE,
    /** 设置 · 界面：翻译服务地址的说明（接口未验证）。 */
    SETTINGS_NEWS_ENDPOINT_HINT,
    /** 设置 · 界面：快捷键那张卡的标题。 */
    SETTINGS_UI_KEYS_TITLE,
    /** 设置 · 界面：快捷键那张卡的说明。 */
    SETTINGS_UI_KEYS_HINT,

    /** 设置 · 其他：设置文件那张卡的标题。 */
    SETTINGS_OTHER_FILE_TITLE,
    /** 设置 · 其他：设置文件那张卡的说明。 */
    SETTINGS_OTHER_FILE_HINT,
    /** 设置 · 其他：没读到设置文件路径。 */
    SETTINGS_OTHER_NO_PATH,
    /** 设置 · 其他：这次运行还没保存过。 */
    SETTINGS_OTHER_NEVER_SAVED,
    /** 设置 · 其他：换机迁移那张卡的标题。 */
    SETTINGS_OTHER_MOVE_TITLE,
    /** 设置 · 其他：换机迁移那张卡的说明。 */
    SETTINGS_OTHER_MOVE_HINT,
    /** 设置 · 其他：导出设置的按钮。 */
    SETTINGS_OTHER_EXPORT,
    /** 设置 · 其他：导入设置的按钮。 */
    SETTINGS_OTHER_IMPORT,
    /** 设置 · 其他：导入导出进行中的提示。 */
    SETTINGS_OTHER_BUSY,
    /** 设置 · 其他：便携模式那张卡的标题。 */
    SETTINGS_PORTABLE_TITLE,
    /** 设置 · 其他：便携模式开着时的说明。 */
    SETTINGS_PORTABLE_ON_HINT,
    /** 设置 · 其他：便携模式里数据目录那一行的标签。 */
    SETTINGS_PORTABLE_DATA_DIR,
    /** 设置 · 其他：便携模式开着时怎么关掉它。 */
    SETTINGS_PORTABLE_ON_HOWTO,
    /** 设置 · 其他：便携模式没开时的说明。 */
    SETTINGS_PORTABLE_OFF_HINT,
    /** 设置 · 其他：现在没开便携模式的说明。 */
    SETTINGS_PORTABLE_OFF_NOW,

    // ---- 实例详情页（docs/73 H3 第四批，2026-12-05）----
    /** 实例详情 · 左栏第一节：总览。 */
    DETAIL_SECTION_OVERALL,
    /** 实例详情 · 左栏：启动与 Java。 */
    DETAIL_SECTION_LAUNCH,
    /** 实例详情 · 左栏：Mod。专有名词，两种语言写法相同。 */
    DETAIL_SECTION_MODS,
    /** 实例详情 · 左栏：资源包与光影。 */
    DETAIL_SECTION_PACKS,
    /** 实例详情 · 左栏：存档与备份；总览里也是同一个按钮。 */
    DETAIL_SAVES_AND_BACKUPS,
    /** 实例详情 · 左栏：高级。 */
    DETAIL_SECTION_ADV,
    /** 实例详情 · 左栏：导出整合包；总览里也是同一个按钮。 */
    DETAIL_SECTION_EXPORT,
    /** 实例详情 · 失败原因缺失时的兜底。 */
    DETAIL_UNKNOWN_REASON,
    /** 实例详情 · 「合并失败：」前缀。 */
    DETAIL_MERGE_FAILED,
    /** 实例详情 · 「改名失败：」前缀。 */
    DETAIL_RENAME_FAILED,
    /** 实例详情 · 启停被取消。 */
    DETAIL_RENAME_CANCELLED,
    /** 实例详情 · 合并结果：一件都不用搬。 */
    DETAIL_MERGE_EMPTY,
    /** 实例详情 · 「删除失败：」前缀。 */
    DETAIL_DELETE_FAILED,
    /** 实例详情 · 删除被取消。 */
    DETAIL_DELETE_CANCELLED,
    /** 实例详情 · 没有后端时删实例。 */
    DETAIL_NO_BACKEND_DELETE,
    /** 实例详情 · 「检查失败：」前缀。 */
    DETAIL_CHECK_FAILED,
    /** 实例详情 · 「补齐失败：」前缀。 */
    DETAIL_REPAIR_FAILED,
    /** 实例详情 · 补齐完正在复核。 */
    DETAIL_REPAIR_DONE_VERIFYING,
    /** 实例详情 · 没有后端时改备注。 */
    DETAIL_NO_BACKEND_NOTE,
    /** 实例详情 · 备注没改。 */
    DETAIL_NOTE_UNCHANGED,
    /** 实例详情 · 「备注没存上：」前缀。 */
    DETAIL_NOTE_SAVE_FAILED,
    /** 实例详情 · 选择备份文件存哪。 */
    DETAIL_BACKUP_PICK_TITLE,
    /** 实例详情 · 正在打包整个实例。 */
    DETAIL_BACKUP_PACKING,
    /** 实例详情 · 「没备份成：」前缀。 */
    DETAIL_BACKUP_FAILED,
    /** 实例详情 · 备份被取消。 */
    DETAIL_BACKUP_CANCELLED,
    /** 实例详情 · 没有后端时改锁。 */
    DETAIL_NO_BACKEND_LOCK,
    /** 实例详情 · 「锁定状态没存上：」前缀。 */
    DETAIL_LOCK_SAVE_FAILED,
    /** 实例详情 · 锁上之后的说明。 */
    DETAIL_LOCKED_ON,
    /** 实例详情 · 解锁之后。 */
    DETAIL_UNLOCKED,
    /** 实例详情 · 没有后端时存设置。 */
    DETAIL_NO_BACKEND_SAVE,
    /** 实例详情 · 「保存失败：」前缀。 */
    DETAIL_SAVE_FAILED,
    /** 实例详情 · 删单个文件的确认框标题。 */
    DETAIL_DELETE_FILE_TITLE,
    /** 实例详情 · 确认框里确认删文件。 */
    DETAIL_DELETE_CONFIRM,
    /** 实例详情 · 确认框里放弃。 */
    DETAIL_CANCEL,
    /** 实例详情 · 删整个实例的确认框标题。 */
    DETAIL_DELETE_INSTANCE_TITLE,
    /** 实例详情 · 删实例那张卡的标题与按钮。 */
    DETAIL_DELETE_INSTANCE,
    /** 实例详情 · 删除进行中。 */
    DETAIL_DELETING,
    /** 实例详情 · 确认框里确认删实例。 */
    DETAIL_DELETE,
    /** 实例详情 · 连存档一起删的勾选项。 */
    DETAIL_SAVES_TOO,
    /** 实例详情 · 目录里有 mods/ 的提醒。 */
    DETAIL_HAS_MODS,
    /** 实例详情 · 回到启动页。 */
    DETAIL_BACK_TO_LAUNCH,
    /** 实例详情 · 标题右侧的锁定标记。 */
    DETAIL_LOCKED_BADGE,
    /** 实例详情 · 正在读实例目录。 */
    DETAIL_LOADING,
    /** 实例详情 · 资源包目录那一行。 */
    DETAIL_RESOURCEPACK_DIR,
    /** 实例详情 · 已装资源包那一行。 */
    DETAIL_RESOURCEPACKS_INSTALLED,
    /** 实例详情 · 光影目录那一行。 */
    DETAIL_SHADER_DIR,
    /** 实例详情 · 已装光影那一行。 */
    DETAIL_SHADERS_INSTALLED,
    /** 实例详情 · 资源包与光影怎么启停的说明。 */
    DETAIL_PACKS_HINT,
    /** 实例详情 · 打开资源包目录之后。 */
    DETAIL_PACK_DIR_OPENED,
    /** 实例详情 · 打开资源包目录的按钮。 */
    DETAIL_OPEN_PACK_DIR,
    /** 实例详情 · 打开光影目录之后。 */
    DETAIL_SHADER_DIR_OPENED,
    /** 实例详情 · 打开光影目录的按钮。 */
    DETAIL_OPEN_SHADER_DIR,
    /** 实例详情 · 跳去下载光影。 */
    DETAIL_GO_DOWNLOAD_SHADERS,
    /** 实例详情 · 资源包列表标题；也当这一类包的类别名用。 */
    DETAIL_RESOURCEPACKS,
    /** 实例详情 · 光影列表标题；也当这一类包的类别名用。 */
    DETAIL_SHADERS,
    /** 实例详情 · 内存与启动参数那张卡。 */
    DETAIL_MEMORY_TITLE,
    /** 实例详情 · 内存这个数与启动页同一个数的说明。 */
    DETAIL_MEMORY_HINT,
    /** 实例详情 · 内存「跟随默认」开关的标签。 */
    DETAIL_MEMORY_FOLLOW,
    /** 实例详情 · JVM 参数输入框的标签。 */
    DETAIL_JVM_ARGS_LABEL,
    /** 实例详情 · JVM 参数交到哪、影响什么。 */
    DETAIL_JVM_ARGS_HINT,
    /** 实例详情 · 游戏参数输入框的标签。 */
    DETAIL_GAME_ARGS_LABEL,
    /** 实例详情 · 游戏参数放错栏会怎样。 */
    DETAIL_GAME_ARGS_HINT,
    /** 实例详情 · 版本隔离那张卡。 */
    DETAIL_ISOLATION,
    /** 实例详情 · 这个实例在哪那张卡。 */
    DETAIL_WHERE_TITLE,
    /** 实例详情 · 版本目录那一行。 */
    DETAIL_VERSION_DIR,
    /** 实例详情 · 游戏根目录那一行。 */
    DETAIL_GAME_ROOT,
    /** 实例详情 · 存档与模组在哪那一行。 */
    DETAIL_SAVES_MODS_AT,
    /** 实例详情 · 打开实例目录之后。 */
    DETAIL_INSTANCE_DIR_OPENED,
    /** 实例详情 · 打开实例目录的按钮。 */
    DETAIL_OPEN_INSTANCE_DIR,
    /** 实例详情 · 打开存档目录之后。 */
    DETAIL_SAVES_DIR_OPENED,
    /** 实例详情 · 打开存档目录的按钮。 */
    DETAIL_OPEN_SAVES_DIR,
    /** 实例详情 · 共享目录那一行。 */
    DETAIL_SHARED_DIR,
    /** 实例详情 · 共享目录那一行说的是什么。 */
    DETAIL_SHARED_DIR_NOTE,
    /** 实例详情 · 多人服务器子页的入口。 */
    DETAIL_SERVERS,
    /** 实例详情 · 截图子页的入口。 */
    DETAIL_SCREENSHOTS,
    /** 实例详情 · 备份整个实例。 */
    DETAIL_BACKUP_INSTANCE,
    /** 实例详情 · 备注那张卡。 */
    DETAIL_NOTE_TITLE,
    /** 实例详情 · 备注输入框的标签。 */
    DETAIL_NOTE_INPUT_LABEL,
    /** 实例详情 · 保存备注的按钮。 */
    DETAIL_SAVE_NOTE,
    /** 实例详情 · 保存进行中。 */
    DETAIL_SAVING,
    /** 实例详情 · 把备注草稿还原成盘上那份。 */
    DETAIL_REVERT,
    /** 实例详情 · 版本文件那张卡。 */
    DETAIL_VERSION_FILES,
    /** 实例详情 · 版本 json 那一行。 */
    DETAIL_VERSION_JSON,
    /** 实例详情 · 文件在。 */
    DETAIL_PRESENT,
    /** 实例详情 · 版本 json 缺了。 */
    DETAIL_VERSION_JSON_MISSING,
    /** 实例详情 · client jar 缺了。 */
    DETAIL_CLIENT_JAR_MISSING,
    /** 实例详情 · 继承自那一行。 */
    DETAIL_INHERITS_FROM,
    /** 实例详情 · 库条目那一行。 */
    DETAIL_LIBRARY_COUNT,
    /** 实例详情 · 需要的 Java 那一行。 */
    DETAIL_REQUIRED_JAVA,
    /** 实例详情 · 检查文件完整性那张卡。 */
    DETAIL_INTEGRITY_TITLE,
    /** 实例详情 · 完整性检查查什么、不联网。 */
    DETAIL_INTEGRITY_HINT,
    /** 实例详情 · 逐个算 sha1 的检查按钮。 */
    DETAIL_CHECK_SHA1,
    /** 实例详情 · 只比大小的检查按钮。 */
    DETAIL_CHECK_FAST,
    /** 实例详情 · 正在读版本清单。 */
    DETAIL_READING_MANIFEST,
    /** 实例详情 · 清单条目那一行。 */
    DETAIL_MANIFEST_ENTRIES,
    /** 实例详情 · 结论那一行。 */
    DETAIL_VERDICT,
    /** 实例详情 · 缺的文件那一行。 */
    DETAIL_MISSING_FILES,
    /** 实例详情 · 对不上的文件那一行。 */
    DETAIL_BROKEN_FILES,
    /** 实例详情 · 要补多少那一行。 */
    DETAIL_TO_REPAIR,
    /** 实例详情 · 问题文件的状态：缺。 */
    DETAIL_STATE_MISSING,
    /** 实例详情 · 问题文件的状态：坏。 */
    DETAIL_STATE_BROKEN,
    /** 实例详情 · 只比大小时的局限。 */
    DETAIL_SIZE_ONLY_WARNING,
    /** 实例详情 · 清掉检查结果。 */
    DETAIL_CLEAR_RESULT,
    /** 实例详情 · 占了多少地方那张卡。 */
    DETAIL_DISK_USAGE_TITLE,
    /** 实例详情 · 注意那张卡。 */
    DETAIL_ATTENTION,
    /** 实例详情 · 保存按钮。 */
    DETAIL_SAVE,
    /** 实例详情 · 当前 Java 设置那一行。 */
    DETAIL_JAVA_CURRENT,
    /** 实例详情 · 没设 Java 时的说明。 */
    DETAIL_JAVA_AUTO,
    /** 实例详情 · 推荐那一行。 */
    DETAIL_JAVA_RECOMMENDED,
    /** 实例详情 · Java 路径输入框的标签。 */
    DETAIL_JAVA_PATH_LABEL,
    /** 实例详情 · 本机一个 Java 都没探测到。 */
    DETAIL_JAVA_NONE_FOUND,
    /** 实例详情 · 跟随设置里的默认隔离。 */
    DETAIL_ISOLATION_FOLLOW,
    /** 实例详情 · 改完要保存才生效的提醒。 */
    DETAIL_AFTER_SAVE,
    /** 实例详情 · 正在合并。 */
    DETAIL_MERGING,
    /** 实例详情 · 复制到游戏根目录的按钮。 */
    DETAIL_MERGE_TO_ROOT,
    /** 实例详情 · 复制而不是移动的说明。 */
    DETAIL_MERGE_NOTE,
    /** 实例详情 · 目录不存在。 */
    DETAIL_NONE,

    // ---- 实例详情页（续）----
    /** 实例详情 · 备注被清空了。 */
    DETAIL_NOTE_CLEARED,
    /** 实例详情 · 备注存好了。 */
    DETAIL_NOTE_SAVED,
    /** 实例详情 · 删实例前正在数文件。 */
    DETAIL_COUNTING_DIR,
    /** 实例详情 · 隔离开关当前是开。 */
    DETAIL_ISOLATION_ON,
    /** 实例详情 · 隔离开关当前是关。 */
    DETAIL_ISOLATION_OFF,
    /** 实例详情 · 开着隔离意味着什么。 */
    DETAIL_ISOLATION_ON_HINT,
    /** 实例详情 · 目录不是标准形状时不给开关。 */
    DETAIL_ISOLATION_NO_TOGGLE,
    /** 实例详情 · 存档与模组跟着别的版本共用时的后缀。 */
    DETAIL_SHARED_NOTE,

    /** 实例详情 · 补齐正在进行时按钮上的那三个字（没有数字）。 */
    DETAIL_REPAIRING,

    /** 实例详情 · 数据包这一类包的名字（列表标题与空态提示用）。 */
    DETAIL_DATAPACKS,

    // ---- 实例页（docs/73 H3 第五批，2026-12-05）----
    /** 实例页 · 返回上一页的按钮。 */
    INSTANCE_BACK,
    /** 实例页 · 整页标题（PCL 的「版本选择」）。 */
    INSTANCE_TITLE,
    /** 实例页 · 标题下面那段说明：扫描与新建各是干什么的。 */
    INSTANCE_INTRO,
    /** 实例页 · 游戏目录输入框的标签。 */
    INSTANCE_ROOT_LABEL,
    /** 实例页 · 选目录对话框的标题。 */
    INSTANCE_PICK_ROOT_TITLE,
    /** 实例页 · 选目录的按钮。 */
    INSTANCE_PICK,
    /** 实例页 · 重扫目录的按钮。 */
    INSTANCE_SCAN,
    /** 实例页 · 从别的启动器找游戏目录。 */
    INSTANCE_IMPORT,
    /** 实例页 · 还原实例时选 zip 备份的对话框标题。 */
    INSTANCE_PICK_BACKUP,
    /** 实例页 · 还原进行中的按钮。 */
    INSTANCE_RESTORING,
    /** 实例页 · 从 zip 还原实例的按钮。 */
    INSTANCE_RESTORE,
    /** 实例页 · 搜索框的标签，写明能搜哪几个字段。 */
    INSTANCE_SEARCH_LABEL,
    /** 实例页 · 清空搜索词。 */
    INSTANCE_SEARCH_CLEAR,
    /** 实例页 · 关掉分段、铺成一片。 */
    INSTANCE_GROUP_FLAT,
    /** 实例页 · 按组分段摆。 */
    INSTANCE_GROUP_SECTIONED,
    /** 实例页 · 一条都没分组时那段说明。 */
    INSTANCE_GROUP_EMPTY_HINT,
    /** 实例页 · 批量给几条实例分组的按钮。 */
    INSTANCE_GROUP_BATCH,
    /** 实例页 · 把扫到的全登记。 */
    INSTANCE_REGISTER_ALL,
    /** 实例页 · 搜索词生效时，只登记眼前这批。 */
    INSTANCE_REGISTER_ALL_FILTERED,
    /** 实例页 · 登记之后能做什么。 */
    INSTANCE_REGISTER_ALL_HINT,
    /** 实例页 · 「直接调用」只是临时玩这一趟的说明。 */
    INSTANCE_DIRECT_LAUNCH_NOTE,
    /** 实例页 · 分段里「没归过类」那一段的标题。 */
    INSTANCE_SECTION_UNGROUPED,
    /** 实例页 · 整组改名的按钮。 */
    INSTANCE_RENAME,
    /** 实例页 · 勾选的实例本来就在那个组里。 */
    INSTANCE_GROUP_NO_CHANGE,
    /** 实例页 · 后端没装配，写不了实例登记。 */
    INSTANCE_ERR_NO_REGISTRY,
    /** 实例页 · 后端没装配，存不了收藏。 */
    INSTANCE_ERR_NO_PIN,
    /** 实例页 · 后端没装配，存不了锁定状态。 */
    INSTANCE_ERR_NO_LOCK,
    /** 实例页 · 后端没装配，存不了备注。 */
    INSTANCE_ERR_NO_NOTE,
    /** 实例页 · 后端没装配，存不了分组。 */
    INSTANCE_ERR_NO_GROUP,
    /** 实例页 · 后端没装配，移除不了登记。 */
    INSTANCE_ERR_NO_REMOVE,
    /** 实例页 · 后端没装配，还原不了实例。 */
    INSTANCE_ERR_NO_RESTORE,
    /** 实例页 · 后端没装配，建不了实例。 */
    INSTANCE_ERR_NO_CREATE,
    /** 实例页 · 登记失败的前缀。 */
    INSTANCE_FAIL_REGISTER,
    /** 实例页 · 存内存设置失败的前缀。 */
    INSTANCE_FAIL_SAVE,
    /** 实例页 · 收藏没存上的前缀。 */
    INSTANCE_FAIL_PIN,
    /** 实例页 · 锁定状态没存上的前缀。 */
    INSTANCE_FAIL_LOCK,
    /** 实例页 · 备注没存上的前缀。 */
    INSTANCE_FAIL_NOTE,
    /** 实例页 · 分组没存上的前缀。 */
    INSTANCE_FAIL_GROUP,
    /** 实例页 · 移除登记失败的前缀。 */
    INSTANCE_FAIL_REMOVE,
    /** 实例页 · 还原失败的前缀。 */
    INSTANCE_FAIL_RESTORE,
    /** 实例页 · 复制失败的前缀。 */
    INSTANCE_FAIL_COPY,
    /** 实例页 · 还原被取消了。 */
    INSTANCE_RESTORE_CANCELLED,
    /** 实例页 · 复制被取消了，说明已经拷过去的那份还在。 */
    INSTANCE_COPY_CANCELLED,
    /** 实例页 · 没填游戏目录就想删文件。 */
    INSTANCE_NEED_ROOT_FOR_DELETE,
    /** 实例页 · 没填游戏目录就想新建实例。 */
    INSTANCE_NEED_ROOT_FOR_CREATE,
    /** 实例页 · 没填版本号就想新建实例。 */
    INSTANCE_NEED_VERSION,
    /** 实例页 · 新建被取消了，说明已下好的文件会留着。 */
    INSTANCE_CREATE_CANCELLED,
    /** 实例页 · 新建刚起步、还没进任何阶段时的进度行。 */
    INSTANCE_STEP_PREPARING,
    /** 实例页 · 删除确认框的标题。 */
    INSTANCE_DELETE_TITLE,
    /** 实例页 · 删除确认框里「连存档一起删」的勾选项。 */
    INSTANCE_DELETE_SAVES_TOO,
    /** 实例页 · 删除确认框里提醒目录里有 mods/。 */
    INSTANCE_DELETE_MODS,
    /** 实例页 · 删除进行中的按钮。 */
    INSTANCE_DELETE_DELETING,
    /** 实例页 · 删除确认框的确认按钮。 */
    INSTANCE_DELETE_CONFIRM,
    /** 实例页 · 删除二次确认框的标题。 */
    INSTANCE_DELETE_AGAIN_TITLE,
    /** 实例页 · 删除二次确认框里说明会把所有东西删除且不可恢复。 */
    INSTANCE_DELETE_ALL,
    /** 实例页 · 对话框的取消按钮。 */
    INSTANCE_CANCEL,
    /** 实例页 · 新建卡片的小标题。 */
    INSTANCE_NEW_TITLE,
    /** 实例页 · 新建卡片上还没填游戏目录。 */
    INSTANCE_NEW_NEED_DIR,
    /** 实例页 · 实例名输入框的标签。 */
    INSTANCE_NEW_NAME_LABEL,
    /** 实例页 · 新建卡片说明会做什么。 */
    INSTANCE_NEW_HINT,
    /** 实例页 · 创建进行中的按钮。 */
    INSTANCE_NEW_BUSY,
    /** 实例页 · 开始创建的按钮。 */
    INSTANCE_NEW_CREATE,
    /** 实例页 · 创建进行中时收起表单的按钮。 */
    INSTANCE_NEW_FOLD,
    /** 实例页 · 版本号输入框的标签。 */
    INSTANCE_VERSION_LABEL,
    /** 实例页 · 清单读取中的按钮。 */
    INSTANCE_VERSION_LOADING,
    /** 实例页 · 重读版本清单的按钮。 */
    INSTANCE_VERSION_RELOAD,
    /** 实例页 · 正在读清单，一行灰字。 */
    INSTANCE_VERSION_READING,
    /** 实例页 · 清单是空的，仍可手填。 */
    INSTANCE_VERSION_EMPTY,
    /** 实例卡片 · 去启动。 */
    INSTANCE_CARD_LAUNCH,
    /** 实例卡片 · 进实例详情。 */
    INSTANCE_CARD_DETAILS,
    /** 实例卡片 · 复制成另一份。 */
    INSTANCE_CARD_COPY,
    /** 实例卡片 · 删除磁盘上的文件。 */
    INSTANCE_CARD_DELETE,
    /** 实例卡片 · 还没分组时的按钮。 */
    INSTANCE_CARD_GROUP,
    /** 实例卡片 · 已经有分组、要换一个。 */
    INSTANCE_CARD_REGROUP,
    /** 实例卡片 · 只移除登记、不删文件。 */
    INSTANCE_CARD_REMOVE,
    /** 实例卡片 · 还没写过备注时那一行。 */
    INSTANCE_CARD_ADD_NOTE,
    /** 实例页 · 异常没有可读信息时的兜底。 */
    INSTANCE_UNKNOWN_ERROR,
    /** 实例卡片 · 加载器徽标：没有加载器。 */
    INSTANCE_LOADER_VANILLA,
    /** 实例卡片 · 加载器徽标：认不出来的那种。 */
    INSTANCE_LOADER_OTHER,
    /** 实例页 · 安装阶段：还没开始。 */
    INSTANCE_STEP_IDLE,
    /** 实例页 · 安装阶段：解析版本元数据。 */
    INSTANCE_STEP_PLANNING,
    /** 实例页 · 安装阶段：下载游戏文件。 */
    INSTANCE_STEP_DOWNLOADING,
    /** 实例页 · 安装阶段：检查 Java。 */
    INSTANCE_STEP_JAVA_CHECK,
    /** 实例页 · 安装阶段：下载 Java 运行时。 */
    INSTANCE_STEP_JAVA_INSTALL,
    /** 实例页 · 安装阶段：装加载器。 */
    INSTANCE_STEP_LOADER,
    /** 实例页 · 安装阶段：登记实例。 */
    INSTANCE_STEP_REGISTERING,
    /** 实例页 · 安装阶段：完成。 */
    INSTANCE_STEP_DONE,

    // ---- 启动页（docs/73 H3 第六批，2026-12-05）----
    /** 启动页 · 后端没装配。 */
    LAUNCH_ERR_NO_BACKEND,
    /** 启动页 · 标题下面那段说明：卡片与身份各在哪。 */
    LAUNCH_INTRO,
    /** 启动页 · 去版本选择副页面。 */
    LAUNCH_MANAGE,
    /** 启动页 · 展开「游戏目录与 Java」这一块。 */
    LAUNCH_ADV_EXPAND,
    /** 启动页 · 收起「游戏目录与 Java」这一块。 */
    LAUNCH_ADV_COLLAPSE,
    /** 启动页 · 直调临时切到被调实例的游戏根：说明全局目录未动。 */
    LAUNCH_DIRECT_ROOT_NOTE,
    /** 启动页 · Java 运行时那一行的小标题。 */
    LAUNCH_JAVA_TITLE,
    /** 启动页 · 正在补 Java 的按钮。 */
    LAUNCH_JAVA_INSTALLING,
    /** 启动页 · 正在探测 Java 的按钮。 */
    LAUNCH_JAVA_DETECTING,
    /** 启动页 · 重新探测 Java 的按钮。 */
    LAUNCH_JAVA_REDETECT,
    /** 启动页 · 还没探测过 Java。 */
    LAUNCH_JAVA_NOT_DETECTED,
    /** 启动页 · 正在探测本机 Java。 */
    LAUNCH_JAVA_DETECTING_HINT,
    /** 启动页 · 探测 Java 失败的前缀。 */
    LAUNCH_FAIL_JAVA_DETECT,
    /** 启动页 · 补 Java 失败的前缀。 */
    LAUNCH_FAIL_JAVA_INSTALL,
    /** 启动页 · 一个 Java 都没找到。 */
    LAUNCH_JAVA_NONE,
    /** 启动页 · 直连服务器输入框的标签。 */
    LAUNCH_QUICK_SERVER_LABEL,
    /** 启动页 · 直连服务器没填时的说明。 */
    LAUNCH_QUICK_SERVER_HINT,
    /** 启动页 · 直连服务器填了之后的说明。 */
    LAUNCH_QUICK_SERVER_SET,
    /** 启动页 · 这一版不支持 --quickPlayMultiplayer 的退路说明。 */
    LAUNCH_QUICK_SERVER_FALLBACK,
    /** 启动页 · 取消「直接进这个存档」。 */
    LAUNCH_QUICK_WORLD_CLEAR,
    /** 启动页 · 这一版不支持 --quickPlaySingleplayer。 */
    LAUNCH_QUICK_WORLD_UNSUPPORTED,
    /** 启动页 · 存档与直连都给时以存档为准。 */
    LAUNCH_QUICK_WORLD_WINS,
    /** 启动页 · 筛过之后那批日志的名称。 */
    LAUNCH_LOG_FILTERED,
    /** 启动页 · 全量日志的名称。 */
    LAUNCH_LOG_ALL,
    /** 启动页 · 复制日志。 */
    LAUNCH_COPY,
    /** 启动页 · 导出日志到文件。 */
    LAUNCH_EXPORT,
    /** 启动页 · 清空日志显示。 */
    LAUNCH_LOG_CLEAR,
    /** 启动页 · 日志已清空。 */
    LAUNCH_LOG_CLEARED,
    /** 启动页 · 打开崩溃报告目录。 */
    LAUNCH_OPEN_CRASH_DIR,
    /** 启动页 · 没选中实例，导不出去。 */
    LAUNCH_EXPORT_NO_INSTANCE,
    /** 启动页 · 日志是空的，没东西可导。 */
    LAUNCH_EXPORT_EMPTY,
    /** 启动页 · 建导出目录失败的前缀。 */
    LAUNCH_FAIL_MKDIR,
    /** 启动页 · 导出失败的前缀。 */
    LAUNCH_FAIL_EXPORT,
    /** 启动页 · 没选中实例，定位不到崩溃报告目录。 */
    LAUNCH_CRASH_NO_INSTANCE,
    /** 启动页 · 把崩溃报告全文收起来。 */
    LAUNCH_CRASH_COLLAPSE,
    /** 启动页 · 摊开崩溃报告全文。 */
    LAUNCH_CRASH_EXPAND,
    /** 启动页 · 复制整份崩溃报告。 */
    LAUNCH_CRASH_COPY_ALL,
    /** 启动页 · 复制全文时那份东西的名字。 */
    LAUNCH_CRASH_REPORT_FULL,
    /** 启动页 · 打开崩溃报告所在目录。 */
    LAUNCH_OPEN_DIR,
    /** 启动页 · 启动浮层的标题。 */
    LAUNCH_STARTING_GAME,
    /** 启动页 · 浮层里「当前步骤」那一格。 */
    LAUNCH_CURRENT_STEP,
    /** 启动页 · 浮层里「启动进度」那一格。 */
    LAUNCH_PROGRESS,
    /** 启动页 · 浮层上取消启动的按钮。 */
    LAUNCH_CANCEL,
    /** 启动页 · 状态行：还没启动。 */
    LAUNCH_STATUS_IDLE,
    /** 启动页 · 启动失败的前缀。 */
    LAUNCH_FAIL_LAUNCH,
    /** 启动页 · 左栏还没有选版本。 */
    LAUNCH_NOT_SELECTED,
    /** 启动页 · 还没选版本时左栏那句指路。 */
    LAUNCH_NOT_SELECTED_HINT,
    /** 启动页 · 离线用户名输入框的标签。 */
    LAUNCH_OFFLINE_NAME,
    /** 启动页 · 离线用户名会被记住。 */
    LAUNCH_OFFLINE_NAME_HINT,
    /** 启动页 · 这一版正在跑时主按钮上的字。 */
    LAUNCH_BTN_RUNNING,
    /** 启动页 · 正在拉起进程时主按钮上的字。 */
    LAUNCH_BTN_STARTING,
    /** 启动页 · 主按钮：启动游戏。 */
    LAUNCH_BTN_LAUNCH,
    /** 启动页 · 左栏的结束按钮。 */
    LAUNCH_BTN_STOP,
    /** 启动页 · 起来的过程中那颗灰按钮。 */
    LAUNCH_BTN_STARTING_WAIT,
    /** 启动页 · 卡片上的「运行中」标记。 */
    LAUNCH_TAG_RUNNING,
    /** 启动页 · 卡片上的「当前」标记。 */
    LAUNCH_TAG_CURRENT,
    /** 启动页 · 卡片在跑时那行说明。 */
    LAUNCH_TILE_RUNNING_HINT,
    /** 启动页 · 卡片上的结束按钮。 */
    LAUNCH_STOP_GAME,
    /** 启动页 · 结束游戏前的二次确认标题。 */
    LAUNCH_STOP_CONFIRM_TITLE,
    /** 启动页 · 结束游戏前的二次确认正文。 */
    LAUNCH_STOP_CONFIRM_BODY,

    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_TITLE。 */
    SAVES_REPAIR_TITLE,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_HINT。 */
    SAVES_REPAIR_HINT,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_BTN。 */
    SAVES_REPAIR_BTN,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_BUSY。 */
    SAVES_REPAIR_BUSY,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_DIALOG_TITLE。 */
    SAVES_REPAIR_DIALOG_TITLE,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_HEALTHY。 */
    SAVES_REPAIR_HEALTHY,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_CONFIRM。 */
    SAVES_REPAIR_CONFIRM,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_CLOSE。 */
    SAVES_REPAIR_CLOSE,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_NOT_REPAIRABLE。 */
    SAVES_REPAIR_NOT_REPAIRABLE,
    /** 修复界面文案（2027-01-01 加）：SAVES_REPAIR_NEED_BACKUP。 */
    SAVES_REPAIR_NEED_BACKUP,
    /** 修复界面文案（2027-01-01 加）：LAUNCH_REPAIR_TITLE。 */
    LAUNCH_REPAIR_TITLE,
    /** 修复界面文案（2027-01-01 加）：LAUNCH_REPAIR_BTN。 */
    LAUNCH_REPAIR_BTN,
    /** 修复界面文案（2027-01-01 加）：LAUNCH_REPAIR_BUSY。 */
    LAUNCH_REPAIR_BUSY,
    /** 修复界面文案（2027-01-01 加）：启动失败修复弹窗里的说明。 */
    LAUNCH_REPAIR_HINT,
    /** 修复界面文案（2027-01-01 加）：LAUNCH_REPAIR_IGNORE。 */
    LAUNCH_REPAIR_IGNORE,
    /** 修复界面文案（2027-01-01 加）：LAUNCH_REPAIR_NO_ISSUES。 */
    LAUNCH_REPAIR_NO_ISSUES,
    /** 修复界面文案（2027-01-01 加）：LAUNCH_REPAIR_DONE。 */
    LAUNCH_REPAIR_DONE,
    /** 启动页 · 卡片上的版本设置按钮。 */
    LAUNCH_VERSION_SETTINGS,
    /** 启动页 · 身份图示：正版账号。 */
    LAUNCH_ID_MS_TITLE,
    /** 启动页 · 身份图示：正版账号的说明。 */
    LAUNCH_ID_MS_DETAIL,
    /** 启动页 · 身份图示：外置登录。 */
    LAUNCH_ID_AUTH_TITLE,
    /** 启动页 · 身份图示：外置登录的说明。 */
    LAUNCH_ID_AUTH_DETAIL,
    /** 启动页 · 身份图示：离线模式。 */
    LAUNCH_ID_OFFLINE_TITLE,
    /** 启动页 · 身份图示：离线模式的说明。 */
    LAUNCH_ID_OFFLINE_DETAIL,
    /** 启动页 · 身份三格：正版。 */
    LAUNCH_ID_TAB_MS,
    /** 启动页 · 身份三格：离线。 */
    LAUNCH_ID_TAB_OFFLINE,
    /** 启动页 · 身份三格：第三方。 */
    LAUNCH_ID_TAB_AUTH,
    /** 启动页 · 一个微软账号都没有。 */
    LAUNCH_ID_EMPTY_MS,
    LAUNCH_ID_MS_LOGIN,
    /** 启动页 · 账号行下面的小字：外置登录。 */
    LAUNCH_ID_KIND_AUTH,
    /** 启动页 · 账号行下面的小字：微软账号。 */
    LAUNCH_ID_KIND_MS,
    /** 启动页 · 去管理账号。 */
    LAUNCH_ID_MANAGE,
    /** 启动页 · 账号行：这就是当前那个。 */
    LAUNCH_ID_PICKED,
    /** 启动页 · 账号行：点一下换成它。 */
    LAUNCH_ID_PICK,
    /** 启动页 · 主按钮为什么是灰的：还没选版本。 */
    LAUNCH_BLOCK_NO_SELECTION,
    /** 启动页 · 阶段文字：正在验证正版账号。 */
    LAUNCH_STAGE_VERIFY_MS,
    /** 启动页 · 阶段文字：正在验证外置登录。 */
    LAUNCH_STAGE_VERIFY_AUTH,
    /** 启动页 · 阶段文字：正在准备外置登录。 */
    LAUNCH_STAGE_PREPARE_AUTH,
    /** 启动页 · 阶段文字：进程起来了。 */
    LAUNCH_STAGE_STARTED,
    /** 启动页 · 阶段文字：正在停。 */
    LAUNCH_STAGE_STOPPING,
    LAUNCH_CANCEL_PENDING,
    /** 启动页 · 正版账号验证失败的前缀。 */
    LAUNCH_FAIL_AUTH_MS,
    /** 启动页 · 外置登录验证失败的前缀。 */
    LAUNCH_FAIL_AUTH_EXTERNAL,
    /** 启动页 · 外置登录准备失败的前缀。 */
    LAUNCH_FAIL_AUTH_SETUP,
    /** 启动页 · 外置登录失败后该去哪。 */
    LAUNCH_AUTH_SETUP_RETRY,
    /** 启动页 · 自动备份没做成的前缀。 */
    LAUNCH_BACKUP_FAILED,
    /** 启动页 · 自动备份做成了的前缀。 */
    LAUNCH_BACKUP_DONE,
    /** 启动页 · 右列版本区的小标题（没扫到的时候只写这两个字）。 */
    LAUNCH_TITLE_VERSION,
    /** 启动页 · 目录里没扫到版本，前半句。 */
    LAUNCH_EMPTY_ROOT_HEAD,
    /** 启动页 · 没扫到版本，目录在这一页的折叠块里改。 */
    LAUNCH_EMPTY_ROOT_IN_PLACE,
    /** 启动页 · 没扫到版本，目录在设置页里改。 */
    LAUNCH_EMPTY_ROOT_ELSEWHERE,
    /** 启动页 · Java 行尾：这份是启动器自己下的。 */
    LAUNCH_JAVA_MANAGED,
    /** 帮助页 · 标题下面那句「每一章只讲这件事该点哪里」。 */
    HELP_INTRO,

    // ---- 联机页（docs/73 H3 第八批）----
    /** 联机页 · 标题下面那句「这一页管什么」。 */
    LINK_INTRO,
    /** 联机页 · 写「本地联机」还是「服务器」。 */
    LINK_TAB_LOCAL,
    /** 联机页 · 两颗芯片的左与右。 */
    LINK_TAB_SERVER,
    /** 联机页 · 跨网直连那张卡的标题。 */
    LINK_CROSS_TITLE,
    /** 联机页 · 跨网直连那张卡的角标：不用装东西。 */
    LINK_CROSS_BADGE,
    /** 联机页 · 跨网直连的两条路（IPv6 与端口映射各一条）。 */
    LINK_CROSS_INTRO,
    /** 联机页 · 端口输入框的标签。 */
    LINK_PORT_LABEL,
    /** 联机页 · 重新扫网卡的按钮。 */
    LINK_PORT_RELOAD,
    /** 联机页 · 端口填哪个数字。 */
    LINK_PORT_NOTE,
    /** 联机页 · 端口填得不在范围内。 */
    LINK_PORT_INVALID,
    /** 联机页 · 这台机器上没有公网地址可发。 */
    LINK_NO_PUBLIC_ADDR,
    /** 联机页 · 公网 IPv6 那段提示。 */
    LINK_IPV6_HINT,
    /** 联机页 · 复制提示里对 IPv6 那条地址的叫法。 */
    LINK_IPV6_ADDR,
    /** 联机页 · 复制提示里对 IPv4 那条地址的叫法。 */
    LINK_IPV4_ADDR,
    /** 联机页 · 复制提示里对「直连地址」那个输入框的叫法。 */
    LINK_DIRECT_ADDR,
    /** 联机页 · 找不到内网地址时，提示里先说这一句。 */
    LINK_LAN_FALLBACK_HOST,
    /** 联机页 · 认出 100.64 开头那条是运营商级 NAT。 */
    LINK_CARRIER_NAT,
    /** 联机页 · 本地程序联机那张卡的标题。 */
    LINK_PROGRAM_TITLE,
    /** 联机页 · 本地程序联机那张卡的角标：拉起一个程序。 */
    LINK_PROGRAM_BADGE,
    /** 联机页 · 本地程序联机那张卡在讲什么。 */
    LINK_PROGRAM_INTRO,
    /** 联机页 · 程序路径输入框的标签。 */
    LINK_PROGRAM_LABEL,
    /** 联机页 · 挑程序那个文件选择框的标题。 */
    LINK_PROGRAM_PICK,
    /** 联机页 · 把程序路径清空的按钮。 */
    LINK_PROGRAM_RESET,
    /** 联机页 · 后端没装配，起不了外部程序。 */
    LINK_PROGRAM_NO_BACKEND,
    /** 联机页 · 填的路径下没有那个文件。 */
    LINK_PROGRAM_NOT_FILE,
    /** 联机页 · 正在拉起那个程序。 */
    LINK_PROGRAM_STARTING,
    /** 联机页 · 起程序那个按钮。 */
    LINK_PROGRAM_START,
    /** 联机页 · 程序启动被取消了。 */
    LINK_PROGRAM_CANCELLED,
    /** 联机页 · 手动填地址那张卡的标题。 */
    LINK_MANUAL_TITLE,
    /** 联机页 · 手动填地址那张卡在讲什么。 */
    LINK_MANUAL_INTRO,
    /** 联机页 · 地址输入框的标签，带示例。 */
    LINK_ADDR_LABEL,
    /** 联机页 · 地址填得既不认 IP 也不认 IP:端口。 */
    LINK_ADDR_INVALID,
    /** 联机页 · 解析并复制那个按钮。 */
    LINK_ADDR_RESOLVE,
    /** 联机页 · 直接进那个按钮。 */
    LINK_ADDR_PLAY,
    /** 联机页 · 后端没装配，读不到服务端登记。 */
    LINK_SERVER_NO_BACKEND,
    /** 联机页 · 读服务端登记失败的前缀。 */
    LINK_SERVER_READ_FAILED,
    /** 联机页 · 自己开的那几台服务器那张卡。 */
    LINK_MY_SERVERS,
    /** 联机页 · 这一页只管开关，装在哪一页。 */
    LINK_MY_SERVERS_NOTE,
    /** 联机页 · 一台服务端都没登记过。 */
    LINK_SERVER_EMPTY,
    /** 联机页 · 刷新服务端列表。 */
    LINK_REFRESH_LIST,
    /** 联机页 · 控制台那张卡。 */
    LINK_CONSOLE,
    /** 联机页 · 服务端在跑。 */
    LINK_RUNNING,
    /** 联机页 · 服务端没在跑。 */
    LINK_STOPPED,
    /** 联机页 · 起来了但还没有任何输出。 */
    LINK_CONSOLE_EMPTY,
    /** 联机页 · 控制台命令输入框的标签。 */
    LINK_COMMAND_LABEL,
    /** 联机页 · 发命令那个按钮。 */
    LINK_SEND,
    /** 联机页 · 后端没装配，删不了登记。 */
    LINK_FORGET_NO_BACKEND,
    /** 联机页 · 从登记里去掉失败的前缀。 */
    LINK_FORGET_FAILED,
    /** 联机页 · 服务端在跑时那个按钮。 */
    LINK_STOP_SERVER,
    /** 联机页 · 服务端没在跑时那个按钮。 */
    LINK_START_SERVER,
    /** 联机页 · 打开服务端配置那个按钮。 */
    LINK_CONFIG,
    /** 联机页 · 打开服务端目录那个按钮。 */
    LINK_DIR,
    /** 联机页 · 把一台服务端从列表里去掉的按钮。 */
    LINK_FROM_LIST,
    /** 联机页 · 外来目录首启确认的标题。 */
    LINK_SCRIPT_CONFIRM_TITLE,
    /** 联机页 · 外来目录首启确认的说明。 */
    LINK_SCRIPT_CONFIRM_BODY,
    /** 联机页 · 外来目录首启确认的「确认并启动」按钮。 */
    LINK_SCRIPT_CONFIRM_START,
    /** 联机页 · 外来目录首启确认的「先不启动」按钮。 */
    LINK_SCRIPT_CONFIRM_NOT_NOW,
    /** 联机页 · 读不到脚本摘要时的一句。 */
    LINK_SCRIPT_CONFIRM_NO_STAT,
    /** 联机页 · 在线玩家那张卡。 */
    LINK_PLAYERS,
    /** 联机页 · 还没问过时的按钮：看谁在线。 */
    LINK_CHECK_ONLINE,
    /** 联机页 · 问过一次之后的按钮：刷新。 */
    LINK_REFRESH,
    /** 联机页 · 问过了，确实一个人都没有。 */
    LINK_NOBODY_ONLINE,
    /** 联机页 · 把一个人踢下线。 */
    LINK_KICK,
    /** 联机页 · 为什么只能踢自己开的服。 */
    LINK_KICK_NOTE,
    /** 联机页 · 服务端没给回执，没问出来。 */
    LINK_PLAYERS_EMPTY_REPLY,
    /** 联机页 · 这条命令走的是标准输入，没有回执。 */
    LINK_PLAYERS_STDIN,
    /** 联机页 · 问名单时服务端已经停了。 */
    LINK_PLAYERS_NOT_RUNNING,
    /** 联机页 · 这条地址是局域网里的。 */
    LINK_LAN_ADDR,
    /** 联机页 · 这条地址是公网 IPv6，对方也有就能连。 */
    LINK_IPV6_ROW,
    /** 联机页 · 这条地址是公网 IPv4，映射完才连得进来。 */
    LINK_IPV4_ROW,
    /** 联机页 · 复制这一条地址的按钮。 */
    LINK_COPY_ADDR,

    // ---- 实例详情 · 已装模组（docs/73 H3 第九批）----
    /** 实例详情 · 模组区 · 正在读 mods 目录。 */
    MOD_SCANNING,
    /** 实例详情 · 模组区 · 还没读到目录。 */
    MOD_NOT_SCANNED_YET,
    /** 实例详情 · 模组区 · 还没有 mods/ 目录。 */
    MOD_NO_MODS_DIR,
    /** 实例详情 · 模组区 · 检查更新进行中。 */
    MOD_UPDATE_CHECKING,
    /** 实例详情 · 模组区 · 检查更新按钮。 */
    MOD_CHECK_UPDATES,
    /** 实例详情 · 模组区 · 退出多选。 */
    MOD_EXIT_PICK,
    /** 实例详情 · 模组区 · 进入多选更新。 */
    MOD_PICK_UPDATES,
    /** 实例详情 · 模组区 · 全选可更新的。 */
    MOD_PICK_ALL,
    /** 实例详情 · 模组区 · 取消全选。 */
    MOD_UNPICK_ALL,
    /** 实例详情 · 模组区 · 更新进行中。 */
    MOD_UPDATING,
    /** 实例详情 · 模组区 · 查冲突进行中。 */
    MOD_CONFLICT_CHECKING,
    /** 实例详情 · 模组区 · 查冲突按钮。 */
    MOD_CHECK_CONFLICTS,
    /** 实例详情 · 模组区 · 去下载页装模组。 */
    MOD_GO_DOWNLOAD,
    /** 实例详情 · 模组区 · 重新扫描。 */
    MOD_RESCAN,
    /** 实例详情 · 模组区 · 检查更新失败的前缀。 */
    MOD_UPDATE_FAILED,
    /** 实例详情 · 模组区 · 查冲突失败的前缀。 */
    MOD_CONFLICT_FAILED,
    /** 实例详情 · 模组区 · 一个都没勾就点了更新。 */
    MOD_NOTHING_PICKED,
    /** 实例详情 · 模组区 · 整批更新失败的前缀。 */
    MOD_BATCH_FAILED,
    /** 实例详情 · 模组区 · 批量里失败项清单的前缀。 */
    MOD_BATCH_LIST_FAILED,
    /** 实例详情 · 模组区 · 这个实例一个模组都没有。 */
    MOD_EMPTY_HINT,
    /** 实例详情 · 模组区 · 有模组但全部停用了。 */
    MOD_ALL_DISABLED_HINT,
    /** 实例详情 · 模组区 · 把共享目录里的模组搬进来是复制。 */
    MOD_LEGACY_NOTE,
    /** 实例详情 · 模组区 · 搬进这个实例。 */
    MOD_ADOPT,
    /** 实例详情 · 模组区 · 这一条已经选进更新队列。 */
    MOD_PICKED_IN_QUEUE,
    /** 实例详情 · 模组区 · 点这一条选进更新队列。 */
    MOD_PICK_TO_QUEUE,
    /** 实例详情 · 模组区 · Modrinth 不认识这个文件。 */
    MOD_UNKNOWN_ON_MODRINTH,
    /** 实例详情 · 模组区 · 没有适配当前版本的更新。 */
    MOD_NO_COMPATIBLE,
    /** 实例详情 · 模组区 · 收起已停用分组。 */
    MOD_COLLAPSE,
    /** 实例详情 · 模组区 · 展开已停用分组。 */
    MOD_EXPAND,
    /** 实例详情 · 模组区 · 停用是怎么实现的。 */
    MOD_DISABLED_EXPLAIN,
    /** 实例详情 · 模组区 · 冲突结论是哪来的。 */
    MOD_CONFLICT_SOURCE,
    /** 实例详情 · 模组区 · 有声明冲突但两个都没装。 */
    MOD_CONFLICT_NONE_TITLE,
    MOD_CONFLICT_FLAG,
    /** 实例详情 · 模组区 · 双方都声明了不兼容。 */
    MOD_CONFLICT_MUTUAL,
    /** 实例详情 · 模组区 · 知道了，关掉冲突卡片。 */
    MOD_KNOW,
    /** 实例详情 · 模组区 · 查不到具体版本号时的兜底叫法。 */
    MOD_NEW_VERSION,
    /** 实例详情 · 模组区 · 装一份文件没成的前缀。 */
    MOD_INSTALL_FAILED,
    /** 实例详情 · 模组区 · 装到一半被取消。 */
    MOD_INSTALL_CANCELLED,

    // ---- 实例详情 · 已装模组 · 固定句（docs/73 H3 第九批）----
    /** 实例详情 · 模组区 · 这个实例没记游戏版本，查不了更新。 */
    MOD_NO_GAME_VERSION,
    /** 实例详情 · 模组区 · 没有可检查的 .jar。 */
    MOD_NOTHING_TO_CHECK,
    /** 实例详情 · 模组区 · mods/ 里没有启用的 .jar，没得查。 */
    MOD_CONFLICT_NOTHING,
    /** 实例详情 · 模组区 · 没发现两个都装着的不兼容。 */
    MOD_CONFLICT_POTENTIAL_ONLY,
    /** 启动前兼容性弹窗 · 缺前置那一项的一键补装按钮。 */
    MOD_LAUNCH_INSTALL_MISSING,
    /** 启动前兼容性弹窗 · 缺前置那条的前置只是被停用了，一键启用按钮。 */
    MOD_LAUNCH_ENABLE_MISSING,
    /** 启动前兼容性弹窗 · 版本不符那一项的一键升级按钮。 */
    MOD_LAUNCH_UPGRADE_MISSING,
    /** 启动前兼容性弹窗 · 升级前置没有范围内版本时，打开 Modrinth 版本页的按钮。 */
    MOD_LAUNCH_OPEN_DEP_VERSIONS,
    /** 启动前兼容性弹窗 · 升级前置没有范围内版本时，复制版本页链接的按钮。 */
    MOD_LAUNCH_COPY_DEP_VERSIONS,
    /** 实例详情 · 模组区 · 旧版没能停用的前缀。 */
    MOD_OLD_NOT_DISABLED,
    /** 实例详情 · 模组区 · 搬模组失败的前缀。 */
    MOD_ADOPT_FAILED,
    /** 实例详情 · 模组区 · 批量里某一条失败时的兜底词。 */
    MOD_ONE_FAILED,

    // ---- 实例详情 · 存档与备份 · 固定句（docs/73 H3 第十批）----
    /** 存档页 · 页头标题。 */
    SAVES_TITLE,
    /** 存档页 · 返回实例详情。 */
    SAVES_BACK_TO_DETAIL,
    /** 存档页 · 打开备份目录那颗按钮。 */
    SAVES_OPEN_BACKUP_DIR,
    /** 存档页 · 备份目录已经交给系统。 */
    SAVES_BACKUP_DIR_OPENED,
    /** 存档页 · 导入存档包的按钮。 */
    SAVES_IMPORT_PACK,
    /** 存档页 · 选 zip 那个对话框的标题。 */
    SAVES_IMPORT_PICKER_TITLE,
    /** 存档页 · 正在读存档目录（占位句与无障碍标签共用，不带省略号）。 */
    SAVES_READING_DIR,
    /** 存档页 · 存档目录那张卡的标题。 */
    SAVES_SECTION_DIR,
    /** 存档页 · 世界列表那张卡的标题。 */
    SAVES_SECTION_WORLDS,
    /** 存档页 · 自动备份那张卡的标题。 */
    SAVES_SECTION_AUTOBACKUP,
    /** 存档页 · 备份列表那张卡的标题。 */
    SAVES_SECTION_BACKUPS,
    /** 存档页 · 这个实例还没有存档目录。 */
    SAVES_EMPTY_NO_DIR,
    /** 存档页 · 存档目录里一个世界都没有。 */
    SAVES_EMPTY_NO_WORLDS,
    /** 存档页 · 自动备份关着时的整段说明。 */
    SAVES_AUTOBACKUP_OFF,
    /** 存档页 · 间隔与份数去设置页改。 */
    SAVES_AUTOBACKUP_SETTINGS_NOTE,
    /** 存档页 · 一个备份都还没有。 */
    SAVES_NO_BACKUPS,
    /** 存档页 · 删世界的确认标题。 */
    SAVES_DELETE_TITLE,
    /** 存档页 · 删除前先自动备份。 */
    SAVES_DELETE_BACKUP,
    /** 存档页 · 世界行上的备份按钮。 */
    SAVES_BACKUP_BUTTON,
    /** 存档页 · 世界行上的设置按钮。 */
    SAVES_SETTINGS_BUTTON,
    /** 存档页 · 进这个世界。 */
    SAVES_LAUNCH_WORLD,
    /** 存档页 · 备份行上的还原按钮。 */
    SAVES_RESTORE_MORE,
    /** 存档页 · 还原对话框的确认按钮。 */
    SAVES_RESTORE,
    /** 存档页 · 世界名这一栏。 */
    SAVES_FIELD_NAME,
    /** 存档页 · 世界名留空的含义。 */
    SAVES_NAME_BLANK_HINT,
    /** 存档页 · 世界名会显示在哪。 */
    SAVES_NAME_SET_HINT,
    /** 存档页 · 游戏模式这一栏。 */
    SAVES_FIELD_GAMETYPE,
    /** 存档页 · 难度这一栏。 */
    SAVES_FIELD_DIFFICULTY,
    /** 存档页 · 硬核模式那个勾。 */
    SAVES_HARDCORE_TITLE,
    /** 存档页 · 打开硬核的后果。 */
    SAVES_HARDCORE_NOTE,
    /** 存档页 · 允许作弊那个勾。 */
    SAVES_CHEATS_TITLE,
    /** 存档页 · 打开允许作弊的后果。 */
    SAVES_CHEATS_NOTE,
    /** 存档页 · 种子、生成器、地形类型为什么改不了。 */
    SAVES_SEED_NOTE,
    /** 存档页 · 还原成哪个名字。 */
    SAVES_RESTORE_NAME_LABEL,
    /** 存档页 · 名字就是目录名时的说明。 */
    SAVES_RESTORE_NAME_SAME,
    /** 存档页 · 不勾覆盖会怎样。 */
    SAVES_RESTORE_OVERWRITE_WARN,
    /** 存档页 · 正在读世界的设置。 */
    SAVES_EDIT_READING_TITLE,
    /** 存档页 · level.dat 读不出来时的兜底词。 */
    SAVES_UNKNOWN_META,
    /** 存档页 · 从来没有记录过。 */
    SAVES_NO_RECORD,
    /** 存档页 · 世界行上的硬核标记。 */
    SAVES_HARDCORE,
    /** 存档页 · 游戏模式那一项读不出来。 */
    SAVES_GAME_TYPE_UNKNOWN,
    /** 存档页 · 兜底的失败前缀。 */
    SAVES_ACTION_FAILED,
    /** 存档页 · 用户取消之后那句话。 */
    SAVES_ACTION_CANCELLED,
    /** 存档页 · 写进去了但读不回来。 */
    SAVES_WRITE_UNREADABLE,

    // ---- 下载页 · 一键安装（docs/73 H3 第十一批）----
    //
    // 这一页的句子大多是「前缀 + 变量 + 后缀」，英文的量词、语序和括号形状都得换位置，
    // 所以带变量的走 UiStrings 上的方法，页面只负责递零件。

    /** 下载页 · 页标题。 */
    DOWNLOADS_TITLE,
    /** 下载页 · 不在下载页时安装完成的弹窗标题。 */
    DOWNLOADS_DONE_TITLE,
    /** 下载页 · 安装完成弹窗的「去启动」按钮。 */
    DOWNLOADS_DONE_GO,
    /** 下载页 · 页标题下面第一句：一键装做什么。 */
    DOWNLOADS_SUBTITLE_HEAD,
    /** 下载页 · 页标题下面第二句：校验与续传。 */
    DOWNLOADS_SUBTITLE_TAIL,
    /** 下载页 · 「只看稳定版」那个勾。 */
    DOWNLOADS_ONLY_STABLE,
    /** 下载页 · 展开着的下拉按钮上写「收起」。 */
    DOWNLOADS_COLLAPSE,
    /** 下载页 · 还没选加载器版本时按钮上的字。 */
    DOWNLOADS_PICK_LOADER,
    /** 下载页 · 勾了只看稳定版、筛得一个不剩时的按钮文案。 */
    DOWNLOADS_NEED_STABLE,
    /** 下载页 · 目标目录输入框的标签。 */
    DOWNLOADS_DIR_LABEL,
    /** 下载页 · 选目录那个对话框的标题。 */
    DOWNLOADS_DIR_PICK,
    /** 下载页 · 选目录按钮上的字。 */
    DOWNLOADS_ELLIPSIS,
    /** 下载页 · 版本号输入框的标签。 */
    DOWNLOADS_VERSION_LABEL,
    /** 下载页 · 取消按钮。 */
    DOWNLOADS_CANCEL,
    /** 下载页 · 关掉单张失败任务卡的按钮。 */
    DOWNLOADS_DISMISS,
    /** 下载页 · 版本过滤框的标签。 */
    DOWNLOADS_FILTER_LABEL,
    /** 下载页 · 版本清单还在拉的占位句。 */
    DOWNLOADS_LIST_LOADING,
    /** 下载页 · 版本清单没拉下来。 */
    DOWNLOADS_LIST_FAILED,
    /** 下载页 · 失败后重来一次的按钮。 */
    DOWNLOADS_RETRY_STEP,
    /** 下载页 · 重试按钮旁边那句：按这个任务发起时的参数重试，已下好的会跳过。 */
    DOWNLOADS_RETRY_NOTE,
    /** 下载页 · 摘要卡的标题：这一趟卡住了。 */
    DOWNLOADS_STATUS_STUCK,
    /** 下载页 · 摘要卡的标题：装完了。 */
    DOWNLOADS_STATUS_DONE,
    /** 下载页 · 摘要卡的标题：正在干活。 */
    DOWNLOADS_STATUS_RUNNING,
    /** 下载页 · 装完后去启动的按钮。 */
    DOWNLOADS_GO_LAUNCH,
    /** 下载页 · 下载源类别：国内镜像。 */
    DOWNLOADS_SOURCE_MIRROR,
    /** 下载页 · 下载源类别：官方源。 */
    DOWNLOADS_SOURCE_OFFICIAL,
    /** 下载页 · 后端没装配时的提示。 */
    DOWNLOADS_HINT_BACKEND,
    /** 下载页 · 目标目录空着时的提示。 */
    DOWNLOADS_HINT_NO_DIR,
    /** 下载页 · 版本号空着时的提示。 */
    DOWNLOADS_HINT_NO_VERSION,
    /** 下载页 · 加载器那一行：还没选原版版本。 */
    DOWNLOADS_LOADER_NO_GAME,
    /** 下载页 · 还没有选中版本时的摘要。 */
    DOWNLOADS_VERSION_NOT_SELECTED,
    /** 下载页 · 加载器选择区的标题。 */
    DOWNLOADS_LOADER_OPTIONAL,
    /** 下载页 · 加载器选项里的「不装加载器」。 */
    DOWNLOADS_LOADER_VANILLA_ONLY,

    // ---- 服务端页（docs/73 H3 第十二批）----
    /** 服务端页 · 另一个长任务占着槽位。 */
    SERVER_BUSY,
    /** 服务端页 · 用户点了取消（下载器会把半个 jar 留着）。 */
    SERVER_CANCELLED,
    /** 服务端页 · 后端没装配，探测不了 Java。 */
    SERVER_NO_BACKEND_JAVA,
    /** 服务端页 · 探测 Java 抛了没带 message 的异常。 */
    SERVER_DETECT_JAVA_FAILED,
    /** 服务端页 · 后端没装配，服务端登记用不了。 */
    SERVER_NO_BACKEND_REGISTRY,
    /** 服务端页 · 拉版本清单抛了没带 message 的异常。 */
    SERVER_MANIFEST_FAILED,
    /** 服务端页 · 保存目录空着。 */
    SERVER_HINT_NO_DIR,
    /** 服务端页 · 版本号空着。 */
    SERVER_HINT_NO_VERSION,
    /** 服务端页 · 内存不是一个合理整数。 */
    SERVER_HINT_BAD_MEMORY,
    /** 服务端页 · 大标题。 */
    SERVER_TITLE,
    /** 服务端页 · 大标题下面的整段说明。 */
    SERVER_SUBTITLE,
    /** 服务端页 · 保存目录输入框的标签。 */
    SERVER_DIR_LABEL,
    /** 服务端页 · 选目录按钮上那句标题。 */
    SERVER_DIR_PICK,
    /** 服务端页 · 加载器那一排的小标题。 */
    SERVER_LOADER_LABEL,
    /** 服务端页 · 版本号输入框的标签。 */
    SERVER_VERSION_LABEL,
    /** 服务端页 · 内存输入框的标签。 */
    SERVER_MEMORY_LABEL,
    /** 服务端页 · 正在下载时按钮上的字。 */
    SERVER_DOWNLOADING,
    /** 服务端页 · 空闲时按钮上的字。 */
    SERVER_START_DOWNLOAD,
    /** 服务端页 · 目录已有服务端文件时，覆盖重装确认的标题。 */
    SERVER_OVERWRITE_CONFIRM_TITLE,
    /** 服务端页 · 覆盖重装确认的说明。 */
    SERVER_OVERWRITE_CONFIRM_BODY,
    /** 服务端页 · 覆盖重装确认的「继续」按钮。 */
    SERVER_OVERWRITE_CONFIRM_YES,
    /** 服务端页 · 覆盖重装确认的「取消」按钮。 */
    SERVER_OVERWRITE_CONFIRM_NO,
    /** 服务端页 · 版本列表过滤框的标签。 */
    SERVER_FILTER_LABEL,
    /** 服务端页 · 正在拉版本清单。 */
    SERVER_LIST_LOADING,
    /** 服务端页 · 版本清单没拉下来。 */
    SERVER_LIST_FAILED,
    /** 服务端页 · 备份被取消。 */
    SERVER_BACKUP_CANCELLED,
    /** 服务端页 · 后端没装配，策略只在本次运行里有效。 */
    SERVER_NO_BACKEND_POLICY,
    /** 服务端页 · 这台还没登记，策略先记在本次运行里。 */
    SERVER_POLICY_UNREGISTERED,
    /** 服务端页 · Java 那一行正在探测。 */
    SERVER_JAVA_DETECTING,
    /** 服务端页 · Java 那一行的小标题。 */
    SERVER_JAVA_LABEL,
    /** 服务端页 · 本机一个 Java 都没探测到。 */
    SERVER_JAVA_NONE,
    /** 服务端页 · Paper 构建号的填法。 */
    SERVER_HINT_PAPER,
    /** 服务端页 · Fabric loader 版本的填法。 */
    SERVER_HINT_FABRIC,
    /** 服务端页 · Forge 版本的填法。 */
    SERVER_HINT_FORGE,
    /** 服务端页 · NeoForge 版本的填法。 */
    SERVER_HINT_NEOFORGE,
    /** 服务端页 · Purpur 构建号的填法。 */
    SERVER_HINT_PURPUR,
    /** 服务端页 · Leaves 构建号的填法。 */
    SERVER_HINT_LEAVES,
    /** 服务端页 · Folia 构建号的填法。 */
    SERVER_HINT_FOLIA,
    /** 服务端页 · Mohist 构建号的填法。 */
    SERVER_HINT_MOHIST,
    /** 服务端页 · Velocity 构建号的填法。 */
    SERVER_HINT_VELOCITY,
    /** 服务端页 · Waterfall 构建号的填法。 */
    SERVER_HINT_WATERFALL,
    /** 服务端页 · 版本号框在 Velocity 下的说明。 */
    SERVER_VHINT_VELOCITY,
    /** 服务端页 · 版本号框在 Waterfall 下的说明。 */
    SERVER_VHINT_WATERFALL,
    /** 服务端页 · 版本号框的通用说明。 */
    SERVER_VHINT_DEFAULT,
    /** 服务端页 · 顶部状态条：正在下载。 */
    SERVER_STATUS_RUNNING,
    /** 服务端页 · 顶部状态条：没装成。 */
    SERVER_STATUS_FAILED,
    /** 服务端页 · 顶部状态条：装好了。 */
    SERVER_STATUS_DONE,
    /** 服务端页 · 顶部状态条：只有一句话时的小标题。 */
    SERVER_STATUS_IDLE,
    /** 服务端页 · 下载进度条的无障碍名字。 */
    SERVER_PROGRESS_LABEL,
    /** 服务端页 · Forge/NeoForge 装完之后提示内存该改哪个文件。 */
    SERVER_MEMORY_NOTE,
    /** 服务端页 · eula.txt 已经替你写好那两句。 */
    SERVER_EULA_NOTE,
    /** 服务端页 · 装完后看开服脚本的按钮。 */
    SERVER_VIEW_START_SCRIPT,
    /** 服务端页 · 登记列表里的启动按钮。 */
    SERVER_START,
    /** 服务端页 · 取消下载的按钮。 */
    SERVER_CANCEL,
    /** 服务端页 · 打开目录的按钮。 */
    SERVER_OPEN_DIR,
    /** 服务端页 · 选目录按钮右侧的省略号。 */
    SERVER_ELLIPSIS,
    /** 服务端页 · 重新探测 Java 的按钮。 */
    SERVER_JAVA_REDETECT,
    // ---- 账号页（docs/73 H3 第十三批）----
    /** 账号页 · 后端没装配，正版登录走不了。 */
    ACCOUNT_NO_BACKEND_LOGIN,
    /** 账号页 · 后端没装配，外置登录走不了。 */
    ACCOUNT_NO_BACKEND_EXTERNAL,
    /** 账号页 · 这次登录点了取消。 */
    ACCOUNT_LOGIN_CANCELLED,
    /** 账号页 · 这次外置登录点了取消。 */
    ACCOUNT_EXTERNAL_CANCELLED,
    /** 账号页 · 外置登录要填账号和密码。 */
    ACCOUNT_EXTERNAL_NEED_FIELDS,
    /** 账号页 · 外置登录刚开始的那一步。 */
    ACCOUNT_EXTERNAL_STEP_START,
    /** 账号页 · 输入框里的 ID 改了却没点保存。 */
    ACCOUNT_ID_UNSAVED,
    /** 账号页 · 第一步那张卡的标题。 */
    ACCOUNT_ID_STEP_TITLE,
    /** 账号页 · 为什么要自己申请一个应用 ID。 */
    ACCOUNT_ID_STEP_HINT,
    /** 账号页 · 申请步骤那段的小标题。 */
    ACCOUNT_ID_STEPS_TITLE,
    /** 账号页 · 申请应用 ID 的四步，带换行。 */
    ACCOUNT_ID_STEPS,
    /** 账号页 · 已经叫起浏览器了。 */
    ACCOUNT_PORTAL_OPENED,
    /** 账号页 · 打开 Azure 门户的按钮。 */
    ACCOUNT_OPEN_PORTAL,
    /** 账号页 · 应用 ID 输入框的标签。 */
    ACCOUNT_CLIENT_ID_LABEL,
    /** 账号页 · 应用 ID 输入框底下的说明。 */
    ACCOUNT_CLIENT_ID_HINT,
    /** 账号页 · 这个框不让复制。 */
    ACCOUNT_COPY_BLOCKED,
    /** 账号页 · 按住看明文的按钮。 */
    ACCOUNT_REVEAL,
    /** 账号页 · 保存 ID 的按钮。 */
    ACCOUNT_SAVE_ID,
    /** 账号页 · 把输入框改回已保存值的按钮。 */
    ACCOUNT_REVERT,
    /** 账号页 · ID 存好了。 */
    ACCOUNT_ID_SAVED,
    /** 账号页 · 第二步那张卡的标题（孵化版，前面还有第一步）。 */
    ACCOUNT_LOGIN_TITLE,
    /** 账号页 · 登录那张卡的标题（正式版，包里自带 ID）。 */
    ACCOUNT_LOGIN_TITLE_PACKAGED,
    /** 账号页 · 设备码流程怎么走。 */
    ACCOUNT_LOGIN_HINT,
    /** 账号页 · 正在向微软要短码，带省略号。 */
    ACCOUNT_REQUESTING_CODE,
    /** 账号页 · 同上，不带省略号，给读屏用。 */
    ACCOUNT_REQUESTING_CODE_PLAIN,
    /** 账号页 · 短码小标题。 */
    ACCOUNT_ENTER_CODE,
    /** 账号页 · 输完码不用再点任何东西。 */
    ACCOUNT_CODE_NO_WAIT,
    /** 账号页 · 取消登录的按钮。 */
    ACCOUNT_CANCEL_LOGIN,
    /** 账号页 · 用微软账号登录的按钮。 */
    ACCOUNT_SIGN_IN,
    /** 账号页 · 正在读本地已登录的账号。 */
    ACCOUNT_READING_ACCOUNTS,
    /** 账号页 · 一个账号都没有时的说明。 */
    ACCOUNT_NO_ACCOUNTS,
    /** 账号页 · 外置登录那张卡的标题。 */
    ACCOUNT_EXTERNAL_TITLE,
    /** 账号页 · 外置登录是怎么回事。 */
    ACCOUNT_EXTERNAL_HINT,
    /** 账号页 · 认证服务器地址输入框的标签。 */
    ACCOUNT_SERVER_URL_LABEL,
    /** 账号页 · 地址该怎么填。 */
    ACCOUNT_SERVER_URL_HINT,
    /** 账号页 · 账号输入框的标签。 */
    ACCOUNT_USER_LABEL,
    /** 账号页 · 密码输入框的标签。 */
    ACCOUNT_PASSWORD_LABEL,
    /** 账号页 · 正在登录，带省略号。 */
    ACCOUNT_SIGNING_IN,
    /** 账号页 · 登录这个服务器。 */
    ACCOUNT_SIGN_IN_SERVER,
    /** 账号页 · 离线模式那张卡的标题。 */
    ACCOUNT_OFFLINE_TITLE,
    /** 账号页 · 离线模式怎么玩、哪些服进不去。 */
    ACCOUNT_OFFLINE_HINT,
    /** 账号页 · 之前选的账号已经不在列表里。 */
    ACCOUNT_OFFLINE_STALE,
    /** 账号页 · 改用离线模式的按钮。 */
    ACCOUNT_USE_OFFLINE,
    /** 账号页 · 列表里当前用的那一行。 */
    ACCOUNT_ACTIVE_BADGE,
    /** 账号页 · 换成用这一行。 */
    ACCOUNT_USE_THIS,
    /** 账号页 · 重新走一遍设备码登录。 */
    ACCOUNT_RELOGIN,
    /** 账号页 · 从列表里移除这一行。 */
    ACCOUNT_REMOVE,
    /** 账号页 · 外置账号的服务器地址是空的。 */
    ACCOUNT_ADDRESS_MISSING,
    /** 账号页 · 这枚令牌验证过持有游戏。 */
    ACCOUNT_OWNS_GAME,
    /** 账号页 · 没查到持有游戏的记录。 */
    ACCOUNT_NOT_OWNS_GAME,
    /** 账号页 · 没有登录记录。 */
    // ---- 模组页（docs/73 H3 第十四批）----
    /** 模组页 · 这个目录不是游戏目录。 */
    MODS_NOT_GAME_DIR,
    /** 模组页 · 还没填关键词就点了搜索。 */
    MODS_SEARCH_NEED_QUERY,
    /** 模组页 · 没选实例，也不知道该搜哪个游戏版本。 */
    MODS_SEARCH_NEED_INSTANCE,
    /** 模组页 · 没填游戏版本就点了搜索。 */
    MODS_SEARCH_NEED_VERSION,
    /** 模组页 · 正在展开前置依赖树。 */
    MODS_DEP_RESOLVING,
    /** 模组页 · 联网安装时没选实例。 */
    MODS_INSTALL_NEED_INSTANCE,
    /** 模组页 · 联网安装时没填游戏版本。 */
    MODS_INSTALL_NEED_VERSION,
    /** 模组页 · 从本地文件安装时没选实例。 */
    MODS_LOCAL_NEED_INSTANCE,
    /** 模组页 · 本地 jar 查不出前置，提醒去别处看冲突。 */
    MODS_LOCAL_NO_DEPS_HINT,
    /** 模组页 · 本地复制点了取消。 */
    MODS_LOCAL_CANCELLED,
    /** 模组页 · 拖进来的东西没有一个是 jar。 */
    MODS_DROP_NOT_JAR,
    /** 模组页 · 拖拽悬停时那条提示。 */
    MODS_DROP_HINT,
    /** 模组页 · 页面标题。 */
    MODS_TITLE,
    /** 模组页 · 游戏目录输入框的标签。 */
    MODS_GAME_DIR_LABEL,
    /** 模组页 · 选游戏目录那个对话框的标题。 */
    MODS_PICK_GAME_DIR,
    /** 模组页 · 选目录按钮。 */
    MODS_PICK_ELLIPSIS,
    /** 模组页 · 选一个本地 jar 的对话框标题。 */
    MODS_PICK_JAR,
    /** 模组页 · 从本地 jar 安装的按钮。 */
    MODS_INSTALL_FROM_FILE,
    /** 模组页 · 还不知道在复制哪个文件时的提示。 */
    MODS_COPYING_PLAIN,
    /** 模组页 · 搜索框的标签。 */
    MODS_SEARCH_LABEL,
    /** 模组页 · 游戏版本输入框的标签。 */
    MODS_GAME_VERSION_LABEL,
    /** 模组页 · 搜索进行中时按钮上的字。 */
    MODS_SEARCHING,
    /** 模组页 · 搜索按钮。 */
    MODS_SEARCH,
    /** 模组页 · 搜完了但一条都没有。 */
    MODS_NO_RESULTS,
    /** 模组页 · 还没搜过。 */
    MODS_SEARCH_IDLE,
    /** 模组页 · 实例列表还在扫。 */
    MODS_FINDING_INSTANCES,
    /** 模组页 · 一个实例都没扫到。 */
    MODS_NO_INSTANCES,
    /** 模组页 · 加载器不限时那个标签，别的加载器是品牌名不走键。 */
    MODS_LOADER_ANY,
    /** 模组页 · 结果卡片上那颗安装按钮。 */
    MODS_INSTALL_TO_MODS,
    /** 模组页 · 装完的提示后面不需要补充时只接一个句号。 */
    MODS_TAIL_DONE,
    /** 模组页 · 前置全装上了。 */
    MODS_DEPS_ALL_DONE,
    /** 模组页 · 冲突项：实例里已经装着。 */
    MODS_CONFLICT_PRESENT,
    /** 模组页 · 冲突项：本次也会一起装。 */
    MODS_CONFLICT_PLANNED,
    /** 模组页 · 冲突项：只是作者声明不能一起用。 */
    MODS_CONFLICT_OTHER,
    /** 模组页 · 已内置的那个 mods/ 里还另有一份。 */
    MODS_EMBEDDED_DUP,
    /** 模组页 · 已内置那一段里接在名字后面的破折号说明。 */
    MODS_EMBEDDED_MARK,
    /** 模组页 · 依赖卡最下面那段总说明。 */
    MODS_DEPS_FOOTNOTE,
    /** 模组页 · 依赖卡上「先不管」那颗按钮。 */
    MODS_DISMISS,
    /** 模组页 · 正在装依赖时按钮上的字。 */
    MODS_INSTALLING_BUTTON,
    /** 模组页 · 一次装齐那颗按钮。 */
    MODS_INSTALL_ALL,
    // ---- 整合包页（docs/73 H3 第十六批）----
    /** 整合包页 · 拖进来的不是整合包。 */
    MODPACK_DROP_NOT_PACK,
    /** 整合包页 · 拖拽悬停时那条提示。 */
    MODPACK_DROP_HINT,
    /** 整合包页 · 页面标题。 */
    MODPACK_TITLE,
    /** 整合包页 · 标题下面那句说明。 */
    MODPACK_PAGE_HINT,
    /** 整合包页 · 游戏目录输入框的标签。 */
    MODPACK_GAME_DIR_LABEL,
    /** 整合包页 · 选游戏目录那个对话框的标题。 */
    MODPACK_PICK_GAME_DIR,
    /** 整合包页 · 选目录按钮。 */
    MODPACK_PICK_ELLIPSIS,
    /** 整合包页 · 还没填目标目录就想导入。 */
    MODPACK_TARGET_DIR_FIRST,
    /** 整合包页 · 后端没装配就点了导入或安装。 */
    MODPACK_NEED_BACKEND,
    /** 整合包页 · 正在补没下齐的文件。 */
    MODPACK_REPAIR_RUNNING,
    /** 整合包页 · 补文件的进度被取消。 */
    MODPACK_REPAIR_CANCELLED,
    /** 整合包页 · 搜完了但一条都没有（非 Technic）。 */
    MODPACK_SEARCH_EMPTY_NARROW,
    /** 整合包页 · Technic 只有固定几个包，搜不到就是没有。 */
    MODPACK_SEARCH_EMPTY_TECHNIC,
    /** 整合包页 · 导入卡片的小标题。 */
    MODPACK_CARD_TITLE,
    /** 整合包页 · 来源页签里的本地文件。 */
    MODPACK_SOURCE_LOCAL,
    /** 整合包页 · 选压缩包那个对话框的标题。 */
    MODPACK_PICK_ARCHIVE,
    /** 整合包页 · 选文件按钮。 */
    MODPACK_PICK_FILE_ELLIPSIS,
    /** 整合包页 · 本地文件那一栏的说明。 */
    MODPACK_LOCAL_HINT,
    /** 整合包页 · FTB 来源那一栏的说明。 */
    MODPACK_NOTE_FTB,
    /** 整合包页 · Technic 来源那一栏的说明。 */
    MODPACK_NOTE_TECHNIC,
    /** 整合包页 · Modrinth 来源那一栏的说明。 */
    MODPACK_NOTE_MODRINTH,
    /** 整合包页 · 正在只读解析压缩包。 */
    MODPACK_READING_ARCHIVE,
    /** 整合包页 · 清单里没有可下载文件的包。 */
    MODPACK_PREVIEW_NO_DOWNLOAD,
    /** 整合包页 · 下载体积算不出来。 */
    MODPACK_SIZE_UNKNOWN,
    /** 整合包页 · 单个文件大小时说的未知。 */
    MODPACK_SIZE_UNKNOWN_SHORT,
    /** 整合包页 · 配置层一个文件都没有。 */
    MODPACK_CONTENT_EMPTY,
    /** 整合包页 · 允许覆盖已有存档那个勾选。 */
    MODPACK_ALLOW_OVERWRITE,
    /** 整合包页 · 远程平台不发压缩包，说明没有配置层。 */
    MODPACK_REMOTE_NO_ARCHIVE,
    /** 整合包页 · 开始导入按钮。 */
    MODPACK_START_IMPORT,
    /** 整合包页 · 取消按钮。 */
    MODPACK_CANCEL,
    /** 整合包页 · 正在补文件中按钮上的字。 */
    MODPACK_REPAIRING,
    /** 整合包页 · 补齐按钮。 */
    MODPACK_REPAIR_BUTTON,
    /** 整合包页 · 补齐按钮下面那句。 */
    MODPACK_REPAIR_HINT,
    /** 整合包页 · 去启动按钮。 */
    MODPACK_GO_LAUNCH,
    /** 整合包页 · 搜索框的标签。 */
    MODPACK_SEARCH_LABEL,
    /** 整合包页 · 游戏版本输入框的标签。 */
    MODPACK_GAME_VERSION_LABEL,
    /** 整合包页 · 加载器不限时那颗按钮。 */
    MODPACK_LOADER_ANY,
    /** 整合包页 · 搜索进行中按钮上的字。 */
    MODPACK_SEARCHING,
    /** 整合包页 · 搜索按钮。 */
    MODPACK_SEARCH,
    /** 整合包页 · 装这个包按钮。 */
    MODPACK_INSTALL_THIS,
    /** 整合包页 · 认不出来的整合包格式。 */
    MODPACK_KIND_UNKNOWN,
    ACCOUNT_NO_RECORD,

    // ---- 服务端配置页（docs/73 H3 第十七批）----

    /** 服务端配置 · 分组：玩家。 */
    PROP_GROUP_PLAYERS,

    /** 服务端配置 · 分组：世界生成。 */
    PROP_GROUP_WORLD,

    /** 服务端配置 · 分组：谁能看见、能不能进。 */
    PROP_GROUP_VISIBILITY,

    /** 服务端配置 · 分组：性能与超时。 */
    PROP_GROUP_PERFORMANCE,

    /** 服务端配置 · 开关项填错。 */
    PROP_ERR_SWITCH,

    /** 服务端配置 · 数字项填错。 */
    PROP_ERR_INTEGER,

    /** 服务端配置 · 文本项为空。 */
    PROP_ERR_BLANK,

    /** 服务端配置 · 世界文件夹名带了非法字符。 */
    PROP_ERR_WORLD_NAME,

    /** 服务端配置 · motd 的名字。 */
    PROP_MOTD_LABEL,

    /** 服务端配置 · motd 的说明。 */
    PROP_MOTD_NOTE,

    /** 服务端配置 · server-port 的名字。 */
    PROP_SERVER_PORT_LABEL,

    /** 服务端配置 · server-port 的说明。 */
    PROP_SERVER_PORT_NOTE,

    /** 服务端配置 · max-players 的名字。 */
    PROP_MAX_PLAYERS_LABEL,

    /** 服务端配置 · player-idle-timeout 的名字。 */
    PROP_PLAYER_IDLE_TIMEOUT_LABEL,

    /** 服务端配置 · player-idle-timeout 的说明。 */
    PROP_PLAYER_IDLE_TIMEOUT_NOTE,

    /** 服务端配置 · difficulty 的名字。 */
    PROP_DIFFICULTY_LABEL,

    /** 服务端配置 · difficulty 的选项 peaceful。 */
    PROP_DIFFICULTY_PEACEFUL,

    /** 服务端配置 · difficulty 的选项 easy。 */
    PROP_DIFFICULTY_EASY,

    /** 服务端配置 · difficulty 的选项 normal。 */
    PROP_DIFFICULTY_NORMAL,

    /** 服务端配置 · difficulty 的选项 hard。 */
    PROP_DIFFICULTY_HARD,

    /** 服务端配置 · gamemode 的名字。 */
    PROP_GAMEMODE_LABEL,

    /** 服务端配置 · gamemode 的选项 survival。 */
    PROP_GAMEMODE_SURVIVAL,

    /** 服务端配置 · gamemode 的选项 creative。 */
    PROP_GAMEMODE_CREATIVE,

    /** 服务端配置 · gamemode 的选项 adventure。 */
    PROP_GAMEMODE_ADVENTURE,

    /** 服务端配置 · gamemode 的选项 spectator。 */
    PROP_GAMEMODE_SPECTATOR,

    /** 服务端配置 · hardcore 的名字。 */
    PROP_HARDCORE_LABEL,

    /** 服务端配置 · hardcore 的说明。 */
    PROP_HARDCORE_NOTE,

    /** 服务端配置 · pvp 的名字。 */
    PROP_PVP_LABEL,

    /** 服务端配置 · online-mode 的名字。 */
    PROP_ONLINE_MODE_LABEL,

    /** 服务端配置 · online-mode 的说明。 */
    PROP_ONLINE_MODE_NOTE,

    /** 服务端配置 · white-list 的名字。 */
    PROP_WHITE_LIST_LABEL,

    /** 服务端配置 · white-list 的说明。 */
    PROP_WHITE_LIST_NOTE,

    /** 服务端配置 · enforce-whitelist 的名字。 */
    PROP_ENFORCE_WHITELIST_LABEL,

    /** 服务端配置 · enforce-whitelist 的说明。 */
    PROP_ENFORCE_WHITELIST_NOTE,

    /** 服务端配置 · allow-flight 的名字。 */
    PROP_ALLOW_FLIGHT_LABEL,

    /** 服务端配置 · allow-flight 的说明。 */
    PROP_ALLOW_FLIGHT_NOTE,

    /** 服务端配置 · allow-nether 的名字。 */
    PROP_ALLOW_NETHER_LABEL,

    /** 服务端配置 · enable-command-block 的名字。 */
    PROP_ENABLE_COMMAND_BLOCK_LABEL,

    /** 服务端配置 · view-distance 的名字。 */
    PROP_VIEW_DISTANCE_LABEL,

    /** 服务端配置 · view-distance 的说明。 */
    PROP_VIEW_DISTANCE_NOTE,

    /** 服务端配置 · simulation-distance 的名字。 */
    PROP_SIMULATION_DISTANCE_LABEL,

    /** 服务端配置 · simulation-distance 的说明。 */
    PROP_SIMULATION_DISTANCE_NOTE,

    /** 服务端配置 · spawn-protection 的名字。 */
    PROP_SPAWN_PROTECTION_LABEL,

    /** 服务端配置 · spawn-protection 的说明。 */
    PROP_SPAWN_PROTECTION_NOTE,

    /** 服务端配置 · op-permission-level 的名字。 */
    PROP_OP_PERMISSION_LEVEL_LABEL,

    /** 服务端配置 · op-permission-level 的说明。 */
    PROP_OP_PERMISSION_LEVEL_NOTE,

    /** 服务端配置 · level-name 的名字。 */
    PROP_LEVEL_NAME_LABEL,

    /** 服务端配置 · level-name 的说明。 */
    PROP_LEVEL_NAME_NOTE,

    /** 服务端配置 · level-seed 的名字。 */
    PROP_LEVEL_SEED_LABEL,

    /** 服务端配置 · level-seed 的说明。 */
    PROP_LEVEL_SEED_NOTE,

    /** 服务端配置 · level-type 的名字。 */
    PROP_LEVEL_TYPE_LABEL,

    /** 服务端配置 · level-type 的说明。 */
    PROP_LEVEL_TYPE_NOTE,

    /** 服务端配置 · level-type 的选项 normal。 */
    PROP_LEVEL_TYPE_NORMAL,

    /** 服务端配置 · level-type 的选项 flat。 */
    PROP_LEVEL_TYPE_FLAT,

    /** 服务端配置 · level-type 的选项 large_biomes。 */
    PROP_LEVEL_TYPE_LARGE_BIOMES,

    /** 服务端配置 · level-type 的选项 amplified。 */
    PROP_LEVEL_TYPE_AMPLIFIED,

    /** 服务端配置 · level-type 的选项 single_biome_surface。 */
    PROP_LEVEL_TYPE_SINGLE_BIOME_SURFACE,

    /** 服务端配置 · generate-structures 的名字。 */
    PROP_GENERATE_STRUCTURES_LABEL,

    /** 服务端配置 · generate-structures 的说明。 */
    PROP_GENERATE_STRUCTURES_NOTE,

    /** 服务端配置 · max-world-size 的名字。 */
    PROP_MAX_WORLD_SIZE_LABEL,

    /** 服务端配置 · max-world-size 的说明。 */
    PROP_MAX_WORLD_SIZE_NOTE,

    /** 服务端配置 · enable-status 的名字。 */
    PROP_ENABLE_STATUS_LABEL,

    /** 服务端配置 · enable-status 的说明。 */
    PROP_ENABLE_STATUS_NOTE,

    /** 服务端配置 · hide-online-players 的名字。 */
    PROP_HIDE_ONLINE_PLAYERS_LABEL,

    /** 服务端配置 · hide-online-players 的说明。 */
    PROP_HIDE_ONLINE_PLAYERS_NOTE,

    /** 服务端配置 · prevent-proxy-connections 的名字。 */
    PROP_PREVENT_PROXY_CONNECTIONS_LABEL,

    /** 服务端配置 · prevent-proxy-connections 的说明。 */
    PROP_PREVENT_PROXY_CONNECTIONS_NOTE,

    /** 服务端配置 · enable-rcon 的名字。 */
    PROP_RCON_ENABLE_LABEL,

    /** 服务端配置 · enable-rcon 的说明。 */
    PROP_RCON_ENABLE_NOTE,

    /** 服务端配置 · rcon.port 的名字。 */
    PROP_RCON_PORT_LABEL,

    /** 服务端配置 · rcon.port 的说明。 */
    PROP_RCON_PORT_NOTE,

    /** 服务端配置 · rcon.password 的名字。 */
    PROP_RCON_PASSWORD_LABEL,

    /** 服务端配置 · rcon.password 的说明。 */
    PROP_RCON_PASSWORD_NOTE,

    /** 服务端配置 · network-compression-threshold 的名字。 */
    PROP_NETWORK_COMPRESSION_THRESHOLD_LABEL,

    /** 服务端配置 · network-compression-threshold 的说明。 */
    PROP_NETWORK_COMPRESSION_THRESHOLD_NOTE,

    /** 服务端配置 · max-tick-time 的名字。 */
    PROP_MAX_TICK_TIME_LABEL,

    /** 服务端配置 · max-tick-time 的说明。 */
    PROP_MAX_TICK_TIME_NOTE,

    /** 服务端配置 · entity-broadcast-range-percentage 的名字。 */
    PROP_ENTITY_BROADCAST_RANGE_LABEL,

    /** 服务端配置 · entity-broadcast-range-percentage 的说明。 */
    PROP_ENTITY_BROADCAST_RANGE_NOTE,

    /** 服务端配置 · sync-chunk-writes 的名字。 */
    PROP_SYNC_CHUNK_WRITES_LABEL,

    /** 服务端配置 · sync-chunk-writes 的说明。 */
    PROP_SYNC_CHUNK_WRITES_NOTE,

    /** 服务端配置 · 按正版账号查到。 */
    SERVERPLAYER_KIND_MOJANG,

    /** 服务端配置 · 接口里没有这个正版账号。 */
    SERVERPLAYER_KIND_OFFLINE,

    /** 服务端配置 · 网络不通，先按离线规则算。 */
    SERVERPLAYER_KIND_ASSUMED_OFFLINE,

    /** 输入的就是 UUID 本身，跳过查询直接采用。 */
    SERVERPLAYER_KIND_UUID,

    /** 服务端配置 · 1 级管理员。 */
    SERVERPLAYER_LEVEL_1,

    /** 服务端配置 · 2 级管理员。 */
    SERVERPLAYER_LEVEL_2,

    /** 服务端配置 · 3 级管理员。 */
    SERVERPLAYER_LEVEL_3,

    /** 服务端配置 · 4 级管理员。 */
    SERVERPLAYER_LEVEL_4,

    /** 服务端配置 · 返回按钮。 */
    SERVERCFG_BACK,

    /** 启动页 · 正版账号 UUID 的复制按钮。 */
    LAUNCH_ID_UUID_COPY,

    /** 账号页 · 登录中把短码复制进剪贴板的按钮。 */
    ACCOUNT_COPY_CODE,

    /** 账号页 · 登录中重新打开验证网页的按钮。 */
    ACCOUNT_REOPEN_BROWSER,

    /** 账号页 · 清空自注册微软 Client ID 的按钮。 */
    ACCOUNT_CLIENT_ID_CLEAR,

    /** 设置 · 内存显示单位的三个选项。 */
    SETTINGS_MEMORY_UNIT_AUTO,
    SETTINGS_MEMORY_UNIT_MB,
    SETTINGS_MEMORY_UNIT_GB,

    /** 服务端配置 · 内存行标签。 */
    SERVERCFG_MEMORY_LABEL,

    /** 服务端配置 · 应用内存按钮。 */
    SERVERCFG_MEMORY_APPLY,

    /** 服务端配置 · 内存改好的提示。 */
    SERVERCFG_MEMORY_OK,

    /** 服务端配置 · 目录里既没有启动脚本也没有 user_jvm_args.txt。 */
    SERVERCFG_MEMORY_NO_SCRIPT,

    /** 服务端配置 · 启动脚本里找不到 -Xmx 行。 */
    SERVERCFG_MEMORY_NO_XMX,

    /** 服务端配置 · 页面标题。 */
    SERVERCFG_TITLE,

    /** 服务端配置 · 有未保存改动。 */
    SERVERCFG_DIRTY,

    /** 服务端配置 · 保存中。 */
    SERVERCFG_SAVING,

    /** 服务端配置 · 保存按钮。 */
    SERVERCFG_SAVE,

    /** 服务端配置 · 服务端在跑时的提示标题。 */
    SERVERCFG_RUNNING_TITLE,

    /** 服务端配置 · 服务端在跑时的解释。 */
    SERVERCFG_RUNNING_NOTE,

    /** 服务端配置 · 设置卡标题。 */
    SERVERCFG_SECTION_PROPERTIES,

    /** 服务端配置 · 正在读文件。 */
    SERVERCFG_READING,

    /** 服务端配置 · 目录里还没有文件。 */
    SERVERCFG_NO_FILE,

    /** 服务端配置 · 白名单卡说明。 */
    SERVERCFG_WHITELIST_NOTE,

    /** 服务端配置 · 白名单为空。 */
    SERVERCFG_WHITELIST_EMPTY,

    /** 服务端配置 · 从白名单删掉按钮。 */
    SERVERCFG_WHITELIST_REMOVE,

    /** 服务端配置 · 加白名单按钮。 */
    SERVERCFG_WHITELIST_ADD,

    /** 服务端配置 · 管理员卡说明。 */
    SERVERCFG_OPS_NOTE,

    /** 服务端配置 · 管理员为空。 */
    SERVERCFG_OPS_EMPTY,

    /** 服务端配置 · 加管理员按钮。 */
    SERVERCFG_OPS_ADD,

    /** 服务端配置 · 当前值不在选项里时的第二句。 */
    SERVERCFG_UNKNOWN_OPTION_NOTE,

    /** 服务端配置 · 随机密码按钮。 */
    SERVERCFG_RANDOM_PASSWORD,

    /** 服务端配置 · 玩家名字输入框标签。 */
    SERVERCFG_PLAYER_NAME,

    /** 服务端配置 · 玩家名字输入框说明。 */
    SERVERCFG_PLAYER_NAME_NOTE,

    /** 服务端配置 · 权限等级标签。 */
    SERVERCFG_LEVEL,

    /** 服务端配置 · 对话框确认按钮。 */
    SERVERCFG_CONFIRM,

    /** 服务端配置 · 对话框取消按钮。 */
    SERVERCFG_CANCEL,

    /** 服务端配置页 · 管理员撤掉之后，服务端没在跑时的补充说明。 */
    SERVERCFG_NEXT_START,

    /** 光影 / 资源包页 · 没选中实例时的提示。 */
    PACKS_PICK_INSTANCE_FIRST,

    /** 光影 / 资源包页 · 搜索前没填游戏版本。 */
    PACKS_SEARCH_NEED_VERSION,

    /** 光影 / 资源包页 · 正在扫描已装清单。 */
    PACKS_SCANNING,

    /** 光影 / 资源包页 · 搜索没有结果。 */
    PACKS_NO_RESULTS,

    /** 光影 / 资源包页 · 已装清单标题（还没扫出数量）。 */
    PACKS_INSTALLED_TITLE,

    /** 资源包页 · 顺序说明。 */
    PACKS_ORDER_HINT,

    /** 资源包页 · 上移按钮。 */
    PACKS_MOVE_UP,

    /** 资源包页 · 下移按钮。 */
    PACKS_MOVE_DOWN,

    /** 包类别名（单数讲法）· 光影。 */
    PACKS_KIND_SHADER,

    /** 包类别名（单数讲法）· 资源包。 */
    PACKS_KIND_RESOURCE,

    /** 包类别名（单数讲法）· 数据包。 */
    PACKS_KIND_DATAPACK,

    /** 光影页标题。 */
    PACKS_TITLE_SHADER,

    /** 资源包页标题。 */
    PACKS_TITLE_RESOURCE,

    /** 数据包页标题。 */
    PACKS_TITLE_DATAPACK,

    /** 光影页说明。 */
    PACKS_INTRO_SHADER,

    /** 资源包页说明。 */
    PACKS_INTRO_RESOURCE,

    /** 数据包页说明。 */
    PACKS_INTRO_DATAPACK,

    /** 光影页搜索框里的示例关键词。 */
    PACKS_EXAMPLE_SHADER,

    /** 资源包页搜索框里的示例关键词。 */
    PACKS_EXAMPLE_RESOURCE,

    /** 数据包页搜索框里的示例关键词。 */
    PACKS_EXAMPLE_DATAPACK,

    /** 中文搜空了、词库里没有这个叫法时的小标题。 */
    SEARCH_HINT_NO_TERM,

    /** 中文搜空了、但词库里有这个叫法时的小标题。 */
    SEARCH_HINT_TRIED,

    /** 词库里没有这个中文叫法时，说明 Modrinth 只认英文。 */
    SEARCH_HINT_MODRINTH_NOTE,

    /** 「把缺的叫法报给我们」按钮上的字。 */
    SEARCH_HINT_FEEDBACK,

    /** 搜索框空着时，给常用词的那句引导。 */
    SEARCH_HINT_POPULAR,

    /** 反馈页打开后的确认话术。 */
    SEARCH_FEEDBACK_OPENED,

    /** 身份种类那两个字：离线。窄地方拼「离线 · 名字」用。 */
    IDENTITY_KIND_OFFLINE,

    /** 身份种类那两个字：微软正版账号。 */
    IDENTITY_KIND_MICROSOFT,

    /** 身份种类那两个字：外置登录（Yggdrasil / authlib-injector）。 */
    IDENTITY_KIND_YGGDRASIL,

    /** 账号记了但名字是空的，窄标签里总得写点什么。 */
    IDENTITY_NAME_MISSING,

    /** 离线身份的悬停说明：名字从哪来、UUID 怎么算。 */
    IDENTITY_DETAIL_OFFLINE,

    /** 外置登录账号没填认证服务器地址时的说明。 */
    IDENTITY_DETAIL_EXTERNAL_MISSING,

    /** 整合包导入 · 步骤：解析整合包。 */
    /** 整合包补文件 · 失败：不知道该从哪下。 */
    REPAIR_NO_SOURCE,

    /** 整合包补文件 · 补救建议：重新导入。 */
    REPAIR_NO_SOURCE_HINT,

    /** 整合包补文件 · 失败：网络断了时的原因兜底。 */
    REPAIR_NETWORK_ERROR,

    /** 整合包补文件 · 补救建议：检查网络再来一次。 */
    REPAIR_NETWORK_BROKEN_HINT,

    STEP_MODPACK_PARSING,

    /** 整合包导入 · 步骤：安装游戏与加载器。 */
    STEP_MODPACK_INSTALLING_GAME,

    /** 整合包导入 · 步骤：下载包内文件。 */
    STEP_MODPACK_DOWNLOADING_FILES,

    /** 整合包导入 · 步骤：核对包内文件。 */
    STEP_MODPACK_VERIFYING,

    /** 整合包导入 · 步骤：解压 overrides。 */
    STEP_MODPACK_EXTRACTING,

    /** 整合包导入 · 步骤：写入实例设置。 */
    STEP_MODPACK_FINISHING,

    /** 一键装 · 加载器阶段：正在查最新稳定版。 */
    STEP_LOADER_LOOKUP_FABRIC,

    /** Fabric 安装 · 步骤：查询版本清单。 */

    /** 一键装 · 加载器阶段：正在查推荐版本。 */
    STEP_LOADER_LOOKUP_FORGE,

    /** 一键装 · 加载器阶段：正在查最新稳定版。 */
    STEP_LOADER_LOOKUP_QUILT,

    /** 一键装 · 加载器阶段：正在查最新稳定版。 */
    STEP_LOADER_LOOKUP_LEGACY_FABRIC,

    STEP_FABRIC_LOADER_LIST,

    /** Fabric 安装 · 查版本失败时给下一步。 */
    STEP_FABRIC_LOADER_LIST_HINT,

    /** Fabric 安装 · 步骤：拉取配置。 */
    STEP_FABRIC_PROFILE,

    /** Fabric 安装 · 拉配置失败时给下一步。 */
    STEP_FABRIC_PROFILE_HINT,

    /** Fabric 安装 · 步骤：写版本 json。 */
    STEP_FABRIC_WRITE_JSON,

    /** Fabric 安装 · 写 json 失败时给下一步。 */
    STEP_FABRIC_WRITE_JSON_HINT,

    /** Fabric 安装 · 步骤：下载依赖库。 */
    STEP_FABRIC_LIBRARIES,

    /** Fabric 安装 · 下库失败时给下一步。 */
    STEP_FABRIC_LIBRARIES_HINT,

    /** Quilt 安装 · 步骤：查询版本清单。 */
    STEP_QUILT_LOADER_LIST,

    /** Quilt 安装 · 查版本失败时给下一步。 */
    STEP_QUILT_LOADER_LIST_HINT,

    /** Quilt 安装 · 步骤：拉取配置。 */
    STEP_QUILT_PROFILE,

    /** Quilt 安装 · 拉配置失败时给下一步。 */
    STEP_QUILT_PROFILE_HINT,

    /** Quilt 安装 · 步骤：写版本 json。 */
    STEP_QUILT_WRITE_JSON,

    /** Quilt 安装 · 写 json 失败时给下一步。 */
    STEP_QUILT_WRITE_JSON_HINT,

    /** Quilt 安装 · 步骤：下载依赖库。 */
    STEP_QUILT_LIBRARIES,

    /** Quilt 安装 · 下库失败时给下一步。 */
    STEP_QUILT_LIBRARIES_HINT,

    /** Legacy Fabric 安装 · 步骤：查询版本清单。 */
    STEP_LEGACY_FABRIC_LOADER_LIST,

    /** Legacy Fabric 安装 · 查版本失败时给下一步。 */
    STEP_LEGACY_FABRIC_LOADER_LIST_HINT,

    /** Legacy Fabric 安装 · 步骤：拉取配置。 */
    STEP_LEGACY_FABRIC_PROFILE,

    /** Legacy Fabric 安装 · 拉配置失败时给下一步。 */
    STEP_LEGACY_FABRIC_PROFILE_HINT,

    /** Legacy Fabric 安装 · 步骤：写版本 json。 */
    STEP_LEGACY_FABRIC_WRITE_JSON,

    /** Legacy Fabric 安装 · 写 json 失败时给下一步。 */
    STEP_LEGACY_FABRIC_WRITE_JSON_HINT,

    /** Legacy Fabric 安装 · 步骤：下载依赖库。 */
    STEP_LEGACY_FABRIC_LIBRARIES,

    /** Legacy Fabric 安装 · 下库失败时给下一步。 */
    STEP_LEGACY_FABRIC_LIBRARIES_HINT,

    /** Forge 安装 · 步骤：查询版本清单。 */
    STEP_FORGE_VERSIONS,

    /** Forge 安装 · 查版本失败时给下一步。 */
    STEP_FORGE_VERSIONS_HINT,

    /** Forge 安装 · 步骤：下载安装器。 */
    STEP_FORGE_INSTALLER,

    /** Forge 安装 · 下安装器失败时给下一步。 */
    STEP_FORGE_INSTALLER_HINT,

    /** Forge 安装 · 步骤：准备启动器档案。 */
    STEP_FORGE_PREPARE,

    /** Forge 安装 · 准备档案失败时给下一步。 */
    STEP_FORGE_PREPARE_HINT,

    /** Forge 安装 · 步骤：运行安装器。 */
    STEP_FORGE_RUN,

    /** Forge 安装 · 安装器失败时给下一步。 */
    STEP_FORGE_RUN_HINT,

    /** Forge 安装 · 步骤：校验安装结果。 */
    STEP_FORGE_VERIFY,

    /** Forge 安装 · 校验不过时给下一步。 */
    STEP_FORGE_VERIFY_HINT,

    /** Forge 安装 · 步骤：补齐版本 jar。 */
    STEP_FORGE_CLIENT_JAR,

    /** Forge 安装 · 补 jar 失败时给下一步。 */
    STEP_FORGE_CLIENT_JAR_HINT,

    /** NeoForge 安装 · 步骤：查询版本清单。 */
    STEP_NEOFORGE_VERSIONS,

    /** NeoForge 安装 · 查版本失败时给下一步。 */
    STEP_NEOFORGE_VERSIONS_HINT,

    /** NeoForge 安装 · 步骤：下载安装器。 */
    STEP_NEOFORGE_INSTALLER,

    /** NeoForge 安装 · 下安装器失败时给下一步。 */
    STEP_NEOFORGE_INSTALLER_HINT,

    /** NeoForge 安装 · 步骤：复核目标游戏版本。 */
    STEP_NEOFORGE_VERIFY_TARGET,

    /** NeoForge 安装 · 版本对不上时给下一步。 */
    STEP_NEOFORGE_VERIFY_TARGET_HINT,

    /** NeoForge 安装 · 步骤：准备启动器档案。 */
    STEP_NEOFORGE_PREPARE,

    /** NeoForge 安装 · 准备档案失败时给下一步。 */
    STEP_NEOFORGE_PREPARE_HINT,

    /** NeoForge 安装 · 步骤：预铺依赖库。 */
    STEP_NEOFORGE_PREPARE_LIBS,

    /** NeoForge 安装 · 预铺失败时给下一步。 */
    STEP_NEOFORGE_PREPARE_LIBS_HINT,

    /** NeoForge 安装 · 步骤：运行安装器。 */
    STEP_NEOFORGE_RUN,

    /** NeoForge 安装 · 安装器失败时给下一步。 */
    STEP_NEOFORGE_RUN_HINT,

    /** NeoForge 安装 · 步骤：校验安装结果。 */
    STEP_NEOFORGE_VERIFY,

    /** NeoForge 安装 · 校验不过时给下一步。 */
    STEP_NEOFORGE_VERIFY_HINT,

    /** NeoForge 安装 · 步骤：补齐版本 jar。 */
    STEP_NEOFORGE_CLIENT_JAR,

    /** NeoForge 安装 · 补 jar 失败时给下一步。 */
    STEP_NEOFORGE_CLIENT_JAR_HINT,

    // ---- 诊断页与网络诊断文本（docs/73 H3 第四批）----

    /** 诊断页 · 标题。 */
    DIAG_TITLE,

    /** 诊断页 · 简介。 */
    DIAG_INTRO,

    /** 诊断页 · 复制按钮。 */
    DIAG_COPY,

    /** 诊断页 · 重新收集进行中的按钮文字。 */
    DIAG_COLLECTING,

    /** 诊断页 · 重新收集按钮。 */
    DIAG_RECOLLECT,

    /** 诊断页 · 导出进行中的按钮文字。 */
    DIAG_PACKING,

    /** 诊断页 · 导出诊断包按钮。 */
    DIAG_EXPORT,

    /** 诊断页 · 网络诊断进行中的按钮文字。 */
    DIAG_NET_BUSY,

    /** 诊断页 · 开始网络诊断按钮。 */
    DIAG_NET_START,

    /** 诊断页 · 拿不到网络探测实现时的置灰说明。 */
    DIAG_NET_UNAVAILABLE,

    /** 诊断页 · 系统卡片标题（也用作系统标签）。 */
    DIAG_SECTION_SYSTEM,

    /** 诊断页 · 游戏目录卡片标题。 */
    DIAG_SECTION_GAME_ROOT,

    /** 诊断页 · Java 运行时卡片标题。 */
    DIAG_SECTION_JAVA,

    /** 诊断页 · 网络卡片标题。 */
    DIAG_SECTION_NET,

    /** 诊断页 · 登录的账号卡片标题。 */
    DIAG_SECTION_ACCOUNT,

    /** 诊断页 · 最近一次崩溃卡片标题。 */
    DIAG_SECTION_CRASH,

    /** 诊断页 · 可粘贴文本区的标题。 */
    DIAG_PASTE_TITLE,

    /** 诊断页 · 启动器标签。 */
    DIAG_LABEL_LAUNCHER,

    /** 诊断页 · 启动器自己跑在哪个 Java 上的标签。 */
    DIAG_LABEL_JAVA_SELF,

    /** 诊断页 · 用户目录标签。 */
    DIAG_LABEL_USER_HOME,

    /** 诊断页 · 根目录标签。 */
    DIAG_LABEL_ROOT,

    /** 诊断页 · 这个目录是不是游戏目录的标签。 */
    DIAG_LABEL_IS_GAME_DIR,

    /** 诊断页 · 是。 */
    DIAG_YES,

    /** 诊断页 · 不存在。 */
    DIAG_MISSING,

    /** 诊断页 · 已登记的版本标签。 */
    DIAG_LABEL_INSTANCES,

    /** 诊断页 · 设置里的默认目录标签。 */
    DIAG_LABEL_SETTINGS_ROOT,

    /** 诊断页 · 结果标签。 */
    DIAG_LABEL_RESULT,

    /** 诊断页 · 还在探测。 */
    DIAG_DETECTING,

    /** 诊断页 · 一个都没找到。 */
    DIAG_NONE_FOUND,

    /** 诊断页 · 结论标签。 */
    DIAG_LABEL_HEADLINE,

    /** 诊断页 · 计数标签。 */
    DIAG_LABEL_COUNTS,

    /** 诊断页 · 文件标签。 */
    DIAG_LABEL_FILE,

    /** 诊断页 · 大小标签。 */
    DIAG_LABEL_SIZE,

    /** 诊断页 · 崩溃描述的标签。 */
    DIAG_LABEL_DESCRIPTION,

    /** 诊断页 · 第一个异常的标签。 */
    DIAG_LABEL_FIRST_EXCEPTION,

    /** 诊断页 · 复制成功后的通知。 */
    DIAG_COPY_DONE,

    /** 诊断页 · 保存诊断包的对话框标题。 */
    DIAG_SAVE_TITLE,

    /** 诊断页 · 拿不到网络探测实现时的通知。 */
    DIAG_NO_PROBE,

    /** 诊断页 · 诊断被取消的通知。 */
    DIAG_CANCELED,

    /** 诊断页 · 网络诊断完成的通知。 */
    DIAG_NET_DONE,

    /** 诊断页 · 没有登录过账号。 */
    DIAG_ACCOUNT_NONE,

    /** 诊断页 · 这个版本目录下没有 crash-reports。 */
    DIAG_CRASH_NONE,

    /** 网络诊断 · 还没测过的结论。 */
    NET_HEADLINE_UNTESTED,

    /** 网络诊断 · 一切正常的结论。 */
    NET_HEADLINE_HEALTHY,

    /** 网络诊断 · 所有域名都解析不出来。 */
    NET_FINDING_ALL_FAILED_TITLE,

    /** 网络诊断 · 所有域名都解析不出来时的说明。 */
    NET_FINDING_ALL_FAILED_DETAIL,

    /** 网络诊断 · 与其它域名一起失败的说明。 */
    NET_FINDING_HOST_TOGETHER_DETAIL,

    /** 网络诊断 · 只有这一个域名失败的说明。 */
    NET_FINDING_HOST_ALONE_DETAIL,

    /** 网络诊断 · 直连没走系统代理。 */
    NET_PROXY_DIRECT_TITLE,

    /** 网络诊断 · 直连时的说明。 */
    NET_PROXY_DIRECT_DETAIL,

    /** 网络诊断 · 走系统代理时的说明。 */
    NET_PROXY_SYSTEM_DETAIL,

    /** 网络诊断 · 代理设置读不出来。 */
    NET_PROXY_UNKNOWN_TITLE,

    /** 网络诊断 · 系统没给代理信息时的说明。 */
    NET_PROXY_UNKNOWN_BLANK_DETAIL,

    /** 网络诊断 · 一条判据都没有时的正常标题。 */
    NET_FINDING_HEALTHY_TITLE,

    /** 网络诊断 · 一条判据都没有时的正常说明。 */
    NET_FINDING_HEALTHY_DETAIL,

    /** 网络诊断 · 计数里还没测过。 */
    NET_COUNTS_UNTESTED,

    /** 网络诊断 · 计数里没有问题。 */
    NET_COUNTS_NONE,

    /** 网络诊断 · 三档里的问题。 */
    NET_LEVEL_PROBLEM,

    /** 网络诊断 · 三档里的提醒。 */
    NET_LEVEL_WARN,

    /** 网络诊断 · 三档里的正常。 */
    NET_LEVEL_OK,

    /** 网络诊断 · 文本首行：正常。 */
    NET_LINE_LABEL_OK,

    /** 网络诊断 · 文本首行：有提醒。 */
    NET_LINE_LABEL_WARN,

    // ---- 安装与导入运行器（docs/73 H3 第二十三批）----

    /** 安装/导入占着槽位时的那句话。 */
    INSTALL_BUSY_HINT,

    /** 一键安装被取消后的说明。 */
    INSTALL_CANCELED_NOTE,

    /** 整合包导入被取消时抛出的原因。 */
    IMPORT_CANCELED_REASON,

    /** 远程整合包 · 正在查版本。 */
    IMPORT_CHECKING_VERSIONS,

    /** 远程整合包 · 正在读压缩包。 */
    IMPORT_READING_ARCHIVE,

    /** 这个平台不给文件清单。 */
    IMPORT_NO_MANIFEST_FOR_SOURCE,

    // ---- 联机页 · 陶瓦卡（docs/73 H3 第二十四批）----
    //
    // 这张卡的中文原本散在三处：界面里 40 来条字面量、core 的 Terracotta 对象（阶段名、
    // 打洞难度、异常 0-5、状态句）、以及 TerracottaClient（建房 / 加入 / 起不来时的回话）。
    // 搬过来之后 core 那两处都改成收一个 UiStrings，默认 UiStringsZhCn，与 FabricInstaller
    // 那批的做法一致 —— 调用方不传就还是中文，不会因为漏改一个调用点就变英文。
    //
    // 键里只放「没有洞的整句」：带房间码、版本号、路径的那几句语序会变，走 UiStrings 的
    // linkTerracotta* 方法，各语言自己决定零件放哪；这里只留单词与定型句。
    /** 陶瓦卡标题。 */
    LINK_TC_TITLE,

    /** 陶瓦卡 · 还没填游戏目录时的状态位。 */
    LINK_TC_STATUS_PICK_ROOT,

    /** 陶瓦卡 · 没装时的状态位。 */
    LINK_TC_STATUS_NOT_INSTALLED,

    /** 陶瓦卡 · 一句话说明这张卡解决什么问题。 */
    LINK_TC_INTRO,

    /** 陶瓦卡 · 没填游戏目录时的指路。 */
    LINK_TC_NEED_ROOT,

    /** 陶瓦卡 · 为什么不把陶瓦打进启动器包里。 */
    LINK_TC_WHY_NOT_BUNDLED,

    /** 陶瓦卡 · 安装 / 更新的按钮。 */
    LINK_TC_ACTION_INSTALL,

    /** 陶瓦卡 · 没查到新版本时的按钮。 */
    LINK_TC_ACTION_CHECK_UPDATE,

    /** 陶瓦卡 · 创建房间。 */
    LINK_TC_ACTION_HOST,

    /** 陶瓦卡 · 复位。 */
    LINK_TC_ACTION_RESET,

    /** 陶瓦卡 · 关闭陶瓦。 */
    LINK_TC_ACTION_SHUTDOWN,

    /** 陶瓦卡 · 房间码这几个字。 */
    LINK_TC_ROOM_CODE,

    /** 陶瓦卡 · 复制房间码。 */
    LINK_TC_COPY_ROOM_CODE,

    /** 陶瓦卡 · 直连地址这几个字。 */
    LINK_TC_DIRECT_ADDR,

    /** 陶瓦卡 · 复制直连地址。 */
    LINK_TC_COPY_DIRECT_ADDR,

    /** 陶瓦卡 · 房主态为什么没有直连地址。 */
    LINK_TC_HOST_NO_DIRECT,

    /** 陶瓦卡 · 加入房间的输入框标签。 */
    LINK_TC_JOIN_LABEL,

    /** 陶瓦卡 · 加入房间。 */
    LINK_TC_ACTION_JOIN,

    /** 陶瓦卡 · 建房与进游戏的两步操作说明。 */
    LINK_TC_HOWTO,

    /** 陶瓦卡 · 忙：正在安装。 */
    LINK_TC_BUSY_INSTALL,

    /** 陶瓦卡 · 忙：正在建房。 */
    LINK_TC_BUSY_HOST,

    /** 陶瓦卡 · 忙：正在复位。 */
    LINK_TC_BUSY_RESET,

    /** 陶瓦卡 · 忙：正在关闭。 */
    LINK_TC_BUSY_SHUTDOWN,

    /** 陶瓦卡 · 忙：正在更新。 */
    LINK_TC_BUSY_UPDATE,

    /** 陶瓦卡 · 忙：正在加入。 */
    LINK_TC_BUSY_JOIN,

    /** 陶瓦卡 · 复位成功的说法。 */
    LINK_TC_RESET_DONE,

    /** 陶瓦卡 · 关闭成功的说法。 */
    LINK_TC_SHUTDOWN_DONE,

    /** 陶瓦卡 · 没装时的状态句。 */
    LINK_TC_NOT_INSTALLED_HINT,

    /** 陶瓦卡 · 没装就点建房 / 加入时的提示句。 */
    LINK_TC_NOT_INSTALLED_START,

    /** 陶瓦卡 · 请求被取消。 */
    LINK_TC_REQUEST_CANCELLED,
    LINK_TC_CANCELLED,
    LINK_TC_CANNOT_REACH,

    /** 陶瓦卡 · 版本未知。 */
    LINK_TC_VERSION_UNKNOWN,

    /** 陶瓦卡 · 「版本：」前缀。 */

    /** 陶瓦卡 · 版本行：两边都不知道。 */

    /** 陶瓦卡 · 阶段：空闲。 */
    LINK_TC_STAGE_WAITING,

    /** 陶瓦卡 · 阶段：等待游戏开启局域网。 */
    LINK_TC_STAGE_HOST_SCANNING,

    /** 陶瓦卡 · 阶段：正在创建房间。 */
    LINK_TC_STAGE_HOST_STARTING,

    /** 陶瓦卡 · 阶段：房间已就绪。 */
    LINK_TC_STAGE_HOST_OK,

    /** 陶瓦卡 · 阶段：正在连接房间。 */
    LINK_TC_STAGE_GUEST_CONNECTING,

    /** 陶瓦卡 · 阶段：正在打洞连接。 */
    LINK_TC_STAGE_GUEST_STARTING,

    /** 陶瓦卡 · 阶段：已连上。 */
    LINK_TC_STAGE_GUEST_OK,

    /** 陶瓦卡 · 阶段：失败。 */
    LINK_TC_STAGE_EXCEPTION,

    /** 陶瓦卡 · 阶段：未运行。 */
    LINK_TC_STAGE_IDLE_NOT_RUNNING,

    /** 陶瓦卡 · 打洞难度：极佳。 */
    LINK_TC_DIFFICULTY_EASIEST,

    /** 陶瓦卡 · 打洞难度：良好。 */
    LINK_TC_DIFFICULTY_SIMPLE,

    /** 陶瓦卡 · 打洞难度：一般。 */
    LINK_TC_DIFFICULTY_MEDIUM,

    /** 陶瓦卡 · 打洞难度：较差。 */
    LINK_TC_DIFFICULTY_TOUGH,

    /** 陶瓦卡 · 打洞难度：还在评估。 */
    LINK_TC_DIFFICULTY_EVALUATING,

    /** 陶瓦卡 · 异常 0：连不上房主。 */
    LINK_TC_EXCEPTION_PEER_GONE,

    /** 陶瓦卡 · 异常 1：房主主动断开。 */
    LINK_TC_EXCEPTION_HOST_LEFT,

    /** 陶瓦卡 · 异常 2：本机组网组件崩了。 */
    LINK_TC_EXCEPTION_LOCAL_CRASH,

    /** 陶瓦卡 · 异常 3：对端组网组件崩了。 */
    LINK_TC_EXCEPTION_PEER_CRASH,

    /** 陶瓦卡 · 异常 4：对端游戏已关闭。 */
    LINK_TC_EXCEPTION_HOST_GAME_CLOSED,

    /** 陶瓦卡 · 异常 5：房间码或版本对不上。 */
    LINK_TC_EXCEPTION_CODE_MISMATCH,

    /** 陶瓦卡 · 未知异常。 */
    LINK_TC_EXCEPTION_UNKNOWN,

    /** 陶瓦卡 · 房间码格式不对。 */
    LINK_TC_CODE_FORMAT,

    /** 陶瓦卡 · 房间码校验位不对。 */
    LINK_TC_CODE_CHECKSUM,

    /** 陶瓦卡 · 房主侧房间结束。 */
    LINK_TC_NOTE_HOST_ENDED,

    /** 陶瓦卡 · 游客侧房主断开。 */
    LINK_TC_NOTE_GUEST_ENDED,

    /** 陶瓦卡 · 状态句：陶瓦未运行。 */
    LINK_TC_STATUS_NOT_RUNNING,

    /** 陶瓦卡 · 状态句：空闲。 */
    LINK_TC_STATUS_IDLE,

    /** 陶瓦卡 · 状态句：等游戏开局域网。 */
    LINK_TC_STATUS_HOST_SCANNING,

    /** 陶瓦卡 · 状态句：起来了但还没有房间。 */
    LINK_TC_STATUS_STARTED_NO_ROOM,

    /** 陶瓦卡 · 状态句：已连上，进游戏怎么进。 */
    LINK_TC_STATUS_GUEST_OK,

    /** 陶瓦卡 · 建房后正在等游戏开局域网。 */
    LINK_TC_WAITING_FOR_LAN,

    // ---- Java 页（docs/73 H3 第二十五批）----

    /** Java 页 · 后端没装配，读不到清单。 */
    JAVA_NO_BACKEND,

    /** Java 页 · 不知道启动器在哪、也没有游戏目录。 */
    JAVA_NO_ROOT,

    /** Java 页 · 官方清单一份可下载的都没有。 */
    JAVA_CATALOG_EMPTY,

    /** Java 页 · 托管运行时那张卡的标题。 */
    JAVA_RUNTIME_CARD_TITLE,

    /** Java 页 · 托管运行时那张卡的说明。 */
    JAVA_RUNTIME_CARD_DESC,

    /** Java 页 · 「挑一个版本下回来」那一段。 */
    JAVA_RUNTIME_CARD_HINT,

    /** Java 页 · 正在读官方清单。 */
    JAVA_READING_CATALOG,

    /** Java 页 · 各版本要的 Java 那张卡的标题。 */
    JAVA_NEED_CARD_TITLE,

    /** Java 页 · 各版本要的 Java 那张卡的说明。 */
    JAVA_NEED_CARD_DESC,

    /** Java 页 · 还没登记过任何版本。 */
    JAVA_NO_INSTANCES,

    /** Java 页 · 本机已经找到的 Java 那张卡的标题。 */
    JAVA_DETECTED_CARD_TITLE,

    /** Java 页 · 本机已经找到的 Java 那张卡的说明。 */
    JAVA_DETECTED_CARD_DESC,

    /** Java 页 · 重新探测按钮。 */
    JAVA_REDETECT,

    /** Java 页 · 探测进行中。 */
    JAVA_DETECTING,

    /** Java 页 · 一个都没探测到。 */
    JAVA_NONE_DETECTED,

    /** Java 页 · 删除按钮。 */
    JAVA_DELETE,

    /** Java 页 · 删除进行中。 */
    JAVA_DELETING,

    /** Java 页 · 删除确认框的标题。 */
    JAVA_DELETE_TITLE,

    /** Java 页 · 删除失败（拿不到具体原因时）。 */
    JAVA_DELETE_FAILED,

    /** Java 页 · 删除确认框的取消按钮。 */
    JAVA_DELETE_CANCEL,

    /** Java 页 · 诊断卡标题。 */
    JAVA_DIAG_CARD_TITLE,

    /** Java 页 · 诊断卡说明。 */
    JAVA_DIAG_CARD_DESC,

    /** Java 页 · 诊断三档：问题。 */
    JAVA_LEVEL_PROBLEM,

    /** Java 页 · 诊断三档：提醒。 */
    JAVA_LEVEL_WARN,

    /** Java 页 · 诊断三档：正常。 */
    JAVA_LEVEL_OK,

    /** Java 页 · 下载进行中。 */
    JAVA_DOWNLOADING,

    /** Java 页 · 已装标记。 */
    JAVA_INSTALLED,

    /** Java 页 · 本机已有同一主版本的 Java 时，清单行用这句话代替下载按钮。 */
    JAVA_LOCAL_PREFERRED,

    /** Java 页 · 下载按钮。 */
    JAVA_DOWNLOAD,

    /** Java 页 · 够用标记。 */
    JAVA_ENOUGH,

    /** Java 诊断 · 计数为空时那一句。 */
    JAVA_COUNTS_NONE,

    /** Java 诊断 · 一条问题都没有时那一句。 */
    JAVA_DIAG_CLEAN,

    // ---- 导出整合包页（docs/73 H3 第二十六批）----

    /** 导出整合包 · 页面标题。 */
    EXPORT_TITLE,
    /** 导出整合包 · 返回详情按钮。 */
    EXPORT_BACK,
    /** 导出整合包 · 选择保存位置对话框的标题。 */
    EXPORT_PICK_TITLE,
    /** 导出整合包 · 「包格式」卡片标题。 */
    EXPORT_FORMAT_CARD,
    /** 导出整合包 · 两种格式不能混写的提醒。 */
    EXPORT_FORMAT_MIX_HINT,
    /** 导出整合包 · MCBBS 格式的说明。 */
    EXPORT_FORMAT_MCBBS_NOTE,
    /** 导出整合包 · Modrinth 格式的说明。 */
    EXPORT_FORMAT_MRPACK_NOTE,
    /** 导出整合包 · CurseForge 格式的说明。 */
    EXPORT_FORMAT_CURSE_NOTE,
    /** 导出整合包 · 「打进去什么」卡片标题。 */
    EXPORT_CATEGORY_CARD,
    /** 导出整合包 · 「包信息」卡片标题。 */
    EXPORT_INFO_CARD,
    /** 导出整合包 · 整合包名称输入框的标签。 */
    EXPORT_NAME_LABEL,
    /** 导出整合包 · 版本号输入框的标签。 */
    EXPORT_VERSION_LABEL,
    /** 导出整合包 · 版本号输入框下面的说明。 */
    EXPORT_VERSION_HINT,
    /** 导出整合包 · 作者输入框的标签。 */
    EXPORT_AUTHOR_LABEL,
    /** 导出整合包 · 简介输入框的标签。 */
    EXPORT_DESCRIPTION_LABEL,
    /** 导出整合包 · 「清单」卡片标题。 */
    EXPORT_MANIFEST_CARD,
    /** 导出整合包 · 正在数文件。 */
    EXPORT_COUNTING,
    /** 导出整合包 · 勾选的目录里一个文件都没有。 */
    EXPORT_EMPTY,
    /** 导出整合包 · 正在导出。 */
    EXPORT_EXPORTING,
    /** 导出整合包 · 选好保存位置就开导。 */
    EXPORT_CHOOSE_TARGET,
    /** 导出整合包 · 取消按钮。 */
    EXPORT_CANCEL,
    /** 导出整合包 · 还没开始报进度时那句话。 */
    EXPORT_PREPARING,
    /** 导出整合包 · 导出完成（标题）。 */
    EXPORT_DONE_TITLE,
    /** 导出整合包 · 打开所在文件夹按钮。 */
    EXPORT_OPEN_FOLDER,
    /** 导出整合包 · 覆盖确认框的标题。 */
    EXPORT_OVERWRITE_TITLE,
    /** 导出整合包 · 覆盖确认框的确认按钮。 */
    EXPORT_OVERWRITE,
    /** 导出整合包 · 分类名：模组。 */
    EXPORT_CATEGORY_MODS_LABEL,
    /** 导出整合包 · 分类说明：模组。 */
    EXPORT_CATEGORY_MODS_NOTE,
    /** 导出整合包 · 分类名：配置。 */
    EXPORT_CATEGORY_CONFIG_LABEL,
    /** 导出整合包 · 分类说明：配置。 */
    EXPORT_CATEGORY_CONFIG_NOTE,
    /** 导出整合包 · 分类名：资源包。 */
    EXPORT_CATEGORY_RESOURCE_PACKS_LABEL,
    /** 导出整合包 · 分类说明：资源包。 */
    EXPORT_CATEGORY_RESOURCE_PACKS_NOTE,
    /** 导出整合包 · 分类名：光影。 */
    EXPORT_CATEGORY_SHADER_PACKS_LABEL,
    /** 导出整合包 · 分类说明：光影。 */
    EXPORT_CATEGORY_SHADER_PACKS_NOTE,
    /** 导出整合包 · 分类名：存档。 */
    EXPORT_CATEGORY_SAVES_LABEL,
    /** 导出整合包 · 分类说明：存档。 */
    EXPORT_CATEGORY_SAVES_NOTE,

    // ---- 导出整合包 · 包内提示（docs/73 H3 第三十二批）----
    /** 导出整合包 · 进度步骤名：收集文件。 */
    EXPORT_STEP_COLLECT,
    /** 导出整合包 · 进度步骤名：向 Modrinth 核对。 */
    EXPORT_STEP_CHECK_MODRINTH,
    /** 导出整合包 · 进度步骤名：计算文件指纹。 */
    EXPORT_STEP_FINGERPRINT,
    /** 导出整合包 · 进度步骤名：向 CurseForge 核对。 */
    EXPORT_STEP_CHECK_CURSEFORGE,
    /** 导出整合包 · 进度步骤名：写入压缩包。 */
    EXPORT_STEP_WRITE_ZIP,
    /** 导出整合包 · 进度步骤名：计算文件哈希。 */
    EXPORT_STEP_HASH,
    /** 导出整合包 · 进度步骤名：完成。 */
    EXPORT_STEP_DONE,
    /** 导出整合包 · 核对失败时没说原因的那句「网络不通」。 */
    EXPORT_NETWORK_DOWN,
    /** 导出整合包 · 没联网核对时说明文件全打进包里了。 */
    EXPORT_OFFLINE_NOTE,
    /** 导出整合包 · 取消时的原因。 */
    EXPORT_CANCELLED,
    /** 导出整合包 · 没填作者时写进包里的默认作者。 */
    EXPORT_DEFAULT_AUTHOR,
    /** 导出整合包 · 格式名：MCBBS v2。 */
    EXPORT_FORMAT_MCBBS_LABEL,
    /** 导出整合包 · 格式名：CurseForge。 */
    EXPORT_FORMAT_CURSE_LABEL,
    /** 导出整合包 · 格式名：Modrinth。 */
    EXPORT_FORMAT_MRPACK_LABEL,

    // ---- 设置 · 数据目录换盘（docs/73 H3 第二十七批）----
    /** 设置 · 数据目录换盘：卡片标题。 */
    SETTINGS_RELOCATE_TITLE,
    /** 设置 · 数据目录换盘：卡片说明（只复制不删除）。 */
    SETTINGS_RELOCATE_SUBTITLE,
    /** 设置 · 数据目录换盘：输入框标签。 */
    SETTINGS_RELOCATE_TARGET_LABEL,
    /** 设置 · 数据目录换盘：输入框示例。 */
    SETTINGS_RELOCATE_PLACEHOLDER,
    /** 设置 · 数据目录换盘：选目录对话框的标题。 */
    SETTINGS_RELOCATE_PICK_TITLE,
    /** 设置 · 数据目录换盘：「检查」按钮。 */
    SETTINGS_RELOCATE_CHECK,
    /** 设置 · 数据目录换盘：「开始搬迁」按钮。 */
    SETTINGS_RELOCATE_START,
    /** 设置 · 数据目录换盘：还没设过游戏目录。 */
    SETTINGS_RELOCATE_NO_ROOT,
    /** 设置 · 数据目录换盘：还没填新位置。 */
    SETTINGS_RELOCATE_PICK_FIRST,
    /** 设置 · 数据目录换盘：正在清点。 */
    SETTINGS_RELOCATE_SCANNING,
    /** 设置 · 数据目录换盘：正在复制。 */
    SETTINGS_RELOCATE_COPYING,
    /** 设置 · 数据目录换盘：复制完了但文件数对不上。 */
    SETTINGS_RELOCATE_COUNT_MISMATCH,
    /** 设置 · 数据目录换盘：用户取消了。 */
    SETTINGS_RELOCATE_CANCELLED,
    /** 设置 · 数据目录换盘：拦下理由 —— 新旧是同一个目录。 */
    SETTINGS_RELOCATE_BLOCKER_SAME_PATH,
    /** 设置 · 数据目录换盘：拦下理由 —— 新位置在旧目录里面。 */
    SETTINGS_RELOCATE_BLOCKER_TARGET_INSIDE_SOURCE,
    /** 设置 · 数据目录换盘：拦下理由 —— 旧目录在新位置里面。 */
    SETTINGS_RELOCATE_BLOCKER_SOURCE_INSIDE_TARGET,
    /** 设置 · 数据目录换盘：拦下理由 —— 新位置同名的是文件。 */
    SETTINGS_RELOCATE_BLOCKER_TARGET_IS_FILE,
    /** 设置 · 数据目录换盘：拦下理由 —— 新位置不是空目录。 */
    SETTINGS_RELOCATE_BLOCKER_NOT_EMPTY,
    /** 设置 · 数据目录换盘：换个位置再试的提示。 */
    SETTINGS_RELOCATE_HINT_RETRY,
    /** 设置 · 数据目录换盘：建不出新目录时的提示。 */
    SETTINGS_RELOCATE_HINT_CANNOT_CREATE,
    /** 设置 · 数据目录换盘：有文件没复制成功时的提示。 */
    SETTINGS_RELOCATE_HINT_COPY_FAILED,

    // ---- 关于页（docs/73 H3 第二十八批）----

    /** 关于页 · 页头标题。 */
    ABOUT_TITLE,
    /** 关于页 · 「版本」这一行的标签。 */
    ABOUT_VERSION_LABEL,
    /** 关于页 · 「通道」这一行的标签。 */
    ABOUT_CHANNEL_LABEL,
    /** 关于页 · 通道值：空壳的开源版，不带下载与搜索服务地址。 */
    ABOUT_CHANNEL_SHELL,
    /** 关于页 · 通道值：孵化版。 */
    ABOUT_CHANNEL_PREVIEW,
    /** 关于页 · 通道值：正式版。 */
    ABOUT_CHANNEL_STABLE,
    /** 关于页 · 「协议」这一行的标签。 */
    ABOUT_LICENSE_LABEL,
    /** 关于页 · 「仓库」这一行的标签。 */
    ABOUT_REPO_LABEL,
    /** 关于页 · 免责声明段的标题。 */
    ABOUT_DISCLAIMER_TITLE,
    /** 关于页 · 「怎么下载」那张卡的标题。 */
    ABOUT_DOWNLOAD_TITLE,
    /** 关于页 · 下载卡第一段：包只放发布页。 */
    ABOUT_DOWNLOAD_INTRO,
    /** 关于页 · 下载卡第二段：桌面端两条线各是什么。 */
    ABOUT_DOWNLOAD_DESKTOP,
    /** 关于页 · 下载卡第三段：安卓端两条线。 */
    ABOUT_DOWNLOAD_ANDROID,
    /** 关于页 · 下载卡上那个按钮。 */
    ABOUT_OPEN_RELEASES,
    /** 关于页 · 点了没有地址的链接时的提示。 */
    ABOUT_NO_URL,
    /** 关于页 · 致谢段的标题。 */
    ABOUT_CREDITS_TITLE,
    /** 关于页 · 打赏段的标题。 */
    ABOUT_DONATE_TITLE,
    /** 关于页 · 打赏段的说明：入口都是原作者自己开的。 */
    ABOUT_DONATE_INTRO,
    /** 关于页 · 每个打赏条目右边的按钮。 */
    ABOUT_DONATE_GO,
    /** 关于页 · 自家打赏卡的标题。 */
    ABOUT_SELF_TITLE,
    /** 关于页 · 自家打赏卡的按钮（开户后才有）。 */
    ABOUT_SELF_DONATE,
    /** 关于页 · 致谢分组说明：真的用了代码。 */
    ABOUT_KIND_CODE,
    /** 关于页 · 致谢分组说明：只读文档自己写。 */
    ABOUT_KIND_REFERENCE,
    /** 关于页 · 致谢分组说明：只用格式与协议。 */
    ABOUT_KIND_SPEC,
    /** 关于页 · 致谢分组说明：运行时依赖与资产。 */
    ABOUT_KIND_LIBRARY,
    /** 致谢分组名：真的把对方实现搬过来了。 */
    CREDIT_KIND_CODE,
    /** 致谢分组名：只读文档与源码，代码自己写。 */
    CREDIT_KIND_REFERENCE,
    /** 致谢分组名：只用到公开协议与数据格式。 */
    CREDIT_KIND_SPEC,
    /** 致谢分组名：运行时依赖与资产。 */
    CREDIT_KIND_LIBRARY,
    // ---- 主框架与顶栏（docs/73 H3 第二十九批）----

    /** 主框架 · 关窗说明：有托盘时，选「收进托盘」之后会怎样。 */
    APP_CLOSE_HIDE_TO_BODY,
    /** 主框架 · 关窗说明：没有托盘时，选「只关启动器」之后会怎样。 */
    APP_CLOSE_NO_TRAY_BODY,
    /** 主框架 · 关窗询问：留在原地。 */
    APP_CLOSE_KEEP_OPEN,
    /** 主框架 · 关窗询问：收进托盘（有托盘时的那颗按钮）。 */
    APP_CLOSE_HIDE_TO_TRAY,
    /** 主框架 · 关窗询问：只关启动器（没有托盘时的同一颗按钮）。 */
    APP_CLOSE_QUIT_ONLY,
    /** 主框架 · 关窗询问：结束游戏并退出。 */
    APP_CLOSE_STOP_GAMES,
    /** 主框架 · 点运行中胶囊展开的卡：什么都没在跑。 */
    APP_RUNNING_NONE,
    /** 主框架 · 运行中卡片：长任务那一段的小标题。 */
    APP_RUNNING_TASKS_HEADER,
    /** 主框架 · 运行中卡片：长任务去哪儿取消。 */
    APP_RUNNING_CANCEL_HINT,
    /** 主框架 · 运行中卡片：每个长任务那一行的取消按钮（点开是二级菜单）。 */
    APP_RUNNING_TASK_CANCEL,
    /** 主框架 · 运行中卡片二级菜单：确认只取消任务。 */
    APP_RUNNING_TASK_CANCEL_CONFIRM,
    /** 主框架 · 运行中卡片二级菜单：取消并把这条任务记录删掉。 */
    APP_RUNNING_TASK_CANCEL_AND_DELETE,
    /** 主框架 · 运行中卡片二级菜单：收起菜单回到上一级。 */
    APP_RUNNING_TASK_CANCEL_BACK,
    /** 主框架 · 运行中卡片：跳到这个任务所在页面。 */
    APP_RUNNING_TASK_OPEN,
    /** 主框架 · 运行中卡片：去启动页结束游戏。 */
    APP_RUNNING_GO_LAUNCH,
    /** 主框架 · 运行中卡片：只有长任务时的确认按钮。 */
    APP_RUNNING_OK,
    /** 主框架 · 运行中卡片：先不看。 */
    APP_RUNNING_LATER,
    /** 顶栏 · 放大镜的悬停说明。 */
    APP_SEARCH_TOOLTIP,

    // ---- 服务端 · 备份与定时卡（docs/73 H3 第三十批）----

    /** 备份与定时卡 · 卡片标题。 */
    SCHED_CARD_TITLE,
    /** 备份与定时卡 · 「整目录备份」那一行的标题。 */
    SCHED_BACKUP_TITLE,
    /** 备份与定时卡 · 备份进行中时的按钮文字。 */
    SCHED_BACKUP_BUSY,
    /** 备份与定时卡 · 空闲时的按钮文字。 */
    SCHED_BACKUP_NOW,
    /** 备份与定时卡 · 「崩了自动重启」那一行的标题。 */
    SCHED_RESTART_TITLE,
    /** 备份与定时卡 · 自动重启关着时的说明（说清打开之后的风险）。 */
    SCHED_RESTART_OFF,
    /** 备份与定时卡 · 自动重启不限次数时的说法。 */
    SCHED_RESTART_UNLIMITED,
    /** 备份与定时卡 · 「按点做事」小标题。 */
    SCHED_TASKS_TITLE,
    /** 备份与定时卡 · 定时任务的时间格式说明。 */
    SCHED_TASKS_HINT,
    /** 备份与定时卡 · 时刻输入框的标签。 */
    SCHED_TASK_AT_LABEL,
    /** 备份与定时卡 · 命令输入框的标签。 */
    SCHED_TASK_COMMAND_LABEL,
    /** 备份与定时卡 · 删掉一条定时任务的按钮。 */
    SCHED_TASK_DELETE,
    /** 备份与定时卡 · 时刻认不出来时的红字。 */
    SCHED_TASK_BAD_TIME,
    /** 备份与定时卡 · 加一条定时任务的按钮。 */
    SCHED_TASK_ADD,

    // ---- 实例分组对话框（docs/73 H3 第三十一批）----

    /** 批量分组对话框 · 标题。 */
    GROUP_BATCH_TITLE,
    /** 分组对话框 · 说明：组名随便起，留空就是不分组。 */
    GROUP_DIALOG_HINT,
    /** 批量分组对话框 · 说明：勾选后填组名，空组名等于移出分组。 */
    GROUP_BATCH_HINT,
    /** 分组对话框 · 「已经有的组：」小标题。 */
    GROUP_KNOWN_HEADER,
    /** 批量分组对话框 · 全选按钮。 */
    GROUP_SELECT_ALL,
    /** 批量分组对话框 · 清空按钮。 */
    GROUP_CLEAR,
    /** 分组对话框 · 列表里那条实例所属的组名。 */
    GROUP_ENTRY_LABELED,
    /** 分组对话框 · 保存按钮。 */
    GROUP_SAVE,
    /** 分组对话框 · 取消按钮。 */
    GROUP_CANCEL,
    /** 整组改名对话框 · 标题。 */
    GROUP_RENAME_TITLE,
    /** 整组改名对话框 · 说明：会一起改几条，留空即解散。 */
    GROUP_RENAME_HINT,
    /** 整组改名对话框 · 「改成一个已有的组就是合并：」小标题。 */
    GROUP_MERGE_HINT,
    // ---- 检查更新卡（docs/73 H3 第三十三批）----

    /** 检查更新卡 · 卡片标题。 */
    UPDATE_TITLE,
    /** 检查更新卡 · 状态：已经是最新。 */
    UPDATE_STATUS_UP_TO_DATE,
    /** 检查更新卡 · 状态：正在查。 */
    UPDATE_STATUS_CHECKING,
    /** 检查更新卡 · 状态：有新版。 */
    UPDATE_STATUS_AVAILABLE,
    /** 检查更新卡 · 状态：这次没查到。 */
    UPDATE_STATUS_FAILED,
    /** 检查更新卡 · 还没查过时那一行。 */
    UPDATE_IDLE,
    /** 检查更新卡 · 「下载 .zip」按钮。 */
    UPDATE_DOWNLOAD_ZIP,
    /** 检查更新卡 · 「打开发布页」按钮。 */
    UPDATE_OPEN_RELEASES,
    /** 检查更新卡 · 已经有新版时的复查按钮。 */
    UPDATE_CHECK_AGAIN,
    /** 检查更新卡 · 平时那个查按钮。 */
    UPDATE_CHECK_NOW,
    /** 检查更新卡 · 底部那句「不会自己把自己换掉」。 */
    UPDATE_SELF_REPLACE_NOTE,
    /** 检查更新卡 · 体积读不出来时的占位。 */
    UPDATE_SIZE_UNKNOWN,
    /** 检查更新卡 · SHA256SUMS 清单拉不到时的占位。 */
    UPDATE_HASH_NONE,

    // ---- 接管已有服务器卡（docs/73 H3 第三十三批）----

    /** 接管卡 · 没填目录就点检查时的提示。 */
    ADOPT_NEED_DIR,
    /** 接管卡 · 检查被取消时的提示。 */
    ADOPT_CHECK_CANCELLED,
    /** 接管卡 · 后端没装配时的提示。 */
    ADOPT_NO_BACKEND,
    /** 接管卡 · 接管被取消时的提示。 */
    ADOPT_CANCELLED,
    /** 接管卡 · 卡片标题。 */
    ADOPT_TITLE,
    /** 接管卡 · 标题下面那段说明。 */
    ADOPT_INTRO,
    /** 接管卡 · 目录输入框的标签。 */
    ADOPT_DIR_LABEL,
    /** 接管卡 · 目录输入框的占位示例。 */
    ADOPT_DIR_PLACEHOLDER,
    /** 接管卡 · 选目录对话框的标题。 */
    ADOPT_PICK_DIR,
    /** 接管卡 · 「选择…」按钮。 */
    ADOPT_PICK_BUTTON,
    /** 接管卡 · 「检查」按钮。 */
    ADOPT_CHECK,
    /** 接管卡 · 「接管」按钮。 */
    ADOPT_ADOPT,

    // ---- 截图页（docs/73 H3 第三十三批）----

    /** 截图页 · 页头标题。 */
    SHOTS_TITLE,
    /** 截图页 · 页头下面那段说明。 */
    SHOTS_INTRO,
    /** 截图页 · 「截图目录」那张卡的标题。 */
    SHOTS_DIR_TITLE,
    /** 截图页 · 打开目录成功的提示。 */
    SHOTS_DIR_OPENED,
    /** 截图页 · 「打开截图目录」按钮。 */
    SHOTS_OPEN_DIR,
    /** 截图页 · 正在读目录时的无障碍名。 */
    SHOTS_READING,
    /** 截图页 · 正在读目录时那一行。 */
    SHOTS_READING_ELLIPSIS,
    /** 截图页 · 目录读不出来时的提示。 */
    SHOTS_UNREADABLE,
    /** 截图页 · 还没有截图那张卡的标题。 */
    SHOTS_NONE_TITLE,
    /** 截图页 · 还没有截图那张卡的正文。 */
    SHOTS_NONE_BODY,
    /** 截图页 · 目录是空的那张卡的标题。 */
    SHOTS_EMPTY_TITLE,
    /** 截图页 · 目录是空的那张卡的正文。 */
    SHOTS_EMPTY_BODY,
    /** 截图页 · 按截图时间分组那一行说明。 */
    SHOTS_GROUP_HINT,
    /** 截图页 · 缩略图读不出来时盖在图上的字。 */
    SHOTS_CANNOT_OPEN,
    /** 截图页 · 分组标签：今天。 */
    SHOTS_TODAY,
    /** 截图页 · 分组标签：昨天。 */
    SHOTS_YESTERDAY,

    // ---- 复制实例对话框 · 多人服务器列表页 · 查服务器卡（docs/73 H3 第三十四批）----

    /** 复制对话框 · 标题。 */
    COPY_TITLE,
    /** 复制对话框 · 版本名输入框的标签。 */
    COPY_ID_LABEL,
    /** 复制对话框 · 「带什么过去」那一行。 */
    COPY_SCOPE_TITLE,
    /** 复制对话框 · 作用域：只复制版本文件。 */
    COPY_SCOPE_VERSION_ONLY_LABEL,
    /** 复制对话框 · 作用域说明：只复制版本文件。 */
    COPY_SCOPE_VERSION_ONLY_DETAIL,
    /** 复制对话框 · 作用域：连存档一起。 */
    COPY_SCOPE_WITH_SAVES_LABEL,
    /** 复制对话框 · 作用域说明：连存档一起。 */
    COPY_SCOPE_WITH_SAVES_DETAIL,
    /** 复制对话框 · 作用域：连存档和模组一起。 */
    COPY_SCOPE_WITH_DATA_LABEL,
    /** 复制对话框 · 作用域说明：连存档和模组一起。 */
    COPY_SCOPE_WITH_DATA_DETAIL,
    /** 复制对话框 · 还没算出字节数时的进度行。 */
    COPY_PROGRESS_FILES,
    /** 复制对话框 · 按钮在复制中的字。 */
    COPY_BUSY,
    /** 复制对话框 · 确认按钮。 */
    COPY_CONFIRM,
    /** 复制结果 · 一个额外目录都没带时的后半句。 */
    COPY_RESULT_VERSION_ONLY,
    /** 多人服务器页 · 页头标题。 */
    SLIST_TITLE,
    /** 多人服务器页 · 那张卡的标题。 */
    SLIST_CARD_TITLE,
    /** 多人服务器页 · 正在读文件时的无障碍名。 */
    SLIST_READING,
    /** 多人服务器页 · 正在读文件时那一行。 */
    SLIST_READING_ELLIPSIS,
    /** 多人服务器页 · 「添加一条」按钮。 */
    SLIST_ADD,
    /** 多人服务器页 · 保存中的字。 */
    SLIST_SAVING,
    /** 多人服务器页 · 打开目录成功的提示。 */
    SLIST_DIR_OPENED,
    /** 多人服务器页 · 「打开游戏目录」按钮。 */
    SLIST_OPEN_DIR,
    /** 多人服务器页 · 有改动没保存那一行。 */
    SLIST_DIRTY,
    /** 多人服务器页 · 名字输入框的标签。 */
    SLIST_NAME_LABEL,
    /** 多人服务器页 · 地址输入框的标签。 */
    SLIST_ADDR_LABEL,
    /** 多人服务器页 · 「删掉」按钮。 */
    SLIST_DELETE,
    /** 多人服务器页 · 列表为空时的总结句。 */
    SLIST_SUMMARY_EMPTY,
    /** 多人服务器页 · 地址为空的提示。 */
    SLIST_ADDR_EMPTY,
    /** 多人服务器页 · 地址读不出主机和端口的提示。 */
    SLIST_ADDR_BROKEN,
    /** 多人服务器页 · 取消写盘那句。 */
    SLIST_NOTICE_CANCELLED,
    /** 查服务器卡 · 卡片标题。 */
    SRVSTATUS_TITLE,
    /** 查服务器卡 · 标题下面那段说明。 */
    SRVSTATUS_INTRO,
    /** 查服务器卡 · 地址输入框的标签。 */
    SRVSTATUS_ADDR_LABEL,
    /** 查服务器卡 · 查询中的字。 */
    SRVSTATUS_BUSY,
    /** 查服务器卡 · 「查询」按钮。 */
    SRVSTATUS_QUERY,
    /** 查服务器卡 · 地址填得不对时的提示。 */
    SRVSTATUS_PARSE_ERROR,
    /** 查服务器卡 · 后端没装配时的原因。 */
    SRVSTATUS_NO_IMPL,
    /** 查服务器卡 · 后端没装配时的建议。 */
    SRVSTATUS_NO_IMPL_HINT,
    /** 查服务器卡 · 服务端没报人数时那一句。 */
    SRVSTATUS_PLAYERS_UNKNOWN,
    /** 查服务器卡 · 服务端没写 MOTD 时那一句。 */
    SRVSTATUS_MOTD_EMPTY,
    /** 查服务器卡 · 取消查询那句。 */
    SRVSTATUS_CANCELLED,

    // ---- 日志过滤条 · 日志区标题（docs/73 H3 第三十五批）----

    /** 日志区标题：一行都没有、也没筛时的那两个字。 */
    LOG_TITLE,
    /** 日志过滤条 · 级别那一排的「不限」。级别名本身不翻译，只有这一项不是级别。 */
    LOG_LEVEL_ANY,
    /** 日志过滤条 · 关键词输入框的标签。 */
    LOG_KEYWORD_LABEL,
    /** 日志过滤条 · 有筛选时右上那颗「清空条件」。 */
    LOG_CLEAR,
    /** 日志过滤条 · 来源下拉里第一项「全部来源」。 */
    LOG_SOURCE_ALL_OPTION,

    // ---- 已装组件行 · 已停用分组（docs/73 H3 第三十五批）----

    /** 组件行 · 已启用时那行小字。 */
    COMP_HINT_ENABLED,
    /** 组件行 · 已停用时那行小字。 */
    COMP_HINT_DISABLED,
    /** 组件行 · 停用按钮。 */
    COMP_DISABLE,
    /** 组件行 · 启用按钮。 */
    COMP_ENABLE,
    /** 组件行 · 删除按钮。 */
    COMP_DELETE,
    /** 组件行 · 删除确认框的正文。 */
    COMP_DELETE_BODY,
    /** 组件行 · 删除确认框的确认按钮。 */
    COMP_DELETE_FILE,
    /** 组件行 · 删除确认框的取消按钮。 */
    COMP_CANCEL,
    /** 已停用分组 · 收起按钮。 */
    COMP_COLLAPSE,
    /** 已停用分组 · 展开按钮。 */
    COMP_EXPAND,
    /** 已停用分组 · 「停用 = 文件名后面加 .disabled」那段说明。 */
    COMP_DISABLED_NOTE,

    // ---- 服务端控制台卡（docs/73 H3 第三十五批）----

    /** 控制台卡 · 正在启动。 */
    CONSOLE_TITLE_STARTING,
    /** 控制台卡 · 运行中。 */
    CONSOLE_TITLE_RUNNING,
    /** 控制台卡 · 已停止。 */
    CONSOLE_TITLE_STOPPED,
    /** 控制台卡 · 停止按钮。 */
    CONSOLE_STOP,
    /** 控制台卡 · 一行输出都没有时那句。 */
    CONSOLE_NO_OUTPUT,
    /** 控制台卡 · 命令输入框的占位文字。 */
    CONSOLE_INPUT_PLACEHOLDER,
    /** 控制台卡 · 发送按钮。 */
    CONSOLE_SEND,
    /** 控制台卡 · 输入框下面那行常用命令。 */
    CONSOLE_COMMON_HINTS,

    // ---- 新闻页（docs/73 H3 第三十五批）----

    /** 新闻页 · 页头标题。 */
    NEWS_TITLE,
    /** 新闻页 · 刷新按钮。 */
    NEWS_REFRESH,
    /** 新闻页 · 标题下面那段说明。 */
    NEWS_INTRO,
    /** 新闻页 · 正在拉取时念给屏幕阅读器的那句。 */
    NEWS_LOADING_ACCESSIBLE,
    /** 新闻页 · 正在拉取时那一行。 */
    NEWS_LOADING,
    /** 新闻页 · 拉不到时那张卡的标题。 */
    NEWS_FAIL_TITLE,
    /** 新闻页 · 拉不到时的后半句（与启动游戏无关）。 */
    NEWS_FAIL_NOTE,
    /** 新闻页 · 没拿到内容时那句。 */
    NEWS_FAIL_RETRY,
    /** 新闻页 · 上游一条都没有时那张卡的标题。 */
    NEWS_EMPTY_TITLE,
    /** 新闻页 · 上游一条都没有时那句。 */
    NEWS_EMPTY_NOTE,
    /** 新闻页 · 已在浏览器里打开的提示。 */
    NEWS_OPENED,
    /** 新闻页 · 「阅读全文」按钮。 */
    NEWS_READ_MORE,
    /** 新闻卡片 · 收起按钮。 */
    NEWS_COLLAPSE,
    /** 新闻卡片 · 展开按钮。 */
    NEWS_EXPAND,
    /** 新闻卡片 · 查看原文按钮。 */
    NEWS_ORIGINAL,
    /** 新闻卡片 · 查看译文按钮。 */
    NEWS_TRANSLATED,
    /** 新闻卡片 · 第三方机器翻译署名。 */
    NEWS_MACHINE_NOTE,
    /** 新闻卡片 · 正在翻译的提示。 */
    NEWS_TRANSLATING,
    /** 新闻卡片 · 翻译失败回退原文的提示。 */
    NEWS_TRANSLATE_FAILED,

    // ---- 服务端报错横幅首行（docs/73 H3 第三十五批）----

    /** 报错横幅 · 只认出一个原因时的首行。 */
    ADVICE_HEADLINE_ONE,

    // ---- 实例备份与还原的收尾句（docs/73 H3 第三十六批）----

    /** 还原收尾 · 还原出来的实例已经在列表里，只差登记。 */
    ARCHIVE_RESTORE_REGISTERED,

    // ---- 备注对话框（docs/73 H3 第三十六批）----
    // 标题与正文带参，见 UiStrings.noteDialogTitle / noteDialogBody；
    // 输入框标签借 DETAIL_NOTE_INPUT_LABEL，两个按钮借 GROUP_SAVE / GROUP_CANCEL。

    // ---- 从别的启动器导入（docs/73 H3 第三十六批）----

    /** 导入对话框 · 标题。 */
    IMPORT_FROM_TITLE,
    /** 导入对话框 · 还在扫的时候那一行。 */
    IMPORT_FROM_SCANNING,
    /** 导入对话框 · 每一行右边那颗按钮。 */
    IMPORT_FROM_USE,
    /** 导入对话框 · 底部那颗按钮。 */
    IMPORT_FROM_CLOSE,
    /**
     * 导入对话框 · 官方 .minecraft 那一行的名字。
     *
     * 另外两个来源是 Prism Launcher 与 MultiMC，都是产品名，两种语言写法一样，
     * 不占键位（见 ForeignGameRoots.Source.labelOf）。
     */
    IMPORT_FROM_SOURCE_VANILLA,

    // ---- 换机迁移的两句提示（docs/73 H3 第三十六批）----

    /** 设置迁移 · 文件里只有本机状态、一项都没导。 */
    SETTINGS_XFER_NOTHING,

    // ---- 界面缩放那两行（docs/73 H3 第三十六批）----

    /** 界面缩放 · 与系统一致。 */
    UI_SCALE_SAME,
    /** 界面缩放 · 与系统一致时下面那段说明。 */
    UI_SCALE_NOTE_SAME,

    // ---- 系统外壳动作失败（docs/73 H3 第三十六批）----

    /** 外壳动作 · 「打开文件夹」。 */
    SHELL_ACTION_OPEN_DIR,
    /** 外壳动作 · 「打开文件」。 */
    SHELL_ACTION_OPEN_FILE,
    /** 外壳动作 · 「打开浏览器」。 */
    SHELL_ACTION_OPEN_URL,
    /** 外壳动作 · 「复制到剪贴板」。 */
    SHELL_ACTION_COPY_TEXT,
    /** 外壳动作 · 后端没装配时那句补充。 */
    SHELL_UNAVAILABLE_HINT,
    /** 外壳动作 · 用户取消了。 */
    SHELL_CANCELLED,

    // ---- 文件选择器动作（docs/73 H3 第三十六批）----

    /** 选择器 · 「选目录」。 */
    PICK_ACTION_DIR,
    /** 选择器 · 「选文件」。 */
    PICK_ACTION_FILE,
    /** 选择器 · 「选保存位置」。 */
    PICK_ACTION_SAVE,
    /** 选择器 · 后端没装配时那句补充。 */
    PICK_UNAVAILABLE_HINT,

    // ---- 内存滑条（docs/73 H3 第三十六批）----

    /** 内存滑条 · 本机内存未知时那句说明。 */
    MEMORY_SLIDER_NOTE,

    // ---- 全局搜索（docs/73 H3 第三十六批）----

    /** 全局搜索 · 结果分组标题「实例」。 */
    SEARCH_KIND_INSTANCE,
    /** 全局搜索 · 结果分组标题「模组」。 */
    SEARCH_KIND_MOD,
    /** 全局搜索 · 结果分组标题「页面」。 */
    SEARCH_KIND_PLACE,
    /** 全局搜索 · 还没打字时那句提示。 */
    SEARCH_DLG_EMPTY_HINT,
    /** 全局搜索 · 对话框标题。 */
    SEARCH_DLG_TITLE,
    /** 全局搜索 · 输入框占位文字。 */
    SEARCH_DLG_PLACEHOLDER,
    /** 全局搜索 · 还在读清单时那一行。 */
    SEARCH_DLG_LOADING,
    /** 全局搜索 · 底部那颗按钮。 */
    SEARCH_DLG_CLOSE,

    // ---- 版本范围那排开关（docs/73 H3 第三十六批）----

    /** 版本范围 · 那排开关前面的标签。 */
    VERSION_SCOPE_LABEL,
    /** 版本范围 · 把测试版也列出来。 */
    VERSION_SCOPE_SNAPSHOT,
    /** 版本范围 · 把远古版本也列出来。 */
    VERSION_SCOPE_ANCIENT,

    // ---- 锁定与收藏两把标记（docs/73 H3 第三十六批）----

    /** 锁定标记 · 已经锁上，提示点一下会怎样。 */
    LOCK_MARK_UNLOCK_TIP,
    /** 锁定标记 · 还没锁，提示点一下会怎样。 */
    LOCK_MARK_LOCK_TIP,
    /** 收藏标记 · 已经收藏，提示点一下会怎样。 */
    PIN_MARK_UNPIN_TIP,
    /** 收藏标记 · 还没收藏，提示点一下会怎样。 */
    PIN_MARK_PIN_TIP,

    // ---- 日志区「回到最新」（docs/73 H3 第三十六批）----

    /** 日志区 · 翻上去之后那颗跳回底部的按钮。 */
    LOG_RETURN_LATEST,

    // ---- 服务端报错横幅的十三类标签（docs/73 H3 第五十八批）----

    /** 报错横幅 · EULA 没同意。 */
    ADVICE_KIND_EULA,
    /** 报错横幅 · 端口被占。 */
    ADVICE_KIND_PORT_IN_USE,
    /** 报错横幅 · Java 版本不对。 */
    ADVICE_KIND_JAVA_VERSION,
    /** 报错横幅 · 缺前置模组。 */
    ADVICE_KIND_MISSING_DEPENDENCY,
    /** 报错横幅 · 客户端模组。 */
    ADVICE_KIND_CLIENT_MOD_ON_SERVER,
    /** 报错横幅 · 模组文件坏了。 */
    ADVICE_KIND_BROKEN_MOD_FILE,
    /** 报错横幅 · 加载器库不全。 */
    ADVICE_KIND_LOADER_LIBRARIES,
    /** 报错横幅 · 核心文件不全。 */
    ADVICE_KIND_MAIN_CLASS,
    /** 报错横幅 · 世界版本不兼容。 */
    ADVICE_KIND_WORLD_VERSION,
    /** 报错横幅 · 存档读不出来。 */
    ADVICE_KIND_WORLD_CORRUPT,
    /** 报错横幅 · 配置文件写坏了。 */
    ADVICE_KIND_PROPERTIES,
    /** 报错横幅 · 内存不够。 */
    ADVICE_KIND_OUT_OF_MEMORY,
    /** 报错横幅 · 写不进磁盘。 */
    ADVICE_KIND_DISK,

    // ---- 服务端报错横幅的十三条结论与下一步（docs/73 H3 第五十八批）----

    /** 报错横幅 · EULA 那一条「发生了什么」。 */
    ADVICE_RULE_EULA_DETAIL,
    /** 报错横幅 · EULA 那一条「下一步做什么」。 */
    ADVICE_RULE_EULA_ACTION,
    /** 报错横幅 · PORT_IN_USE 那一条「发生了什么」。 */
    ADVICE_RULE_PORT_IN_USE_DETAIL,
    /** 报错横幅 · PORT_IN_USE 那一条「下一步做什么」。 */
    ADVICE_RULE_PORT_IN_USE_ACTION,
    /** 报错横幅 · JAVA_VERSION 那一条「发生了什么」。 */
    ADVICE_RULE_JAVA_VERSION_DETAIL,
    /** 报错横幅 · JAVA_VERSION 那一条「下一步做什么」。 */
    ADVICE_RULE_JAVA_VERSION_ACTION,
    /** 报错横幅 · MISSING_DEPENDENCY 那一条「发生了什么」。 */
    ADVICE_RULE_MISSING_DEPENDENCY_DETAIL,
    /** 报错横幅 · MISSING_DEPENDENCY 那一条「下一步做什么」。 */
    ADVICE_RULE_MISSING_DEPENDENCY_ACTION,
    /** 报错横幅 · CLIENT_MOD_ON_SERVER 那一条「发生了什么」。 */
    ADVICE_RULE_CLIENT_MOD_ON_SERVER_DETAIL,
    /** 报错横幅 · CLIENT_MOD_ON_SERVER 那一条「下一步做什么」。 */
    ADVICE_RULE_CLIENT_MOD_ON_SERVER_ACTION,
    /** 报错横幅 · BROKEN_MOD_FILE 那一条「发生了什么」。 */
    ADVICE_RULE_BROKEN_MOD_FILE_DETAIL,
    /** 报错横幅 · BROKEN_MOD_FILE 那一条「下一步做什么」。 */
    ADVICE_RULE_BROKEN_MOD_FILE_ACTION,
    /** 报错横幅 · LOADER_LIBRARIES 那一条「发生了什么」。 */
    ADVICE_RULE_LOADER_LIBRARIES_DETAIL,
    /** 报错横幅 · LOADER_LIBRARIES 那一条「下一步做什么」。 */
    ADVICE_RULE_LOADER_LIBRARIES_ACTION,
    /** 报错横幅 · MAIN_CLASS 那一条「发生了什么」。 */
    ADVICE_RULE_MAIN_CLASS_DETAIL,
    /** 报错横幅 · MAIN_CLASS 那一条「下一步做什么」。 */
    ADVICE_RULE_MAIN_CLASS_ACTION,
    /** 报错横幅 · WORLD_VERSION 那一条「发生了什么」。 */
    ADVICE_RULE_WORLD_VERSION_DETAIL,
    /** 报错横幅 · WORLD_VERSION 那一条「下一步做什么」。 */
    ADVICE_RULE_WORLD_VERSION_ACTION,
    /** 报错横幅 · WORLD_CORRUPT 那一条「发生了什么」。 */
    ADVICE_RULE_WORLD_CORRUPT_DETAIL,
    /** 报错横幅 · WORLD_CORRUPT 那一条「下一步做什么」。 */
    ADVICE_RULE_WORLD_CORRUPT_ACTION,
    /** 报错横幅 · PROPERTIES 那一条「发生了什么」。 */
    ADVICE_RULE_PROPERTIES_DETAIL,
    /** 报错横幅 · PROPERTIES 那一条「下一步做什么」。 */
    ADVICE_RULE_PROPERTIES_ACTION,
    /** 报错横幅 · OUT_OF_MEMORY 那一条「发生了什么」。 */
    ADVICE_RULE_OUT_OF_MEMORY_DETAIL,
    /** 报错横幅 · OUT_OF_MEMORY 那一条「下一步做什么」。 */
    ADVICE_RULE_OUT_OF_MEMORY_ACTION,
    /** 报错横幅 · DISK 那一条「发生了什么」。 */
    ADVICE_RULE_DISK_DETAIL,
    /** 报错横幅 · DISK 那一条「下一步做什么」。 */
    ADVICE_RULE_DISK_ACTION,

    // ---- 空列表引导卡（docs/73 H3 第五十八批）----

    /** 空列表引导卡 · 或者只打版本号的一部分，比如 1.20 */
    GUIDE_STEP_TYPE_PARTIAL,
    /** 空列表引导卡 · 清空搜索 */
    GUIDE_ACTION_CLEAR_SEARCH,
    /** 空列表引导卡 · 或者直接在版本号里手填，照样能装 */
    GUIDE_STEP_TYPE_DIRECTLY,
    /** 空列表引导卡 · 清空过滤框 */
    GUIDE_ACTION_CLEAR_FILTER,
    /** 空列表引导卡 · 还没扫过这个目录 */
    GUIDE_TITLE_NOT_SCANNED,
    /** 空列表引导卡 · 启动器不知道这个目录里有哪些版本。扫一遍就知道— */
    GUIDE_DETAIL_NOT_SCANNED,
    /** 空列表引导卡 · 确认上面填的是 .minecraft（或它的上一 */
    GUIDE_STEP_CONFIRM_MINECRAFT,
    /** 空列表引导卡 · 点「扫描」，下面就会列出所有能识别的版本 */
    GUIDE_STEP_CLICK_SCAN,
    /** 空列表引导卡 · 扫描这个目录 */
    GUIDE_ACTION_SCAN,
    /** 空列表引导卡 · 这个目录不像游戏目录 */
    GUIDE_TITLE_NOT_GAME_DIR,
    /** 空列表引导卡 · 扫到了一些东西，但 versions/ 下没有能 */
    GUIDE_DETAIL_NOT_GAME_DIR,
    /** 空列表引导卡 · 点「换一个目录…」重新挑，一般选到 .minec */
    GUIDE_STEP_PICK_AGAIN,
    /** 空列表引导卡 · 已经在别的启动器里装过？点「从别的启动器导入…」 */
    GUIDE_STEP_IMPORT_FROM_OTHER,
    /** 空列表引导卡 · 换一个目录… */
    GUIDE_ACTION_PICK_DIR,
    /** 空列表引导卡 · 这个目录里还没有版本 */
    GUIDE_TITLE_NO_VERSIONS,
    /** 空列表引导卡 · versions/ 下每个版本都要有同名 .js */
    GUIDE_DETAIL_NO_VERSIONS,
    /** 空列表引导卡 · 点「新建实例」，挑一个版本下下来，Java 缺了 */
    GUIDE_STEP_CREATE_INSTANCE,
    /** 空列表引导卡 · 文件其实在盘上？多半是版本 json 丢了，重新 */
    GUIDE_STEP_REINSTALL,
    /** 空列表引导卡 · 新建实例 */
    GUIDE_ACTION_CREATE,
    /** 空列表引导卡 · 正在拉版本清单 */
    GUIDE_TITLE_LOADING,
    /** 空列表引导卡 · 第一次打开要下几 MB 的清单，通常一两秒。清单 */
    GUIDE_DETAIL_LOADING_FIRST,
    /** 空列表引导卡 · 清单到手后这里会换成版本列表。 */
    GUIDE_DETAIL_LOADING,
    /** 空列表引导卡 · 版本清单没拉下来 */
    GUIDE_TITLE_LOAD_FAILED,
    /** 空列表引导卡 · 官方源不通时会自动退到 BMCLAPI 兜底，两 */
    GUIDE_DETAIL_LOAD_FAILED,
    /** 空列表引导卡 · 点「重新拉」再试一次 */
    GUIDE_STEP_RETRY,
    /** 空列表引导卡 · 手填版本号也能装（比如 1.20.1），会走 B */
    GUIDE_STEP_TYPE_VERSION,
    /** 空列表引导卡 · 重新拉版本清单 */
    GUIDE_ACTION_RETRY,
    /** 空列表引导卡 · 这一档没有版本 */
    GUIDE_TITLE_NO_ENTRIES,
    /** 空列表引导卡 · 现在只列正式版。快照和远古版要勾上才会出现在这里 */
    GUIDE_DETAIL_NO_ENTRIES,
    /** 空列表引导卡 · 换一个档位看看 */
    GUIDE_STEP_SWITCH_CHANNEL,
    /** 空列表引导卡 · 或者直接在版本号里手填 */
    GUIDE_STEP_TYPE_VERSION_SHORT,
    INSTANCE_GO_DOWNLOAD,
    INSTANCE_IMPORT_DIRECTORY,
    INSTANCE_RESTORE_IMPORT,
    IMPORT_FROM_SOURCE_SELECTED,
    IMPORT_DIRECTORY_TITLE,
    IMPORT_DIRECTORY_SCANNING,
    IMPORT_DIRECTORY_NONE,
    IMPORT_DIRECTORY_FOUND_NOTE,
    LAUNCH_OFFLINE_UUID_LABEL,
    LAUNCH_OFFLINE_UUID_HINT,
    LAUNCH_OFFLINE_UUID_INVALID,
    LAUNCH_EXTERNAL_INLINE_HINT,
    LAUNCH_OFFLINE_UUID_CUSTOM,
    LAUNCH_OFFLINE_UUID_VALUE,
    LAUNCH_OFFLINE_UUID_COPY,
    LAUNCH_OFFLINE_UUID_COPIED,
    GUIDE_TITLE_LAUNCHER_FOLDER,
    GUIDE_DETAIL_LAUNCHER_FOLDER,
    GUIDE_ACTION_DOWNLOAD,
    INSTANCE_CARD_DIRECT_LAUNCH,
    INSTANCE_CARD_SAVE_LOCAL,
    /** 说明弹层的标题（点 ⓘ 打开全文）。 */
    HINT_TITLE,
    /** 读屏念的 ⓘ 入口名；界面上只画图标。 */
    HINT_SHOW_FULL,

    // ---- 实例批量操作（docs/73 B13）----
    /** 实例页 · 进入批量多选态 */
    INSTANCE_BATCH_SELECT,
    /** 实例页 · 退出批量多选态 */
    INSTANCE_BATCH_EXIT,
    /** 实例批量 · 全选眼前这批 */
    INSTANCE_BATCH_SELECT_ALL,
    /** 实例批量 · 全不选 */
    INSTANCE_BATCH_SELECT_NONE,
    /** 实例批量 · 批量检查更新 */
    INSTANCE_BATCH_CHECK_UPDATES,
    /** 实例批量 · 批量更新模组 */
    INSTANCE_BATCH_UPDATE_MODS,
    /** 实例批量 · 批量改内存与 Java */
    INSTANCE_BATCH_EDIT,
    /** 实例批量 · 批量导出备份 */
    INSTANCE_BATCH_EXPORT,
    /** 实例批量 · 批量改设置对话框标题 */
    INSTANCE_BATCH_EDIT_TITLE,
    /** 实例批量 · 批量改设置对话框说明 */
    INSTANCE_BATCH_EDIT_NOTE,
    /** 实例批量 · 选导出目录的对话框标题 */
    INSTANCE_BATCH_EXPORT_TITLE,
    /** 实例批量 · 一个都没勾就点了动作 */
    INSTANCE_BATCH_NO_PICKED,
    /** 实例批量 · 汇总句里失败明细的前缀 */
    INSTANCE_BATCH_FAILED_LABEL,
    /** 实例批量 · 查到了新版本却没有能安装的文件 */
    INSTANCE_BATCH_UPDATE_NO_TARGET,
}
