package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import java.io.IOException

/**
 * 直接对 Modrinth 发 HTTP 的两个小函数。

 * 为什么单独有这个文件：[ModrinthMeta] 只拼地址、只解析文本，不碰网络；网络这段以前住在
 * 旧的 `ModInstaller` 里，导致「想查一次 Modrinth」就得先认一个安装器。搬出来之后，
 * 搜索、升级检查、冲突检查、整合包浏览各自直接用它，删掉安装器也不牵连它们。

 * 2026-11-24 起它不再自己碰 `HttpURLConnection`，改走 [Http]。所以这里只剩下
 * 「Modrinth 这个站要怎么问」：问哪个地址、要什么头、非 2xx 说什么话。
 * 换传输层（比如换成平台自带的实现）只动 [JvmHttp] 一处，这里不用改。
 */
internal object ModrinthHttp {

    private val http: Http = JvmHttp()

    /**
     * POST 一小段 JSON 并读回文本。
     *
     * 只有 `/version_files` 用它：Modrinth 的反查接口是 POST，且请求体就是一串 sha1，
     * 用不到完整的序列化框架。响应体大小有限（只回命中的那些），30 秒读超时够。
     */
    suspend fun postJson(url: String, body: String, strings: UiStrings = UiStringsZhCn): String {
        // 空壳包没填镜像根时 url 是空串，直接给中文说明，不要拿空地址去发请求。
        if (url.isBlank()) throw IOException(Endpoints.SHELL_HINT)
        val outcome = http.execute(
            HttpRequest(
                url = url,
                method = HttpMethod.POST,
                body = body,
                headers = mapOf(
                    "Accept" to "application/json",
                    "Content-Type" to "application/json",
                ),
            ),
        )
        return text(url, outcome, strings)
    }

    suspend fun fetchText(url: String, strings: UiStrings = UiStringsZhCn): String {
        if (url.isBlank()) throw IOException(Endpoints.SHELL_HINT)
        val outcome = http.execute(
            HttpRequest(
                url = url,
                method = HttpMethod.GET,
                headers = mapOf("Accept" to "application/json"),
            ),
        )
        return text(url, outcome, strings)
    }

    /**
     * 把 [Outcome] 翻回「抛 IOException」。
     *
     * 为什么还抛：这里的历史调用方（[ModrinthSource]、依赖求解、升级检查）本来就是
     * try/catch IOException 的形状，一次改到底会把六七个文件的错误处理同时动掉。
     * 先把传输层收成一处，形状的改造留给各自那条链路 —— 到这里之前没有第六种写法。
     */
    private fun text(
        url: String,
        outcome: Outcome<io.github.huang404yan.platypus.core.contract.http.HttpResponse>,
        strings: UiStrings,
    ): String {
        return when (outcome) {
            is Outcome.Ok -> {
                val response = outcome.value
                if (!response.ok) throw IOException(strings.modrinthHttpStatus(response.status, url))
                response.text
            }
            is Outcome.Failed -> throw IOException(outcome.reason.message, outcome.reason.cause)
            Outcome.Cancelled -> throw kotlinx.coroutines.CancellationException(strings.modrinthRequestCancelled)
        }
    }
}
