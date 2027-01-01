package io.github.huang404yan.platypus.core.engine.task

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.task.TaskId
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskJob
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.contract.task.TaskFailureStore
import io.github.huang404yan.platypus.core.contract.task.TaskSnapshot
import io.github.huang404yan.platypus.core.contract.task.TaskSpec
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

/**
 * 桌面端长任务的**槽位**中心：一件事只在这里决定「现在能不能开跑、跑起来以后归谁管」。
 *
 * 它现在只剩一层薄壳 —— 槽位、并发上限、终态、取消后的收尾全在 core 的
 * [io.github.huang404yan.platypus.core.engine.task.DefaultTaskRunner] 里，这里只负责
 * 「把界面用的字符串 key 翻译成 [TaskSpec]」与「记住 key 对应的 [TaskId]」。
 * 之所以薄壳还要留着：一键安装、整合包导入、服务端安装三个调用方只认
 * `open(ONE_CLICK) { … }` 这种写法，而组装根（[LauncherBackend]）还没把 runner 带出来。
 * 等 runner 进了组装根，这一层就可以整个删掉，调用点直接拿实例。
 *
 * 两种用法，界限很清楚：
 * - [open] 占一个并发名额，会出现在 [tasks] 里，用户看得到、点得到取消。
 * - [launch] 不占名额、也不进列表：解析一个压缩包、下一个预览包这类「准备」动作
 *   不算长任务，但同样不能挂在页面的 rememberCoroutineScope 上，否则切页就断。
 *
 * 并发上限来自设置里的 parallelTasks（[parallelLimit]，开程序时由 App 灌一次）。
 * 到上限时 [open] 返回 false，调用方负责说一句人话 —— 老代码是静默 return，
 * 用户看到的只是按钮没反应。
 */
object TaskCenter {

    /** 一键安装占的槽位。 */
    const val ONE_CLICK = "one-click"

    /** 整合包导入占的槽位。 */
    const val MODPACK = "modpack"

    /** 服务端安装占的槽位。 */
    const val SERVER = "server"

    /**
     * 整个进程只这一个。槽位规矩见 [DefaultTaskRunner] 的类注释。
     *
     * 初值 1 是「还没人灌过设置」时的保底值，与搬迁前的老行为一致；
     * 真正生效的数在 core 的 LauncherSettings.parallelTasks。
     */
    private val runner = DefaultTaskRunner(initialParallelLimit = 1)

    /** key 到这次运行的 [TaskId] 的对照，[cancel] 要靠它把字符串翻译成 id。 */
    private val opened = LinkedHashMap<String, TaskId>()

    /**
     * 全部任务，按开跑顺序，**含已经结束的**（历史留在列表里，界面上用户点「知道了」才抹）。
     * 只想知道「现在有几个在跑」用 [running]；画任务卡、胶囊用这一份。
     */
    val tasks: StateFlow<List<TaskSnapshot>> get() = runner.tasks

    /** 最近失败的任务摘要（诊断页用）；与任务列表无关，dismiss 不会清。 */
    val recentFailures: StateFlow<List<TaskFailure>> get() = runner.recentFailures

    /** 启动时把上次落盘的最近失败装回内存；空表等同于没有历史。 */
    fun restoreRecentFailures(items: List<TaskFailure>) {
        runner.replaceRecentFailures(items)
    }

    /** 启动恢复后持续把最近失败变化写回存储；读失败按空表继续，不让坏文件阻断启动。 */
    suspend fun syncRecentFailures(store: TaskFailureStore) {
        val loaded = withContext(Dispatchers.IO) {
            try {
                store.load()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
        restoreRecentFailures(loaded)
        recentFailures.collect { failures ->
            withContext(Dispatchers.IO) {
                try {
                    store.save(failures)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
        }
    }

    /**
     * 同一时刻最多允许几个长任务。
     *
     * 读写都转给 runner：读它的是界面线程，改它的是设置线程，可见性由 runner 的
     * Volatile 字段保证。只调大不调小的写法够用 —— 调小时正在跑的那几个不会被掐断，
     * 只是不再放新的进来。
     */
    var parallelLimit: Int
        get() = runner.parallelLimit
        set(value) {
            runner.setParallelLimit(value)
        }

    /** 还没进终态的那几个，按开跑顺序。界面拿它决定「取消按钮指哪一件事」。 */
    fun running(): List<TaskSnapshot> = runner.tasks.value.filter { it.running }

    /**
     * 占一个槽位并把 [block] 丢到后台跑。
     *
     * @param title 给人看的标题（「安装 1.21.4」「导入光影包.zip」）。不传就退回种类名 ——
     *   顶栏胶囊要显示「是哪几个在跑」，没有标题只能显示一串 key，那不如不显示。
     * @param kind 任务种类。省略时按 [id] 反查（[ONE_CLICK] / [MODPACK] / [SERVER] 等固定 key
     *   的老写法）；同一种任务要同时跑多个时，每次用不同的 [id] 并显式传它，
     *   这样每个任务各有各的槽位、顶栏也能按种类显示文案/图标。
     * @return 拿到槽位返回 true；槽位已满、或同一个 [id] 还在跑，返回 **false** 且什么都不做。
     *   调用方必须处理 false（老代码是静默 return，用户只看到按钮没反应，所以那边改成提示一句）。
     */
    fun open(
        id: String,
        title: String = "",
        strings: UiStrings = UiStringsZhCn,
        kind: TaskKind? = null,
        block: suspend () -> Unit,
    ): Boolean {
        val spec = TaskSpec(
            key = id,
            kind = kind ?: kindOf(id),
            title = title.ifBlank { (kind ?: kindOf(id)).labelOf(strings) },
            // block 是搬家前那套写法（自己 try/catch、自己写状态），这里只补一个成功出口。
            // 它抛的异常由 runner 收成 Failed —— 与自家 catch 的路径不冲突。
            action = { _ ->
                block()
                Outcome.Ok(Unit)
            },
        )
        val taskId = runner.start(spec) ?: return false
        synchronized(opened) { opened[id] = taskId }
        return true
    }

    /** 这个槽位上有没有活的东西（含「已经点了取消、但协程还在收尾」的那一小段）。 */
    fun isBusy(id: String): Boolean = runner.isBusy(id)

    /**
     * 在同一个作用域里跑一段**不占槽位**的后台活。
     *
     * 给「准备」类动作用：解析一个压缩包、从 Modrinth 下一个 .mrpack。它们不算长任务
     * （不占并发名额、不该出现在任务列表里），但同样不能挂在页面的 rememberCoroutineScope 上，
     * 否则切页就断。要取消就把返回的句柄留着。
     */
    fun launch(block: suspend () -> Unit): TaskJob = runner.backstage(block)

    /** 取消一个槽位上的任务；不在跑就什么都不做。 */
    fun cancel(id: String) {
        val taskId = synchronized(opened) { opened[id] } ?: return
        // 取消不在这里摘登记：协程真的结束时会自己摘。
        // 先摘的话，下面这段等待期间它还在写界面状态，就成了「已取消但还在动」。
        runner.cancel(taskId)
    }

    /** 按任务 id 取消（后台任务卡里每行一个的「取消」按钮用它，不依赖槽位 key）。 */
    fun cancelTask(taskId: TaskId) = runner.cancel(taskId)

    /** 从任务列表里抹掉一条已经取消 / 结束的记录。 */
    fun dismissTask(taskId: TaskId) = runner.dismiss(taskId)

    /** 取消并从任务列表里删掉它（弹窗上的「取消并删除」）。 */
    fun cancelAndDismiss(taskId: TaskId) {
        runner.cancel(taskId)
        runner.dismiss(taskId)
    }

    /** 退出应用时把还在跑的统统掐掉，别让 JVM 卡在非 daemon 的 IO 上。 */
    fun cancelAll() = runner.cancelAll()

    /** key 决定种类 —— 种类只影响显示名与将来的分组，不参与槽位判定。 */
    private fun kindOf(id: String): TaskKind = when (id) {
        ONE_CLICK -> TaskKind.ONE_CLICK
        MODPACK -> TaskKind.MODPACK
        SERVER -> TaskKind.SERVER
        else -> TaskKind.OTHER
    }
}
