package io.github.huang404yan.platypus.core.engine.settings

/**
 * 界面缩放：把整个启动器放大或缩小，单位是百分比（2026-12-02 加）。
 *
 * 为什么需要它：这个启动器在 1080p 笔记本上默认字号偏小，而在 4K 屏上如果系统缩放
 * 没开够，一行字只有几毫米高。系统级 DPI 缩放解决不了「只有这一个程序想放大」的情况，
 * 而改字号又会让布局在别处挤坏 —— 整棵树一起缩，比例才是对的。
 *
 * 与 [LauncherSettings.uiMode] 是两件事：那一格决定「露多少」，这一格只改「多大」。
 * 缩到 80% 不会让任何东西消失，放大到 150% 也不会多出任何入口。
 *
 * 存的是百分比而不是浮点倍数：手改配置文件时 125 比 1.25 更不容易写错，
 * 而且 int 不会出现 0.30000000000000004 那种尾巴。
 */
object UiScale {

    /** 最小 80%：再小的话中文小字在 1080p 上就糊成一团了。 */
    const val MIN_PERCENT: Int = 80

    /** 最大 150%：再大的话 1280x820 的窗口一屏放不下一个设置卡，用户得一路滚。 */
    const val MAX_PERCENT: Int = 150

    /** 滑条一格 10%：步进太细没有意义，一档差 5% 肉眼几乎看不出来。 */
    const val STEP: Int = 10

    /** 没设过时用 100%：与系统 DPI 完全一致，等于没开这个功能。 */
    const val DEFAULT_PERCENT: Int = 100

    /**
     * 把设置里那个数收敛到合法范围。
     *
     * 0 与负数当作 [DEFAULT_PERCENT]：手改文件写坏、或旧配置文件里根本没有这一格时，
     * 都要落到「不缩放」上，而不是变成一个 0% 的空白窗口 —— 那种情况下用户连设置页
     * 都看不见，也就没法改回来。
     */
    fun normalize(raw: Int): Int =
        if (raw <= 0) DEFAULT_PERCENT else raw.coerceIn(MIN_PERCENT, MAX_PERCENT)

    /** 百分比换算成 Compose 的 density 倍数：125 → 1.25f。 */
    fun scaleOf(percent: Int): Float = normalize(percent) / 100f

    /** 滑条上那行字：「125%」。 */
    fun label(percent: Int): String = normalize(percent).toString() + "%"

    /** 这一档是不是默认值（界面据此决定要不要显示「恢复默认」）。 */
    fun isDefault(percent: Int): Boolean = normalize(percent) == DEFAULT_PERCENT

    /** 滑条可选的档位：80、90、…、150。 */
    val STOPS: List<Int> = (MIN_PERCENT..MAX_PERCENT step STEP).toList()

    /**
     * 把任意百分比吸到最近的一档上。
     *
     * 滑条只认 [STOPS] 里那几档，手改文件写进来的 137 要先吸到 140 再画滑条，
     * 否则滑条会停在一个没有刻度的地方、拖一下就跳。
     */
    fun nearestStop(percent: Int): Int {
        val safe = normalize(percent)
        return STOPS.minByOrNull { kotlin.math.abs(it - safe) } ?: DEFAULT_PERCENT
    }
}
