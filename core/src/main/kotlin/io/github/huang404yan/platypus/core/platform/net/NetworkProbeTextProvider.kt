package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText

/**
 * 当前该用哪一份 [NetworkProbeText]。
 *
 * 端上装语言处调用 [install]；[JvmNetworkProbe] 的构造参数默认值就取这里的 [text]，
 * 所以什么都没装时是中文。
 */
object NetworkProbeTextProvider {

    @Volatile
    private var current: NetworkProbeText? = null

    val text: NetworkProbeText
        get() = current ?: ZhCnNetworkProbeText

    fun install(text: NetworkProbeText) {
        current = text
    }
}
