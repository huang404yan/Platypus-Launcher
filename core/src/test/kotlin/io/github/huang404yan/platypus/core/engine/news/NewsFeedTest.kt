package io.github.huang404yan.platypus.core.engine.news

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NewsFeedTest {

    private val javaEntry = """
        {
          "title": "New on Java Realms: Frankenstein's Map",
          "date": "2026-11-27",
          "id": "852e68b66353c35ebe952d9b758d7220900a037dab3ff0dee62377e9c6d26640",
          "text": "A monstrous release of 26 new map experiments!",
          "newsPageImage": { "title": "x", "url": "/v2/images/nov26772x350.jpg" },
          "readMoreLink": "https://www.minecraft.net/article/new-on-java-realms--frankenstein-s-map?OCID=Launcher",
          "newsType": ["Java", "News page"]
        }
    """.trimIndent()

    private val bedrockEntry = """
        {
          "title": "A new skin pack",
          "date": "2026-12-01",
          "id": "bedrock-1",
          "text": "Only for Bedrock.",
          "newsPageImage": { "title": "x", "url": "/v2/images/bed.png" },
          "readMoreLink": "https://www.minecraft.net/article/skin",
          "newsType": ["Bedrock", "News page"]
        }
    """.trimIndent()

    private fun feed(vararg entries: String): String =
        """{"version":1,"entries":[""" + entries.joinToString(",") + "]}"

    @Test
    fun onlyJavaEntriesSurvive() {
        val snapshot = NewsFeed.parse(feed(javaEntry, bedrockEntry), imageRoot = "https://content.example")
        assertEquals(1, snapshot.items.size, "只该留下那条 Java 的，实际得到 " + snapshot.items.size + " 条")
        assertEquals("New on Java Realms: Frankenstein's Map", snapshot.items[0].title)
    }

    @Test
    fun javaTagIsCaseInsensitiveAndTrimmed() {
        assertTrue(NewsFeed.mentionsJava(listOf(" News page", " JAVA ")), "带空白、大小写不同也算 Java")
        assertFalse(NewsFeed.mentionsJava(listOf("Bedrock", "Dungeons")), "没有 Java 就不算")
        assertFalse(NewsFeed.mentionsJava(emptyList()), "空标签表不算 Java")
    }

    @Test
    fun entryWithoutTitleIsSkippedAndSaid() {
        val broken = """{"title":"","date":"2026-11-01","id":"no-title","newsType":["Java"]}"""
        val snapshot = NewsFeed.parse(feed(javaEntry, broken), imageRoot = "https://content.example")
        assertEquals(1, snapshot.items.size, "缺标题的那条该被跳过")
        assertTrue(
            snapshot.warnings.any { it.contains("缺标题") },
            "跳过要说一声，实际得到 " + snapshot.warnings,
        )
    }

    @Test
    fun imagePathIsJoinedWithTheRoot() {
        val snapshot = NewsFeed.parse(feed(javaEntry), imageRoot = "https://content.example")
        assertEquals(
            "https://content.example/v2/images/nov26772x350.jpg",
            snapshot.items[0].imageUrl,
            "相对路径要拼到主机后面",
        )
        assertTrue(snapshot.items[0].hasImage, "有配图地址就算有图")
    }

    @Test
    fun emptyRootLeavesImageEmpty() {
        val snapshot = NewsFeed.parse(feed(javaEntry), imageRoot = "")
        assertEquals("", snapshot.items[0].imageUrl, "没配镜像根时配图地址为空")
        assertFalse(snapshot.items[0].hasImage, "没有地址就当没图")
    }

    @Test
    fun absoluteImageIsKept() {
        assertEquals(
            "https://cdn.example/a.png",
            NewsFeed.absoluteImage("https://cdn.example/a.png", "https://content.example"),
            "已经是绝对地址的原样留下",
        )
    }

    @Test
    fun dateIsNormalizedToTenCharacters() {
        assertEquals("2026-11-27", NewsFeed.normalizeDate("2026-11-27T10:00:00Z"), "只取前十位")
        assertEquals("", NewsFeed.normalizeDate("昨天"), "认不出就是空串")
        assertEquals("", NewsFeed.normalizeDate(null), "没有日期就是空串")
        assertEquals("", NewsFeed.normalizeDate("2026/11/27"), "分隔符不是横杠就不认")
    }

    @Test
    fun dateTextOmitsYearOnlyForThisYear() {
        val thisYear = NewsItem(id = "a", title = "t", date = "2026-11-27")
        assertEquals("11/27", thisYear.dateText(2026), "今年的事只写月日")
        assertEquals("2026/11/27", thisYear.dateText(2027), "往年要带年份")
        assertEquals("", NewsItem(id = "a", title = "t").dateText(2026), "没日期就不显示")
    }

    @Test
    fun textIsCollapsedToOneLine() {
        assertEquals("第一行 第二行", NewsFeed.oneLine("第一行\n第二行"), "换行压成空格")
        assertEquals("A B", NewsFeed.oneLine("A\r\n\r\nB"), "连续空行也只留一个空格")
        assertEquals("A B", NewsFeed.oneLine("A     B"), "连续空格收成一个")
    }

    @Test
    fun newestFirstRegardlessOfSourceOrder() {
        val older = """{"title":"旧","date":"2026-01-01","id":"old","newsType":["Java"]}"""
        val newer = """{"title":"新","date":"2026-06-01","id":"new","newsType":["Java"]}"""
        val snapshot = NewsFeed.parse(feed(newer, older), imageRoot = "")
        assertEquals(listOf("新", "旧"), snapshot.items.map { it.title }, "新的排前面")
    }

    @Test
    fun tooManyEntriesAreCut() {
        val many = (1..5).map { i ->
            """{"title":"第${i} 条","date":"2026-01-0${i}","id":"id-${i}","newsType":["Java"]}"""
        }
        val snapshot = NewsFeed.parse(feed(*many.toTypedArray()), imageRoot = "", maxEntries = 3)
        assertEquals(3, snapshot.items.size, "超出上限要被截断")
        assertTrue(
            snapshot.warnings.any { it.contains("只显示最近的 3 条") },
            "截断要说一声，实际得到 " + snapshot.warnings,
        )
    }

    @Test
    fun duplicateIdsCollapse() {
        val snapshot = NewsFeed.parse(feed(javaEntry, javaEntry), imageRoot = "")
        assertEquals(1, snapshot.items.size, "同一条出现两次只留一条")
    }

    @Test
    fun brokenJsonDoesNotThrow() {
        val snapshot = NewsFeed.parse("这不是 json", imageRoot = "")
        assertTrue(snapshot.isEmpty, "读不出来就是空表")
        assertEquals(1, snapshot.warnings.size, "要说一句为什么空")
    }

    @Test
    fun missingEntriesSectionIsSaid() {
        val snapshot = NewsFeed.parse("""{"version":1}""", imageRoot = "")
        assertTrue(snapshot.isEmpty, "没有 entries 就没有新闻")
        assertTrue(
            snapshot.warnings.any { it.contains("entries") },
            "要说清缺的是哪一段，实际得到 " + snapshot.warnings,
        )
    }

    @Test
    fun emptyFeedIsQuietlyEmpty() {
        val snapshot = NewsFeed.parse("""{"version":1,"entries":[]}""", imageRoot = "")
        assertTrue(snapshot.isEmpty, "一条都没有就是空")
        assertTrue(snapshot.warnings.isEmpty(), "空表不是错，不该报警，实际得到 " + snapshot.warnings)
    }
}
