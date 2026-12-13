package io.github.huang404yan.platypus.core.engine.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 「移除」那一类按钮的两段式确认。
 *
 * 起因（docs/73 的 L5）：删实例、删存档这些**真删磁盘**的按钮两端早就有确认框，漏掉的是
 * 只把一条记录从列表里去掉的那些 —— 移除登记、从列表里去掉、移除账户。真点了的后果不算严重
 * （文件都还在、账户重新登录一次就回来），但**点错了当场看不出来**：列表里那一行没了，
 * 用户往往以为文件也删了，去目录里翻半天。
 *
 * 口径（用户 2026-11-29 定）：这类按钮不弹框，改成**点一下变文字、再点才执行**——
 * 「移除登记」→「确认移除？」→ 点了才移除。弹框太重：这些操作可逆，值得拦一下但不值得打断。
 *
 * 为什么放在 core 而不是各端各写一份：桌面的 InstancePage / ServerPage / LinkPage / AccountTab
 * 和安卓的 AccountPage / ServerPage 是同一套规矩，六处各写一遍必然有一处写歪（漏清状态、
 * 判反了）；而且端上没有 Compose UI 测试框架，状态机抽在这里才能被 core/src/test 直接测。
 *
 * 这个文件只有判断，没有状态：**「哪一个按钮正在等第二次点击」由界面自己的
 * remember 存**。原因是同一个列表里有十几行，状态跟着行渲染，交给 Core 管一份单例反而要
 * 处理「行滚走了 / 列表换了」的生命周期。Core 只回答两个问题：这一下该不该执行、按钮该写什么字。
 */
object ConfirmArm {

    /**
     * 「确认移除？」这几个字挂多久。
     *
     * 为什么不无限挂着：两段式没有取消按钮，挂着不动就没有退路了 —— 用户点了一下
     * 又改主意，只能真移除或者刷新页面。到点自己变回「移除登记」，等于免费给了一次取消。
     *
     * 为什么是 8 秒：够读完这四个字再想一秒，又不至于久到用户走开回来还挂着。
     * 这个数是界面用的，[resolve] 那三个判断不看时间 —— 超时收起由界面的
     * LaunchedEffect 到点把 [nextArmedKey] 的结果清掉，判断逻辑本身不依赖时钟。
     */
    const val WINDOW_MILLIS: Long = 8_000

    /**
     * 这一下要不要真执行。
     *
     * [armedKey] 是界面记住的「上一次点的那一行」，[targetKey] 是这一下点的行。
     * 两者相同 = 同一行点了第二下 = 执行；否则只是第一下（包括从 A 行换到 B 行，
     * 那样 B 行从「移除」变「确认移除？」，A 行自己变回「移除」）。
     */
    fun resolve(armedKey: String?, targetKey: String?): Boolean {
        if (targetKey.isNullOrBlank()) return false
        return armedKey == targetKey
    }

    /** 按钮上该写什么字：等第二次点击的那一行写「确认移除？」，其余照旧。 */
    fun label(
        armedKey: String?,
        targetKey: String?,
        plain: String,
        strings: UiStrings = UiStringsZhCn,
    ): String = if (resolve(armedKey, targetKey)) strings.confirmArmArmed else plain

    /**
     * 点完之后界面上该记住哪一行。
     *
     * 执行完（[resolve] 为 true）就清空：这一次的确认已经用掉了，下次点还得从头来。
     * 否则把这一行记下来，等着第二下。界面到点（[WINDOW_MILLIS]）没等到第二下，
     * 也要把它清回 null。
     */
    fun nextArmedKey(armedKey: String?, targetKey: String?): String? {
        if (targetKey.isNullOrBlank()) return null
        return if (resolve(armedKey, targetKey)) null else targetKey
    }
}
