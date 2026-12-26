package io.github.huang404yan.platypus.core.engine.instance

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class InstanceRegisteredReadTest {
    private val instance = Instance(
        id = "i1",
        name = "一",
        gameVersion = "1.21.4",
        directory = "D:/mc/versions/i1",
    )

    @Test
    fun 登记实例读取成功返回列表() = runBlocking {
        assertEquals(listOf(instance), loadRegisteredInstances { listOf(instance) })
    }

    @Test
    fun 登记实例读取普通异常返回空表() = runBlocking {
        assertTrue(loadRegisteredInstances { throw IOException("registry broken") }.isEmpty())
    }

    @Test
    fun 登记实例读取取消原样重抛() = runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            loadRegisteredInstances { throw CancellationException("registry-list-cancelled") }
        }
        assertEquals("registry-list-cancelled", thrown.message)
    }
}
