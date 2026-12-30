package io.github.huang404yan.platypus.desktop

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskFailureStore
import io.github.huang404yan.platypus.core.engine.task.TaskFailureCodec
import java.io.File

/** 桌面端最近任务失败落盘：配置目录下的 task-failures.json；坏文件按空表，不拖垮启动。 */
internal class FileTaskFailureStore(private val file: File) : TaskFailureStore {
    override fun load(): List<TaskFailure> =
        runCatching { if (file.isFile) TaskFailureCodec.decode(file.readText(Charsets.UTF_8)) else emptyList() }
            .getOrDefault(emptyList())

    override fun save(failures: List<TaskFailure>) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(TaskFailureCodec.encode(failures), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }
}
