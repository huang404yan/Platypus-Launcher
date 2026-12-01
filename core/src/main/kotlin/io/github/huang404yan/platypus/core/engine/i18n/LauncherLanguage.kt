package io.github.huang404yan.platypus.core.engine.i18n

import java.util.Locale

/**
 * 启动器自己说的是哪国话。
 *
 * 与 [io.github.huang404yan.platypus.core.engine.launch.GameLanguage] 是两件事，别混：
 * 那一族 id（`zh_cn` / `en_us` / `ja_jp` …）是写给游戏看的，落进实例的 options.txt，
 * 决定游戏里说什么话；这里这一个是给启动器界面用的，只决定窗口里的字。
 * 两件事的值域也早就分了家 —— 游戏那份有十种，界面这份本批只有两种。
 *
 * 只做两种（简中 / 英文）不是偷懒：i18n 的地基（键表、查表、切换、退路）铺完以后，
 * 加第三种语言只是多写一份 [UiStrings] 实现、这里多一个枚举项，
 * 而每加一个语言都要把所有文案过一遍 —— 没有那个人手之前，多列几种语言等于
 * 摆一排点下去还是中文的按钮。
 *
 * [label] 用这种语言自己的写法：语言选择器里永远显示 "English" 而不是「英语」，
 * 否则一个只能读英文的人在全中文的列表里找不到自己那一项。
 */
enum class LauncherLanguage(val id: String, val label: String) {
    ZH_CN("zh_cn", "简体中文"),
    EN_US("en_us", "English"),

    ; // 后面还有 companion object，枚举项末尾这个分号不能省

    companion object {
        /**
         * 系统语言认不出来时退哪一种。
         *
         * 退英文而不是中文：认不出来的多半是这台机器说的不是中文（中文（含港澳台）
         * 会被 [systemDefault] 的 `zh` 前缀认出来），而英文对谁都是第二语言。
         * 反过来说，一个中文系统几乎不可能落到这条分支上。
         */
        val FALLBACK: LauncherLanguage = EN_US

        /** 设置页语言选择器里列出来的顺序：简体中文在前（当前用户群的主体）。 */
        val CHOICES: List<LauncherLanguage> = entries

        /**
         * 把设置里存的那个字符串读成语言；**空串与认不出的值都返回 null**。
         *
         * 返回 null 而不是直接退某一种语言，是因为「没选过」与「选了英文」在界面上
         * 是两种状态：设置页要把「跟随系统」那一格点亮，而不是替用户点一个具体语言。
         * 真要用到具体语言时走 [resolve]。
         */
        fun of(raw: String): LauncherLanguage? =
            entries.firstOrNull { it.id == raw.trim().lowercase(Locale.ROOT) }

        /**
         * 这台机器说的是哪种我们支持的语言。
         *
         * 只看主语言标签，不看地区：`zh-CN` / `zh-TW` / `zh-HK` 一律算简体中文。
         * 为什么不按地区再分一份繁体 —— 见这个枚举的说明，本批只做两种；
         * 而把港澳台用户推到英文比给他们简体字更不友好。
         */
        fun systemDefault(locale: Locale = Locale.getDefault()): LauncherLanguage {
            val language = locale.language.lowercase(Locale.ROOT)
            return if (language == "zh") ZH_CN else FALLBACK
        }

        /**
         * 设置值 + 系统语言 → 现在到底用哪种。
         *
         * 非空且认得出来就用它；空串（没选过、或用户把这一格删了）与认不出的值都跟随系统。
         * 认不出的值不当成错误：那多半是以后版本写进去的，退「跟随系统」至少能让界面还能看。
         */
        fun resolve(setting: String, locale: Locale = Locale.getDefault()): LauncherLanguage =
            of(setting) ?: systemDefault(locale)
    }
}
