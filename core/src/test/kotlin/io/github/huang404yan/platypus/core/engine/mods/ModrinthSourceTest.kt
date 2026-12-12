package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [ModrinthSource] 的翻译层单测。
 *
 * 全部注入假的 fetchText：不发真请求，只在「真实网络会怎样」的地方把异常抛出来，
 * 验证的是「异常怎么变成终态」这一件事。解析逻辑本身在 [ModrinthMetaTest] 里测。
 */
class ModrinthSourceTest {

    /** 记下被请求过的地址，让「不该发请求时确实没发」也能被断言。 */
    private val calls = mutableListOf<String>()

    private fun source(respond: (String) -> String) = ModrinthSource(fetchText = { url ->
        calls += url
        respond(url)
    })

    private val searchBody = """
        {"hits":[{"slug":"sodium","title":"Sodium","description":"perf","author":"jellysquid3",
        "downloads":250402653,"project_id":"AANobbMI"}],"total_hits":1}
    """.trimIndent()

    private val versionsBody = """
        [{"id":"V1","version_number":"0.5.13","version_type":"release",
        "dependencies":[],"files":[{"hashes":{"sha1":"abc"},
        "url":"https://cdn.modrinth.com/a.jar","filename":"sodium.jar","primary":true,"size":100}]}]
    """.trimIndent()

    private val projectsBody = """
        [{"id":"P7dR8mSH","slug":"fabric-api","title":"Fabric API","description":"core",
        "downloads":1000}]
    """.trimIndent()

    @Test
    fun `搜到东西是 Ok，解析结果原样带出来`() = runBlocking {
        val result = source { searchBody }.search(ModQuery(text = "sodium", gameVersion = "1.20.1", loader = LoaderKind.FABRIC))
        val hits = assertNotNull((result as? Outcome.Ok)?.value)
        assertEquals(1, hits.size)
        assertEquals("sodium", hits[0].slug)
        assertEquals(1, calls.size, "只该发一次请求")
    }

    @Test
    fun `空关键词不发请求，直接给空列表`() = runBlocking {
        val result = source { error("不该发请求") }.search(ModQuery(text = "   "))
        val ok = assertNotNull(result as? Outcome.Ok<*>, "空关键词该给 Ok")
        assertEquals(emptyList<Any>(), ok.value as List<*>)
        assertTrue(calls.isEmpty(), "空关键词还在发请求：" + calls)
    }

    @Test
    fun `中文查询发出去的是英文词，不是原文`() = runBlocking {
        // 这一条是「中文能直接搜到」的验收点：用户敲「钠」点搜索，请求里必须是 sodium。
        // 只要这一条还在，界面就不需要「翻译后让人再点一次」的中间态。
        val result = source { searchBody }.search(ModQuery(text = "钠"))
        assertNotNull(result as? Outcome.Ok)
        assertEquals(1, calls.size, "中文查询该发一次请求")
        assertTrue(calls[0].contains("query=sodium"), "发出去的不是英文词：" + calls[0])
        assertFalse(calls[0].contains("%E9%92%A0"), "中文被原样编码发出去了：" + calls[0])
    }

    @Test
    fun `词库里没有的中文不发请求`() = runBlocking {
        // 发出去必定是空结果，白等一轮转圈不如立刻说「换个英文名」。
        val result = source { error("不该发请求") }.search(ModQuery(text = "完全不存在的模组叫法"))
        val ok = assertNotNull(result as? Outcome.Ok<*>)
        assertEquals(emptyList<Any>(), ok.value as List<*>)
        assertTrue(calls.isEmpty(), "词库外的中文还在发请求：" + calls)
    }

    @Test
    fun `英文查询原样发出，词库不插手`() = runBlocking {
        val result = source { searchBody }.search(ModQuery(text = "sodium"))
        assertNotNull(result as? Outcome.Ok)
        assertTrue(calls[0].contains("query=sodium"), calls[0])
    }

    @Test
    fun `网络挂了是 Failed，带原因和下一步`() = runBlocking {
        val result = source { throw IOException("连不上 " + it + "：timeout") }
            .search(ModQuery(text = "sodium"))
        val failed = assertNotNull(result as? Outcome.Failed)
        assertTrue(failed.reason.message.contains("timeout"), failed.reason.message)
        assertNotNull(failed.reason.hint, "网络失败要给出下一步")
        assertNotNull(failed.reason.cause, "原始异常要留着进日志")
        assertEquals("search", failed.reason.stage)
    }

    @Test
    fun `响应是坏 JSON 时是 Failed，不崩`() = runBlocking {
        val result = source { "<html>cloudflare</html>" }.search(ModQuery(text = "sodium"))
        val failed = assertNotNull(result as? Outcome.Failed)
        assertTrue(failed.reason.message.contains("解析"), failed.reason.message)
    }

    @Test
    fun `意料之外的异常也收成 Failed，不往界面抛`() = runBlocking<Unit> {
        // 空地址那条分支在完整版构建里走不到（BASE_URL 恒有值），只能靠空壳包验证；
        // 这里守的是「任何非 IO 异常都不许冒到调用方」这条底线。
        val result = source { throw IllegalStateException("连接被重置") }.search(ModQuery(text = "sodium"))
        val failed = assertNotNull(result as? Outcome.Failed)
        assertEquals("连接被重置", failed.reason.message)
        assertEquals("search", failed.reason.stage)
    }

    @Test
    fun `取消原样抛出去，不包成 Cancelled`() = runBlocking {
        // 关键约定：包成 Outcome.Cancelled 会让上层以为「做完了，只是没结果」。
        var thrown = false
        try {
            source { throw CancellationException("用户点了取消") }.search(ModQuery(text = "sodium"))
        } catch (e: CancellationException) {
            thrown = true
        }
        assertTrue(thrown, "取消被吞掉了")
    }

    @Test
    fun `查不到的项目不出现，但不算失败`() = runBlocking {
        val result = source { projectsBody }.projects(listOf("P7dR8mSH", "deletedProject"))
        val projects = assertNotNull((result as? Outcome.Ok)?.value)
        assertEquals(1, projects.size)
        assertNotNull(projects["P7dR8mSH"])
        assertNull(projects["deletedProject"], "作者删了项目的 id 不该凭空补出一个")
    }

    @Test
    fun `空 id 列表不发请求，直接给空表`() = runBlocking {
        val result = source { error("不该发请求") }.projects(emptyList())
        val ok = assertNotNull(result as? Outcome.Ok<*>, "空 id 该给 Ok")
        assertTrue((ok.value as Map<*, *>).isEmpty())
        assertTrue(calls.isEmpty(), "空 id 还在发请求")
    }

    @Test
    fun `空 slug 不发请求，直接说没给标识`() = runBlocking {
        val result = source { error("不该发请求") }.versionsOf("  ", "1.20.1", LoaderKind.FABRIC)
        val failed = assertNotNull(result as? Outcome.Failed)
        assertEquals("versions", failed.reason.stage)
        assertTrue(calls.isEmpty(), "空 slug 还在发请求")
    }

    @Test
    fun `版本列表能解析出来，slug 由调用方补上`() = runBlocking {
        val result = source { versionsBody }.versionsOf("sodium", "1.20.1", LoaderKind.FABRIC)
        val versions = assertNotNull((result as? Outcome.Ok)?.value)
        assertEquals(1, versions.size)
        assertEquals("sodium.jar", versions[0].fileName)
        assertEquals("abc", versions[0].sha1)
        assertEquals("sodium", versions[0].projectSlug, "slug 要由调用方补上")
    }
}
