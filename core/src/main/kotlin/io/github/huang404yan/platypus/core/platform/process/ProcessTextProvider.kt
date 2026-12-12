package io.github.huang404yan.platypus.core.platform.process

import io.github.huang404yan.platypus.core.contract.process.ProcessText

/**
 * 当前该用哪一份 [ProcessText]。
 *
 * 为什么不把话术做成 [JvmProcess] 的构造参数：它的生产构造点横跨 core 与 app-desktop，
 * 那些类拿不到界面语言（语言是端上的设置），一路透传等于把整个仓库改一遍 ——
 * 与第六十六批否掉 [io.github.huang404yan.platypus.core.contract.fs.LocalFilesText]
 * 走参数的理由相同。端上装语言处调用 [install]。
 */
object ProcessTextProvider {

    @Volatile
    private var current: ProcessText? = null

    val text: ProcessText
        get() = current ?: ZhCnProcessText

    fun install(text: ProcessText) {
        current = text
    }
}
