package io.github.huang404yan.platypus.launcher.preview

import android.content.Context
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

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

/**
 * 用系统浏览器打开一个网址。
 *
 * [strings] 一路传到 [AndroidSystemShell]：失败时那句原因要在那里按语种拼出来。
 * 这里的默认值只服务预览与单测 —— 真调用点都在 Composable 里，拿得到 LocalUiStrings。
 */
internal fun openUrl(
    context: Context,
    url: String,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Unit> = AndroidSystemShell(context, strings).openUrl(url)

/** 把文字放进剪贴板。[strings] 的说明同 [openUrl]。 */
internal fun copyText(
    context: Context,
    text: String,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Unit> = AndroidSystemShell(context, strings).copyText(text)

/**
 * 失败时给一句能直接显示的话，成功返回 null。
 *
 * 给「原来只在失败时才提示」的调用点用 —— 成功时不该多弹一句「已打开」。
 */
internal fun shellFailure(done: Outcome<Unit>, strings: UiStrings = UiStringsZhCn): String? = when (done) {
    is Outcome.Ok -> null
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> strings[UiText.SHELL_CANCELLED]
}

/**
 * 把一次系统动作的结果变成一句可以直接显示的提示。
 *
 * 成功时用调用点给的 [ok]（各处的「已打开 XXX」「已复制 XXX」本来就该不同），
 * 失败时用契约层给的原因 —— 那是唯一知道「为什么没做成」的地方，
 * 界面再拼一遍只会又长出一套话术。
 */
internal fun shellNotice(
    done: Outcome<Unit>,
    ok: String,
    strings: UiStrings = UiStringsZhCn,
): String = when (done) {
    is Outcome.Ok -> ok
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> strings[UiText.SHELL_CANCELLED]
}

/**
 * 「一句原因 + 一句下一步」，与桌面 ui/InstallRunners.kt 的 describeFailure 逐字一致。
 *
 * [strings] 这里用不上，但留着同一个参数位：三个包装都收它，调用点才不用记「哪个收哪个不收」。
 */
internal fun describeFailure(
    message: String,
    hint: String?,
    @Suppress("UNUSED_PARAMETER") strings: UiStrings = UiStringsZhCn,
): String = if (hint.isNullOrBlank()) message else message + " " + hint
