package io.github.huang404yan.platypus.core.contract.task

/** 最近任务失败的落盘存储：实现自己保证读失败/坏文件按空表处理，不抛给启动流程。 */
interface TaskFailureStore {
    fun load(): List<TaskFailure>

    fun save(failures: List<TaskFailure>)
}
