package io.github.huang404yan.platypus.core.contract.task

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import kotlinx.coroutines.flow.StateFlow

/**
 * 进程级长任务的统一入口。
 *
 * 为什么要有它：一键安装、整合包导入、服务端安装、安卓那边五个 Runner，
 * 原来各自写了一遍「一个 SupervisorJob 的 CoroutineScope 加一个 job 字段」，
 * 于是「同时只跑一个」这条规矩也抄了好几遍，想放开并发就得逐个改，漏一处就变成
 * 「下载能并发、导入不能」，用户看到的是「有时候行有时候不行」。
 *
 * 两种用法，界限很清楚：
 * - [start] 占一个并发名额，会出现在 [tasks] 里，用户看得到、点得到取消。
 * - [backstage] 不占名额，也不进列表：解析一个压缩包、下一个预览包这类「准备」动作
 *   不算长任务，但同样不能挂在页面作用域上，否则切页就断。
 */
interface TaskRunner {

    /** 现在最多允许同时跑几个 [start] 出来的任务。读它的人可能在界面线程，实现要保证可见性。 */
    val parallelLimit: Int

    /**
     * 全部任务，按开跑顺序；结束的也从列表里摘掉（历史不在这里）。
     *
     * 只放 [start] 出来的任务。[backstage] 的不进这里 —— 它们不该出现在用户的任务列表里。
     */
    val tasks: StateFlow<List<TaskSnapshot>>

    /**
     * 最近失败的任务，按发生顺序（旧→新），只留最近若干条（由实现定）。
     * 取消与成功不进来；条目与 [tasks] 的生命周期无关，用户点「知道了」也不会清掉。
     */
    val recentFailures: StateFlow<List<TaskFailure>>

    /**
     * 外部自己接住并转成页面状态的失败也记进 [recentFailures]（安卓各任务不走 [start]，
     * 失败由各自页面收住后上报）；与 [start]/[backstage] 的失败共用同一份记录与条数上限。
     */
    fun recordFailure(failure: TaskFailure)

    /**
     * 占一个名额并把 [spec] 丢到后台跑。
     *
     * @return 拿到名额返回 [TaskId]；名额已满、或同一个 [TaskSpec.key] 还在跑，返回 **null** 且什么都不做。
     *   调用方必须处理 null —— 老代码是静默 return，用户只看到按钮点下去没反应。
     */
    fun start(spec: TaskSpec): TaskId?

    /** 取消一个任务；不在跑就什么都不做。已写好的文件留在盘上，由各任务自己决定怎么复用。 */
    fun cancel(id: TaskId)

    /** 从列表里抹掉一条**已结束**的记录（用户点了「知道了」）。还在跑的不受影响。 */
    fun dismiss(id: TaskId)

    /** 退出应用时把还在跑的统统掐掉，别让进程卡在非 daemon 的 IO 上。 */
    fun cancelAll()

    /**
     * 在同一个作用域里跑一段**不占名额**的后台活，返回可取消的 [TaskJob]。
     *
     * 需要取消就把返回的句柄留着；只是不想让它随页面销毁而断，丢掉返回值即可。
     */
    fun backstage(block: suspend () -> Unit): TaskJob

    /** 改并发上限。调小时正在跑的那几个不会被掐断，只是不再放新的进来。 */
    fun setParallelLimit(limit: Int)

    /** 某个 key 上有没有活的东西（含「已经点了取消、但协程还在收尾」的那一小段）。 */
    fun isBusy(key: String): Boolean
}

/**
 * 任务的一次启动请求。
 *
 * [action] 里的 [report] 只在任务开始时给的协程里有效，别存下来事后调。
 * 返回 [Outcome.Failed] 与直接抛异常等价（实现会把异常包成 Failed），但前者能带一句给人读的原因与 [FailureReason.hint]。
 */
data class TaskSpec(
    /** 同一个 key 在跑时，再 [TaskRunner.start] 会被拒。用页面级的固定名字，别用时间戳。 */
    val key: String,
    val kind: TaskKind,
    /** 给人看的标题，会出现在任务列表与顶栏胶囊里。 */
    val title: String,
    val action: suspend (report: (TaskProgress) -> Unit) -> Outcome<Unit>,
)

/**
 * 任务的种类。
 *
 * 加一种任务 = 在这里加一个分支 + 各自界面按它过滤，不动状态机。
 * 这是与「每种任务一个 StateFlow + 一枚 job 字段」相比唯一真正省下来的东西。
 *
 * 枚举值本身进日志与 [FailureReason.stage]，不跟语言走；界面上的名字由
 * `engine/task/TaskKinds.kt` 里的 `labelOf` 现取，与 InstallStep 同一个先例。
 */
enum class TaskKind {
    ONE_CLICK,
    MODPACK,
    SERVER,
    JAVA,
    GRAPHICS,
    INSTANCE_COPY,
    OTHER,
}

/** 任务的生命周期。终态三个，进终态之后不会再变。 */
sealed interface TaskPhase {
    data object Queued : TaskPhase
    data object Running : TaskPhase
    data object Done : TaskPhase
    data class Failed(val reason: FailureReason) : TaskPhase
    data object Cancelled : TaskPhase
}

/**
 * 任务进度。
 *
 * [total] 为 0 表示「还不知道有多大」，这时只有 [detail] 有意义；
 * 界面别拿 0 去算百分比，那会一直显示 0%（下载开始时还没拿到 Content-Length 就是这个样子）。
 */
data class TaskProgress(
    /** 一句话说明现在在干什么，例如「正在下载 library.jar」。 */
    val detail: String = "",
    val done: Long = 0L,
    val total: Long = 0L,
) {
    /** 已知总量时才有意义，夹在 0..1。 */
    val fraction: Float
        get() = if (total > 0L) (done.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

    val known: Boolean get() = total > 0L
}

/** 任务列表里的一行。界面拿它画胶囊与任务卡，不再各自维护一份 `XxxState`。 */
data class TaskSnapshot(
    val id: TaskId,
    val key: String,
    val kind: TaskKind,
    val title: String,
    val phase: TaskPhase,
    val progress: TaskProgress? = null,
    val startedAtMillis: Long = 0L,
    val finishedAtMillis: Long = 0L,
) {
    val running: Boolean get() = phase is TaskPhase.Queued || phase is TaskPhase.Running
    val finished: Boolean get() = !running
}

/** 最近一次任务失败的摘要，给诊断页与诊断包用；进程内保留，不落盘、不跨重启。 */
data class TaskFailure(
    val kind: TaskKind,
    val title: String,
    val stage: String,
    val message: String,
    /** 原始异常的类名与消息，用来在日志或代码里搜；没有原始异常时为 null。 */
    val cause: String? = null,
    val hint: String? = null,
    val atMillis: Long = 0L,
)

/** 任务句柄。只用它来取消，不拿它读状态（状态一律走 [TaskRunner.tasks]）。 */
@JvmInline
value class TaskId(val value: Long)

/** [TaskRunner.backstage] 返回的句柄。这里只暴露「等它跑完」与「取消它」两件事。 */
interface TaskJob {
    suspend fun join()
    fun cancel()
}
