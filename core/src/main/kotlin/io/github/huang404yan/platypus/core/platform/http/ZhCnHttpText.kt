package io.github.huang404yan.platypus.core.platform.http

import io.github.huang404yan.platypus.core.contract.http.HttpText

/** 中文那一份。也是 [HttpTextProvider] 在端上装之前用的默认值。 */
object ZhCnHttpText : HttpText {

    override val stageRequest: String = "访问网络"

    override val emptyUrl: String = "还没有填服务地址"

    override fun contentTooLarge(limit: Long, url: String): String =
        "内容超过上限（" + limit + " 字节）：" + url

    override fun connectFailed(url: String, detail: String): String =
        "连不上 " + url + "：" + detail

    override fun notHttp(url: String): String = "这个地址不是 http/https：" + url

    override val requestFailed: String = "请求失败"

    override fun retryHint(url: String): String =
        "检查网络与下载源设置后重试。地址：" + url
}
