package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class JavaRuntimeDetectionTest {
    private val runtime = JavaRuntime("C:/jdk/bin/java.exe", 21)

    @Test
    fun 运行时探测成功返回列表() = runBlocking {
        assertEquals(listOf(runtime), loadDetectedRuntimes { listOf(runtime) })
    }

    @Test
    fun 运行时探测普通失败返回空表() = runBlocking {
        assertTrue(loadDetectedRuntimes { throw IOException("detect broken") }.isEmpty())
    }

    @Test
    fun 运行时探测取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadDetectedRuntimes { throw CancellationException("runtime-detect-cancelled") }
        }
        assertEquals("runtime-detect-cancelled", thrown.message)
    }
}
