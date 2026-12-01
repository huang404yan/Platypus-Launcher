package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.net.STAGE_SERVER_PING
import io.github.huang404yan.platypus.core.contract.net.ServerPingReply
import io.github.huang404yan.platypus.core.contract.net.ServerPinger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * [ServerPinger] 在 JVM 上的实现：走原版的 Server List Ping 协议。
 *
 * 协议只有三步，但每一步的字节序都得对：
 * 1. 发 Handshake（包 id 0x00）：协议号、地址、端口、下一状态 = 1（status）；
 * 2. 发 Status Request（包 id 0x00，无内容）；
 * 3. 读 Status Response（包 id 0x00，内容是一段 JSON 字符串）。
 *
 * 包长与整数都是 VarInt（每字节 7 位、最高位表示「后面还有」），字符串是
 * 「VarInt 长度 + UTF-8 字节」。写错一处，服务端会静默不回 —— 所以下面两个
 * VarInt 函数是整个文件里最该照着规范写的地方。
 *
 * 为什么不放 engine：Socket 在 `java.net` 里，`checkEngineImports` 明确不许 engine
 * 自己连网络。判据（拿这段 JSON 算出 MOTD 与人数的）在 engine 的 `ServerStatus` 里。
 */
class JvmServerPinger : ServerPinger {

    override suspend fun ping(host: String, port: Int, timeoutMillis: Long): Outcome<ServerPingReply> {
        val cleaned = host.trim()
        if (cleaned.isBlank()) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = "服务器地址是空的。",
                    hint = "填一个地址，例如 play.example.com 或 127.0.0.1:25565。",
                ),
            )
        }
        if (port !in 1..65535) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = "端口 " + port + " 不在 1 到 65535 之间。",
                    hint = "端口是地址里冒号后面那个数；不写就是 25565。",
                ),
            )
        }
        val budget = timeoutMillis.coerceIn(200L, 60_000L)
        val startedAt = System.nanoTime()
        return try {
            // 连接与读取都会阻塞，必须挪出调用方线程。
            val json = withContext(Dispatchers.IO) { exchange(cleaned, port, budget) }
            val millis = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
            Outcome.Ok(ServerPingReply(cleaned, port, json, millis))
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = "等了 " + budget + " 毫秒，" + cleaned + ":" + port + " 没有回应。",
                    cause = e,
                    hint = "先确认地址和端口对不对（游戏里能进去就说明对）。如果游戏能进、这里不行，" +
                        "多半是服务器只对游戏协议开放，或者中间有防火墙只放行了游戏端口。",
                ),
            )
        } catch (e: UnknownHostException) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = "找不到这个地址：" + cleaned,
                    cause = e,
                    hint = "检查有没有拼错。域名解析的问题可以在「更多 → 诊断」的网络卡里单独查一次。",
                ),
            )
        } catch (e: ConnectException) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = "连不上 " + cleaned + ":" + port + "（对方拒绝连接）。",
                    cause = e,
                    hint = "端口上没有程序在听：服没开，或者端口填错了。自己开的服要等日志里出现 Done 之后再查。",
                ),
            )
        } catch (e: IOException) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = "查 " + cleaned + ":" + port + " 时断了：" + (e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = "这个端口上跑的可能不是 Minecraft 服务端，或者它不接受状态查询。",
                ),
            )
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = "查 " + cleaned + ":" + port + " 时出错：" + (e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = "换一个服务器再试一次，能区分「这个服的问题」与「这台机器连不出去」。",
                ),
            )
        }
    }

    /** 完整走一遍三步，返回 Status Response 里的 JSON。 */
    private fun exchange(host: String, port: Int, timeoutMillis: Long): String {
        Socket().use { socket ->
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(host, port), timeoutMillis.toInt())
            socket.soTimeout = timeoutMillis.toInt()
            val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

            // Handshake 的包体要先算长度才能写，所以先攒在内存里（不到一百字节）。
            val body = ByteArrayOutputStream()
            val bodyOut = DataOutputStream(body)
            writeVarInt(bodyOut, PACKET_HANDSHAKE)
            writeVarInt(bodyOut, PROTOCOL_VERSION)
            writeString(bodyOut, host)
            bodyOut.writeShort(port)
            writeVarInt(bodyOut, NEXT_STATE_STATUS)
            writeVarInt(out, body.size())
            body.writeTo(out)

            // Status Request：包长 1，包 id 0。
            writeVarInt(out, 1)
            writeVarInt(out, PACKET_STATUS_REQUEST)
            out.flush()

            val length = readVarInt(input)
            if (length <= 0 || length > MAX_REPLY_BYTES) {
                throw IOException("回执长度不对：" + length)
            }
            val packetId = readVarInt(input)
            if (packetId != PACKET_STATUS_RESPONSE) {
                throw IOException("回执不是状态包（id=" + packetId + "）")
            }
            return readString(input, MAX_REPLY_BYTES)
        }
    }

    private fun writeVarInt(out: DataOutputStream, value: Int) {
        var rest = value
        while (true) {
            if (rest and 0x7F.inv() == 0) {
                out.writeByte(rest)
                return
            }
            out.writeByte((rest and 0x7F) or 0x80)
            rest = rest ushr 7
        }
    }

    private fun readVarInt(input: DataInputStream): Int {
        var result = 0
        var shift = 0
        while (true) {
            val byte = input.readUnsignedByte()
            result = result or ((byte and 0x7F) shl shift)
            if (byte and 0x80 == 0) return result
            shift += 7
            if (shift > 35) throw IOException("VarInt 太长，这个回执不是 Minecraft 协议")
        }
    }

    private fun writeString(out: DataOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        writeVarInt(out, bytes.size)
        out.write(bytes)
    }

    private fun readString(input: DataInputStream, maxBytes: Int): String {
        val length = readVarInt(input)
        if (length < 0 || length > maxBytes) throw IOException("字符串长度不对：" + length)
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    private companion object {
        /**
         * 报给服务端的协议号。用 1.8 的 47 而不是最新版：状态查询这一问在 1.8 之后
         * 就没再变过，而报一个新版本号会被那些只认老协议的老服（和一部分代理端）当成
         * 「客户端太新」直接断开 —— 我们要的是「它回不回」，不是「它能接受哪个版本」。
         */
        const val PROTOCOL_VERSION = 47
        const val PACKET_HANDSHAKE = 0x00
        const val PACKET_STATUS_REQUEST = 0x00
        const val PACKET_STATUS_RESPONSE = 0x00
        const val NEXT_STATE_STATUS = 1

        /** 回执上限。正常服一两 KB，带 favicon 也就几十 KB；超过这个数说明对面不是 Minecraft。 */
        const val MAX_REPLY_BYTES = 512 * 1024
    }
}
