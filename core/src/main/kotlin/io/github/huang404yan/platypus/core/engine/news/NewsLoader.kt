package io.github.huang404yan.platypus.core.engine.news

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * 去官方内容站把新闻拉回来并解析。
 *
 * **只读，不缓存到磁盘。** 新闻是「今天有什么」的展示，不是游戏能不能启动的依赖；
 * 存一份在本地的代价是：断网时把三天前说过的话当最新消息摆出来，比空着更误导。
 * 拉不到就照实说拉不到，页面留一个重试按钮。
 */
object NewsLoader {

    /**
     * 失败时记录的「卡在哪一步」。
     *
     * 语言无关的标识：界面另有一层话术，这里只用于日志与比较。
     */
    private const val STAGE_REQUEST = "news"

    private const val CONNECT_TIMEOUT_MS = 10_000

    /** 一张配图最多这么多字节。见 [image] 里的说明。 */
    private const val MAX_IMAGE_BYTES: Long = 2L * 1024 * 1024
    private const val READ_TIMEOUT_MS = 15_000
    private val USER_AGENT: String = "PlatypusLauncher/0.1 (+" + Brand.HOMEPAGE + ")"

    private val http: Http = JvmHttp(userAgent = USER_AGENT)

    /** 新闻 json 的完整地址；空壳包没填镜像根时是空串。 */
    val FEED_URL: String
        get() = Endpoints.join(Endpoints.launcherContent(), NewsFeed.NEWS_PATH)

    /**
     * 拉一次。
     *
     * 失败返 [Outcome.Failed]，不抛异常 —— 调用点在界面上，它要的是能直接显示的一句话。
     * 取消原样抛 [CancellationException]：用户切走页面不是一次失败。
     */
    suspend fun load(url: String = FEED_URL, strings: UiStrings = UiStringsZhCn): Outcome<NewsSnapshot> =
        withContext(Dispatchers.IO) {
        if (url.isBlank()) {
            return@withContext Outcome.Failed(
                FailureReason(
                    stage = STAGE_REQUEST,
                    message = strings.newsNoServiceAddress,
                    hint = Endpoints.SHELL_HINT,
                ),
            )
        }
        val outcome = http.execute(
            HttpRequest(
                url = url,
                headers = mapOf("Accept" to "application/json"),
                connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                readTimeoutMillis = READ_TIMEOUT_MS,
            ),
        )
        val response = when (outcome) {
            is Outcome.Ok -> outcome.value
            // 网络层已经把原因与下一步说清了，原样往上传，别在这里重写一句更含糊的
            is Outcome.Failed -> return@withContext outcome
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }
        if (!response.ok) {
            return@withContext Outcome.Failed(reasonOfStatus(response.status, strings))
        }
        Outcome.Ok(NewsFeed.parse(response.text, strings = strings))
    }

    /**
     * 拉一张配图。
     *
     * 只给新闻列表用，所以上限压得比图标宽、比 jar 紧：一张新闻配图超过 2 MB 就该怀疑
     * 地址给错了 —— 把它整份读进内存再交给图片解码器，等来的只会是 OutOfMemory。
     *
     * 失败返回 null 而不是 Outcome：调用点在列表里，画不出图就画占位，
     * 一条配图没下来不该在页面上多一行红字。
     */
    suspend fun image(url: String): ByteArray? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        val outcome = http.download(
            HttpRequest(
                url = url,
                connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                readTimeoutMillis = READ_TIMEOUT_MS,
            ),
            maxBytes = MAX_IMAGE_BYTES,
        )
        val binary = (outcome as? Outcome.Ok)?.value ?: return@withContext null
        if (!binary.ok || binary.bytes.isEmpty()) return@withContext null
        binary.bytes
    }

    /**
     * 一个非 2xx 的状态码该怎么说。
     *
     * 抽出来是为了能单测 —— 这三句是用户唯一能看到的东西。
     */
    internal fun reasonOfStatus(status: Int, strings: UiStrings = UiStringsZhCn): FailureReason = when (status) {
        404 -> FailureReason(
            stage = STAGE_REQUEST,
            message = strings.newsGoneMessage,
            hint = strings.newsGoneHint,
        )
        403, 429 -> FailureReason(
            stage = STAGE_REQUEST,
            message = strings.newsBlockedMessage(status),
            hint = strings.newsRetryHint,
        )
        in 500..599 -> FailureReason(
            stage = STAGE_REQUEST,
            message = strings.newsServerErrorMessage(status),
            hint = strings.newsNotOurFaultHint,
        )
        else -> FailureReason(
            stage = STAGE_REQUEST,
            message = strings.newsUnexpectedStatusMessage(status),
            hint = strings.newsIgnoreHint,
        )
    }
}
