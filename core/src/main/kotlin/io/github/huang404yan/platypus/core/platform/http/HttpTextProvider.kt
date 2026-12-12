package io.github.huang404yan.platypus.core.platform.http

import io.github.huang404yan.platypus.core.contract.http.HttpText

/**
 * 当前该用哪一份 [HttpText]。
 *
 * 为什么不把话术做成 [JvmHttp] 的构造参数：它的生产构造点散在 engine 的十几个业务类里，
 * 那些类拿不到界面语言（语言是端上的设置），一路透传等于把整个仓库改一遍 ——
 * 与第六十六批否掉 [io.github.huang404yan.platypus.core.contract.fs.LocalFilesText]
 * 走参数的理由相同。端上装语言处调用 [install]。
 */
object HttpTextProvider {

    @Volatile
    private var current: HttpText? = null

    val text: HttpText
        get() = current ?: ZhCnHttpText

    fun install(text: HttpText) {
        current = text
    }
}
