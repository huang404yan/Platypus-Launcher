package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.server.ServerRuntime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class ServerRuntimeInstanceTest {

    @Test
    fun `两个运行时实例的状态互不影响`() {
        val first = ServerRuntime()
        val second = ServerRuntime()
        assertNotSame(first.state, second.state)

        first.start("", null)

        assertTrue(first.state.value.notice.isNotBlank())
        assertEquals("", second.state.value.notice)
        assertFalse(second.state.value.starting)
        assertFalse(second.state.value.running)
    }
}
