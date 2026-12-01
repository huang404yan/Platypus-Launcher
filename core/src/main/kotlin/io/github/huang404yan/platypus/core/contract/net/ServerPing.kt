package io.github.huang404yan.platypus.core.contract.net

import io.github.huang404yan.platypus.core.contract.Outcome

/**
 * 一次「服务器列表查询」（Server List Ping）拿回来的原始回执。
 *
 * 为什么平台层只交回原始 JSON 而不是解析好的字段：协议那半截是字节与超时，
 * 解析那半截是「MOTD 里带 § 颜色码、description 可能是字符串也可能是对象」
 * 这类文本规则。前者非 JVM 不可，后者要能单独跑测试。中间用一段 JSON 切开，
 * 两边各自简单。
 *
 * @param json 服务端回的 Status Response 里那个 JSON 字符串，原样。
 * @param latencyMillis 从连上到收完回执用了多久。不含 DNS 解析，那一段已经算在
 *   [io.github.huang404yan.platypus.core.engine.server.ServerStatus] 的耗时里没意义。
 */
data class ServerPingReply(
    val host: String,
    val port: Int,
    val json: String,
    val latencyMillis: Long,
)

/**
 * 一个 Java 版服务器此刻的状态。
 *
 * 只留界面上真会显示的那几项。不存 favicon 的 base64 —— 一张图标动辄几十 KB，
 * 存进状态里就为了显示一个方块，不如只记「有没有」。
 */
data class ServerStatus(
    val host: String,
    val port: Int,
    /** MOTD 已经剥掉颜色码、把换行折成空格；服务端没写时是空串。 */
    val motd: String,
    val playersOnline: Int,
    val playersMax: Int,
    /** 服务端自己报的版本名，例如 "Paper 1.20.1"；老服可能没有。 */
    val versionName: String,
    /** 协议号；0 表示服务端没报。 */
    val protocol: Int,
    val latencyMillis: Long,
    val hasIcon: Boolean,
) {
    /** 「play.example.com:25565」。 */
    val address: String get() = host + ":" + port

    /** 「3 / 20」。 */
    val playerText: String get() = playersOnline.toString() + " / " + playersMax
}

/**
 * 问一个服务器「你现在什么状态」。
 *
 * 与 [NetworkProbe] 分开：那边问的是「本机 DNS 与代理通不通」，这边问的是
 * 「某个具体的游戏服开没开、里面几个人」。同一个域名在诊断里解析得出来、
 * 但这个服没开，是两件互不相干的事。
 *
 * 三条约定与 [io.github.huang404yan.platypus.core.contract.http.Http] 一致：
 * 不抛异常（一律 [Outcome.Failed]）、取消要冒出去、不重试。
 */
interface ServerPinger {

    /**
     * 查一次。
     *
     * @param timeoutMillis 连上与读取各自的上限。游戏服普遍在几百毫秒内回，
     *   超过五秒基本就是没开或被墙了，不值得再等。
     */
    suspend fun ping(
        host: String,
        port: Int = DEFAULT_SERVER_PING_PORT,
        timeoutMillis: Long = DEFAULT_PING_TIMEOUT_MILLIS,
    ): Outcome<ServerPingReply>
}

/** 失败时写进 [io.github.huang404yan.platypus.core.contract.FailureReason.stage] 的那句话。 */
const val STAGE_SERVER_PING: String = "查询服务器状态"

/** 地址里没写端口时用的端口。 */
const val DEFAULT_SERVER_PING_PORT: Int = 25565

/** 连上与读取各自最多等这么久。 */
const val DEFAULT_PING_TIMEOUT_MILLIS: Long = 5_000L
