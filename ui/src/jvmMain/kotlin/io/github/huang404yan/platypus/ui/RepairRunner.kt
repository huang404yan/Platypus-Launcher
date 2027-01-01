package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.install.InstanceRepair
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.repair.RepairProgress
import io.github.huang404yan.platypus.core.engine.repair.RepairStage
import io.github.huang404yan.platypus.core.engine.saves.WorldEntry
import io.github.huang404yan.platypus.core.engine.saves.WorldIssueSeverity
import io.github.huang404yan.platypus.core.engine.saves.WorldRepair
import io.github.huang404yan.platypus.core.engine.saves.WorldRepairStatus
import io.github.huang404yan.platypus.core.engine.task.TaskCenter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** 修复任务修的是存档还是实例。 */
internal enum class RepairKind { WORLD, INSTANCE }

/**
 * 一条后台修复任务。
 *
 * [target] 用来防重：存档看目录、实例看 [instanceKey]，同一目标同时只跑一个。
 */
internal data class RepairJob(
    val id: Long,
    val kind: RepairKind,
    val target: String,
    val title: String,
    val stage: RepairStage? = null,
    /** 0f..1f；null 表示还不知道总量，界面画不确定进度条。 */
    val fraction: Float? = null,
    val doneBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val doneFiles: Int = 0,
    val totalFiles: Int = 0,
    val notice: String = "",
    val noticeIsError: Boolean = false,
    val finished: Boolean = false,
    /** 完成时刻（System.currentTimeMillis）；完成提示从这一刻起保留 3 秒后自动关闭。 */
    val finishedAtMillis: Long = 0L,
)

/** 修复完成提示卡在屏幕上保留的时长；切换页面不重置。 */
internal const val REPAIR_FINISHED_HOLD_MILLIS = 3_000L

internal fun RepairJob.matchesWorld(worldDir: FsPath): Boolean =
    kind == RepairKind.WORLD && target == worldDir.text

internal fun RepairJob.matchesInstance(instance: Instance): Boolean =
    kind == RepairKind.INSTANCE && target == instanceKey(instance)

/**
 * 进程级的后台修复运行器。
 *
 * 修复任务活在页面与弹窗外：关掉确认框、切页、启动游戏都不打断它，界面只订阅 [jobs]。
 * 状态是进程级单例（见 build.gradle.kts 的 inRegister 登记）。
 */
internal object RepairRunner {

    private val lock = Any()
    private var nextJobId = 1L
    // 完成提示的 3 秒自动关闭计时用独立作用域：不能借 TaskCenter，否则会被算成一件新任务。
    private val dismissScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _jobs = MutableStateFlow<List<RepairJob>>(emptyList())

    /** 还挂着的修复任务（在跑 / 已完成等关闭），按开跑顺序。 */
    val jobs: StateFlow<List<RepairJob>> = _jobs.asStateFlow()

    /**
     * 后台修一个存档。先只读诊断：健康或自动修不了的就直接给结论，不备份也不写盘。
     *
     * @return 新 job 的 id；同一世界已有在跑的 job 时返回它原来的 id，不重复开。
     */
    fun startWorld(world: WorldEntry, gameRoot: FsPath, strings: UiStrings): Long {
        val target = world.dir.text
        val id = synchronized(lock) {
            val running = _jobs.value.firstOrNull {
                it.kind == RepairKind.WORLD && it.target == target && !it.finished
            }
            if (running != null) return running.id
            val id = nextJobId++
            val job = RepairJob(
                id = id,
                kind = RepairKind.WORLD,
                target = target,
                title = strings.repairWorldTitle(world.displayName),
                stage = RepairStage.DIAGNOSING,
            )
            _jobs.value = _jobs.value.filterNot {
                it.kind == RepairKind.WORLD && it.target == target && it.finished
            } + job
            id
        }
        TaskCenter.launch { withContext(Dispatchers.IO) { runWorld(id, world, gameRoot, strings) } }
        return id
    }

    /**
     * 后台修一个实例。先只读诊断：没有问题就直接给结论，不下载也不写盘。
     *
     * @param gameDir 游戏根目录（含 versions/、libraries/、assets/，即 InstanceLayout.gameRoot）；
     *   实例自身的版本目录仍以 [Instance.directory] 为准。
     * @return 新 job 的 id；同一实例已有在跑的 job 时返回它原来的 id，不重复开。
     */
    fun startInstance(
        instance: Instance,
        gameDir: FsPath,
        strings: UiStrings,
        manifestCacheFile: FsPath?,
        javaPath: String?,
    ): Long {
        val target = instanceKey(instance)
        val id = synchronized(lock) {
            val running = _jobs.value.firstOrNull {
                it.kind == RepairKind.INSTANCE && it.target == target && !it.finished
            }
            if (running != null) return running.id
            val id = nextJobId++
            val job = RepairJob(
                id = id,
                kind = RepairKind.INSTANCE,
                target = target,
                title = strings.repairInstanceTitle(instance.name),
                stage = RepairStage.DIAGNOSING,
            )
            _jobs.value = _jobs.value.filterNot {
                it.kind == RepairKind.INSTANCE && it.target == target && it.finished
            } + job
            id
        }
        TaskCenter.launch { withContext(Dispatchers.IO) { runInstance(id, instance, gameDir, strings, manifestCacheFile, javaPath) } }
        return id
    }

    /** 关掉一条已完成的修复卡；还在跑的不受影响。 */
    fun dismiss(id: Long) {
        synchronized(lock) {
            _jobs.value = _jobs.value.filterNot { it.id == id && it.finished }
        }
    }

    /** 测试隔离用：清空任务表。还在跑的任务之后写回来的状态会被忽略。 */
    internal fun clear() {
        synchronized(lock) {
            _jobs.value = emptyList()
        }
    }

    private suspend fun runWorld(id: Long, world: WorldEntry, gameRoot: FsPath, strings: UiStrings) {
        val title = strings[UiText.SAVES_REPAIR_TITLE]
        try {
            val diagnosis = WorldRepair.diagnose(world.dir, strings)
            if (diagnosis.healthy) {
                finish(id, strings[UiText.SAVES_REPAIR_HEALTHY], isError = false)
                return
            }
            if (!diagnosis.canAutoRepair) {
                finish(id, strings[UiText.SAVES_REPAIR_NOT_REPAIRABLE], isError = true)
                return
            }
            val done = WorldRepair.repair(world.dir, gameRoot, strings) { progress ->
                applyProgress(id, progress)
            }
            when (done) {
                is Outcome.Ok -> {
                    val report = done.value
                    val remaining = report.remaining.count { it.severity == WorldIssueSeverity.ERROR }
                    val isError = report.status == WorldRepairStatus.PARTIALLY_REPAIRED ||
                        report.status == WorldRepairStatus.NOT_REPAIRABLE
                    finish(id, strings.savesRepairResult(report.status, remaining), isError)
                }
                is Outcome.Failed -> finish(id, strings.failureLine(title, done.reason.message), isError = true)
                Outcome.Cancelled -> finish(id, strings[UiText.SAVES_ACTION_CANCELLED], isError = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            finish(id, strings.failureLine(title, e.message ?: e.javaClass.simpleName), isError = true)
        }
    }

    private suspend fun runInstance(
        id: Long,
        instance: Instance,
        gameDir: FsPath,
        strings: UiStrings,
        manifestCacheFile: FsPath?,
        javaPath: String?,
    ) {
        val title = strings[UiText.LAUNCH_REPAIR_TITLE]
        try {
            val diagnosis = InstanceRepair.diagnose(gameDir, instance, strings, javaPath)
            if (diagnosis.issues.isEmpty()) {
                finish(id, strings[UiText.LAUNCH_REPAIR_NO_ISSUES], isError = false)
                return
            }
            val done = InstanceRepair.repair(
                gameDir = gameDir,
                instance = instance,
                strings = strings,
                manifestCacheFile = manifestCacheFile,
                javaPath = javaPath,
                onProgress = { progress -> applyProgress(id, progress) },
            )
            when (done) {
                is Outcome.Ok -> {
                    val report = done.value
                    finish(
                        id = id,
                        notice = if (report.ok) {
                            strings[UiText.LAUNCH_REPAIR_DONE]
                        } else {
                            strings.launchRepairPartial(report.remaining.size)
                        },
                        isError = !report.ok,
                    )
                }
                is Outcome.Failed -> finish(id, strings.failureLine(title, done.reason.message), isError = true)
                Outcome.Cancelled -> finish(id, strings[UiText.SAVES_ACTION_CANCELLED], isError = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            finish(id, strings.failureLine(title, e.message ?: e.javaClass.simpleName), isError = true)
        }
    }

    private fun applyProgress(id: Long, progress: RepairProgress) {
        update(id) { job ->
            if (job.finished) {
                job
            } else {
                job.copy(
                    stage = progress.stage,
                    fraction = progress.fraction,
                    doneBytes = progress.doneBytes,
                    totalBytes = progress.totalBytes,
                    doneFiles = progress.doneFiles,
                    totalFiles = progress.totalFiles,
                )
            }
        }
    }

    private fun finish(id: Long, notice: String, isError: Boolean) {
        update(id) { job ->
            job.copy(
                stage = RepairStage.DONE,
                fraction = 1f,
                notice = notice,
                noticeIsError = isError,
                finished = true,
                finishedAtMillis = System.currentTimeMillis(),
            )
        }
        // 完成提示 3 秒后自动关闭；切页、副页面盖上都照常计时（按完成时刻算，不看何时被画出来）。
        dismissScope.launch {
            delay(REPAIR_FINISHED_HOLD_MILLIS)
            dismiss(id)
        }
    }

    private fun update(id: Long, transform: (RepairJob) -> RepairJob) {
        synchronized(lock) {
            _jobs.value = _jobs.value.map { if (it.id == id) transform(it) else it }
        }
    }
}
