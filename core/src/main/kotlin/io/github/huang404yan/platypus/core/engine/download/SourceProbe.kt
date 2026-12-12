package io.github.huang404yan.platypus.core.engine.download

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * 在一条地址上实测一次：拿到多少字节、花了多少毫秒。
 *
 * 记的是「这一次」而不是长期成绩：镜像会按 IP 限速，早上与晚间的结果能差十倍，
 * 把历史平均存下来反而会骗人。用户点一次测速看一次，就够用了。
 */
data class ProbeResult(
    val url: String,
    val millis: Long,
    val bytes: Long,
    val error: String? = null,
) {
    val ok: Boolean get() = error == null

    /** 每秒多少字节。没读到东西或没花时间时为 0，界面据此不画速度。 */
    val bytesPerSecond: Long
        get() = if (!ok || bytes <= 0L) 0L else bytes * 1000L / millis.coerceAtLeast(1L)
}

/**
 * 下载源测速。
 *
 * 为什么需要它：默认源是「优先国内镜像」，但不是每台机器、每个时段镜像都快 ——
 * 实测过镜像对本机 IP 短时限速之后，同一地址能从 8 秒掉到 200 毫秒。用户感觉「下载慢」
 * 时，能自己点一下看当前哪条路真的快，比在设置里盲试两个选项有用。
 *
 * 只读一小段：取 [DEFAULT_BYTES] 就断开。整份清单也就几百 KB，读全了既慢又没必要 ——
 * 要比较的是「这两条路的响应速度」，不是「这个文件能不能下完」。
 *
 * 2026-11-24 起不再自己碰 `HttpURLConnection`，改走 [Http.probe]（读够就断开的那一条）。
 * 换传输层只动 platform 里那个实现，这里不用改。
 */
class SourceProbe(
    private val http: Http = JvmHttp(userAgent = USER_AGENT),
) {

    /**
     * 并发测这几条地址。
     *
     * 并发而不是依次测：依次测的话第一条卡满 6 秒超时，后面几条还没开始，用户以为点了没反应。
     * 返回顺序与传入顺序一致 —— 界面按「官方源 / 镜像」两行摆，不能因为谁先返回就换位置。
     */
    suspend fun probe(
        urls: List<String>,
        bytes: Int = DEFAULT_BYTES,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        strings: UiStrings = UiStringsZhCn,
    ): List<ProbeResult> = coroutineScope {
        urls.filter { it.isNotBlank() }.distinct()
            .map { url -> async(Dispatchers.IO) { probeOne(url, bytes, timeoutMs, strings) } }
            .awaitAll()
    }

    private suspend fun probeOne(url: String, bytes: Int, timeoutMs: Int, strings: UiStrings): ProbeResult {
        val startedAt = System.nanoTime()
        fun elapsed(): Long = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
        val request = HttpRequest(
            url = url,
            method = HttpMethod.GET,
            headers = mapOf(
                // gzip 会让 Range 的偏移对不上，也把「读了多少字节」算歪
                "Accept-Encoding" to "identity",
                "Range" to "bytes=0-" + (bytes - 1),
            ),
            // 测速是给人看的，卡住十几秒不如早说「这条不通」，所以连读超时都用同一个数。
            connectTimeoutMillis = timeoutMs,
            readTimeoutMillis = timeoutMs,
        )
        return when (val outcome = http.probe(request, bytes.toLong())) {
            is Outcome.Ok -> {
                val reading = outcome.value
                if (reading.ok) {
                    ProbeResult(url, reading.millis, reading.bytes)
                } else {
                    // 非 2xx 是一次「正常读数」，但对测速来说就是「这条路上没东西」。
                    ProbeResult(url, reading.millis, 0L, "HTTP " + reading.status)
                }
            }
            is Outcome.Failed -> ProbeResult(url, elapsed(), 0L, outcome.reason.message)
            Outcome.Cancelled -> throw CancellationException(strings.sourceProbeCancelled)
        }
    }

    companion object {

        /** 每条地址读这么多字节就够判断快慢了。 */
        const val DEFAULT_BYTES: Int = 256 * 1024

        /** 单条地址的超时。测速是给人看的，卡住十几秒不如早说「这条不通」。 */
        const val DEFAULT_TIMEOUT_MS: Int = 6_000

        private const val USER_AGENT =
            "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"

        /** 这几条里最快的一条；一条都没测成都返回 null。 */
        fun fastest(results: List<ProbeResult>): ProbeResult? =
            results.filter { it.ok && it.bytesPerSecond > 0L }.maxByOrNull { it.bytesPerSecond }

        /**
         * 按实测结果推荐一个源偏好。
         *
         * 最快的那条是镜像就选「优先国内镜像」，是官方就选「官方源优先」——
         * 正好对应设置里那两个选项，用户点一下就能把结论落成设置，不用自己对着数字想该点哪个。
         */
        fun suggestedSource(results: List<ProbeResult>): DownloadSource? {
            val best = fastest(results) ?: return null
            return if (DownloadSources.isMirror(best.url)) DownloadSource.MIRROR else DownloadSource.AUTO
        }

        /** 一行话：这条地址测出了什么。 */
        fun describe(result: ProbeResult, strings: UiStrings = UiStringsZhCn): String {
            if (!result.ok) {
                return strings.sourceProbeFailed(result.error ?: strings.sourceProbeUnknownReason)
            }
            if (result.bytes <= 0L) return strings.sourceProbeNoData
            return strings.sourceProbeReading(
                formatBytes(result.bytes),
                formatMillis(result.millis, strings),
                formatBytes(result.bytesPerSecond),
            )
        }

        private fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> bytes.toString() + " B"
            bytes < 1024L * 1024L -> String.format(java.util.Locale.ROOT, "%.1f KB", bytes / 1024.0)
            else -> String.format(java.util.Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0))
        }

        private fun formatMillis(millis: Long, strings: UiStrings): String =
            if (millis < 1000L) {
                strings.sourceProbeMillis(millis)
            } else {
                strings.sourceProbeSeconds(String.format(java.util.Locale.ROOT, "%.1f", millis / 1000.0))
            }
    }
}