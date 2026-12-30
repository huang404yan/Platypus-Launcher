package io.github.huang404yan.platypus.core.engine.task

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskFailureStore
import io.github.huang404yan.platypus.core.platform.fs.AtomicFiles
import java.io.File

/** 最近任务失败的文件落盘：缺/坏文件读作空表，写入走 AtomicFiles（失败时原文件不动）。 */
class FileTaskFailureStore(private val file: File) : TaskFailureStore {
    override fun load(): List<TaskFailure> =
        runCatching { if (file.isFile) TaskFailureCodec.decode(file.readText(Charsets.UTF_8)) else emptyList() }
            .getOrDefault(emptyList())

    override fun save(failures: List<TaskFailure>) {
        AtomicFiles.writeText(file, TaskFailureCodec.encode(failures))
    }
}
