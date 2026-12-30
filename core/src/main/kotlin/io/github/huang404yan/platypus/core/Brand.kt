package io.github.huang404yan.platypus.core

/**
 * 品牌与法务文案的唯一真源。
 *
 * 界面上所有出现名字、口号、免责声明的地方都从这里取，避免各处写死之后漂移。
 * 免责声明的措辞是模板固定的，品牌决策在写这一版之前就定死了，别随手改措辞。
 */
object Brand {
    const val NAME_ZH: String = "鸭嘴兽启动器"
    const val NAME_EN: String = "Platypus Launcher"

    const val PREVIEW_NAME_ZH: String = "鸭嘴兽·孵化版"
    const val PREVIEW_NAME_EN: String = "Platypus Preview"

    const val SLOGAN: String = "把好东西，缝在一起。"
    const val PREVIEW_SLOGAN: String = "自然界早就缝合好了。"

    const val HOMEPAGE: String = "https://github.com/huang404yan/Platypus-Launcher"

    /** 发布页。编译好的包只在这里，仓库里只有源码 —— 界面上的「下载」一律指向这里。 */
    val RELEASES: String get() = HOMEPAGE + "/releases"

    /**
     * 本项目自己的打赏入口。**空串是合法状态**：没开户就不渲染按钮，只在页面上写一句
     * 「暂未开设」，而不是画一个点不动的空按钮骗点击。
     *
     * 为什么位置固定在这里而不是写死在界面里：这是唯一真源，填进去的那一刻全端同时生效，
     * 不用去两端界面各改一次。**参考开发者的入口不在这里**，它们在 Credits 的 donateUrl 上。
     */
    const val SELF_DONATE_URL: String = ""

    /** 没开户时显示的那句话。有账户了这条就不会被渲染到。 */
    const val SELF_DONATE_NONE: String = "本项目暂未开设打赏入口"

    /** 当前构建版本，由 Gradle 在编译期写入 BuildInfo。 */
    val version: String get() = BuildInfo.VERSION

    /** 内核版本号规则：0.x-preview.N 走孵化线，1.0.0 起才是正式版。 */
    val isPreview: Boolean get() = version.contains("-preview")

    const val DISCLAIMER_ZH: String =
        "鸭嘴兽启动器（Platypus Launcher）是一个由第三方开发者制作的非官方 Minecraft 启动器。" +
            "本项目与 Mojang Studios 及 Microsoft 无任何关联，未获得其授权、认可或赞助。" +
            "Minecraft 是 Mojang Studios 的注册商标。请支持购买正版游戏。"

    const val DISCLAIMER_EN: String =
        "Platypus Launcher is an unofficial third-party Minecraft launcher. " +
            "This project is not affiliated with, endorsed by, or sponsored by Mojang Studios or Microsoft. " +
            "Minecraft is a registered trademark of Mojang Studios. " +
            "Please support the official game by purchasing it."

    /** 一句话短版，放主界面底部那种很窄的位置。 */
    const val DISCLAIMER_SHORT: String =
        "非官方 Minecraft 启动器，与 Mojang Studios 及 Microsoft 无关联。"

    /** 短版英文，英文界面侧栏页脚用（与 [DISCLAIMER_SHORT] 对应）。 */
    const val DISCLAIMER_SHORT_EN: String =
        "Unofficial Minecraft launcher, not affiliated with Mojang Studios or Microsoft."
}
