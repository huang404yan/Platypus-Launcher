package io.github.huang404yan.platypus.core.engine.news

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull

/**
 * 文本翻译能力，由调用方注入实现（H15）。
 *
 * 接口只收明文与目标语言，不碰账号、本机路径或设备信息：调用方只该把公开文本交给它。
 * 失败或取消由 [Outcome] 表达，调用方据此回退原文；翻译不是启动游戏的依赖。
 */
interface TranslateService {

    /** 把 [text] 译成 [targetLanguage]（BCP-47 主语言标签，如 `zh` / `en`）。 */
    suspend fun translate(text: String, targetLanguage: String): Outcome<String>
}

/**
 * HTTP 翻译服务：向可配置端点 POST 一段 JSON，返回译文。
 *
 * 默认端点按 MCIM 类第三方服务的惯例给出，**未经实测**：公开资料里能核实到的 MCIM
 * 翻译路由只面向 Modrinth 简介（`/translate/modrinth?project_id=`），没有查到适用于
 * 任意新闻文本的接口。因此这里把端点做成可配置，请求按常见的 LibreTranslate 兼容格式发送
 * (`q` / `source` / `target` / `format`)，响应兼容读取 `translatedText` / `translated` / `text`。
 * 默认关的翻译开关由调用方把关，开关关着时根本不会构造请求。
 */
class HttpTranslateService(
    endpoint: String = DEFAULT_ENDPOINT,
    private val http: Http = JvmHttp(userAgent = USER_AGENT),
    private val sourceLanguage: String = SOURCE_LANGUAGE,
) : TranslateService {

    private val endpoint: String = endpoint.trim().ifBlank { DEFAULT_ENDPOINT }

    override suspend fun translate(text: String, targetLanguage: String): Outcome<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Outcome.Ok(text)
        val body = buildJsonObject {
            put("q", JsonPrimitive(trimmed))
            put("source", JsonPrimitive(sourceLanguage))
            put("target", JsonPrimitive(targetLanguage.trim()))
            put("format", JsonPrimitive("text"))
        }.toString()
        val outcome = http.execute(
            HttpRequest(
                url = endpoint,
                method = HttpMethod.POST,
                body = body,
                headers = mapOf(
                    "Accept" to "application/json",
                    "Content-Type" to "application/json",
                ),
                connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                readTimeoutMillis = READ_TIMEOUT_MS,
            ),
        )
        val response = when (outcome) {
            is Outcome.Ok -> outcome.value
            is Outcome.Failed -> return outcome
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        if (!response.ok) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE,
                    message = "translate HTTP " + response.status,
                ),
            )
        }
        val translated = parseTranslated(response.text)
        return if (translated == null) {
            Outcome.Failed(FailureReason(stage = STAGE, message = "translate response has no text"))
        } else {
            Outcome.Ok(translated)
        }
    }

    companion object {
        /** 翻译请求的步骤名（失败时写进 FailureReason，不上界面）。 */
        const val STAGE: String = "translate"

        /** 内置默认端点，未经实测；设置里可以覆盖。 */
        const val DEFAULT_ENDPOINT: String = "https://mod.mcimirror.top/translate"

        /** 新闻原文是英文，让服务自己判断源语言。 */
        const val SOURCE_LANGUAGE: String = "auto"

        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private val USER_AGENT: String = "PlatypusLauncher/0.1 (+" + Brand.HOMEPAGE + ")"

        internal fun parseTranslated(raw: String): String? {
            val obj = runCatching { Json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
                ?: return null
            return listOf("translatedText", "translated", "text")
                .firstNotNullOfOrNull { key ->
                    (obj[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                }
        }
    }
}
