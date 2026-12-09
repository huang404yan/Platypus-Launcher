package io.github.huang404yan.platypus.core.engine.diagnosis

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.contract.net.HostResolution
import io.github.huang404yan.platypus.core.contract.net.ProxyInfo

/**
 * 「网络诊断」：把解析结果与代理设置摊开，按能出问题的地方一条条判。
 *
 * 与「测速」是两件事：测速回答「这几条下载源此刻谁快」，诊断回答「为什么一条都下不动」——
 * 域名解析不出来（DNS 不通 / 被投毒）、明明没配代理却在走代理、配了代理但代理没起来。
 * 这三件事在界面上看起来都是「下载卡住」，不分开说用户只能瞎试。
 *
 * 刻意做成纯函数：输入是已经取回来的解析结果与代理信息，输出是一组 [Finding]。
 * 不联网、不碰 `java.net` —— 取值在 [io.github.huang404yan.platypus.core.contract.net.NetworkProbe]，
 * 因此桌面与安卓共用同一套判据，单测也不必真的连网。
 */
object NetworkDiagnosis {

    /**
     * 一条判据的严重程度。
     *
     * 与 Java 诊断同一套三档，界面可以直接复用同一种画法：
     * 问题（现在这样下不动）、提醒（能用但可能是坑）、正常（这里没问题）。
     */
    enum class Level { OK, WARN, PROBLEM }

    /** 一条判据。`title` 一句话说清是什么，`detail` 展开说为什么、下一步做什么。 */
    data class Finding(val level: Level, val title: String, val detail: String)

    /** 一次诊断的结论。findings 已按严重程度排好（问题在前、正常在后）。 */
    data class Report(val findings: List<Finding>) {

        val problems: List<Finding> get() = findings.filter { it.level == Level.PROBLEM }

        val warnings: List<Finding> get() = findings.filter { it.level == Level.WARN }

        /** 有没有「现在这样下不动」级别的问题。 */
        val healthy: Boolean get() = problems.isEmpty()

        /** 一行话结论，给卡片标题或诊断文本用。 */
        fun headline(strings: UiStrings = UiStringsZhCn): String =
            strings.networkHeadline(findings.size, problems.size, warnings.size)
    }

    /**
     * 判一遍。
     *
     * @param resolutions 逐个域名的解析结果，顺序即显示顺序
     * @param proxy 本机认的代理设置
     * @param dnsHosts 参与判断的域名集合；解析结果少于它说明有几次没测成，会说一声
     */
    fun inspect(
        resolutions: List<HostResolution>,
        proxy: ProxyInfo,
        dnsHosts: List<String> = emptyList(),
        strings: UiStrings = UiStringsZhCn,
    ): Report {
        val findings = mutableListOf<Finding>()

        // 一次都没测过时不给结论：这时候既没有解析结果、代理也只是「本机现在怎么配的」，
        // 报出来会让人以为已经诊断完了。headline 那句「还没测过」就是给这种状态用的。
        if (resolutions.isEmpty()) return Report(emptyList())

        val failed = resolutions.filter { !it.ok }
        val resolved = resolutions.filter { it.ok }

        // 「一个都解析不出来」与「就某一个不行」是两种完全不同的坏法：
        // 前者是本机 DNS / 网络断了，后者多半是这个域名被挡了或者写错了。
        if (failed.isNotEmpty() && resolved.isEmpty() && resolutions.isNotEmpty()) {
            findings += Finding(
                Level.PROBLEM,
                strings[UiText.NET_FINDING_ALL_FAILED_TITLE],
                strings[UiText.NET_FINDING_ALL_FAILED_DETAIL],
            )
        }
        for (result in failed) {
            if (failed.size > 1 && resolved.isEmpty()) {
                // 全都挂了时上面那条已经说清了，这里只补一句是哪些，不再逐条报问题。
                findings += Finding(
                    Level.WARN,
                    strings.networkHostResolveTitle(result.host),
                    strings[UiText.NET_FINDING_HOST_TOGETHER_DETAIL],
                )
                continue
            }
            findings += Finding(
                Level.PROBLEM,
                strings.networkHostResolveTitle(result.host),
                strings[UiText.NET_FINDING_HOST_ALONE_DETAIL],
            )
        }

        for (result in resolved) {
            findings += Finding(
                Level.OK,
                strings.networkResolveCountTitle(result.host, result.addresses.size),
                strings.networkAddressDetail(result.addresses, result.millis),
            )
        }

        // 解析慢是「能用但会难受」：超过 1 秒的解析会让每一次下载都先卡一下。
        val slow = resolved.filter { it.millis > SLOW_RESOLVE_MILLIS }
        if (slow.isNotEmpty()) {
            findings += Finding(
                Level.WARN,
                strings.networkSlowTitle(slow.map { it.host }),
                strings.networkSlowDetail(SLOW_RESOLVE_MILLIS / 1000),
            )
        }

        when (proxy.kind) {
            ProxyInfo.Kind.DIRECT -> findings += Finding(
                Level.OK,
                strings[UiText.NET_PROXY_DIRECT_TITLE],
                strings[UiText.NET_PROXY_DIRECT_DETAIL],
            )
            ProxyInfo.Kind.HTTP, ProxyInfo.Kind.SOCKS -> findings += Finding(
                Level.WARN,
                strings.networkProxySystemTitle(proxy.address),
                strings[UiText.NET_PROXY_SYSTEM_DETAIL],
            )
            ProxyInfo.Kind.UNKNOWN -> findings += Finding(
                Level.WARN,
                strings[UiText.NET_PROXY_UNKNOWN_TITLE],
                if (proxy.address.isBlank()) strings[UiText.NET_PROXY_UNKNOWN_BLANK_DETAIL]
                else strings.networkProxyUnknownDetail(proxy.address),
            )
        }

        // 少测了几个域名要说一声：不然「只测了两个就说没问题」会让人以为全都通了。
        val expected = dnsHosts.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val missing = expected.filter { host -> resolutions.none { it.host == host } }
        if (missing.isNotEmpty()) {
            findings += Finding(
                Level.WARN,
                strings.networkMissingTitle(missing.size),
                strings.networkMissingDetail(missing),
            )
        }

        if (findings.isEmpty()) {
            findings += Finding(
                Level.OK,
                strings[UiText.NET_FINDING_HEALTHY_TITLE],
                strings[UiText.NET_FINDING_HEALTHY_DETAIL],
            )
        }

        // Level 的 ordinal 越大越严重，倒序排就是「问题在前、正常在后」。
        return Report(findings.sortedByDescending { it.level.ordinal })
    }

    /** 解析超过这个毫秒数就算慢。1 秒是「每一次下载都先卡一下」的门槛。 */
    const val SLOW_RESOLVE_MILLIS: Long = 1000L

    /**
     * 诊断默认测这几个域名。
     *
     * 挑的是「下载真正会走的那几条路」：官方版本清单、国内镜像、模组平台。
     * 三个都在时能区分「全都解析不出来」（本机网络）与「就某一个不行」（被挡或写错）。
     */
    val DEFAULT_HOSTS: List<String> = listOf(
        "piston-meta.mojang.com",
        "bmclapi2.bangbang93.com",
        "api.modrinth.com",
    )
}