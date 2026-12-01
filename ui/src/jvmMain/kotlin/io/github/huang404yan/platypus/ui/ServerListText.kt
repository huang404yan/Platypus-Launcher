package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.nbt.ServerList
import io.github.huang404yan.platypus.core.engine.nbt.ServerListEntry
import io.github.huang404yan.platypus.core.engine.server.ServerStatusReader

/**
 * 多人列表页顶上那句总结。
 *
 * 空列表不说「0 个服务器」：这个文件本来就可能不存在（从没进过多人游戏），
 * 说「0 个」像是在报错，而它其实是正常的初始状态。
 */
internal fun serverListSummary(list: ServerList): String = when {
    list.isEmpty -> "这个版本还没有服务器。下面加一个，下次进游戏就能直接连。"
    list.servers.size == 1 -> "1 个服务器。"
    else -> list.servers.size.toString() + " 个服务器。"
}

/** 列表里的一行：名字为空时只说地址，不显示一个空荡荡的分隔点。 */
internal fun serverListEntryText(entry: ServerListEntry): String =
    if (entry.name.isBlank()) entry.ip else entry.name + " · " + entry.ip

/**
 * 写盘结果压成一句话。
 *
 * 取消单独一句：用户点了取消，磁盘上那份没动，不能说得像写坏了。
 */
internal fun serverListNotice(done: Outcome<FsPath>): String = when (done) {
    is Outcome.Ok -> "已保存到 " + done.value.text + "，下次打开游戏就能在多人列表里看到。"
    is Outcome.Failed -> describeFailure(done.reason.message, done.reason.hint)
    Outcome.Cancelled -> "这次没写，磁盘上那份还是原来的。"
}

/**
 * 地址能不能用。能用的返回 null，不能用的返回一句人话。
 *
 * 判据与「查服务器状态」那一页共用同一份解析（[ServerStatusReader.parseAddress]）：
 * 这边放过、那边报错的话，用户会以为地址存进去了却查不到，
 * 两处认同一套写法才不会互相打脸。
 */
internal fun serverListAddressProblem(ip: String): String? {
    if (ip.isBlank()) return "地址是空的。"
    if (ServerStatusReader.parseAddress(ip) == null) {
        return "这个地址读不出主机和端口。写 host 或 host:port，IPv6 要加方括号，例如 [::1]:25565。"
    }
    return null
}

/** 加一条之前把地址补成原版那种写法：没写端口的补 25565。 */
internal fun serverListNormalizeAddress(ip: String): String {
    val parsed = ServerStatusReader.parseAddress(ip) ?: return ip.trim()
    return parsed.first + ":" + parsed.second
}
