package io.github.huang404yan.platypus.core.engine.diagnosis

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
        val headline: String
            get() = when {
                findings.isEmpty() -> "还没测过，先点一下开始诊断。"
                problems.isNotEmpty() -> "有 " + problems.size + " 个问题要先解决。"
                warnings.isNotEmpty() -> "能连上，有 " + warnings.size + " 处值得看一眼。"
                else -> "网络这块没问题。"
            }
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
                "所有域名都解析不出来",
                "这通常是本机 DNS 或整个网络断了，不是某个网站的问题。先确认能打开网页；" +
                    "能打开网页却全都解析不出来，多半是启动器所在的网络环境与浏览器不同（例如浏览器走代理、这里没走）。",
            )
        }
        for (result in failed) {
            if (failed.size > 1 && resolved.isEmpty()) {
                // 全都挂了时上面那条已经说清了，这里只补一句是哪些，不再逐条报问题。
                findings += Finding(
                    Level.WARN,
                    result.host + " 解析不出来",
                    "和其它域名一起失败的，属于同一次网络问题。",
                )
                continue
            }
            findings += Finding(
                Level.PROBLEM,
                result.host + " 解析不出来",
                "别的域名能解析、就这个不行：可能是域名写错了，也可能是这个域名被挡了。" +
                    "换一个下载源试试（设置 → 下载 → 优先国内镜像）。",
            )
        }

        for (result in resolved) {
            findings += Finding(
                Level.OK,
                result.host + " 解析到 " + result.addresses.size + " 个地址",
                result.addresses.joinToString("、") + "（用了 " + result.millis + " 毫秒）",
            )
        }

        // 解析慢是「能用但会难受」：超过 1 秒的解析会让每一次下载都先卡一下。
        val slow = resolved.filter { it.millis > SLOW_RESOLVE_MILLIS }
        if (slow.isNotEmpty()) {
            findings += Finding(
                Level.WARN,
                "解析偏慢（" + slow.joinToString("、") { it.host } + "）",
                "超过 " + (SLOW_RESOLVE_MILLIS / 1000) + " 秒。换一个 DNS 通常能好，" +
                    "或者在设置里改用国内镜像绕开这些域名的解析。",
            )
        }

        when (proxy.kind) {
            ProxyInfo.Kind.DIRECT -> findings += Finding(
                Level.OK,
                "直连，没走系统代理",
                "请求直接发出去。如果这台机器其实要靠代理才能上网，这就是下载不动的原因。",
            )
            ProxyInfo.Kind.HTTP, ProxyInfo.Kind.SOCKS -> findings += Finding(
                Level.WARN,
                "请求会走系统代理 " + proxy.address,
                "代理没起来、或者它不认 Mojang 与镜像的地址时，下载会卡在连接上。" +
                    "确认那个端口上的程序还活着；不需要代理的话，关掉系统代理再试。",
            )
            ProxyInfo.Kind.UNKNOWN -> findings += Finding(
                Level.WARN,
                "代理设置读不出来",
                if (proxy.address.isBlank()) "系统没给出代理信息。下载会照常尝试直连。"
                else "系统给的信息认不出来：" + proxy.address + "。下载会照常尝试，出问题时从这里查。",
            )
        }

        // 少测了几个域名要说一声：不然「只测了两个就说没问题」会让人以为全都通了。
        val expected = dnsHosts.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val missing = expected.filter { host -> resolutions.none { it.host == host } }
        if (missing.isNotEmpty()) {
            findings += Finding(
                Level.WARN,
                "有 " + missing.size + " 个域名没测到",
                missing.joinToString("、") + " 这一次没测成，结论只覆盖测到的那些。",
            )
        }

        if (findings.isEmpty()) {
            findings += Finding(Level.OK, "网络这块没问题", "域名解析得出来，代理设置也正常。")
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