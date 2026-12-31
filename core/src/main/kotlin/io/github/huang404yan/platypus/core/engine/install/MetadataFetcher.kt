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

/**
 * 拉文本元数据：候选地址按偏好排序，同一轮内失败立刻换下一个地址；
 * 一轮全败只重试本轮里可重试的那些地址，确定性 4xx 不再重发。
 */
class MetadataFetcher(
    private val http: Http,
    private val connectTimeoutMillis: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMillis: Int = DEFAULT_READ_TIMEOUT_MS,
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

    /** 与 [fetchText] 相同的地址轮换与重试逻辑，只是把实际命中的地址一并带回来。 */
    suspend fun fetchTextFrom(
        urls: List<String>,
        strings: UiStrings = UiStringsZhCn,
        source: DownloadSource = DownloadSource.DEFAULT,
    ): FetchedText {
        if (!Endpoints.serviceReady()) throw IOException(Endpoints.SHELL_HINT)
        var active = DownloadSources.orderAll(urls, source)
        val tried = LinkedHashSet<String>()
        var round = 0
        while (active.isNotEmpty() && round < ROUNDS) {
            val retry = mutableListOf<String>()
            for (url in active) {
                tried += url
                when (val result = attempt(url, strings)) {
                    is Attempt.Ok -> return FetchedText(url, result.text)
                    Attempt.Retryable -> retry += url
                    Attempt.Fatal -> Unit
                }
            }
            active = retry
            round++
            if (active.isNotEmpty() && round < ROUNDS) pause(RETRY_PAUSE_MS)
        }
        throw IOException(strings.fetchAllFailed(tried.size, tried.joinToString(strings.listSeparator())))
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
                    else -> Attempt.Fatal
                }
            }
            is Outcome.Failed -> Attempt.Retryable
            Outcome.Cancelled -> throw CancellationException(strings.metadataFetchCancelled)
        }
    }

    private sealed interface Attempt {
        data class Ok(val text: String) : Attempt
        data object Retryable : Attempt
        data object Fatal : Attempt
    }

    companion object {
        const val ROUNDS = 2
        const val RETRY_PAUSE_MS = 350L
        const val DEFAULT_CONNECT_TIMEOUT_MS = 10_000
        const val DEFAULT_READ_TIMEOUT_MS = 30_000
    }
}
