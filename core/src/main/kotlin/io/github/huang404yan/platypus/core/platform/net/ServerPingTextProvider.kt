package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.ServerPingText

/**
 * 当前这次进程用的那份查服务器状态的话。端上在语言生效处换掉，换之前一律中文。
 *
 * 为什么不走函数参数：ping 是 contract 接口 ServerPinger 的方法，加一个 strings
 * 参数等于把界面语言塞进一条协议查询的签名里，而调用方只有一处、它本来也拿不到
 * 「这次该用哪种语言」—— 语言是端上的设置。
 */
object ServerPingTextProvider {

    @Volatile
    private var current: ServerPingText? = null

    val text: ServerPingText
        get() = current ?: ZhCnServerPingText

    fun install(text: ServerPingText) {
        current = text
    }
}
