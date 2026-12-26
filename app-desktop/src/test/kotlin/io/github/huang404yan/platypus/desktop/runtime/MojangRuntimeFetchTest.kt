package io.github.huang404yan.platypus.desktop.runtime

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class MojangRuntimeFetchTest {
    @Test
    fun 运行时抓取成功返回值() = runBlocking {
        assertEquals(
            "ok",
            loadRuntimeOrInstallFailure(read = { "ok" }, describe = { "failed" }),
        )
    }

    @Test
    fun 运行时抓取普通失败转安装异常并保留原因() = runBlocking {
        val cause = IOException("boom")
        val thrown = assertFailsWith<JavaRuntimeInstallException> {
            loadRuntimeOrInstallFailure<String>(
                read = { throw cause },
                describe = { error -> "失败文案:${error.message}" },
            )
        }
        assertEquals("失败文案:boom", thrown.message)
        assertEquals(cause, thrown.cause)
    }

    @Test
    fun 运行时抓取取消原样重抛且不写失败原因() = runBlocking {
        var described = false
        val thrown = assertFailsWith<CancellationException> {
            loadRuntimeOrInstallFailure<String>(
                read = { throw CancellationException("fetch-cancelled") },
                describe = { described = true; "should-not-run" },
            )
        }
        assertEquals("fetch-cancelled", thrown.message)
        assertEquals(false, described)
    }
}
