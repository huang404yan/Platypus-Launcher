package io.github.huang404yan.platypus.core.engine.news

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import java.security.MessageDigest

/**
 * 新闻翻译的目标语言（H15）：新闻原文是英文，只有界面不是英文时才需要译。
 * 返回 null 表示界面语言与原文一致，不发起翻译请求。
 */
object NewsTranslateTargets {

    const val SOURCE_LANGUAGE: String = "en"

    fun of(language: LauncherLanguage): String? = when (language) {
        LauncherLanguage.ZH_CN -> "zh"
        LauncherLanguage.EN_US -> null
    }
}

/** 一次翻译尝试的结果：[translated] 为 false 时 [text] 仍是原文。 */
data class TranslatedText(val text: String, val translated: Boolean)

/** 一条新闻的标题与摘要译文；[failed] 表示至少有一项请求失败、界面回退原文。 */
data class NewsItemTranslation(
    val title: String,
    val summary: String,
    val titleTranslated: Boolean,
    val summaryTranslated: Boolean,
    val failed: Boolean,
) {
    val hasTranslation: Boolean get() = titleTranslated || summaryTranslated
}

/**
 * 译文本地缓存：键是「原文 SHA-256 + 目标语言」。
 *
 * 只看原文哈希与目标语言，不看新闻 id 或时间，所以同一条文本刷新后、切换新闻后仍能命中。
 * 只存在内存里，进程退出即失效；不把第三方译文另写一份到磁盘。
 */
class TranslationCache(private val maxEntries: Int = DEFAULT_MAX_ENTRIES) {

    private val limit = maxEntries.coerceAtLeast(1)
    private val entries = LinkedHashMap<String, String>()

    /** 缓存键：「原文哈希 + 目标语言」。 */
    fun keyOf(text: String, targetLanguage: String): String =
        sha256Hex(text) + "|" + targetLanguage.trim().lowercase()

    @Synchronized
    fun get(key: String): String? = entries[key]

    @Synchronized
    fun put(key: String, translated: String) {
        entries[key] = translated
        while (entries.size > limit) {
            val oldest = entries.entries.iterator()
            if (!oldest.hasNext()) break
            oldest.next()
            oldest.remove()
        }
    }

    @Synchronized
    fun size(): Int = entries.size

    companion object {
        const val DEFAULT_MAX_ENTRIES: Int = 200

        fun sha256Hex(text: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(text.toByteArray(Charsets.UTF_8))
                .joinToString("") { b -> "%02x".format(b) }
    }
}

/**
 * 新闻翻译入口：先查缓存，未命中才调注入的 [service]；失败或关闭时回退原文。
 *
 * 不在这里拼界面或读设置：开关与目标语言由调用方传入，关闭时连缓存都不查、绝不发请求。
 */
class NewsTranslator(
    private val service: TranslateService,
    private val cache: TranslationCache = TranslationCache(),
) {

    /** 翻译一段文本；[enabled] 为 false 时原样返回，不向 [service] 发任何请求。 */
    suspend fun translate(text: String, targetLanguage: String, enabled: Boolean = true): TranslatedText {
        if (!enabled || text.isBlank()) return TranslatedText(text, false)
        val key = cache.keyOf(text, targetLanguage)
        cache.get(key)?.let { cached -> return TranslatedText(cached, true) }
        return when (val done = service.translate(text, targetLanguage)) {
            is Outcome.Ok -> {
                val value = done.value.trim()
                if (value.isEmpty()) {
                    TranslatedText(text, false)
                } else {
                    cache.put(key, value)
                    TranslatedText(value, true)
                }
            }
            is Outcome.Failed -> TranslatedText(text, false)
            Outcome.Cancelled -> TranslatedText(text, false)
        }
    }

    /** 翻译一条新闻的标题与摘要；只发送这两段公开文本，不碰链接与其他字段。 */
    suspend fun translateItem(
        item: NewsItem,
        targetLanguage: String,
        enabled: Boolean = true,
    ): NewsItemTranslation {
        val title = translate(item.title, targetLanguage, enabled)
        val summary = if (item.summary.isBlank()) {
            TranslatedText("", false)
        } else {
            translate(item.summary, targetLanguage, enabled)
        }
        val titleFailed = enabled && item.title.isNotBlank() && !title.translated
        val summaryFailed = enabled && item.summary.isNotBlank() && !summary.translated
        return NewsItemTranslation(
            title = title.text,
            summary = summary.text,
            titleTranslated = title.translated,
            summaryTranslated = summary.translated,
            failed = titleFailed || summaryFailed,
        )
    }

    /** 翻译整份快照，键是新闻 id；调用方用同一份结果渲染译文与原文切换。 */
    suspend fun translateAll(
        snapshot: NewsSnapshot,
        targetLanguage: String,
        enabled: Boolean = true,
    ): Map<String, NewsItemTranslation> =
        snapshot.items.associate { item -> item.id to translateItem(item, targetLanguage, enabled) }
}
