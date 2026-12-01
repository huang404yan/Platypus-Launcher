package io.github.huang404yan.platypus.core.contract.net

import io.github.huang404yan.platypus.core.contract.Outcome

/**
 * 本机到外面那一层的两条事实：域名解析得出来吗、请求走不走代理。
 *
 * 为什么这两条要单独成接口：它们**只能由平台层回答** —— 解析要 `InetAddress`，
 * 代理设置要问 `ProxySelector`，两者都在 `java.net` 里。而 `core/engine` 不许自己
 * import `java.net`（`checkEngineImports` 拦着），所以判据留在 engine、取值放到 platform，
 * 中间隔这一条接口。安卓端将来走 `InetAddress` 与 `Proxy` 各有一份，判据一行都不用改。
 *
 * 三条约定与 [io.github.huang404yan.platypus.core.contract.http.Http] 一致：
 * **不抛异常**（解析不出来就是 [Outcome.Failed]，理由里写清是哪个域名）、
 * **不重试**（解析一次就是一次，要不要再试由调用方决定）、
 * **取消原样冒出去**。
 */
interface NetworkProbe {

    /**
     * 把一个域名解析成地址。
     *
     * 只解析、不连接：连不连得上要另外测（下载源测速已经能做这件事）。
     * 解析失败最常见的原因是本机 DNS 不通、域名被投毒、或者干脆断网了 ——
     * 这三种在界面上要说成不同的话，所以失败理由里带上原始报错。
     */
    suspend fun resolve(host: String): Outcome<HostResolution>

    /**
     * 现在这套 JVM 认的代理是什么。
     *
     * 同步、不联网：问的是本机的设置，不是「代理还活着吗」。代理进程挂了照样会返回
     * 「走 HTTP 代理 127.0.0.1:7890」，这正是诊断要区分的两种坏法。
     */
    fun proxyInfo(): ProxyInfo
}

/** 一次域名解析的结果。
 *
 * @param addresses 解析到的地址，可能多于一个（IPv4 + IPv6、CDN 多机房）
 * @param millis 花了多少毫秒，至少 1
 */
data class HostResolution(
    val host: String,
    val addresses: List<String>,
    val millis: Long,
) {
    val ok: Boolean get() = addresses.isNotEmpty()
}

/**
 * 本机认的代理设置。
 *
 * [kind] 只有四种：直连、HTTP 代理、SOCKS 代理、读不出来。不再细分协议版本 ——
 * 对用户来说「走代理 / 不走」就是全部区别。
 */
data class ProxyInfo(val kind: Kind, val address: String = "") {

    enum class Kind { DIRECT, HTTP, SOCKS, UNKNOWN }

    val isProxy: Boolean get() = kind == Kind.HTTP || kind == Kind.SOCKS

    /** 一句话说清现在走不走代理，界面与诊断文本都用它。 */
    val describe: String
        get() = when (kind) {
            Kind.DIRECT -> "直连，没走系统代理"
            Kind.HTTP -> "走系统 HTTP 代理 " + address
            Kind.SOCKS -> "走系统 SOCKS 代理 " + address
            Kind.UNKNOWN -> if (address.isBlank()) "代理设置读不出来" else "走代理 " + address
        }
}

/** 解析域名失败时用的步骤名。界面直接显示它，所以写成给人看的词。 */
const val STAGE_RESOLVE_HOST: String = "解析域名"