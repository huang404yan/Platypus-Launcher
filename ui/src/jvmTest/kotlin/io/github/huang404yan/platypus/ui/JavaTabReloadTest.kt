package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeOffer
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class JavaTabReloadTest {
    private val offer = JavaRuntimeOffer(component = "java-runtime-gamma", majorVersion = 17, versionName = "17.0.1")

    @Test
    fun 加载成功返回目录本机运行时与已装实例() = runBlocking {
        val owned = listOf(Instance(id = "i1", name = "实例", gameVersion = "1.21.4", directory = "D:/mc/versions/i1"))
        val offers = listOf(offer)
        val loaded = loadJavaTabData(
            catalog = { offers },
            detect = { emptyList() },
            listOwned = { owned },
        )
        assertTrue(loaded is Outcome.Ok)
        val data = loaded.value
        assertEquals(offers, data.offers)
        assertTrue(data.detected.isEmpty())
        assertEquals(owned, data.owned)
    }

    @Test
    fun 目录读取普通异常返回失败并保留原因() = runBlocking {
        val loaded = loadJavaTabData(
            catalog = { throw IOException("catalog broken") },
            detect = { emptyList() },
            listOwned = { emptyList() },
        )
        val failed = loaded as? Outcome.Failed ?: error("expected Failed, got $loaded")
        assertEquals("catalog broken", failed.reason.message)
    }

    @Test
    fun 本机探测普通异常返回失败并保留原因() = runBlocking {
        val loaded = loadJavaTabData(
            catalog = { emptyList() },
            detect = { throw IOException("detect broken") },
            listOwned = { emptyList() },
        )
        val failed = loaded as? Outcome.Failed ?: error("expected Failed, got $loaded")
        assertEquals("detect broken", failed.reason.message)
    }

    @Test
    fun 目录读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadJavaTabData(
                catalog = { throw CancellationException("catalog-cancelled") },
                detect = { emptyList() },
                listOwned = { emptyList() },
            )
        }
        assertEquals("catalog-cancelled", thrown.message)
    }

    @Test
    fun 本机探测取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadJavaTabData(
                catalog = { emptyList() },
                detect = { throw CancellationException("detect-cancelled") },
                listOwned = { emptyList() },
            )
        }
        assertEquals("detect-cancelled", thrown.message)
    }

    @Test
    fun 实例列表普通异常仍降级为空表() = runBlocking {
        val loaded = loadJavaTabData(
            catalog = { listOf(offer) },
            detect = { emptyList() },
            listOwned = { throw IOException("instances broken") },
        )
        assertTrue(loaded is Outcome.Ok)
        assertEquals(listOf(offer), loaded.value.offers)
        assertTrue(loaded.value.owned.isEmpty())
    }

    @Test
    fun 实例列表取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadJavaTabData(
                catalog = { emptyList() },
                detect = { emptyList() },
                listOwned = { throw CancellationException("instances-cancelled") },
            )
        }
        assertEquals("instances-cancelled", thrown.message)
    }

    @Test
    fun Java页尝试操作成功返回成功结果() = runBlocking {
        val result = javaTabAttempt { "ok" }
        assertTrue(result.isSuccess)
        assertEquals("ok", result.getOrNull())
    }

    @Test
    fun Java页尝试操作普通失败保留异常() = runBlocking {
        val result = javaTabAttempt<String> { throw IOException("java-tab-broken") }
        assertTrue(result.isFailure)
        assertEquals("java-tab-broken", result.exceptionOrNull()?.message)
    }

    @Test
    fun Java页尝试操作取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            javaTabAttempt<String> { throw CancellationException("java-tab-action-cancelled") }
        }
        assertEquals("java-tab-action-cancelled", thrown.message)
    }
}
