package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.BuildInfo
import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.modpack.ModpackExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.nio.charset.StandardCharsets

/**
 * 拿本地文件的 CurseForge 指纹去问「这是哪个项目的哪个文件」，问到就带回 (projectID, fileID)。
 *
 * 导出的 CurseForge 包靠它对上号：manifest.json 的 files 里只写 ID，导入方自己去下。
 * 和 Modrinth 那条路有一个根本区别 —— **CurseForge 的 API 要 Key**，而 Modrinth 不要。
 * Key 两条路：正式版由构建方以 AES-256-GCM 密文注入（[BuildInfo.cfApiKey]，明文不进包、
 * 不进仓库），开箱即用；孵化版与仓库源码恒为空串，Key 由用户自己填在「设置 → 下载设置」
 * 里，没填就整项功能关闭。曾经不做内置的理由是「内置 Key 会随源码一起公开」，密文注入后
 * 这条不再成立 —— 源码里依旧没有，只有包里有密文。
 *
 * 一条都没命中是正常结果（本地改过的 jar、自己编译的、非 CurseForge 来源），返回空表；
 * 网络或接口出错则抛 IOException。Key 不对（403）单独说一句，别让用户以为是网络问题。
 */
object CurseForgeLookup {

    /** Minecraft 在 CurseForge 里的游戏 ID，接口路径里写死这一个数。 */
    const val GAME_ID: Int = 432

    /**
     * 指纹反查接口。空壳发布包里是用户填的镜像根 + /v1/fingerprints/432，没填就是空串。
     *
     * GAME_ID 写死在路径里（CurseForge 只认 432 = Minecraft）；Kotlin 的 const 拼不了
     * 取值器，所以这里写成 val + getter，路径末尾仍与 GAME_ID 保持一致。
     */
    val FINGERPRINTS_URL: String
        get() = Endpoints.join(Endpoints.curseForge(), "/v1/fingerprints/" + GAME_ID)

    /** CurseForge 用这个头收 Key，名字不是 Authorization。 */
    const val API_KEY_HEADER: String = "x-api-key"

    /** 一次问多少个指纹。接口本身没写上限，一批 100 与检查更新那边保持同一个量级。 */
    const val LOOKUP_BATCH: Int = 100

    private const val CONNECT_TIMEOUT_MS: Int = 15_000
    private const val READ_TIMEOUT_MS: Int = 30_000

    /** 发请求走统一的那一层。 */
    private val http: Http = JvmHttp(
        userAgent = USER_AGENT,
        defaultConnectTimeoutMillis = CONNECT_TIMEOUT_MS,
        defaultReadTimeoutMillis = READ_TIMEOUT_MS,
    )
    private const val USER_AGENT: String =
        "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"

    private val JSON = Json { ignoreUnknownKeys = true }

    /**
     * 指纹 → (projectID, fileID)。
     *
     * 指纹是无符号 32 位，所以一律用 Long 装（Kotlin 的 Int 装不下 40 亿那种值）。
     */
    suspend fun lookup(
        apiKey: String,
        fingerprints: List<Long>,
        strings: UiStrings = UiStringsZhCn,
    ): Map<Long, Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isEmpty()) throw IOException(strings.curseNoKey)
            val clean = fingerprints.filter { it > 0L }.distinct()
            if (clean.isEmpty()) return@withContext emptyMap()
            val out = mutableMapOf<Long, Pair<Int, Int>>()
            for (batch in clean.chunked(LOOKUP_BATCH)) {
                out += parseMatches(post(key, requestBody(batch), strings))
            }
            out
        }

    /**
     * 到底用哪个 Key：包里注入的（正式版）优先，其次用户在设置里填的。
     * 每次现读不缓存，与 [io.github.huang404yan.platypus.core.engine.auth.ClientIds] 同一口径。
     */
    fun resolve(userValue: String): String {
        val builtin = BuildInfo.cfApiKey.trim()
        if (builtin.isNotEmpty()) return builtin
        return userValue.trim()
    }

    /** 给导出层用的适配器。网络错统一包成 IOException；取消原样上抛。 */
    fun asCurseLookup(apiKey: String, strings: UiStrings = UiStringsZhCn): ModpackExport.CurseLookup =
        ModpackExport.CurseLookup { fingerprints ->
            try {
                lookup(apiKey, fingerprints, strings)
            } catch (e: CancellationException) {
                throw e
            } catch (error: Exception) {
                throw IOException(error.message ?: strings.curseReasonMissing, error)
            }
        }

    /**
     * 请求体。指纹是数字，不能加引号 —— 加了 CurseForge 会当成字符串全部忽略，
     * 返回一个空列表，看起来像「一个都没认出来」。
     */
    fun requestBody(fingerprints: List<Long>): String =
        "{\"fingerprints\":[" + fingerprints.joinToString(",") + "]}"

    /**
     * 解析 exactMatches。
     *
     * 三个字段名是权威的（PCL 的源码里也是这么读的）：modId 是项目 ID、id 是文件 ID、
     * file.fileFingerprint 是我们送进去的那个指纹（用它把结果对回本地文件）。
     * 少任何一个字段的条目直接跳过 —— 拼不出 files[] 里的一项，留着只会让导入方困惑。
     */
    fun parseMatches(text: String): Map<Long, Pair<Int, Int>> {
        val root = runCatching { JSON.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return emptyMap()
        val data = root["data"] as? JsonObject ?: return emptyMap()
        val matches = data["exactMatches"] as? JsonArray ?: return emptyMap()
        val out = linkedMapOf<Long, Pair<Int, Int>>()
        for (element in matches) {
            val item = element as? JsonObject ?: continue
            val projectId = (item["modId"] as? JsonPrimitive)?.intOrNull ?: continue
            val fileId = (item["id"] as? JsonPrimitive)?.intOrNull ?: continue
            val file = item["file"] as? JsonObject
            val fingerprint = (file?.get("fileFingerprint") as? JsonPrimitive)?.longOrNull ?: continue
            if (projectId <= 0 || fileId <= 0 || fingerprint <= 0L) continue
            out[fingerprint] = projectId to fileId
        }
        return out
    }

    /** 填 Key 那一格的问题提示。返回 null 表示能用了。 */
    fun apiKeyProblem(raw: String, strings: UiStrings = UiStringsZhCn): String? {
        val key = raw.trim()
        if (key.isEmpty()) return null
        if (key.length < 16) return strings.curseKeyTooShort
        if (key.any { it.isWhitespace() }) return strings.curseKeyHasSpace
        return null
    }

    private suspend fun post(apiKey: String, body: String, strings: UiStrings): String {
        val url = FINGERPRINTS_URL
        if (url.isEmpty()) throw IOException(Endpoints.SHELL_HINT)
        val outcome = http.execute(
            HttpRequest(
                url = url,
                method = HttpMethod.POST,
                body = body,
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "Accept" to "application/json",
                    API_KEY_HEADER to apiKey,
                ),
                connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                readTimeoutMillis = READ_TIMEOUT_MS,
            ),
        )
        val response = when (outcome) {
            is Outcome.Ok -> outcome.value
            is Outcome.Failed ->
                throw IOException(strings.curseUnreachable(outcome.reason.message), outcome.reason.cause)
            Outcome.Cancelled -> throw CancellationException(strings.curseCancelled)
        }
        return when {
            response.ok -> response.text
            response.status == 403 -> throw IOException(strings.curseForbidden)
            response.status == 429 -> throw IOException(strings.curseRateLimited)
            response.status >= 500 -> throw IOException(strings.curseServerError(response.status))
            else -> throw IOException(strings.curseBadResponse(response.status, response.text.take(200)))
        }
    }
}
