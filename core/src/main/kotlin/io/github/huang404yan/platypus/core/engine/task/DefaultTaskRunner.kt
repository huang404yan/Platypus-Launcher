package io.github.huang404yan.platypus.core.engine.task

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.task.TaskId
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.contract.task.TaskPhase
import io.github.huang404yan.platypus.core.contract.task.TaskProgress
import io.github.huang404yan.platypus.core.contract.task.TaskRunner
import io.github.huang404yan.platypus.core.contract.task.TaskSnapshot
import io.github.huang404yan.platypus.core.contract.task.TaskSpec
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * [TaskRunner] 的进程级实现。整个程序只要一个，放在组合根里持有。
 *
 * 槽位规则与搬迁前一致，只是多带了三样东西：种类、标题、终态。
 *
 * - **到上限就拒，不排队。** 排队会让用户点完按钮看不到任何反应（连「排队中」都没有），
 *   而老行为的提示语（「上一次还在跑，先等它结束」）是用户已经熟悉的。要排队是另一件事，
 *   改这里一处即可，别在调用方各写一遍。
 * - **先登记再 start。** 直接 `launch` 会在极窄的窗口里出现「已经在跑但表里没有」，
 *   那时 [cancel] 找不着它，用户点取消毫无反应。
 * - **取消不在这里摘登记。** 摘的是协程真正结束时的完成回调；先摘的话，等待期间它还在写界面状态，
 *   就成了「已取消但还在动」。
 */
class DefaultTaskRunner(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    initialParallelLimit: Int = 1,
    private val now: () -> Long = System::currentTimeMillis,
    private val strings: UiStrings = UiStringsZhCn,
) : TaskRunner {

    private val lock = Any()
    private val handlers = LinkedHashMap<TaskId, Job>()

    /** key 是 [TaskSpec.key]，值是最新那次的 id。取消后到收尾前仍在表里，所以同一个 key 不会被叠两次。 */
    private val byKey = LinkedHashMap<String, TaskId>()

    private val nextId = AtomicLong(1L)

    @Volatile
    private var limit: Int = initialParallelLimit.coerceAtLeast(1)

    private val _tasks = MutableStateFlow<List<TaskSnapshot>>(emptyList())

    override val tasks: StateFlow<List<TaskSnapshot>> = _tasks.asStateFlow()

    private val _recentFailures = MutableStateFlow<List<TaskFailure>>(emptyList())

    override val recentFailures: StateFlow<List<TaskFailure>> = _recentFailures.asStateFlow()

    override val parallelLimit: Int get() = limit

    override fun setParallelLimit(limitValue: Int) {
        limit = limitValue.coerceAtLeast(1)
    }

    override fun start(spec: TaskSpec): TaskId? {
        val id = TaskId(nextId.getAndIncrement())
        val entry = TaskSnapshot(
            id = id,
            key = spec.key,
            kind = spec.kind,
            title = spec.title,
            phase = TaskPhase.Queued,
            startedAtMillis = now(),
        )
        synchronized(lock) {
            if (byKey.containsKey(spec.key)) return null
            if (handlers.size >= limit) return null
            // 懒启动 + 登记完再 start：见类注释。
            val job = scope.launch(start = CoroutineStart.LAZY) { body(spec, id) }
            handlers[id] = job
            byKey[spec.key] = id
            _tasks.value = _tasks.value + entry
            job.invokeOnCompletion { forget(id, job) }
            job.start()
        }
        return id
    }

    override fun cancel(id: TaskId) {
        // 取消不在这里摘登记：协程真的结束时完成回调会摘。先摘的话，
        // 下面这段等待期间它还在写界面状态，就成了「已取消但还在动」。
        val job = synchronized(lock) { handlers[id] } ?: return
        // 快照先于 job.cancel() 进 Cancelled：否则吞掉取消后直接返回成功的任务可能
        // 在 job.cancel() 之后、这里 update 之前把 Done 写进去，取消就成了 Done。
        update(id) {
            if (it.finished) it
            else it.copy(phase = TaskPhase.Cancelled, progress = null, finishedAtMillis = now())
        }
        job.cancel()
    }

    override fun cancelAll() {
        val ids = synchronized(lock) { handlers.keys.toList() }
        ids.forEach { cancel(it) }
    }

    override fun dismiss(id: TaskId) {
        synchronized(lock) {
            val current = _tasks.value.firstOrNull { it.id == id } ?: return
            if (current.running) return
            _tasks.value = _tasks.value.filterNot { it.id == id }
        }
    }

    override fun backstage(block: suspend () -> Unit): TaskJob {
        val job = scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // 后台任务没有页面状态机替它接异常：记下来，不让它打穿到作用域（Android 上会崩进程）。
                val title = strings.taskBackstageTitle
                recordFailure(
                    TaskFailure(
                        kind = TaskKind.OTHER,
                        title = title,
                        stage = title,
                        message = (e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: strings.taskUnknownError)).take(MAX_TEXT_LENGTH),
                        cause = describeThrowable(e).take(MAX_TEXT_LENGTH),
                        atMillis = now(),
                    ),
                )
            }
        }
        return object : TaskJob {
            override suspend fun join() = job.join()
            override fun cancel() {
                job.cancel()
            }
        }
    }

    override fun isBusy(key: String): Boolean = synchronized(lock) { byKey.containsKey(key) }

    private suspend fun body(spec: TaskSpec, id: TaskId) {
        update(id) { if (it.finished) it else it.copy(phase = TaskPhase.Running) }
        val outcome = try {
            spec.action { progress -> update(id) { if (it.finished) it else it.copy(progress = progress) } }
        } catch (e: CancellationException) {
            // 取消不是失败：往上抛让协程正常结束，终态在 forget 里落。
            throw e
        } catch (e: Throwable) {
            // 任务方没按约定返回 Outcome 而是直接抛了，也收成一条能读的失败，
            // 别让异常打穿到作用域的默认处理器上变成一句堆栈。
            Outcome.Failed(
                FailureReason(
                    stage = spec.kind.labelOf(strings),
                    message = e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: strings.taskUnknownError),
                    cause = e,
                ),
            )
        }
        val finishedAt = now()
        // 终态不可改写：取消先落地时，迟到的成功/失败只能收尾，不能覆盖快照。
        when (outcome) {
            is Outcome.Ok -> update(id) {
                if (it.finished) it
                else it.copy(phase = TaskPhase.Done, progress = null, finishedAtMillis = finishedAt)
            }
            is Outcome.Failed -> completeFailed(id, spec, outcome.reason, finishedAt)
            Outcome.Cancelled -> update(id) {
                if (it.finished) it
                else it.copy(phase = TaskPhase.Cancelled, progress = null, finishedAtMillis = finishedAt)
            }
        }
    }

    /** 终态与失败摘要同一把锁写入：快照已被取消或摘掉时不得再记失败。 */
    private fun completeFailed(id: TaskId, spec: TaskSpec, reason: FailureReason, atMillis: Long) {
        synchronized(lock) {
            val current = _tasks.value.firstOrNull { it.id == id } ?: return
            if (current.finished) return
            _tasks.value = _tasks.value.map {
                if (it.id == id) current.copy(phase = TaskPhase.Failed(reason), progress = null, finishedAtMillis = atMillis) else it
            }
            recordFailure(spec, reason, atMillis)
        }
    }

    private inline fun update(id: TaskId, crossinline change: (TaskSnapshot) -> TaskSnapshot) {
        synchronized(lock) {
            val next = _tasks.value.map { if (it.id == id) change(it) else it }
            _tasks.value = next
        }
    }

    private fun recordFailure(spec: TaskSpec, reason: FailureReason, atMillis: Long) {
        recordFailure(
            TaskFailure(
                kind = spec.kind,
                title = spec.title.take(MAX_TEXT_LENGTH),
                stage = reason.stage.take(MAX_TEXT_LENGTH),
                message = reason.message.take(MAX_TEXT_LENGTH),
                cause = reason.cause?.let { describeThrowable(it).take(MAX_TEXT_LENGTH) },
                hint = reason.hint?.take(MAX_TEXT_LENGTH),
                atMillis = atMillis,
            ),
        )
    }

    override fun recordFailure(failure: TaskFailure) {
        synchronized(lock) {
            _recentFailures.value = (_recentFailures.value + failure).takeLast(MAX_RECENT_FAILURES)
        }
    }

    /** 启动时把上次落盘的最近失败装回内存；仍只保留实现自己的上限。 */
    fun replaceRecentFailures(items: List<TaskFailure>) {
        synchronized(lock) {
            _recentFailures.value = items.takeLast(MAX_RECENT_FAILURES)
        }
    }

    private fun describeThrowable(cause: Throwable): String {
        val name = cause::class.qualifiedName ?: cause::class.simpleName ?: "Throwable"
        val message = cause.message?.takeIf { it.isNotBlank() } ?: return name
        return name + ": " + message
    }

    /**
     * 摘登记。
     *
     * 带 job 参数是为了防一个很窄但真实的情况：同一个 key 取消后立刻又开一个新的，
     * 旧协程的完成回调慢一步才到，若不比对就会把新登记删掉 —— 新任务随即「消失」，
     * [cancel] 再也找不到它。
     *
     * 被取消的任务在这里补上终态：协程体里那段 `update` 在取消时可能根本没机会跑完。
     */
    private fun forget(id: TaskId, job: Job) {
        synchronized(lock) {
            if (handlers[id] !== job) return
            handlers.remove(id)
            byKey.entries.firstOrNull { it.value == id }?.let { byKey.remove(it.key) }
            _tasks.value = _tasks.value.map {
                // 已经是终态（正常跑完 / 失败）就别盖掉那条更有信息量的记录；
                // 没到终态就没别的可能了 —— 协程结束而没写终态，只有被取消。
                if (it.id != id || it.finished) it
                else it.copy(phase = TaskPhase.Cancelled, progress = null, finishedAtMillis = now())
            }
        }
    }

    private companion object {
        const val MAX_RECENT_FAILURES = 5
        const val MAX_TEXT_LENGTH = 500
    }
}
