package io.github.huang404yan.platypus.ui

import androidx.compose.runtime.compositionLocalOf
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 当前界面用哪一份文案。
 *
 * 形状照 [LocalReduceMotion]：整棵树在 App.kt 最外层灌一次，页面里只读，
 * 不各自去读设置文件。切语言时换掉这个值，整棵树按新语言重组一遍 ——
 * 不需要重启，也不需要「点保存」。
 *
 * 默认值给 [UiStringsZhCn] 而不是英文：CompositionLocal 的默认值只在
 * 「没人在上面 provides」时用得上（预览、单独测某个 Composable），
 * 而单独画一个组件时，写它的人看的是仓库里的中文原文。
 */
internal val LocalUiStrings = compositionLocalOf<UiStrings> { UiStringsZhCn }

/**
 * 页面名 / 二级项名 / 分组标题 / 模式名 —— 四种「表里存的是键」的东西怎么变成字。
 *
 * 收在这里而不是每个渲染点各写一次 `strings[item.textKey]`：以后要给某一类名字加
 * 「窄窗口用短写法」之类的规则，只改这几行，不必回到 App.kt 里那五处调用点。
 */
internal fun UiStrings.pageName(page: Page): String = this[page.textKey]

internal fun UiStrings.subName(sub: SubTab): String = this[sub.textKey]

/** 分组标题；不带标题的组返回 null（左列据此决定画不画那一行灰字）。 */
internal fun UiStrings.groupName(group: SubTabGroup): String? = group.textKey?.let { this[it] }

internal fun UiStrings.modeName(mode: UiMode): String = this[mode.textKey]

/**
 * 设置里存的那个字符串 → 现在用哪种语言。
 *
 * 放在 ui 层而不是 core：它读的是 `java.util.Locale` 的当前默认值，
 * 而 core 里 [LauncherLanguage.resolve] 已经把这份判断完整地做成可测的纯函数，
 * 这里只是替调用方补上「本机的系统语言是什么」这一个参数。
 */
internal fun launcherLanguageOf(setting: String): LauncherLanguage =
    LauncherLanguage.resolve(setting)
