package io.github.huang404yan.platypus.core.contract.http

import io.github.huang404yan.platypus.core.contract.Outcome

/**
 * 发一次 HTTP 请求的能力。
 *
 * 为什么要在契约层有这一条：改这次之前，全仓有 14 个文件各自 new 了一遍
 * `HttpURLConnection`，超时、UA、要不要跟随重定向、出错说什么话，各写各的。
 * 于是「改一个超时」要在 14 个地方找，「为什么这台机器上搜不到模组」要逐个排查。
 * 收成一条接口之后，engine 里只剩「拼地址、解析结果」，碰网络的只有 platform 里
 * 那一个实现。
 *
 * 三条约定：
 * 1. **不抛异常**。连不上、超时、非 2xx、读不出内容，一律 [Outcome.Failed]，
 *    理由写在 [io.github.huang404yan.platypus.core.contract.FailureReason] 里。
 * 2. **取消要冒出去**。用户点了取消就让 `CancellationException` 一路往上抛，
 *    不要包成 [Outcome.Cancelled] —— 那会让上层以为「请求做完了」。
 * 3. **不重试**。重试策略属于调用方（下载器有它自己的重试与换源逻辑），
 *    这一层发一次就是一次。
 */
interface Http {

    /** 发一次请求。实现要自己切到 IO 上，调用方不必包 `withContext`。 */
    suspend fun execute(request: HttpRequest): Outcome<HttpResponse>

    /**
     * 下载一份**二进制**内容（图片、jar、压缩包）。
     *
     * 为什么不在 [execute] 里返回字节：绝大多数调用要的是文本（JSON、清单、sha1 文件），
     * 每次都把整个响应体读成 ByteArray 再转字符串没意义。分开之后，[execute] 的返回
     * 可以放心地当成「一份文本」，而这里可以带上限。
     *
     * @param maxBytes 超过就中断并返回 [Outcome.Failed]，0 表示由实现决定上限。
     *   这条参数存在的理由很实在：模组图标的缓存路径必须能挡住「一个 2 GB 的 URL」。
     */
    suspend fun download(request: HttpRequest, maxBytes: Long = 0L): Outcome<HttpBinary>

    /**
     * 读一小段就断开，用来测速。
     *
     * 为什么不能复用上面两个：**要的是「响应有多快」，不是「文件能不能下完」**。
     * [execute] 会把整份响应体读成文本，[download] 会把整份读成字节数组 ——
     * 为了判断「这条镜像此刻快不快」而拉完几百 KB 到几十 MB，测出来的就是带宽而不是响应。
     * 所以这一条必须在读够 [maxBytes] 之后**停手并断开**，不能读完再截断。
     *
     * 与 [execute] 一致的两条：**非 2xx 也是 [Outcome.Ok]**（测速时看到 404 是信息，不是故障，
     * 实现不必读错误页，把 [ProbeReading.bytes] 留成 0 即可）；**不抛异常、不重试**。
     *
     * @param maxBytes 最多读这么多字节。传 0 表示由实现决定上限，但那样就退化成下载了，别传 0。
     */
    suspend fun probe(request: HttpRequest, maxBytes: Long): Outcome<ProbeReading>

    /**
     * 边收边交出去，不把整份攒在内存里。
     *
     * 前三条都是「把结果整个拿回来」：文本、字节数组、一个读数。下载器不能这么用 ——
     * 一个四十兆的 jar 攒成 ByteArray 再写盘，峰值内存翻倍，而且中途断了就得从头再来。
     * 这一条把响应体切成块交出去，调用方边收边落盘、边算摘要、边报进度。
     *
     * 两段回调对应 HTTP 自己的两段结构，不是为了凑参数：
     * - [onStart] 在**拿到响应头之后、读第一个字节之前**调用，给它状态码与响应头。
     *   返回 `false` 表示「不用读了」，实现立刻断开并返回 —— 断点续传发现服务器给的起点
     *   与本地对不上时就是这样停的。
     * - [onChunk] 每收到一块调一次，返回 `false` 表示「够了，停手」—— 分段下载读满自己
     *   那一段就停，不必等对端把剩下的发完。
     *
     * 这两条回调里**抛出的异常会原样穿过这一层**，不包成 [Outcome.Failed]。
     * 回调里的失败是调用方自己的事（写盘满了、摘要算错了），包成 Failed 会让它把
     * 「磁盘满了」当成「网络不行」，去重试一个永远不会成功的地址。
     *
     * [onChunk] 收到的数组**会被复用**，要在回调之外留住内容就自己复制一份。
     *
     * 非 2xx 时不会调 [onChunk]（错误页不是你要的数据），但 [onStart] 照样调 ——
     * 下载器要能看见 206 与 416，那是它判断「这条源认不认断点」的唯一依据。
     */
    suspend fun stream(
        request: HttpRequest,
        onStart: suspend (status: Int, headers: Map<String, String>) -> Boolean = { _, _ -> true },
        onChunk: suspend (chunk: ByteArray, length: Int) -> Boolean,
    ): Outcome<HttpStreamResult>
}

/** 目前用得到的三种方法。要加别的先在这里加，别在实现里偷偷判断字符串。 */
enum class HttpMethod { GET, HEAD, POST }

/**
 * 一次请求要带的东西。
 *
 * [url] 是空串时按「包没配置服务地址」处理，实现要给一句能指路的理由，
 * 不要拿空地址去连接（那会得到一个看不懂的 `Protocol not found`）。
 */
data class HttpRequest(
    val url: String,
    val method: HttpMethod = HttpMethod.GET,
    /** 只有 [HttpMethod.POST] 用；按 UTF-8 写进请求体。 */
    val body: String? = null,
    val headers: Map<String, String> = emptyMap(),
    /** 0 表示用实现自己的默认值。 */
    val connectTimeoutMillis: Int = 0,
    val readTimeoutMillis: Int = 0,
    val followRedirects: Boolean = true,
    /** 陶瓦那边要求直连、不走系统代理，是这条参数唯一的使用者。 */
    val useProxy: Boolean = true,
)

/**
 * 一次请求的结果。
 *
 * 非 2xx **也是** [HttpResponse]，不是失败：[Http.kt] 的调用方里，
 * 「Mojang 说没有这个人（404）」与「网络断了」是两件事，前者要能拿到状态码自己判断。
 * 只有「根本没拿到响应」（连不上、超时、读一半断了）才是 [Outcome.Failed]。
 */
data class HttpResponse(
    val status: Int,
    /** 响应体，按 UTF-8 解；[HttpMethod.HEAD] 下是空串。 */
    val text: String = "",
    /** 响应头，名字统一小写；同名多值用逗号连接（同 HTTP 的规矩）。 */
    val headers: Map<String, String> = emptyMap(),
) {
    val ok: Boolean get() = status in 200..299

    /** 取一个响应头；没有就 null。名字不分大小写。 */
    fun header(name: String): String? = headers[name.lowercase()]
}

/**
 * 一次二进制下载的结果。
 *
 * 写成普通 class 而不是 data class：[bytes] 是数组，data class 自动生成的 equals/hashCode
 * 对数组只比引用，看起来正确其实永远不等 —— 与其留个陷阱，不如不给这两个方法。
 */
class HttpBinary(
    val status: Int,
    val bytes: ByteArray,
    val headers: Map<String, String> = emptyMap(),
) {
    val ok: Boolean get() = status in 200..299

    fun header(name: String): String? = headers[name.lowercase()]
}

/**
 * 一次「读一小段」的读数：拿到了什么状态、读了多少字节、花了多久。
 *
 * [millis] 由实现测量，起点是「开始建连接」，终点是「读够或流结束」。
 * 让实现测而不是调用方测，是因为只有实现知道连接什么时候真的建立起来；
 * 由调用方掐表的话，排队等 IO 线程的那段时间也会被算进「网络慢」里。
 * 至少为 1，免得后面拿它做除法时出现除零。
 */
data class ProbeReading(
    /** 响应状态码。非 2xx 时 [bytes] 是 0：看到 404 就没必要再把错误页当数据读。 */
    val status: Int,
    /** 实际读到的字节数，可能小于请求的数量（流提前结束了）。 */
    val bytes: Long,
    val millis: Long,
) {
    val ok: Boolean get() = status in 200..299
}

/**
 * 一次流式读取的结果。
 *
 * 与 [HttpBinary] 的区别：这里**没有内容**，内容在 [Http.stream] 的 `onChunk` 里已经交出去了。
 * 留下的只是「读完了吗、读了多少、对面是什么状态」这三件事实 —— 下载器要靠它们判断
 * 「这条源认不认断点」「是不是该换个镜像」「这份是不是真的下全了」。
 */
data class HttpStreamResult(
    val status: Int,
    /** 实际交给 `onChunk` 的字节总数。非 2xx 时是 0。 */
    val bytes: Long,
    /** 响应头，名字统一小写。 */
    val headers: Map<String, String> = emptyMap(),
    /**
     * 是不是回调说「够了」而提前停的。
     *
     * 下载器要分清两种「没读完」：分段下载读满自己那一段叫**正常**（[stoppedEarly] 为 true，
     * 不能当成文件不完整）；流提前结束、对端关连接叫**不正常**（false 且 [bytes] 小于预期）。
     */
    val stoppedEarly: Boolean = false,
) {
    val ok: Boolean get() = status in 200..299

    /** 取一个响应头；没有就 null。名字不分大小写。 */
    fun header(name: String): String? = headers[name.lowercase()]
}
