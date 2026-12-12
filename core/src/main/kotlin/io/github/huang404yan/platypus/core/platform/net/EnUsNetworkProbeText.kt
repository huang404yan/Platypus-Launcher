package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText

/** 英文那一份。由端上在语言生效处经 [NetworkProbeTextProvider.install] 装上。 */
object EnUsNetworkProbeText : NetworkProbeText {

    override val stageResolveHost: String = "Resolve the name"

    override val hostEmpty: String = "The host name is empty, so there is nothing to resolve."

    override val hostEmptyHint: String = "Enter a full host name, for example piston-meta.mojang.com."

    override fun unknownHost(host: String, detail: String): String = "Could not resolve " + host + ": " + detail

    override val noAddress: String = "the local DNS returned no address"

    override val unknownHostHint: String =
        "First check that web pages open. If nothing resolves, DNS or the whole network is down; " +
            "if only this one fails, the name may be misspelled or blocked."

    override fun resolveFailed(host: String, detail: String): String =
        "Resolving " + host + " failed: " + detail

    override val resolveFailedHint: String =
        "Try another host name: that tells apart a broken local DNS from one unreachable host."
}
