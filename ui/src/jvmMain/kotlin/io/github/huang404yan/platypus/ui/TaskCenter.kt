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
 * 现在三处的差别只剩「槽位 id」与「拿不到槽位时说什么」，规矩只有这一份。
 *
 * 这一版**并发上限固定为 1**（[parallelLimit] 默认值），与搬迁前的行为逐条等价：
 * 正在跑时再点按钮，[open] 返回 false，调用方照旧提示一句「上一次还在跑」。
 * 接到设置里的 `parallelTasks` 是下一步（docs/66 的主线 3b），那时这里换成排队而不是拒绝。
 */
internal object TaskCenter {

    /** 一键安装占的槽位。 */
    const val ONE_CLICK = "one-click"

    /** 整合包导入占的槽位。3b 搬进来之后才用得上。 */
    const val MODPACK = "modpack"

    /** 服务端安装占的槽位。同上。 */
    const val SERVER = "server"

    /**
     * 同一时刻最多允许几个长任务。
     *
     * 用 `@Volatile` 而不是普通字段：读它的地方在界面线程，改它的是设置线程。
     * 只调大不调小的写法够用 —— 调小时正在跑的那几个不会被掐断，只是不再放新的进来。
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
     * @return 拿到槽位返回 true；槽位已满、或同一个 id 已经在跑，返回 **false** 且什么都不做。
     *   调用方必须处理 false（老代码是静默 return，用户只看到按钮没反应，所以那边改成提示一句）。
     */
    fun open(id: String, block: suspend () -> Unit): Boolean {
        synchronized(lock) {
            if (slots.containsKey(id) || slots.size >= parallelLimit) return false
            // 先登记再 start：直接 launch 会在极窄的窗口里出现「已经在跑但表里没有」，
            // 那时 cancel 找不着它，用户点取消毫无反应。懒启动 + 登记完再 start 没有这个窗口。
            val job = scope.launch(start = CoroutineStart.LAZY) { block() }
            slots[id] = job
            job.invokeOnCompletion { release(id) }
            _running.value = slots.keys.toList()
            job.start()
            return true
        }
    }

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

    private fun release(id: String) {
        synchronized(lock) {
            slots.remove(id)
            _running.value = slots.keys.toList()
        }
    }
}
