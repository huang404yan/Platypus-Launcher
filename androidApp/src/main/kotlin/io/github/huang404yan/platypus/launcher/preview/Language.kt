package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.runtime.compositionLocalOf
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 当前界面用哪一份文案（桌面端 ui/.../Language.kt 的同形副本）。
 *
 * 为什么两端各留一份：桌面那份是 :ui 模块里的 internal，安卓端只依赖 :core，
 * 拿不到 —— 与 [PlatypusTheme]、[LocalReduceMotion] 是同一个理由。
 *
 * 整棵树在 AppRoot 最外层灌一次，页面里只读，不各自去读设置文件。切语言时换掉这个值，
 * 整棵树按新语言重组一遍 —— 不需要重启，也不需要「点保存」。
 *
 * 默认值给中文而不是英文：CompositionLocal 的默认值只在「没人在上面 provides」时用得上
 * （预览、单独测某个 Composable），而单独画一个组件时，写它的人看的是仓库里的中文原文。
 */
internal val LocalUiStrings = compositionLocalOf<UiStrings> { UiStringsZhCn }

/**
 * 设置里存的那个字符串 → 现在用哪种语言。
 *
 * 与桌面同一份口径：空串与认不出的值都跟随系统，判断本身在 core 的
 * [LauncherLanguage.resolve] 里，这里只是补上「本机系统语言是什么」这一个参数。
 */
internal fun launcherLanguageOf(setting: String): LauncherLanguage =
    LauncherLanguage.resolve(setting)

/**
 * 启动时读一次界面语言。读不到、读坏了、字段认不出来，一律跟随系统。
 */
internal suspend fun readLauncherLanguage(): LauncherLanguage {
    val stored = readSettingsFile() ?: return LauncherLanguage.systemDefault()
    return launcherLanguageOf(stored.launcherLanguage)
}
