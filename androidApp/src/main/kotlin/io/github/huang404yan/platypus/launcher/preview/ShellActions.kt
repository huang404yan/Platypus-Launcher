package io.github.huang404yan.platypus.launcher.preview

import android.content.Context
import io.github.huang404yan.platypus.core.contract.Outcome

// 「打开文件夹 / 打开网址 / 复制文字」在安卓界面上的入口。
//
// 与桌面端 ui/ShellActions.kt 是同名的四个包装，但拿的是 Context 而不是后端：
// 安卓页面本来就有 LocalContext.current，再插一层 CompositionLocal 只是把同一个对象换个
// 名字往下传，没有换来任何东西。
//
// 为什么还要这四个包装而不是各处直接 AndroidSystemShell(context).openUrl(..)：
// 每个调用点都得先 new 一个实现，就等于又多一处「知道实现是谁」的地方；
// 收在这里，将来换成可注入的假实现只改这一个文件。

// 「打开目录 / 打开文件」这两个包装这里刻意没有：安卓上做不到（见 AndroidSystemShell 的类注释），
// 界面上也没有这样的按钮 —— 以前需要「到那个文件夹去」的地方，早就换成了「复制路径」。
// 将来真要用再加，而不是先摆一个没人调的函数在那里假装支持。

/** 用系统浏览器打开一个网址。 */
internal fun openUrl(context: Context, url: String): Outcome<Unit> =
    AndroidSystemShell(context).openUrl(url)

/** 把文字放进剪贴板。 */
internal fun copyText(context: Context, text: String): Outcome<Unit> =
    AndroidSystemShell(context).copyText(text)

/**
 * 失败时给一句能直接显示的话，成功返回 null。
 *
 * 给「原来只在失败时才提示」的调用点用 —— 成功时不该多弹一句「已打开」。
 */
internal fun shellFailure(done: Outcome<Unit>): String? = when (done) {
    is Outcome.Ok -> null
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> "已取消。"
}

/**
 * 把一次系统动作的结果变成一句可以直接显示的提示。
 *
 * 成功时用调用点给的 [ok]（各处的「已打开 XXX」「已复制 XXX」本来就该不同），
 * 失败时用契约层给的原因 —— 那是唯一知道「为什么没做成」的地方，
 * 界面再拼一遍只会又长出一套话术。
 */
internal fun shellNotice(done: Outcome<Unit>, ok: String): String = when (done) {
    is Outcome.Ok -> ok
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> "已取消。"
}

/** 「一句原因 + 一句下一步」，与桌面 ui/InstallRunners.kt 的 describeFailure 逐字一致。 */
internal fun describeFailure(message: String, hint: String?): String =
    if (hint.isNullOrBlank()) message else message + " " + hint
