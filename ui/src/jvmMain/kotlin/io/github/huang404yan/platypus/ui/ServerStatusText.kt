package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.net.ServerStatus

/**
 * 服务器状态卡上那几行字。
 *
 * 抽成纯函数是为了能测：这些句子决定用户看到的到底是「3 / 20」还是「人数没报」，
 * 而 Compose 里的分支没人会去读第二遍。
 */

/**
 * 一行摘要：`在线 3 / 20 · 延迟 42 ms · Paper 1.20.1`。
 *
 * 服务端不报人数（`players` 整个缺了）时写「人数没报」，而不是 `0 / 0` ——
 * 那看起来像「一个空服」，实际是「它没说」。延迟与版本同理，缺了就不写那一段。
 */
internal fun serverStatusSummary(status: ServerStatus): String {
    val parts = mutableListOf<String>()
    if (status.playersMax > 0 || status.playersOnline > 0) {
        parts += "在线 " + status.playersOnline + " / " + status.playersMax
    } else {
        parts += "人数没报"
    }
    parts += "延迟 " + status.latencyMillis + " ms"
    if (status.versionName.isNotBlank()) parts += status.versionName
    return parts.joinToString(" · ")
}

/** MOTD 那两行；服务端没写时给一句说明，而不是留一片空白让人以为没读到。 */
internal fun serverStatusMotd(status: ServerStatus): String =
    if (status.motd.isBlank()) "这个服没写 MOTD。" else status.motd

/**
 * 查一次的结果怎么说。
 *
 * 失败与取消要分开：取消是用户自己按的，说成失败会让人以为服务器挂了。
 */
internal fun serverStatusText(done: Outcome<ServerStatus>): String = when (done) {
    is Outcome.Ok -> serverStatusSummary(done.value)
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> "这次查询取消了，服务器那边没动。"
}
