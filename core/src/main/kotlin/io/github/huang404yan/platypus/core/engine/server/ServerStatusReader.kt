package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.net.DEFAULT_SERVER_PING_PORT
import io.github.huang404yan.platypus.core.contract.net.STAGE_SERVER_PING
import io.github.huang404yan.platypus.core.contract.net.ServerPingReply
import io.github.huang404yan.platypus.core.contract.net.ServerStatus
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * 把 Server List Ping 拿回来的那段 JSON 算成界面上要显示的东西。
 *
 * 为什么这一段单独在 engine：协议那一半（Socket、VarInt、超时）只有 JVM 上做得了，
 * 所以它在 platform 的 [io.github.huang404yan.platypus.core.platform.net.JvmServerPinger]；
 * 而「MOTD 里带颜色码怎么剥」「description 是字符串还是对象」「缺字段算 0 还是算没报」
 * 是纯文本规则，要能脱离网络单独测 —— 它们全在这里。
 *
 * **字段缺了不编。** 服务端可以不报 players、不报 version（代理端与老服都常见），
 * 这时人数写 0 / 0、版本名留空，而不是猜一个「20 人上限」。界面上一眼能看出「这个服
 * 没报」，比一个看着像真的的假数字强。
 */
object ServerStatusReader {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** 颜色码：MOTD 里用 `§` 加一个字符表示颜色与样式。 */
    private val COLOR = Regex("§.")

    /** 把一段回执算成状态；JSON 读不动就是 [Outcome.Failed]。 */
    fun read(reply: ServerPingReply, strings: UiStrings = UiStringsZhCn): Outcome<ServerStatus> {
        val root = try {
            json.parseToJsonElement(reply.json)
        } catch (e: Exception) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_SERVER_PING,
                    message = strings.serverStatusBadJson(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.serverStatusBadJsonHint(),
                ),
            )
        }
        val obj = root as? JsonObject ?: return Outcome.Failed(
            FailureReason(
                stage = STAGE_SERVER_PING,
                message = strings.serverStatusNotObject(),
                hint = strings.serverStatusNotObjectHint(),
            ),
        )

        val players = obj["players"] as? JsonObject
        val version = obj["version"] as? JsonObject
        val online = (players?.get("online") as? JsonPrimitive)?.intOrNull ?: 0
        val max = (players?.get("max") as? JsonPrimitive)?.intOrNull ?: 0
        // favicon 是一张 base64 的 png，几十 KB；这里只记「有没有」，不把它存进状态里。
        val icon = (obj["favicon"] as? JsonPrimitive)?.content.orEmpty()

        return Outcome.Ok(
            ServerStatus(
                host = reply.host,
                port = reply.port,
                motd = motdOf(obj["description"]),
                playersOnline = online.coerceAtLeast(0),
                playersMax = max.coerceAtLeast(0),
                versionName = (version?.get("name") as? JsonPrimitive)?.content.orEmpty().trim(),
                protocol = (version?.get("protocol") as? JsonPrimitive)?.intOrNull ?: 0,
                latencyMillis = reply.latencyMillis,
                hasIcon = icon.isNotBlank(),
            ),
        )
    }

    /**
     * MOTD。
     *
     * 两种写法都要认：1.16 之后服务端给的是**组件对象**（`{"text":"...","extra":[...]}`），
     * 更早与一部分代理端给的是**纯字符串**。组件对象要把 text 与 extra 里每一段的 text
     * 按顺序拼起来，只取 text 会丢掉后半句（很多服把「服务器名」放 text、「第二行」放 extra）。
     */
    internal fun motdOf(element: JsonElement?): String = clean(rawOf(element))

    /**
     * 递归取出原文，**不做任何清理**。
     *
     * 清理必须留到最后一并做：每一段单独 clean 会把段与段之间的空格吃掉 ——
     * `{"text":"Server ","extra":[{"text":"Line 2"}]}` 拼出来就成了 `ServerLine 2`。
     * 这个错是跑测试时才发现的（`componentTextAndExtraAreJoinedInOrder` 红在少一个空格）。
     */
    private fun rawOf(element: JsonElement?): String = when (element) {
        null -> ""
        is JsonPrimitive -> element.content
        is JsonArray -> element.joinToString("") { rawOf(it) }
        is JsonObject -> {
            val head = (element["text"] as? JsonPrimitive)?.content.orEmpty()
            val extra = element["extra"] as? JsonArray
            if (extra == null) head else head + extra.joinToString("") { rawOf(it) }
        }
        else -> ""
    }

    /** 剥颜色码、把换行与多余空白折成一个空格。空串就空串，不填「未知」。 */
    internal fun clean(text: String): String =
        COLOR.replace(text, "")
            .replace('\n', ' ')
            .replace('\r', ' ')
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .trim()

    /**
     * 把界面上填的一行地址拆成「主机 + 端口」。
     *
     * 三种写法：`play.example.com`、`play.example.com:25566`、`[::1]:25565`（IPv6 要方括号，
     * 否则冒号分不清是端口还是地址的一部分）。拆不出来返回 null，让界面自己去说地址写错了。
     */
    fun parseAddress(text: String): Pair<String, Int>? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("[")) {
            val close = trimmed.indexOf(']')
            if (close <= 1) return null
            val host = trimmed.substring(1, close)
            val rest = trimmed.substring(close + 1)
            if (rest.isEmpty()) return host to DEFAULT_SERVER_PING_PORT
            if (!rest.startsWith(":")) return null
            val port = rest.substring(1).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            return host to port
        }
        val colon = trimmed.lastIndexOf(':')
        // 没有冒号，或者冒号在最后（`host:`）都当没写端口。
        if (colon < 0) return trimmed to DEFAULT_SERVER_PING_PORT
        val host = trimmed.substring(0, colon)
        val portText = trimmed.substring(colon + 1)
        if (host.isEmpty()) return null
        if (portText.isEmpty()) return host to DEFAULT_SERVER_PING_PORT
        // 裸 IPv6（多个冒号、没有方括号）拆不出来，别把它当成「host + 一个很长的端口」。
        if (host.contains(':')) return null
        val port = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        return host to port
    }
}
