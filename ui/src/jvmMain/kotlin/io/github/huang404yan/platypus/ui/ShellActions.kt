package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.system.STAGE_COPY_TEXT
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_DIRECTORY
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_FILE
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_URL
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

// 「打开文件夹 / 打开网址 / 复制文字」在界面上的三入口。
//
// 这三件事以前是十二份手写：八处 java.awt.Desktop（各自判一遍 isDesktopSupported、
// 各有各的失败话术）、四份剪贴板。收进 SystemShell 之后，界面只剩「拿后端那一份、
// 按结果说一句话」，判断与话术都在实现里。
//
// 为什么还要这三个包装函数而不是各处直接 backend?.systemShell?.openDirectory(..)：
// 后端可能没装配（预览、假实现），那时得返回一个「说得清为什么没做成」的失败，
// 而不是让每个调用点各写一次 `?: return false`。

/**
 * 后端没装配时的那句原因。
 *
 * 只在预览与测试里会走到：生产装配（DesktopServices）一定会给一份。
 */
private fun noShell(stage: String, what: String, strings: UiStrings): Outcome<Unit> =
    Outcome.Failed(
        FailureReason(
            stage = stage,
            message = strings.shellUnavailable(what),
            hint = strings[UiText.SHELL_UNAVAILABLE_HINT],
        ),
    )

/** 打开一个目录。拿不到后端时返回失败，不抛。 */
internal fun openFolder(
    shell: SystemShell?,
    dir: FsPath,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Unit> =
    shell?.openDirectory(dir) ?: noShell(STAGE_OPEN_DIRECTORY, strings[UiText.SHELL_ACTION_OPEN_DIR], strings)

/**
 * 把一个文件交给系统关联程序打开。
 *
 * 与 [openFolder] 分成两个入口而不是合成一个「打开路径」：同一个系统 API，
 * 但用户看到的结果完全不同 —— 一个停在那个目录，一个是真的把 jar 或 bat 跑起来。
 * 猜错了就是在别人的机器上跑他没打算运行的东西。
 */
internal fun openFile(
    shell: SystemShell?,
    path: FsPath,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Unit> =
    shell?.openFile(path) ?: noShell(STAGE_OPEN_FILE, strings[UiText.SHELL_ACTION_OPEN_FILE], strings)

/** 用默认浏览器打开一个网址。拿不到后端时返回失败，不抛。 */
internal fun openUrl(
    shell: SystemShell?,
    url: String,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Unit> =
    shell?.openUrl(url) ?: noShell(STAGE_OPEN_URL, strings[UiText.SHELL_ACTION_OPEN_URL], strings)

/** 把文字放进剪贴板。拿不到后端时返回失败，不抛。 */
internal fun copyText(
    shell: SystemShell?,
    text: String,
    strings: UiStrings = UiStringsZhCn,
): Outcome<Unit> =
    shell?.copyText(text) ?: noShell(STAGE_COPY_TEXT, strings[UiText.SHELL_ACTION_COPY_TEXT], strings)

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
 * 界面再拼一遍只会长出第十三套话术。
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
