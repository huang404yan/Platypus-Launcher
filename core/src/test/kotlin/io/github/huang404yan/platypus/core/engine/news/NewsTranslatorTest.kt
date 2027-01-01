package io.github.huang404yan.platypus.core.engine.news

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NewsTranslatorTest {

    private class FakeService(
        var reply: (String, String) -> Outcome<String> = { text, _ -> Outcome.Ok("[译]" + text) },
    ) : TranslateService {
        val requests = mutableListOf<Pair<String, String>>()

        override suspend fun translate(text: String, targetLanguage: String): Outcome<String> {
            requests += text to targetLanguage
            return reply(text, targetLanguage)
        }
    }

    private val item = NewsItem(
        id = "news-1",
        title = "A new snapshot is out",
        summary = "Performance fixes and bug fixes.",
        link = "https://example.com/news-1",
    )

    @Test
    fun 翻译开关关时不发任何请求() = runBlocking {
        val service = FakeService()
        val translator = NewsTranslator(service)
        val once = translator.translate(item.title, "zh", enabled = false)
        assertEquals(item.title, once.text)
        assertFalse(once.translated)
        val whole = translator.translateItem(item, "zh", enabled = false)
        assertEquals(item.title, whole.title)
        assertEquals(item.summary, whole.summary)
        assertFalse(whole.hasTranslation)
        assertFalse(whole.failed)
        assertEquals(0, service.requests.size, "翻译关着时不该向服务发请求")
        assertTrue(translator.translate(item.title, "zh", enabled = false).text == item.title)
        assertEquals(0, service.requests.size)
    }

    @Test
    fun 缓存命中后不再发第二次请求() = runBlocking {
        val service = FakeService()
        val translator = NewsTranslator(service)
        val first = translator.translate(item.title, "zh")
        val second = translator.translate(item.title, "zh")
        assertEquals("[译]" + item.title, first.text)
        assertEquals(first.text, second.text)
        assertTrue(first.translated && second.translated)
        assertEquals(1, service.requests.size, "同一原文同一目标语言第二次应命中本地缓存")
        assertEquals(item.title to "zh", service.requests.single())
        // 目标语言不同是另一个缓存键，必须重新请求。
        val otherTarget = translator.translate(item.title, "en")
        assertEquals("[译]" + item.title, otherTarget.text)
        assertEquals(2, service.requests.size)
    }

    @Test
    fun 缓存键只看原文哈希与目标语言() {
        val cache = TranslationCache()
        val key = cache.keyOf(item.title, "zh")
        assertEquals(key, cache.keyOf(item.title, "zh"))
        assertNotEquals(key, cache.keyOf(item.title + " ", "zh"))
        assertNotEquals(key, cache.keyOf(item.title, "en"))
        assertTrue(key.contains("|zh"))
        assertFalse(key.contains(item.title), "键里不该放原文，只放它的哈希")
    }

    @Test
    fun 服务失败时回退原文并标记失败() = runBlocking {
        val service = FakeService { _, _ -> Outcome.Failed(FailureReason(stage = "translate", message = "down")) }
        val translator = NewsTranslator(service)
        val result = translator.translateItem(item, "zh")
        assertEquals(item.title, result.title, "标题失败要回退原文")
        assertEquals(item.summary, result.summary, "摘要失败要回退原文")
        assertFalse(result.hasTranslation)
        assertTrue(result.failed)
        // 失败不进缓存：服务恢复后再试应当重新请求并拿到译文。
        service.reply = { text, _ -> Outcome.Ok("[译]" + text) }
        val retried = translator.translateItem(item, "zh")
        assertTrue(retried.hasTranslation)
        assertEquals(4, service.requests.size)
    }

    @Test
    fun 返回空译文也算失败回退原文() = runBlocking {
        val service = FakeService { _, _ -> Outcome.Ok("   ") }
        val translator = NewsTranslator(service)
        val result = translator.translate(item.title, "zh")
        assertEquals(item.title, result.text)
        assertFalse(result.translated)
    }

    @Test
    fun 整份快照的每条都翻译并共用缓存() = runBlocking {
        val snapshot = NewsSnapshot(
            items = listOf(item, item.copy(id = "news-2", title = item.title, summary = "Other summary")),
        )
        val service = FakeService()
        val translator = NewsTranslator(service)
        val all = translator.translateAll(snapshot, "zh")
        assertEquals(2, all.size)
        assertTrue(all.getValue("news-1").hasTranslation)
        assertTrue(all.getValue("news-2").hasTranslation)
        // 两条标题相同，同一条原文的标题只请求一次，摘要各不相同各请求一次。
        assertEquals(3, service.requests.size)
        assertEquals(listOf(item.title, item.summary, "Other summary"), service.requests.map { it.first })
    }

    @Test
    fun 目标语言跟随界面且英文不重复翻译() {
        assertEquals("zh", NewsTranslateTargets.of(LauncherLanguage.ZH_CN))
        assertEquals(null, NewsTranslateTargets.of(LauncherLanguage.EN_US))
    }

    @Test
    fun 响应解析兼容三种常见字段名() {
        assertEquals("你好", HttpTranslateService.parseTranslated("{\"translatedText\":\"你好\"}"))
        assertEquals("译文", HttpTranslateService.parseTranslated("{\"translated\":\"译文\"}"))
        assertEquals("text", HttpTranslateService.parseTranslated("{\"text\":\"text\"}"))
        assertEquals(null, HttpTranslateService.parseTranslated("{}"))
        assertEquals(null, HttpTranslateService.parseTranslated("not json"))
    }
}
