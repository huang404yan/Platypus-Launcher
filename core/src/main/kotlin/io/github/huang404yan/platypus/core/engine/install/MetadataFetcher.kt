package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.download.DownloadSources
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * 拉文本元数据：候选地址按偏好排序，同一轮内失败立刻换下一个地址；
 * 一轮全败只重试本轮里可重试的那些地址，确定性 4xx 不再重发。
 */
class MetadataFetcher(
    private val http: Http,
    private val connectTimeoutMillis: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMillis: Int = DEFAULT_READ_TIMEOUT_MS,
    // 整次拉取（含全部轮次与间隔）的硬上限。下面的单请求超时只能约束一次连接，
    // DNS 解析这类底层环节不在它们的保护之内；没有这条兜底，一次卡死的解析
    // 就能让界面停在「查询构建列表」上 indefinitely。超了就折成一句明确报错。
    private val totalTimeoutMillis: Long = DEFAULT_TOTAL_TIMEOUT_MS,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {

    suspend fun fetchText(
        urls: List<String>,
        strings: UiStrings = UiStringsZhCn,
        source: DownloadSource = DownloadSource.DEFAULT,
    ): String = fetchTextFrom(urls, strings, source).text

    /** 一次文本拉取的结果：实际命中哪个地址、文本是什么。要校验内容的调用方需要地址来决定这份文本可不可信。 */
    data class FetchedText(
        val url: String,
        val text: String,
    )

    suspend fun fetchTextFrom(
        urls: List<String>,
        strings: UiStrings = UiStringsZhCn,
        source: DownloadSource = DownloadSource.DEFAULT,
    ): FetchedText {
        if (!Endpoints.serviceReady()) throw IOException(Endpoints.SHELL_HINT)
        var active = DownloadSources.orderAll(urls, source)
        val tried = LinkedHashSet<String>()
        var lastFatalStatus = 0
        var round = 0
        val fetched: FetchedText? = try {
            withTimeout(totalTimeoutMillis) {
                // 命中的结果先落在局部变量里：for 循环里的 when 表达式值会被丢掉，
                // 必须显式接住再交给 lambda 返回。
                var hit: FetchedText? = null
                loop@ while (hit == null && active.isNotEmpty() && round < ROUNDS) {
                    val retry = mutableListOf<String>()
                    for (url in active) {
                        tried += url
                        when (val result = attempt(url, strings)) {
                            is Attempt.Ok -> {
                                hit = FetchedText(url, result.text)
                                break@loop
                            }
                            Attempt.Retryable -> retry += url
                            is Attempt.Fatal -> lastFatalStatus = result.status
                        }
                    }
                    round++
                    // 这轮没有命中：写回下一轮名单，while 头部的判断要用。
                    active = retry
                    if (active.isNotEmpty() && round < ROUNDS) pause(RETRY_PAUSE_MS)
                }
                hit
            }
        } catch (e: TimeoutCancellationException) {
            // 总预算耗尽：这不是取消，也不是哪个地址的问题，是整体等太久。说清这一点，
            // 让上层把它当一次普通失败处理（而不是当成用户取消吞掉）。
            throw IOException(strings.metadataFetchTimeout, e)
        }
        // 命中就交出去；没命中（withTimeout 的 lambda 只会以 null 结束）折成一次失败。
        if (fetched != null) return fetched
        // 全部失败时把最后一次确定性拒绝的 HTTP 状态带上：404（版本不存在）这类结果
        // 光看「拉取失败」猜不出来，看到 404 就知道该去核对这个地址对不对。
        val statusNote = if (lastFatalStatus > 0) " " + strings.fetchLastHttpStatus(lastFatalStatus) else ""
        throw IOException(strings.fetchAllFailed(tried.size, tried.joinToString(strings.listSeparator())) + statusNote)
    }

    private suspend fun attempt(url: String, strings: UiStrings): Attempt {
        val request = HttpRequest(
            url = url,
            connectTimeoutMillis = connectTimeoutMillis,
            readTimeoutMillis = readTimeoutMillis,
        )
        return when (val outcome = http.execute(request)) {
            is Outcome.Ok -> {
                val response = outcome.value
                when {
                    response.ok -> Attempt.Ok(response.text)
                    response.status == 408 || response.status == 425 || response.status == 429 -> Attempt.Retryable
                    response.status in 500..599 -> Attempt.Retryable
                    else -> Attempt.Fatal(response.status)
                }
            }
            is Outcome.Failed -> Attempt.Retryable
            Outcome.Cancelled -> throw CancellationException(strings.metadataFetchCancelled)
        }
    }

    private sealed interface Attempt {
        data class Ok(val text: String) : Attempt
        data object Retryable : Attempt
        /** 确定性拒绝（403/404 这类）：带着状态码走，全败时能说清对面到底回了什么。 */
        data class Fatal(val status: Int) : Attempt
    }

    companion object {
        const val ROUNDS = 2
        const val RETRY_PAUSE_MS = 350L
        const val DEFAULT_CONNECT_TIMEOUT_MS = 10_000
        const val DEFAULT_READ_TIMEOUT_MS = 30_000
        // 两轮最坏 2 × (连接超时 + 读超时) + 重试间隔 ≈ 80s，留一点余量。
        const val DEFAULT_TOTAL_TIMEOUT_MS = 90_000L
    }
}