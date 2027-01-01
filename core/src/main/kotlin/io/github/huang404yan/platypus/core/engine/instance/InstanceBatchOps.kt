package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.mods.InstanceMods
import io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateChecker
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateResult
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateStatus
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateTransaction
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 一条实例的批量结果：[ok] 为 false 时 [message] 是能直接显示的原因。 */
data class BatchItemResult(
    val id: String,
    val name: String,
    val ok: Boolean,
    val message: String,
)

/**
 * 一轮批量操作的台账：成功与失败各列一份，失败不中断也不回滚已成功的。
 *
 * 多实例玩家的预期是「能成的都成了，不能成的告诉我为什么」——所以汇总时
 * 不能只说「N 成功 M 失败」，还得把失败原因逐条列出来（[summarize]）。
 */
data class BatchReport(
    val succeeded: List<BatchItemResult>,
    val failed: List<BatchItemResult>,
) {
    /** 直接能显示的汇总句：成败计数在前，失败原因逐条跟在后面。 */
    fun summarize(strings: UiStrings): String {
        val base = strings.batchSummary(succeeded.size, failed.size)
        if (failed.isEmpty()) return base
        val detail = failed.joinToString(strings.listSeparator()) { item ->
            strings.batchItemFailed(item.name, item.message)
        }
        return base + " " + strings[UiText.INSTANCE_BATCH_FAILED_LABEL] + " " + detail
    }
}

/**
 * 多实例批量操作的核心 seam（docs/73 B13）。
 *
 * 四个批量动作（检查更新 / 更新模组 / 改内存与 Java / 导出备份）都长同一个样子：
 * 外层逐实例执行，一条失败不让后面的白等，成败逐条记进 [BatchReport]。这个
 * 「外层怎么记账」的规矩只有一份，放在 core 才能单测盯着；每个动作里真正干活的
 * 那一步复用单实例的既有能力（[ModUpdateChecker]、[InstanceEdits]、[InstanceArchive]），
 * 并以可注入参数暴露给单测塞假实现。
 */
object InstanceBatchOps {

    private const val STAGE_BATCH = "instance-batch"
    private const val STAGE_BATCH_EDIT = "instance-batch-edit"
    private const val STAGE_BATCH_UPDATE_MODS = "instance-batch-update-mods"

    /**
     * 逐实例跑 [action]，一条失败不中断其余；取消时停在这一条，跑完的照记账。
     *
     * action 抛出的取消原样向上冒（见 [Outcome.Cancelled] 的口径），普通异常折成
     * 该实例的失败原因，不让一条坏实例掀翻整轮批量。
     */
    suspend fun runEach(
        instances: List<Instance>,
        strings: UiStrings,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
        action: suspend (Instance) -> Outcome<String>,
    ): BatchReport {
        val succeeded = mutableListOf<BatchItemResult>()
        val failed = mutableListOf<BatchItemResult>()
        var done = 0
        for (instance in instances) {
            onProgress(done, instances.size, instance.name)
            val outcome = try {
                action(instance)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Outcome.Failed(
                    FailureReason(
                        stage = STAGE_BATCH,
                        message = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName,
                        cause = e,
                    ),
                )
            }
            done++
            when (outcome) {
                is Outcome.Ok -> succeeded += BatchItemResult(instance.id, instance.name, ok = true, message = outcome.value)
                is Outcome.Failed -> failed += BatchItemResult(instance.id, instance.name, ok = false, message = outcome.reason.message)
                Outcome.Cancelled -> return BatchReport(succeeded, failed)
            }
        }
        return BatchReport(succeeded, failed)
    }

    /** 单实例「扫 mods/ 问 Modrinth」这一步，批量检查与批量更新共用。 */
    fun defaultCheck(
        strings: UiStrings,
    ): suspend (Instance) -> Outcome<List<ModUpdateResult>> = { instance ->
        ModUpdateChecker.check(
            modsDir = InstanceMods.modsDirOf(instance),
            gameVersion = instance.gameVersion,
            loader = instance.loader,
            strings = strings,
        )
    }

    /**
     * 批量检查更新：每个实例各自问一遍 Modrinth，结论一句「有 N 个可更新」。
     * 只查不改：盘上一个文件都不动。
     */
    suspend fun checkUpdates(
        instances: List<Instance>,
        strings: UiStrings,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
        check: suspend (Instance) -> Outcome<List<ModUpdateResult>> = defaultCheck(strings),
    ): BatchReport = runEach(instances, strings, onProgress) { instance ->
        when (val found = check(instance)) {
            is Outcome.Ok -> {
                val outdated = found.value.count { it.status == ModUpdateStatus.OUTDATED && it.latest != null }
                Outcome.Ok(strings.batchCheckUpdatesDone(outdated))
            }
            is Outcome.Failed -> Outcome.Failed(found.reason)
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /**
     * 批量更新模组：先逐实例检查，再把判为 OUTDATED 的逐个换上新版。
     *
     * 一条模组更新失败不影响同一实例里其余模组，也不回滚已换上的（事务自身
     * 只回滚它那一条）；整个实例有失败时按该实例失败记账，成功几个照说。
     */
    suspend fun updateMods(
        instances: List<Instance>,
        flow: ModInstallFlow,
        historyFile: FsPath?,
        strings: UiStrings,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
        check: suspend (Instance) -> Outcome<List<ModUpdateResult>> = defaultCheck(strings),
        install: suspend (Instance, ModUpdateResult) -> Outcome<Unit> = { instance, result ->
            val latest = result.latest
            if (latest == null) {
                Outcome.Failed(
                    FailureReason(STAGE_BATCH_UPDATE_MODS, strings[UiText.INSTANCE_BATCH_UPDATE_NO_TARGET]),
                )
            } else when (
                val done = ModUpdateTransaction.installUpdate(
                    flow = flow,
                    gameDir = InstanceLayouts.of(instance).gameDir,
                    old = result,
                    latest = latest,
                    title = result.project?.title ?: result.title,
                    instanceDir = instance.directory,
                    historyFile = historyFile,
                    strings = strings,
                )
            ) {
                is Outcome.Ok -> Outcome.Ok(Unit)
                is Outcome.Failed -> Outcome.Failed(done.reason)
                Outcome.Cancelled -> Outcome.Cancelled
            }
        },
    ): BatchReport = runEach(instances, strings, onProgress) { instance ->
        when (val found = check(instance)) {
            is Outcome.Ok -> {
                val targets = found.value.filter { it.status == ModUpdateStatus.OUTDATED && it.latest != null }
                if (targets.isEmpty()) return@runEach Outcome.Ok(strings.batchCheckUpdatesDone(0))
                // 与单实例的 updateMany 同一规矩：一条模组更新失败不让其余的白等，
                // 失败原因记在本实例的账上，已换上的不回滚。
                var updated = 0
                var firstFailure: Pair<String, FailureReason>? = null
                for (target in targets) {
                    when (val done = install(instance, target)) {
                        is Outcome.Ok -> updated++
                        is Outcome.Failed -> {
                            if (firstFailure == null) firstFailure = target.fileName to done.reason
                        }
                        Outcome.Cancelled -> return@runEach Outcome.Cancelled
                    }
                }
                val failedCount = targets.size - updated
                if (failedCount == 0) return@runEach Outcome.Ok(strings.batchUpdateModsDone(updated))
                val failure = firstFailure!!
                Outcome.Failed(
                    FailureReason(
                        stage = STAGE_BATCH_UPDATE_MODS,
                        message = strings.batchUpdateModsPartial(updated, failedCount) +
                            " " + strings.batchItemFailed(failure.first, failure.second.message),
                        cause = failure.second.cause,
                        hint = failure.second.hint,
                    ),
                )
            }
            is Outcome.Failed -> Outcome.Failed(found.reason)
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /**
     * 批量改内存与 Java：同一组输入套到每个实例上，走 [InstanceEdits.fromInput]
     * 的同一套校验（整数、夹紧、锁定拦截）。某一条改失败不影响已保存的其它实例，
     * 也没有「改一半退回去」——每个实例本来就是独立落盘。
     */
    suspend fun applyEdits(
        instances: List<Instance>,
        memoryText: String,
        jvmArgsText: String,
        javaPath: String,
        strings: UiStrings,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
        // commit 放在最后：调用方用尾随 lambda 传它（Kotlin 尾随 lambda 恒绑最后一个参数）。
        commit: suspend (Instance) -> Outcome<Unit>,
    ): BatchReport = runEach(instances, strings, onProgress) { instance ->
        when (val edited = InstanceEdits.fromInput(instance, memoryText, jvmArgsText, javaPath, strings = strings)) {
            is InstanceEditResult.Invalid -> Outcome.Failed(FailureReason(STAGE_BATCH_EDIT, edited.message))
            is InstanceEditResult.Ok -> {
                if (edited.lockedRefused) {
                    Outcome.Failed(FailureReason(STAGE_BATCH_EDIT, strings.instanceLocked))
                } else {
                    when (val saved = commit(edited.instance)) {
                        is Outcome.Ok -> Outcome.Ok(InstanceEdits.savedMessage(edited, strings))
                        is Outcome.Failed -> Outcome.Failed(saved.reason)
                        Outcome.Cancelled -> Outcome.Cancelled
                    }
                }
            }
        }
    }

    /**
     * 批量导出备份：每个实例往 [targetDir] 打一份自己的 zip。
     *
     * 文件名取 [InstanceArchive.suggestedNameOf]；与目录里已有的或本轮已占用的
     * 撞名时往后编 `-2`、`-3`——批量导出是「一份都不想少」，悄悄覆盖等于替用户
     * 删了他上次的备份。
     */
    suspend fun exportBackups(
        instances: List<Instance>,
        targetDir: FsPath,
        strings: UiStrings,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
        backup: suspend (Instance, FsPath) -> Outcome<InstanceArchiveResult> = { instance, target ->
            withContext(Dispatchers.IO) { InstanceArchive.backup(instance, target, strings) }
        },
    ): BatchReport {
        val used = mutableSetOf<String>()
        val names: Map<String, String> = instances.associate { instance ->
            val base = instance.id.ifBlank { "instance" }
            var name = base + ".zip"
            var index = 2
            while (!used.add(name.lowercase()) || LocalFiles.exists(targetDir.child(name))) {
                name = base + "-" + index + ".zip"
                index++
            }
            instanceDirectoryKey(instance.directory) to name
        }
        return runEach(instances, strings, onProgress) { instance ->
            val fileName = names[instanceDirectoryKey(instance.directory)]
                ?: InstanceArchive.suggestedNameOf(instance)
            val target = targetDir.child(fileName)
            when (val done = backup(instance, target)) {
                is Outcome.Ok -> Outcome.Ok(strings.batchBackupDone(done.value.zip.name))
                is Outcome.Failed -> Outcome.Failed(done.reason)
                Outcome.Cancelled -> Outcome.Cancelled
            }
        }
    }
}