package io.github.huang404yan.platypus.core.engine

import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CancellableCatchingTest {

    @Test
    fun successReturnsValue() {
        assertEquals(42, runCancellableCatching { 42 }.getOrNull())
    }

    @Test
    fun ordinaryFailureBecomesResultFailure() {
        val result = runCancellableCatching { throw IllegalStateException("bad") }
        assertTrue(result.isFailure)
        assertEquals("bad", result.exceptionOrNull()?.message)
    }

    @Test
    fun cancellationIsRethrownInsteadOfFailure() {
        val thrown = assertFailsWith<CancellationException> {
            runCancellableCatching { throw CancellationException("cancelled") }
        }
        assertEquals("cancelled", thrown.message)
    }
}
