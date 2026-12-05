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
 * 本批只收导航层的字（一级五项、二级十七项、分组标题、两档模式名、快捷键说明、
 * 帮助页的「去这里」、设置页那张语言卡）。其余页面仍是硬编码中文，
 * 逐页往后迁 —— 每一批都要让「英文模式」比上一批少一点中文，而不是等一次翻完。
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
}
