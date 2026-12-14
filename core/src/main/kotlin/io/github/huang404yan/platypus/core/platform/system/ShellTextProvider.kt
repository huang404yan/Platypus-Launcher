package io.github.huang404yan.platypus.core.platform.system

import io.github.huang404yan.platypus.core.contract.system.ShellText

/**
 * 当前该用哪一份 [ShellText]。
 *
 * 为什么不把话术做成 `DesktopSystemShell` 的构造参数：它在
 * `DesktopServices.create(...)` 里装配，而那一步发生在 `application {` 之前 ——
 * 界面语言那时还没从设置里读回来，更要紧的是切语言之后得跟着变，
 * 构造参数只在建对象那一刻有效。端上装语言处调用 [install]。
 */
object ShellTextProvider {

    @Volatile
    private var current: ShellText? = null

    val text: ShellText
        get() = current ?: ZhCnShellText

    fun install(text: ShellText) {
        current = text
    }
}
