package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskFailureStore
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TaskFailureSyncTest {

    private class FakeStore(initial: List<TaskFailure>) : TaskFailureStore {
        private val state = AtomicReference(initial)
        val saved = CopyOnWriteArrayList<List<TaskFailure>>()

        override fun load(): List<TaskFailure> = state.get()

        override fun save(failures: List<TaskFailure>) {
            saved += failures
        }
    }

    @Test
    fun restoresSavedFailuresAndPersistsNewOnes() = runBlocking<Unit> {
        TaskCenter.cancelAll()
        withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
        val old = TaskFailure(kind = TaskKind.JAVA, title = "旧", stage = "下载", message = "旧失败", atMillis = 1L)
        val store = FakeStore(listOf(old))
        val job = launch(Dispatchers.Default) { TaskCenter.syncRecentFailures(store) }
        try {
            withTimeout(5_000) { TaskCenter.recentFailures.first { it == listOf(old) } }
            withTimeout(5_000) { store.saved.first { it == listOf(old) } }
            TaskCenter.parallelLimit = 1
            assertTrue(TaskCenter.open("sync-test", title = "同步测试失败") { error("boom") })
            withTimeout(5_000) { TaskCenter.recentFailures.first { list -> list.size == 2 } }
            withTimeout(5_000) { store.saved.first { list -> list.size == 2 && list.last().title == "同步测试失败" } }
            assertEquals(listOf("旧失败", "boom"), store.saved.last().map { it.message })
        } finally {
            job.cancelAndJoin()
            TaskCenter.cancelAll()
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            TaskCenter.restoreRecentFailures(emptyList())
        }
    }

    @Test
    fun loadFailureStartsEmptyAndStillSavesNewOnes() = runBlocking<Unit> {
        TaskCenter.cancelAll()
        withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
        val store = object : TaskFailureStore {
            val saved = CopyOnWriteArrayList<List<TaskFailure>>()
            override fun load(): List<TaskFailure> = error("坏文件")
            override fun save(failures: List<TaskFailure>) { saved += failures }
        }
        val job = launch(Dispatchers.Default) { TaskCenter.syncRecentFailures(store) }
        try {
            withTimeout(5_000) { store.saved.first { it.isEmpty() } }
            assertTrue(TaskCenter.open("sync-test-2", title = "同步测试失败2") { error("boom2") })
            withTimeout(5_000) { store.saved.first { list -> list.any { it.title == "同步测试失败2" } } }
        } finally {
            job.cancelAndJoin()
            TaskCenter.cancelAll()
            withTimeout(5_000) { TaskCenter.tasks.first { list -> list.none { it.running } } }
            TaskCenter.restoreRecentFailures(emptyList())
        }
    }
}
