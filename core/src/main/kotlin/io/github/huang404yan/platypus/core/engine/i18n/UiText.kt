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
 * 第一批（2026-12-01）只收导航层的字（一级五项、二级十七项、分组标题、两档模式名、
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

    /** 设置页二级：启动。 */
    SUB_SETTINGS_LAUNCH,
    /** 设置页二级：账号。 */
    SUB_SETTINGS_ACCOUNT,
    /** 设置页二级：下载。 */
    SUB_SETTINGS_DOWNLOAD,
    /** 设置页二级：存档。 */
    SUB_SETTINGS_SAVES,
    /** 设置页二级：界面。 */
    SUB_SETTINGS_UI,
    /** 设置页二级：其他。 */
    SUB_SETTINGS_OTHER,

    /** 更多页二级：帮助。 */
    SUB_HELP,
    /** 更多页二级：新闻。 */
    SUB_NEWS,
    /** 更多页二级：关于与鸣谢。 */
    SUB_ABOUT,
    /** 更多页二级：诊断。 */
    SUB_DIAG,
    /** 更多页二级：百宝箱。 */
    SUB_TOOLBOX,

    /** 简洁模式下左列那一行灰字小标题（把不常用的二级项收在它下面）。 */
    GROUP_MORE,

    /** 界面模式：完整。 */
    MODE_FULL,
    /** 界面模式：简洁。 */
    MODE_SIMPLE,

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
    /** 设置页：页头下面那句「改动存成一份 JSON」。 */
    SETTINGS_INTRO,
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
    /** 设置页：界面模式写盘失败的前缀。 */
    SETTINGS_FAIL_UI_MODE,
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
    /** 设置页：点了「填回默认值」之后的提示。 */
    SETTINGS_RESET_FILLED,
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
    /** 设置 · 存档：还没做的那张卡的标题。 */
    SETTINGS_SAVES_TODO_TITLE,
    /** 设置 · 存档：还没做的那张卡的说明。 */
    SETTINGS_SAVES_TODO_HINT,
    /** 设置 · 存档：三条里的「定时」。 */
    SETTINGS_SAVES_TODO_TIMER,
    /** 设置 · 存档：三条里的定时说明。 */
    SETTINGS_SAVES_TODO_TIMER_NOTE,
    /** 设置 · 存档：三条里的「云备份」。 */
    SETTINGS_SAVES_TODO_CLOUD,
    /** 设置 · 存档：三条里的云备份说明。 */
    SETTINGS_SAVES_TODO_CLOUD_NOTE,
    /** 设置 · 存档：三条里的「整目录」。 */
    SETTINGS_SAVES_TODO_WHOLE,
    /** 设置 · 存档：三条里的整目录说明。 */
    SETTINGS_SAVES_TODO_WHOLE_NOTE,
    /** 设置 · 界面：配色那张卡的标题。 */
    SETTINGS_UI_THEME_TITLE,
    /** 设置 · 界面：配色那张卡的说明。 */
    SETTINGS_UI_THEME_HINT,
    /** 设置 · 界面：标题栏跟着换深浅的说明。 */
    SETTINGS_UI_THEME_TITLEBAR,
    /** 设置 · 界面：界面模式那张卡的标题。 */
    SETTINGS_UI_MODE_TITLE,
    /** 设置 · 界面：界面模式那张卡的说明。 */
    SETTINGS_UI_MODE_HINT,

    /** 完整模式下每个二级项都平铺出来。 */
    SETTINGS_UI_MODE_FULL_NOTE,

    /** 简洁模式收起不常用的二级项。 */
    SETTINGS_UI_MODE_SIMPLE_NOTE,
    /** 设置 · 界面：界面缩放那张卡的标题。 */
    SETTINGS_UI_SCALE_TITLE,
    /** 设置 · 界面：界面缩放那张卡的说明。 */
    SETTINGS_UI_SCALE_HINT,
    /** 设置 · 界面：缩放回到 100% 的按钮。 */
    SETTINGS_UI_SCALE_RESET,
    /** 设置 · 界面：缩放只改大小不改布局的那半句。 */
    SETTINGS_UI_SCALE_SCOPE,
    /** 设置 · 界面：动效那张卡的标题。 */
    SETTINGS_UI_MOTION_TITLE,
    /** 设置 · 界面：动效那张卡的说明。 */
    SETTINGS_UI_MOTION_HINT,
    /** 设置 · 界面：简洁模式下的动效说明。 */
    SETTINGS_UI_MOTION_SIMPLE,
    /** 设置 · 界面：完整模式下的动效说明。 */
    SETTINGS_UI_MOTION_FULL,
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
    /** 设置 · 界面：快捷键那张卡的标题。 */
    SETTINGS_UI_KEYS_TITLE,
    /** 设置 · 界面：快捷键那张卡的说明。 */
    SETTINGS_UI_KEYS_HINT,
    /** 设置 · 界面：还没做的那张卡的标题。 */
    SETTINGS_UI_TODO_TITLE,

    /** 「没做的不摆控件」那句说明：这一页与存档页各有一张。 */
    SETTINGS_UI_TODO_HINT,
    /** 设置 · 界面：三条里的「字号」。 */
    SETTINGS_UI_TODO_FONT,
    /** 设置 · 界面：三条里的字号说明。 */
    SETTINGS_UI_TODO_FONT_NOTE,
    /** 设置 · 界面：三条里的「导航」。 */
    SETTINGS_UI_TODO_NAV,
    /** 设置 · 界面：三条里的导航说明。 */
    SETTINGS_UI_TODO_NAV_NOTE,
    /** 设置 · 界面：三条里的「翻译范围」。 */
    SETTINGS_UI_TODO_I18N,
    /** 设置 · 界面：三条里的翻译范围说明（本批改写）。 */
    SETTINGS_UI_TODO_I18N_NOTE,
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
    /** 设置 · 其他：恢复默认值那张卡的标题。 */
    SETTINGS_OTHER_RESET_TITLE,
    /** 设置 · 其他：恢复默认值那张卡的说明。 */
    SETTINGS_OTHER_RESET_HINT,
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
}
