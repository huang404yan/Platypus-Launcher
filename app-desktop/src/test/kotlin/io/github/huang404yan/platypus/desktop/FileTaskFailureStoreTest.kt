package io.github.huang404yan.platypus.desktop

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.task.FileTaskFailureStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FileTaskFailureStoreTest {

    private fun withTempFile(block: (File) -> Unit) {
        val file = Files.createTempFile("platypus-desktop-task-failures-", ".json").toFile()
        try {
            block(file)
        } finally {
            file.delete()
            File(file.parentFile, file.name + ".part").delete()
        }
    }

    @Test
    fun saveThenLoadRoundTripsInOrder() = withTempFile { file ->
        val store = FileTaskFailureStore(file)
        val failures = listOf(
            TaskFailure(
                kind = TaskKind.JAVA,
                title = "Java 21",
                stage = "下载",
                message = "连不上",
                cause = "java.io.IOException: 断了",
                hint = "重试",
                atMillis = 1_700_000_000_000L,
            ),
            TaskFailure(kind = TaskKind.GRAPHICS, title = "渲染器", stage = "安装", message = "缺文件", atMillis = 2L),
        )
        store.save(failures)
        assertEquals(failures, store.load())
    }

    @Test
    fun corruptFileLoadsEmptyAndCanSaveAgain() = withTempFile { file ->
        val store = FileTaskFailureStore(file)
        file.writeText("{not json", Charsets.UTF_8)
        assertTrue(store.load().isEmpty())
        val failure = TaskFailure(kind = TaskKind.OTHER, title = "T", stage = "下载", message = "新的错", atMillis = 3L)
        store.save(listOf(failure))
        assertEquals(listOf(failure), store.load())
    }

    @Test
    fun missingFileLoadsEmpty() = withTempFile { file ->
        file.delete()
        assertTrue(FileTaskFailureStore(file).load().isEmpty())
    }

    @Test
    fun saveTwiceReplacesExistingFileAndLeavesNoPartFile() = withTempFile { file ->
        val store = FileTaskFailureStore(file)
        val first = TaskFailure(kind = TaskKind.OTHER, title = "T", stage = "下载", message = "旧", atMillis = 1L)
        val second = TaskFailure(kind = TaskKind.OTHER, title = "T", stage = "下载", message = "新", atMillis = 2L)
        store.save(listOf(first))
        store.save(listOf(second))
        assertEquals(listOf(second), store.load())
        assertTrue(!File(file.parentFile, file.name + ".part").exists())
    }

    @Test
    fun saveFailureDoesNotThrowOrLeavePartFile() {
        val root = Files.createTempDirectory("platypus-desktop-task-failures-dir-").toFile()
        val target = File(root, "task-failures.json")
        try {
            assertTrue(target.mkdirs())
            val store = FileTaskFailureStore(target)
            store.save(listOf(TaskFailure(kind = TaskKind.OTHER, title = "T", stage = "下载", message = "写不进", atMillis = 1L)))
            assertTrue(target.isDirectory)
            assertTrue(store.load().isEmpty())
            assertTrue(!File(root, target.name + ".part").exists())
        } finally {
            target.delete()
            File(root, target.name + ".part").delete()
            root.delete()
        }
    }
}
