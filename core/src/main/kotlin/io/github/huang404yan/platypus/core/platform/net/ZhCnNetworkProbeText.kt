package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText

/** 中文那一份。也是 [NetworkProbeTextProvider] 在端上装之前用的默认值。 */
object ZhCnNetworkProbeText : NetworkProbeText {

    override val stageResolveHost: String = "解析域名"

    override val hostEmpty: String = "域名是空的，没法解析。"

    override val hostEmptyHint: String = "填一个完整域名，例如 piston-meta.mojang.com。"

    override fun unknownHost(host: String, detail: String): String = "解析不出 " + host + "：" + detail

    override val noAddress: String = "本机 DNS 没有给出地址"

    override val unknownHostHint: String =
        "先确认能打开网页。全都解析不出来多半是 DNS 或网络断了；只这一个解析不出来，" +
            "可能是域名写错，或者它被挡了。"

    override fun resolveFailed(host: String, detail: String): String = "解析 " + host + " 时出错：" + detail

    override val resolveFailedHint: String =
        "换一个域名再试一次，能区分「这台机器 DNS 坏了」与「就这个域名不通」。"
}
