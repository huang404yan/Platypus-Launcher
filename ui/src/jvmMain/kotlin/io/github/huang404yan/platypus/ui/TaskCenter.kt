package io.github.huang404yan.platypus.ui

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
 * 进程级长任务的**槽位**中心：一件事只在这里决定「现在能不能开跑、跑起来以后归谁管」。
 *
 * 为什么要有它：一键安装、整合包导入、服务端安装三处原来各写了一遍
 * 「一个 SupervisorJob 的 CoroutineScope 加一个 job 字段」，
 * 三份代码结构一模一样，于是「同时只跑一个」这条规矩也被抄了三遍，
 * 想放开并发就得改三处，漏一处就变成「下载能并发、导入不能」，用户看到的是「有时候行有时候不行」。
 *
 * 现在三处的差别只剩「槽位 id」与「拿不到槽位时说什么」，规矩只有这一份；
 * 连 [launch] 这类不占槽位的准备动作也共用同一个作用域 —— 挂在页面上会被「切页」打断，
 * 挂在这里不会。
 *
 * 并发上限来自设置里的 parallelTasks（[parallelLimit]，开程序时由 App 灌一次）。
 * 到上限时 [open] 返回 false，调用方负责说一句人话 —— 老代码是静默 return，
 * 用户看到的只是按钮没反应。
 */
internal object TaskCenter {

    /** 一键安装占的槽位。 */
    const val ONE_CLICK = "one-click"

    /** 整合包导入占的槽位。 */
    const val MODPACK = "modpack"

    /** 服务端安装占的槽位。 */
    const val SERVER = "server"

    /**
     * 同一时刻最多允许几个长任务。
     *
     * 用 Volatile 而不是普通字段：读它的地方在界面线程，改它的是设置线程。
     * 只调大不调小的写法够用 —— 调小时正在跑的那几个不会被掐断，只是不再放新的进来。
     *
     * 这里的 1 是「还没人灌过」时的保底值，与搬迁前的老行为一致；
     * 真正生效的数在 core 的 LauncherSettings.parallelTasks。
     */
    @Volatile
    var parallelLimit: Int = 1

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val slots = LinkedHashMap<String, Job>()

    private val _running = MutableStateFlow<List<String>>(emptyList())

    /** 正在占槽的 id，按开跑顺序。界面拿它决定「取消按钮指哪一件事」。 */
    val running: StateFlow<List<String>> = _running.asStateFlow()

    /**
     * 占一个槽位并把 [block] 丢到后台跑。
     *
     * @return 拿到槽位返回 true；槽位已满、或同一个 id 还在跑，返回 **false** 且什么都不做。
     *   调用方必须处理 false（老代码是静默 return，用户只看到按钮没反应，所以那边改成提示一句）。
     */
    fun open(id: String, block: suspend () -> Unit): Boolean {
        synchronized(lock) {
            if (slots.containsKey(id) || slots.size >= parallelLimit) return false
            // 先登记再 start：直接 launch 会在极窄的窗口里出现「已经在跑但表里没有」，
            // 那时 cancel 找不着它，用户点取消毫无反应。懒启动 + 登记完再 start 没有这个窗口。
            val job = scope.launch(start = CoroutineStart.LAZY) { block() }
            slots[id] = job
            job.invokeOnCompletion { release(id, job) }
            _running.value = slots.keys.toList()
            job.start()
            return true
        }
    }

    /** 这个槽位上有没有活的东西（含「已经点了取消、但协程还在收尾」的那一小段）。 */
    fun isBusy(id: String): Boolean = synchronized(lock) { slots.containsKey(id) }

    /**
     * 在同一个作用域里跑一段**不占槽位**的后台活，返回可取消的 [Job]。
     *
     * 给「准备」类动作用：解析一个压缩包、从 Modrinth 下一个 .mrpack。它们不算长任务
     * （不占并发名额、不该出现在任务列表里），但同样不能挂在页面的 rememberCoroutineScope 上，
     * 否则切页就断。
     */
    fun launch(block: suspend () -> Unit): Job = scope.launch { block() }

    /** 取消一个槽位上的任务；不在跑就什么都不做。 */
    fun cancel(id: String) {
        val job = synchronized(lock) { slots[id] } ?: return
        // 取消不在这里摘登记：协程真的结束时 invokeOnCompletion 会摘。
        // 先摘的话，下面这段等待期间它还在写界面状态，就成了「已取消但还在动」。
        job.cancel()
    }

    /** 退出应用时把还在跑的统统掐掉，别让 JVM 卡在非 daemon 的 IO 上。 */
    fun cancelAll() {
        val jobs = synchronized(lock) { slots.values.toList() }
        jobs.forEach { it.cancel() }
    }

    /**
     * 摘登记。
     *
     * 带 job 参数是为了防一个很窄但真实的情况：同一个 id 取消后立刻又开一个新的，
     * 旧协程的完成回调慢一步才到，若不比对就会把新登记删掉 —— 新任务随即「消失」，
     * cancel 再也找不到它。
     */
    private fun release(id: String, job: Job) {
        synchronized(lock) {
            if (slots[id] !== job) return
            slots.remove(id)
            _running.value = slots.keys.toList()
        }
    }
}
