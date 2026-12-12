package io.github.huang404yan.platypus.core.platform.http

import io.github.huang404yan.platypus.core.contract.http.HttpText

/** 英文那一份。由端上在语言生效处经 [HttpTextProvider.install] 装上。 */
object EnUsHttpText : HttpText {

    override val stageRequest: String = "Network request"

    override val emptyUrl: String = "No server address is set yet"

    override fun contentTooLarge(limit: Long, url: String): String =
        "The response is over the limit of " + limit + " bytes: " + url

    override fun connectFailed(url: String, detail: String): String =
        "Could not connect to " + url + ": " + detail

    override fun notHttp(url: String): String = "This address is not http/https: " + url

    override val requestFailed: String = "The request failed"

    override fun retryHint(url: String): String =
        "Check the network and the download source settings, then try again. Address: " + url
}
