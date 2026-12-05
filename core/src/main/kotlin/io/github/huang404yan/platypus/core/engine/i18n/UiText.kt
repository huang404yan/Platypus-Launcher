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
}
