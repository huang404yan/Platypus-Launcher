package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.settings.UiScale

/**
 * 设置页「界面缩放」那一行右边的副标题。
 *
 * 单独拎出来是因为它有三个容易写错的地方：100% 不能说成「比系统大 0%」；
 * 手改坏的百分比要先归一化再比，否则 400% 会被说成「比系统大 300%」；
 * 缩小时要写「小」而不是负数 —— 负数读起来像出了问题。
 */
internal fun uiScaleSummary(percent: Int): String {
    val delta = UiScale.normalize(percent) - UiScale.DEFAULT_PERCENT
    return when {
        delta == 0 -> "与系统一致"
        delta > 0 -> "比系统大 " + delta + "%"
        else -> "比系统小 " + (-delta) + "%"
    }
}

/**
 * 滑条下面那句解释。
 *
 * 默认档要说清「现在就是系统本来的大小」，非默认档要说清「改回去随时可以」，
 * 不然拖到 80% 的人会以为再也回不去。
 */
internal fun uiScaleNote(percent: Int): String {
    val delta = UiScale.normalize(percent) - UiScale.DEFAULT_PERCENT
    return when {
        delta == 0 -> "现在就是系统本来的大小。这一格只影响启动器自己，不动系统的显示缩放。"
        delta > 0 -> "比系统本来的大小放大了 " + delta + "%，点「恢复 100%」就回默认。"
        else -> "比系统本来的大小缩小了 " + (-delta) + "%，点「恢复 100%」就回默认。"
    }
}
