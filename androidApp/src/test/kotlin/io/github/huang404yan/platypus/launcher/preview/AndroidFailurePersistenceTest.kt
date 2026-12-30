package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.task.TaskKind
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AndroidFailurePersistenceTest {

    private fun withTempFile(block: (File) -> Unit) {
        val file = Files.createTempFile("platypus-task-failures-", ".json").toFile()
        try {
            block(file)
        } finally {
            AndroidTasks.init(null)
            file.delete()
            File(file.parentFile, file.name + ".part").delete()
        }
    }

    @Test
    fun failuresSurviveRestartAndKeepOrder() = withTempFile { file ->
        AndroidTasks.init(file)
        AndroidTasks.recordFailure(
            title = "Java 21",
            stage = "下载",
            message = "连不上",
            kind = TaskKind.JAVA,
            cause = java.io.IOException("断了"),
            hint = "重试",
        )
        AndroidTasks.recordFailure(title = "Pack", stage = "安装", message = "缺文件")
        assertEquals(2, AndroidTasks.runner.recentFailures.value.size)
        AndroidTasks.init(file)
        val kept = AndroidTasks.runner.recentFailures.value
        assertEquals(listOf("连不上", "缺文件"), kept.map { it.message })
        assertEquals(TaskKind.JAVA, kept[0].kind)
        assertEquals("java.io.IOException: 断了", kept[0].cause)
        assertEquals("重试", kept[0].hint)
        assertTrue(kept[0].atMillis > 0L)
    }

    @Test
    fun restartKeepsOnlyRecentFive() = withTempFile { file ->
        AndroidTasks.init(file)
        repeat(6) { i -> AndroidTasks.recordFailure(title = "T$i", stage = "下载", message = "错$i") }
        assertEquals(5, AndroidTasks.runner.recentFailures.value.size)
        AndroidTasks.init(file)
        assertEquals(listOf("错1", "错2", "错3", "错4", "错5"), AndroidTasks.runner.recentFailures.value.map { it.message })
    }

    @Test
    fun corruptFileStartsEmptyAndCanRecordAgain() = withTempFile { file ->
        file.writeText("{not json", Charsets.UTF_8)
        AndroidTasks.init(file)
        assertTrue(AndroidTasks.runner.recentFailures.value.isEmpty())
        AndroidTasks.recordFailure(title = "T", stage = "下载", message = "新的错")
        AndroidTasks.init(file)
        assertEquals(listOf("新的错"), AndroidTasks.runner.recentFailures.value.map { it.message })
    }
}
