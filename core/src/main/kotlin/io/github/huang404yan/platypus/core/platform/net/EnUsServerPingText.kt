package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.ServerPingText

/** 英文那一份。由 engine 的 LocalizedPlatformTexts 统一装入。 */
object EnUsServerPingText : ServerPingText {

    override fun addressEmpty(): String = "The server address is empty."

    override fun addressEmptyHint(): String = "Enter an address, for example play.example.com or 127.0.0.1:25565."

    override fun portOutOfRange(port: Int): String = "Port " + port + " is not between 1 and 65535."

    override fun portOutOfRangeHint(): String =
        "The port is the number after the colon; if you leave it out it is 25565."

    override fun timeout(budget: Long, host: String, port: Int): String =
        "Waited " + budget + " ms; " + host + ":" + port + " did not answer."

    override fun timeoutHint(): String =
        "First check the address and port (if the game can join, they are right). " +
            "If the game can join but this cannot, the server probably only serves the game protocol, " +
            "or a firewall only lets the game port through."

    override fun hostNotFound(host: String): String = "Could not find this address: " + host

    override fun hostNotFoundHint(): String =
        "Check the spelling. Name resolution has its own check in the network card under More - Diagnostics."

    override fun refused(host: String, port: Int): String =
        "Could not connect to " + host + ":" + port + " (connection refused)."

    override fun refusedHint(): String =
        "Nothing is listening on that port: the server is not running, or the port is wrong. " +
            "For a server you host, wait until Done shows up in the log."

    override fun broken(host: String, port: Int, reason: String): String =
        "The connection to " + host + ":" + port + " broke: " + reason

    override fun brokenHint(): String =
        "Whatever runs on that port is probably not a Minecraft server, or it refuses status queries."

    override fun failed(host: String, port: Int, reason: String): String =
        "Querying " + host + ":" + port + " failed: " + reason

    override fun failedHint(): String =
        "Try another server once; that tells apart a problem with this server from this machine being unable to reach out."

    override fun replyLengthInvalid(length: Int): String = "Bad reply length: " + length

    override fun replyNotStatus(packetId: Int): String = "The reply is not a status packet (id=" + packetId + ")"

    override fun varIntTooLong(): String = "VarInt too long; this reply is not the Minecraft protocol"

    override fun stringLengthInvalid(length: Int): String = "Bad string length: " + length
}
