package io.github.huang404yan.platypus.core.contract.net

/**
 * 查服务器状态失败时说给用户听的话。
 *
 * 为什么单独一份、而不是直接用 UiStrings：查状态这一步在 platform 层（Socket 在
 * java.net 里，engine 不许自己连网络），而 platform 不能反向 import engine
 * （docs/67 边界铁律的反向同样成立，UiStrings 就在 engine/i18n 里）。所以这里只留
 * 一份纯数据契约，具体是中文还是英文由端上注入。
 *
 * 为什么不做成每个调用点传 strings：ping 是 contract 接口 ServerPinger 的方法，
 * 调用方（界面）只知道「查一下」，不知道失败文案在哪一层拼。默认是中文，
 * 见 platform/net/ZhCnServerPingText 与 platform/net/ServerPingTextProvider。
 */
interface ServerPingText {

    fun addressEmpty(): String

    fun addressEmptyHint(): String

    fun portOutOfRange(port: Int): String

    fun portOutOfRangeHint(): String

    fun timeout(budget: Long, host: String, port: Int): String

    fun timeoutHint(): String

    fun hostNotFound(host: String): String

    fun hostNotFoundHint(): String

    fun refused(host: String, port: Int): String

    fun refusedHint(): String

    fun broken(host: String, port: Int, reason: String): String

    fun brokenHint(): String

    fun failed(host: String, port: Int, reason: String): String

    fun failedHint(): String

    fun replyLengthInvalid(length: Int): String

    fun replyNotStatus(packetId: Int): String

    fun varIntTooLong(): String

    fun stringLengthInvalid(length: Int): String
}
