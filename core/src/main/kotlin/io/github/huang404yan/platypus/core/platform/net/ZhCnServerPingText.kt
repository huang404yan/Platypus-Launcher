package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.ServerPingText

/** 中文那一份。也是 [ServerPingTextProvider] 在端上装之前用的默认值。 */
object ZhCnServerPingText : ServerPingText {

    override fun addressEmpty(): String = "服务器地址是空的。"

    override fun addressEmptyHint(): String = "填一个地址，例如 play.example.com 或 127.0.0.1:25565。"

    override fun portOutOfRange(port: Int): String = "端口 " + port + " 不在 1 到 65535 之间。"

    override fun portOutOfRangeHint(): String = "端口是地址里冒号后面那个数；不写就是 25565。"

    override fun timeout(budget: Long, host: String, port: Int): String =
        "等了 " + budget + " 毫秒，" + host + ":" + port + " 没有回应。"

    override fun timeoutHint(): String =
        "先确认地址和端口对不对（游戏里能进去就说明对）。如果游戏能进、这里不行，" +
            "多半是服务器只对游戏协议开放，或者中间有防火墙只放行了游戏端口。"

    override fun hostNotFound(host: String): String = "找不到这个地址：" + host

    override fun hostNotFoundHint(): String =
        "检查有没有拼错。域名解析的问题可以在「更多 → 诊断」的网络卡里单独查一次。"

    override fun refused(host: String, port: Int): String =
        "连不上 " + host + ":" + port + "（对方拒绝连接）。"

    override fun refusedHint(): String =
        "端口上没有程序在听：服没开，或者端口填错了。自己开的服要等日志里出现 Done 之后再查。"

    override fun broken(host: String, port: Int, reason: String): String =
        "查 " + host + ":" + port + " 时断了：" + reason

    override fun brokenHint(): String = "这个端口上跑的可能不是 Minecraft 服务端，或者它不接受状态查询。"

    override fun failed(host: String, port: Int, reason: String): String =
        "查 " + host + ":" + port + " 时出错：" + reason

    override fun failedHint(): String = "换一个服务器再试一次，能区分「这个服的问题」与「这台机器连不出去」。"

    override fun replyLengthInvalid(length: Int): String = "回执长度不对：" + length

    override fun replyNotStatus(packetId: Int): String = "回执不是状态包（id=" + packetId + "）"

    override fun varIntTooLong(): String = "VarInt 太长，这个回执不是 Minecraft 协议"

    override fun stringLengthInvalid(length: Int): String = "字符串长度不对：" + length
}
