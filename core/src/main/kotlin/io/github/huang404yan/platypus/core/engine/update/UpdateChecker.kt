package io.github.huang404yan.platypus.core.engine.update

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.Endpoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlin.coroutines.cancellation.CancellationException

/** 一个发布包里能下载的东西。 */
data class ReleaseAsset(
    val name: String,
    val size: Long = 0L,
    val downloadUrl: String,
) {
    /** 小写扩展名（不含点）。 */
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
}

/** GitHub 上的一个 Release。 */
data class ReleaseInfo(
    val tagName: String,
    val name: String = "",
    val body: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val publishedAt: String = "",
    val htmlUrl: String = "",
    val assets: List<ReleaseAsset> = emptyList(),
) {
    /** tag 去掉前缀 v 之后的版本号。 */
    val version: String get() = tagName.trim().removePrefix("v").removePrefix("V")

    /** 这个包里第一个扩展名匹配的资产。 */
    fun assetWith(extension: String): ReleaseAsset? {
        val wanted = extension.trim().removePrefix(".").lowercase()
        return assets.firstOrNull { it.extension == wanted }
    }
}

/** 一次检查的结果。 */
data class UpdateCheckResult(
    val currentVersion: String,
    /** 比自己新的那个发布；没有更新的就是 null。 */
    val latest: ReleaseInfo? = null,
    /** 候选里最新的一个（可能等于当前版本，也可能没有）。 */
    val newestSeen: ReleaseInfo? = null,
    /**
     * 最新版 .zip 在官方 SHA256SUMS.txt 里的哈希；清单拉不到或没对上文件就为 null。
     * 只拿来给用户和官方公布值对账 —— 这里不装包，也不拿它自动校验任何东西。
     */
    val zipSha256: String? = null,
) {
    val hasUpdate: Boolean get() = latest != null
}

/**
 * 检查 GitHub 上有没有比自己新的版本。
 *
 * **只检查、不自动下载替换。** 自己替换正在运行的 exe 要处理文件占用、签名、
 * 半途失败回滚，失败了用户手里就是一个打不开的启动器 —— 这属于「宁可让他手动点两次，
 * 也不要替他冒险」的事。所以这里只回答「有没有新版、是哪一版、说明写在哪」，
 * 真正的安装交给用户点那个链接。
 *
 * 通道规则：孵化版（版本号带 -preview）才看 Pre-release，正式版不看。
 * 反过来把 Pre-release 推给正式版用户，等于让稳定版的人天天收到实验包提醒。
 */
object UpdateChecker {

    const val REPOSITORY: String = "huang404yan/Platypus-Launcher"

    /**
     * 一次拿 30 条：一个通道一年也发不到这么多，够挑最新了。
     *
     * 空壳包里是用户填的镜像根 + 同一段路径，没填就是空串 —— 检查更新会直接失败，
     * 但那只影响「有没有新版」的提示，不影响启动与游戏。
     */
    val RELEASES_URL: String
        get() = Endpoints.join(
            Endpoints.gitHubApi(),
            "/repos/" + REPOSITORY + "/releases?per_page=30",
        )

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private val USER_AGENT: String = "PlatypusLauncher/0.1 (+" + Brand.HOMEPAGE + ")"

    /** 发请求走统一的那一层。 */
    private val http: Http = JvmHttp(userAgent = USER_AGENT)

    /**
     * 拉一个仓库的全部 Release 并挑出比 [currentVersion] 新的那个。
     *
     * 失败返 [Outcome.Failed]，不抛异常：三处调用点全在界面上，而且都是「进页面自动查一次」，
     * 它们要的是一个能直接显示的原因，不是一个要 catch 的异常。
     * 「检查失败」与「已经是最新」仍然是两件必须分清的事 —— [Outcome.Ok] 里 latest 为 null
     * 才是「已是最新」，[Outcome.Failed] 一律是「这次没查成」。
     *
     * 取消原样抛 [CancellationException]，不折成 [Outcome.Cancelled]：用户切走页面不是一次失败。
     */
    suspend fun check(
        currentVersion: String = Brand.version,
        url: String = RELEASES_URL,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<UpdateCheckResult> = withContext(Dispatchers.IO) {
        val body = when (val fetched = fetch(url, strings)) {
            is Outcome.Ok -> fetched.value
            is Outcome.Failed -> return@withContext fetched
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }
        val releases = parseReleases(body)
        val newest = pickNewest(releases, currentVersion)
        val latest = newest?.takeIf { compareVersions(it.version, currentVersion) > 0 }
        // 哈希清单拉取失败不算失败：更新提示照常，只是哈希区显示「暂无」。
        // 已是最新时也拉：对账目标退到候选里最新的那个发布（通常就是自己这版），
        // 否则 UpToDate 分支的哈希区永远是「暂无」，摆出来也没有意义。
        val zipSha256 = (latest ?: newest)?.let { fetchZipSha256(it) }
        Outcome.Ok(
            UpdateCheckResult(
                currentVersion = currentVersion,
                latest = latest,
                newestSeen = newest,
                zipSha256 = zipSha256,
            ),
        )
    }

    /** GitHub 的 Release 数组。字段名与 API 一致，别的字段一律忽略。 */
    fun parseReleases(text: String): List<ReleaseInfo> {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonArray
            ?: return emptyList()
        return root.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            ReleaseInfo(
                tagName = tag,
                name = obj["name"]?.jsonPrimitive?.contentOrNull ?: "",
                body = obj["body"]?.jsonPrimitive?.contentOrNull ?: "",
                prerelease = obj["prerelease"]?.jsonPrimitive?.booleanOrNull ?: false,
                draft = obj["draft"]?.jsonPrimitive?.booleanOrNull ?: false,
                publishedAt = obj["published_at"]?.jsonPrimitive?.contentOrNull ?: "",
                htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull ?: "",
                assets = (obj["assets"] as? JsonArray)?.mapNotNull { item ->
                    val asset = item as? JsonObject ?: return@mapNotNull null
                    val assetName = asset["name"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val download = asset["browser_download_url"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    ReleaseAsset(
                        name = assetName,
                        size = asset["size"]?.jsonPrimitive?.longOrNull ?: 0L,
                        downloadUrl = download,
                    )
                }.orEmpty(),
            )
        }
    }

    /**
     * 解析 GNU sha256sum 格式的清单文本：`<64 位十六进制> <文件名>`（hash 后是两个空格、
     * 或一个空格加 `*`）。缺文件名、hash 不是 64 位十六进制的坏行直接跳过，
     * 一行坏了不能把整份清单作废。
     */
    fun parseSha256Sums(text: String): Map<String, String> {
        val validHash = Regex("^[0-9a-fA-F]{64}$")
        val result = mutableMapOf<String, String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val split = line.indexOfFirst { it.isWhitespace() }
            if (split <= 0) continue
            val hash = line.substring(0, split)
            val name = line.substring(split + 1).trim().removePrefix("*").trim()
            if (!validHash.matches(hash) || name.isEmpty()) continue
            result[name] = hash.lowercase()
        }
        return result
    }

    /**
     * 拉 [release] 的 SHA256SUMS 附件并取出 .zip 的哈希。
     * 任何一步拿不到（没挂附件、网络坏了、里面没有 zip 条目）都返回 null，
     * 让界面显示「暂无校验清单」，而不是把检查更新判成失败。
     */
    private suspend fun fetchZipSha256(release: ReleaseInfo): String? {
        val sumsUrl = release.assets
            .firstOrNull {
                it.name.equals("SHA256SUMS.txt", ignoreCase = true) ||
                    it.name.equals("SHA256SUMS", ignoreCase = true)
            }
            ?.downloadUrl
            ?: return null
        val text = try {
            val outcome = http.execute(
                HttpRequest(
                    url = sumsUrl,
                    headers = mapOf("Accept" to "text/plain"),
                    connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                    readTimeoutMillis = READ_TIMEOUT_MS,
                ),
            )
            val response = (outcome as? Outcome.Ok)?.value ?: return null
            if (!response.ok) return null
            response.text
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 网络层抛错（DNS 断连等）与 Outcome.Failed 同义：拿不到校验和，不判更新。
            return null
        }
        val sums = parseSha256Sums(text)
        val zipName = release.assetWith("zip")?.name
        return zipName?.let { sums[it] }
            ?: sums.entries.firstOrNull { it.key.endsWith(".zip", ignoreCase = true) }?.value
    }

    /**
     * 从一堆发布里挑出这个通道上最新的一个。
     *
     * 跳过草稿（那是还没发出去的）；[includePrerelease] 为 false 时也跳过 Pre-release。
     * 版本号认不出来的（比如 tag 写的是日期）直接跳过，比错认成「有新版」强。
     */
    fun pickNewest(
        releases: List<ReleaseInfo>,
        currentVersion: String,
        includePrerelease: Boolean = currentVersion.contains("-preview"),
    ): ReleaseInfo? = releases
        .asSequence()
        .filter { !it.draft }
        .filter { includePrerelease || !it.prerelease }
        .filter { it.version.firstOrNull()?.isDigit() == true }
        .maxWithOrNull { left, right -> compareVersions(left.version, right.version) }

    /**
     * 比较两个版本号：负数表示 [left] 更旧，0 表示相同，正数表示更新。
     *
     * 规则按 0.x-preview.N 这套实际在用的号来：先比点分的数字段，位数不够的补 0；
     * 数字段一样时，**没有预发布后缀的更大**（0.8.0 > 0.8.0-preview.20）；
     * 两边都有后缀就按 token 逐段比，都是数字按数值比，否则按字符串比；
     * 一边 token 用完了算更小（preview < preview.1）。
     */
    fun compareVersions(left: String, right: String): Int {
        val a = splitVersion(left)
        val b = splitVersion(right)
        val numberCount = maxOf(a.numbers.size, b.numbers.size)
        for (index in 0 until numberCount) {
            val diff = a.numbers.getOrElse(index) { 0 }.compareTo(b.numbers.getOrElse(index) { 0 })
            if (diff != 0) return diff
        }
        val leftTail = a.tail
        val rightTail = b.tail
        if (leftTail.isEmpty() && rightTail.isEmpty()) return 0
        // 正式版比同一号的预发布版新。
        if (leftTail.isEmpty()) return 1
        if (rightTail.isEmpty()) return -1
        val tailCount = minOf(leftTail.size, rightTail.size)
        for (index in 0 until tailCount) {
            val diff = compareToken(leftTail[index], rightTail[index])
            if (diff != 0) return diff
        }
        return leftTail.size.compareTo(rightTail.size)
    }

    private fun compareToken(left: String, right: String): Int {
        val leftNumber = left.toIntOrNull()
        val rightNumber = right.toIntOrNull()
        return if (leftNumber != null && rightNumber != null) {
            leftNumber.compareTo(rightNumber)
        } else {
            left.compareTo(right)
        }
    }

    private data class VersionParts(val numbers: List<Int>, val tail: List<String>)

    private fun splitVersion(raw: String): VersionParts {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        if (cleaned.isEmpty()) return VersionParts(emptyList(), emptyList())
        val core = cleaned.substringBefore('-')
        val rest = if (cleaned.contains('-')) cleaned.substringAfter('-') else ""
        val numbers = core.split('.').map { it.toIntOrNull() ?: 0 }
        val tail = if (rest.isBlank()) {
            emptyList()
        } else {
            rest.split('.', '-', '_').filter { it.isNotBlank() }
        }
        return VersionParts(numbers, tail)
    }

    /**
     * 拉 GitHub 的 Release 列表。
     *
     * 404 / 403 / 429 的文案是分开的，因为对用户是三件不同的事：仓库没了、被限流了、
     * 别的失败。混成一句「检查更新失败」的话，用户除了再点一次没有别的办法。
     * 三种都给 hint：那一句是「下一步能做什么」，比状态码本身有用。
     */
    private suspend fun fetch(url: String, strings: UiStrings): Outcome<String> {
        if (url.isBlank()) {
            return Outcome.Failed(
                FailureReason(
                    stage = strings.updateStage,
                    message = strings.updateNoServiceAddress,
                    hint = Endpoints.SHELL_HINT,
                ),
            )
        }
        val outcome = http.execute(
            HttpRequest(
                url = url,
                headers = mapOf("Accept" to "application/vnd.github+json"),
                connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                readTimeoutMillis = READ_TIMEOUT_MS,
            ),
        )
        val response = when (outcome) {
            is Outcome.Ok -> outcome.value
            // 网络层的失败已经带着说清原因的一句话与建议，原样往上传，别在这里重写一遍
            is Outcome.Failed -> return outcome
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        if (response.ok) return Outcome.Ok(response.text)
        return Outcome.Failed(reasonOfStatus(response.status, strings))
    }

    /**
     * 一个非 2xx 的状态码该怎么说。抽出来是为了能单测 —— 这三句是用户唯一能看到的东西。
     *
     * 404 / 403 / 429 分开：对用户是三件不同的事（仓库地址不对 / 被限流 / 别的失败）。
     * 混成一句「检查更新失败」的话，用户除了再点一次没有别的办法。
     */
    internal fun reasonOfStatus(status: Int, strings: UiStrings = UiStringsZhCn): FailureReason = when (status) {
        404 -> FailureReason(
            stage = strings.updateStage,
            message = strings.updateRepoGoneMessage,
            hint = strings.updateRepoGoneHint,
        )
        403, 429 -> FailureReason(
            stage = strings.updateStage,
            message = strings.updateRateLimitedMessage(status),
            hint = strings.updateRateLimitedHint,
        )
        else -> FailureReason(
            stage = strings.updateStage,
            message = strings.updateUnexpectedMessage(status),
            hint = strings.updateUnexpectedHint,
        )
    }
}
