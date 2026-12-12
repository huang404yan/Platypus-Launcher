package io.github.huang404yan.platypus.core.engine.news

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 一条新闻。字段全部来自官方启动器的 news.json，只取界面上真用得着的几个。 */
data class NewsItem(
    /** 稳定标识，同一篇新闻在多次拉取里不变，用来去重。 */
    val id: String,
    val title: String,
    /** 发布日期，形如 2026-12-04。认不出就是空串，界面不显示日期。 */
    val date: String = "",
    /** 一句话摘要，已压成单行。可能为空。 */
    val summary: String = "",
    /** 「阅读全文」的地址。可能为空，空的时候界面不给按钮。 */
    val link: String = "",
    /** 配图的绝对地址。空壳包没配镜像根时是空串，界面就不画图。 */
    val imageUrl: String = "",
) {
    /** 有配图才画。 */
    val hasImage: Boolean get() = imageUrl.isNotBlank()

    /** 列表上显示的日期：今年的事只写月日，往年的带上年。认不出日期返回空串。 */
    fun dateText(thisYear: Int): String {
        if (date.length < 10) return ""
        val year = date.substring(0, 4).toIntOrNull() ?: return ""
        val monthDay = date.substring(5, 10).replace('-', '/')
        return if (year == thisYear) monthDay else year.toString() + "/" + monthDay
    }
}

/** 一次拉取的结果。失败不进这里 —— 失败是 Outcome.Failed，不折成「零条新闻」。 */
data class NewsSnapshot(
    val items: List<NewsItem> = emptyList(),
    /** 解析时跳过的条目、被截掉的条数，各说一句。界面折成一行提示，不打断列表。 */
    val warnings: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = items.isEmpty()
}

/**
 * 官方启动器内容站上的新闻。
 *
 * ## 为什么只挑 Java
 *
 * 那个 json 里混着基岩版、地下城、传奇的公告，一百条里只有三十来条与 Java 版有关。
 * 这个启动器只启动 Java 版，把基岩版的「新皮肤上架」摆在 Java 玩家面前是噪音。
 * 判据是条目自己的 newsType 里有 Java —— 官方自己标好了，不靠我们猜分类。
 *
 * ## 为什么这里不联网
 *
 * 取原文的那一步在 NewsLoader 里，这个文件只有解析。解析是纯函数，能被单测逐条钉住；
 * 「网络会不会通」测不了，也不该让解析逻辑依赖它。
 */
object NewsFeed {

    /** 新闻源。v2 是官方启动器当前用的那一版契约。 */
    const val NEWS_PATH: String = "/v2/news.json"

    /** 一次最多留这么多条。更早的没人看，白占屏幕。 */
    const val MAX_ENTRIES: Int = 30

    /** 这一条是不是与 Java 版有关。官方用 newsType 数组标类别。 */
    fun mentionsJava(newsTypes: List<String>): Boolean =
        newsTypes.any { it.trim().equals("java", ignoreCase = true) }

    /**
     * 解析 news.json 原文。
     *
     * 认不出的结构一律当「没有新闻」而不是抛异常：这是个随时可能改版的第三方契约，
     * 它一变就让整页报错，比显示「这次没拉到」糟糕得多。
     * [imageRoot] 是配图主机；空壳包没填镜像根时传空串，配图地址也就是空串，界面不画图。
     */
    fun parse(
        text: String,
        imageRoot: String = Endpoints.launcherContent(),
        maxEntries: Int = MAX_ENTRIES,
        strings: UiStrings = UiStringsZhCn,
    ): NewsSnapshot {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return NewsSnapshot(warnings = listOf(strings.newsFeedNotJson))
        val entries = root["entries"] as? JsonArray
            ?: return NewsSnapshot(warnings = listOf(strings.newsFeedNoEntries))

        val seen = mutableSetOf<String>()
        var skipped = 0
        val items = entries.mapNotNull { element ->
            val obj = element as? JsonObject
            if (obj == null) {
                skipped++
                return@mapNotNull null
            }
            val types = (obj["newsType"] as? JsonArray)?.mapNotNull { it.primitiveOrNull() }.orEmpty()
            if (!mentionsJava(types)) return@mapNotNull null
            val title = obj.stringOrNull("title").orEmpty().trim()
            if (title.isEmpty()) {
                skipped++
                return@mapNotNull null
            }
            val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() }
                ?: (title + "@" + obj.stringOrNull("date").orEmpty())
            if (!seen.add(id)) return@mapNotNull null
            val image = obj["newsPageImage"] as? JsonObject
            NewsItem(
                id = id,
                title = title,
                date = normalizeDate(obj.stringOrNull("date")),
                summary = oneLine(obj.stringOrNull("text").orEmpty()),
                link = obj.stringOrNull("readMoreLink").orEmpty().trim(),
                imageUrl = absoluteImage(image?.stringOrNull("url").orEmpty(), imageRoot),
            )
        }

        val notes = mutableListOf<String>()
        if (skipped > 0) notes += strings.newsFeedSkipped(skipped)
        // 日期是 yyyy-MM-dd，字典序就是时间序；sortedByDescending 是稳定排序，
        // 同一天发的那几条保持官方给的先后。
        val sorted = items.sortedByDescending { it.date }
        if (sorted.size > maxEntries) {
            notes += strings.newsFeedTruncated(sorted.size, maxEntries)
        }
        return NewsSnapshot(items = sorted.take(maxEntries), warnings = notes)
    }

    /** 把多行正文压成一行：列表里一格里放不下换行，压的是排版不是内容。 */
    fun oneLine(raw: String): String = raw
        .replace("\r\n", " ")
        .replace('\n', ' ')
        .replace('\r', ' ')
        .replace(Regex("[ \t]{2,}"), " ")
        .trim()

    /**
     * 只认 yyyy-MM-dd。认不出返回空串 —— 界面就不显示日期，
     * 而不是显示一句「日期不明」白占一行。
     */
    fun normalizeDate(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.length < 10) return ""
        val head = text.substring(0, 10)
        val digitsOk = head.withIndex().all { (index, ch) ->
            if (index == 4 || index == 7) ch == '-' else ch.isDigit()
        }
        return if (digitsOk) head else ""
    }

    /**
     * 配图地址拼成绝对地址：已经是 http 开头的原样留下（但仍走 Endpoints.use，
     * 空壳包要把它换掉），相对路径拼到 [root] 后面。
     */
    fun absoluteImage(raw: String, root: String): String {
        val path = raw.trim()
        if (path.isEmpty()) return ""
        if (path.startsWith("http://", ignoreCase = true) ||
            path.startsWith("https://", ignoreCase = true)
        ) {
            return Endpoints.use(path)
        }
        if (root.isBlank()) return ""
        return root.trimEnd('/') + "/" + path.trimStart('/')
    }

    private fun JsonElement.primitiveOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
