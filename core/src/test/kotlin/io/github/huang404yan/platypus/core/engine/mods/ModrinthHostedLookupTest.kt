package io.github.huang404yan.platypus.core.engine.mods

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

class ModrinthHostedLookupTest {

    @Test
    fun `导出适配器在已取消的协程里不把取消包成 IOException`() = runBlocking {
        val adapter = ModrinthHostedLookup.asHostedLookup()
        var thrown: Throwable? = null
        val job = launch {
            coroutineContext[Job]?.cancel()
            thrown = runCatching { adapter.lookup(listOf("abc")) }.exceptionOrNull()
        }
        job.join()
        assertTrue(thrown is CancellationException, thrown.toString())
    }
}
