package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.DeletionPlan
import io.github.huang404yan.platypus.core.engine.instance.DirUsage
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceDeleter
import io.github.huang404yan.platypus.core.engine.instance.InstanceDetails
import io.github.huang404yan.platypus.core.engine.instance.InstanceDetailsLoader
import io.github.huang404yan.platypus.core.engine.instance.InstanceEditResult
import io.github.huang404yan.platypus.core.engine.instance.InstanceEdits
import io.github.huang404yan.platypus.core.engine.instance.InstanceIntegrity
import io.github.huang404yan.platypus.core.engine.instance.IntegrityReport
import io.github.huang404yan.platypus.core.engine.instance.IntegrityState
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.contract.fs.parsePath

/**
 * 实例详情（手机）。
 *
 * 桌面端的 [InstanceDetailPanel] 有一半是桌面独有的：探测本机 Java、用资源管理器打开目录。
 * 手机上没有这两样，所以这里只保留「这个实例到底是什么」和「它能改的那几个值」，
 * 磁盘统计全部来自 core 的 [InstanceDetailsLoader] —— 一行扫描逻辑都没重写。
 *
 * 改出来的内存与 JVM 参数写进 <游戏目录>/platypus/instances.json，与桌面端是同一个文件：
 * 同一份游戏目录在手机和电脑之间拷来拷去时，两边看到的是同一份设置。
 */
@Composable
internal fun InstanceDetailScreen(
    instance: Instance,
    gameRoot: String,
    onBack: () -> Unit,
    onSaved: (Instance) -> Unit,
    /** 这个实例的版本目录已经被删掉了：调用方要退出详情页并重扫。 */
    onDeleted: () -> Unit,
) {
    val strings = LocalUiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var details by remember(instance.directory) { mutableStateOf<InstanceDetails?>(null) }
    var loading by remember(instance.directory) { mutableStateOf(true) }
    var memoryText by remember(instance.directory, instance.memoryMb) { mutableStateOf(instance.memoryMb.toString()) }
    // 设置页的「默认内存」。跟随默认的实例，这一格显示的是生效值而不是 instances.json 里存的老数
    // （规则见 [Instance.effectiveMemoryMb]，与桌面详情页同一套）。
    // 它要读一次 settings.json，是异步的，所以下面另有 LaunchedEffect 回填。
    var defaultMemoryMb by remember { mutableStateOf(Instance.DEFAULT_MEMORY_MB) }
    var jvmArgsText by remember(instance.directory) { mutableStateOf(instance.extraJvmArgs.joinToString("\n")) }
    // 游戏参数与 JVM 参数分开两栏，与桌面详情页同一套字段（core 的 Instance.extraGameArgs）。
    var gameArgsText by remember(instance.directory) { mutableStateOf(instance.extraGameArgs.joinToString("\n")) }
    var javaPath by remember(instance.directory, instance.javaPath) { mutableStateOf(instance.javaPath.orEmpty()) }
    var notice by remember(instance.directory) { mutableStateOf("") }
    var saving by remember(instance.directory) { mutableStateOf(false) }

    // 完整性检查。core 里的 InstanceIntegrity 是纯 Kotlin、不碰平台，
    // 桌面端「版本设置 → 总览」用的就是它，这里只是换一套 Compose 界面。
    var integrity by remember(instance.directory) { mutableStateOf<IntegrityReport?>(null) }
    var integrityChecking by remember(instance.directory) { mutableStateOf(false) }
    var integrityProgress by remember(instance.directory) { mutableStateOf(0 to 0) }
    var repairing by remember(instance.directory) { mutableStateOf(false) }
    var repairText by remember(instance.directory) { mutableStateOf("") }

    // 删除实例：先算计划（要遍历目录统计体积，放 IO），拿到数字才弹确认框。
    var deletePlan by remember(instance.directory) { mutableStateOf<DeletionPlan?>(null) }
    var deleteSavesToo by remember(instance.directory) { mutableStateOf(false) }
    var deleting by remember(instance.directory) { mutableStateOf(false) }

    // 存档是整页替换的（与桌面端「版本设置 → 存档」一样是「返回详情」那种），
    // 不塞成详情页里的一张卡：世界多的时候那一列会很长，且它自己有一堆按钮与对话框。
    var showSaves by remember(instance.directory) { mutableStateOf(false) }

    LaunchedEffect(instance.directory) {
        loading = true
        try {
            details = withContext(Dispatchers.IO) { InstanceDetailsLoader.load(instance, strings) }
        } catch (e: CancellationException) {
            throw e
        } finally {
            loading = false
        }
    }

    LaunchedEffect(instance.directory, gameRoot) {
        val settingsRoot = File(gameRoot.trim().ifBlank { AndroidServices.gameRoot().text })
        val stored = withContext(Dispatchers.IO) {
            runCancellableCatching {
                AndroidServices.settings(settingsRoot.toFsPath()).load()
            }.getOrNull()
        } ?: return@LaunchedEffect
        // 设置页那边开着「自动」时，defaultMemoryMb 里存的是上次算出来的快照；
        // 换了台机器、或者设置被手改过，就地按这台手机的物理内存重算一遍才准。
        val fallback = MemoryDefaults.resolve(
            stored.defaultMemoryMb,
            stored.defaultMemoryAuto,
            deviceTotalMemoryMb(context),
        )
        defaultMemoryMb = fallback
        // 跟随默认的实例：这一格要显示生效的那个数，而不是 instances.json 里写死的老数。
        if (instance.memoryFollowsDefault) memoryText = fallback.toString()
    }

    /**
     * 按版本清单对一遍这个实例的文件。
     *
     * 只在本地读：拿 version json（含 inheritsFrom 合并）算出「应该有哪些文件」，
     * 再逐个比大小与 sha1。不联网、不写盘。
     *
     * @param verifyHashes false 时只比大小，几秒钟能过几万个文件，但同样大小的坏文件发现不了。
     */
    fun checkIntegrity(verifyHashes: Boolean) {
        if (integrityChecking || repairing) return
        repairText = ""
        integrityChecking = true
        integrityProgress = 0 to 0
        scope.launch {
            val report = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceIntegrity.inspect(instance, verifyHashes = verifyHashes, strings = strings) { done, total ->
                        integrityProgress = done to total
                    }
                }.getOrElse { error ->
                    IntegrityReport(
                        versionId = instance.gameVersion,
                        warnings = listOf(
                            strings.failureLine(strings[UiText.DETAIL_CHECK_FAILED], describe(error, strings)),
                        ),
                    )
                }
            }
            integrity = report
            integrityChecking = false
        }
    }

    /** 把上一步查出来的问题文件补回来，补完立刻复检一遍（用与上次相同的方式）。 */
    fun repairIntegrity() {
        val report = integrity ?: return
        if (repairing || integrityChecking) return
        repairing = true
        repairText = strings.repairStarted(report.problemFiles)
        scope.launch {
            val verifyHashes = report.hashesChecked
            val outcome = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceIntegrity.repair(report, strings = strings, preferences = AndroidServices.downloadPreferences) { progress ->
                        repairText = strings.repairProgress(
                            progress.completedFiles,
                            progress.totalFiles,
                            fmtBytes(progress.completedBytes),
                            fmtBytes(progress.totalBytes),
                        )
                    }
                }
            }
            val failure = outcome.exceptionOrNull()
            repairing = false
            if (failure != null) {
                repairText = strings.failureLine(strings[UiText.DETAIL_REPAIR_FAILED], describe(failure, strings))
                return@launch
            }
            val result = outcome.getOrNull()
            repairText = if (result == null || result.ok) {
                strings[UiText.DETAIL_REPAIR_DONE_VERIFYING]
            } else {
                // 与桌面同一套说法：文件名、原因、以及「这批失败像什么」都由 core 给，
                // 界面不再自己拼一句话（以前两端各写一份，都没说清是哪个文件、为什么）。
                strings.repairDoneWithFailures(DownloadFailureText.describe(result.failures, strings = strings))
            }
            val again = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    InstanceIntegrity.inspect(instance, verifyHashes = verifyHashes, strings = strings) { done, total ->
                        integrityProgress = done to total
                    }
                }.getOrNull()
            }
            if (again != null) integrity = again
        }
    }

    /** 点「删除这个实例」：只算计划、弹确认框，不动磁盘。 */
    fun prepareDelete() {
        if (deletePlan != null || deleting) return
        val root = details?.layout?.gameRoot ?: parsePath(gameRoot)
        scope.launch {
            val plan = withContext(Dispatchers.IO) {
                InstanceDeleter.inspect(gameRoot = root, instanceId = instance.id, strings = strings)
            }
            deletePlan = plan
            deleteSavesToo = false
        }
    }

    /** 确认框里点「删除」：删版本目录，删完把 instances.json 里那条登记也移除，再退出详情页。 */
    fun confirmDelete() {
        val plan = deletePlan ?: return
        if (!plan.deletable) {
            notice = plan.refusalReason
            deletePlan = null
            return
        }
        deleting = true
        val root = details?.layout?.gameRoot ?: parsePath(gameRoot)
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                InstanceDeleter.delete(plan, includeSaves = deleteSavesToo, strings = strings)
            }
            if (!outcome.ok) {
                deleting = false
                deletePlan = null
                notice = outcome.summary(strings)
                return@launch
            }
            // 文件没了，登记也必须跟着没：否则下次扫描会把「已登记却指向不存在的目录」留在列表里。
            withContext(Dispatchers.IO) {
                runCancellableCatching { AndroidServices.instances(root).remove(instance.id, instance.directory) }
            }
            deleting = false
            deletePlan = null
            onDeleted()
        }
    }

    /**
     * 保存：只写登记文件，不动版本 json、不动目录结构。
     *
     * 内存走 [Instance.clampMemoryMb]，与桌面端同一套钳制（512–32768），
     * 手填成 999999 不会写出一个起不来的实例。
     */
    fun save() {
        // 输入合并规则在 core 的 InstanceEdits 里，与桌面详情页是同一个函数。
        val result = when (
            val edited = InstanceEdits.fromInput(
                instance, memoryText, jvmArgsText, javaPath, gameArgsText = gameArgsText,
            )
        ) {
            is InstanceEditResult.Invalid -> {
                notice = edited.message
                return
            }
            is InstanceEditResult.Ok -> edited
        }
        // 锁着的实例 fromInput 会原样返回并置 lockedRefused：这一版不让改，不是填错了。
        if (result.lockedRefused) {
            notice = strings.instanceLocked
            return
        }
        // 填的数等于「跟随默认」时的生效值 → 继续跟随；填成别的数就脱离。
        // 与桌面详情页、启动页同一条口径，三处不能各判一套。
        val following = instance.memoryFollowsDefault &&
            result.instance.memoryMb == Instance.effectiveMemoryMb(instance, defaultMemoryMb)
        val updated = result.instance.copy(memoryFollowsDefault = following)
        val memoryMb = updated.memoryMb
        val root = details?.layout?.gameRoot ?: parsePath(gameRoot)
        saving = true
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    AndroidServices.instances(root).save(updated)
                }.exceptionOrNull()
            }
            saving = false
            if (error != null) {
                notice = strings.failureLine(strings[UiText.DETAIL_SAVE_FAILED], error.message ?: error.toString())
                return@launch
            }
            notice = when {
                result.memoryWasClamped -> strings.memoryClampedLine(
                    Instance.MIN_MEMORY_MB,
                    Instance.MAX_MEMORY_MB,
                    memoryMb,
                )
                following -> strings.followingDefaultLine(memoryMb)
                else -> InstanceEdits.savedMessage(result, strings)
            }
            onSaved(updated)
        }
    }

    // 存档整页替换详情：它自己有一列世界、一列备份和三个对话框，塞成卡片会太长。
    if (showSaves) {
        SavesScreen(instance = instance, gameRoot = gameRoot, onBack = { showSaves = false })
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            TextButton(onClick = onBack) { Text(strings[UiText.INSTANCE_BACK]) }
            Text(instance.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            strings.androidDetailGameLine(
                instance.gameVersion,
                instance.loaderVersion,
                instance.registered,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val d = details
        if (loading || d == null) {
            Card {
                Text(
                    strings[UiText.DETAIL_LOADING],
                    Modifier.padding(Space.MD),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@Column
        }

        DetailCard(strings[UiText.DETAIL_WHERE_TITLE]) {
            DetailLine(strings[UiText.DETAIL_VERSION_DIR], d.versionDir.text)
            DetailLine(strings[UiText.DETAIL_GAME_ROOT], d.gameRoot.text)
            DetailLine(strings[UiText.DETAIL_SHARED_DIR], strings.androidDetailSharedDirNote)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedButton(
                    onClick = { notice = copyToClipboard(context, d.versionDir.text, strings) },
                ) { Text(strings.androidDetailCopyInstancePath) }
                OutlinedButton(
                    onClick = { notice = copyToClipboard(context, d.gameRoot.text, strings) },
                ) { Text(strings.androidDetailCopyRootPath) }
            }
        }

        DetailCard(strings[UiText.DETAIL_VERSION_FILES]) {
            DetailLine(
                strings[UiText.DETAIL_VERSION_JSON],
                if (d.versionJsonExists) {
                    strings[UiText.DETAIL_PRESENT]
                } else {
                    strings[UiText.DETAIL_VERSION_JSON_MISSING]
                },
            )
            DetailLine(
                "client jar",
                if (d.clientJarExists) {
                    strings.clientJarPresent(fmtBytes(d.clientJarBytes))
                } else {
                    strings[UiText.DETAIL_CLIENT_JAR_MISSING]
                },
            )
            if (d.mainClass.isNotBlank()) DetailLine("mainClass", d.mainClass)
            d.inheritsFrom?.let { DetailLine(strings[UiText.DETAIL_INHERITS_FROM], it) }
            DetailLine(strings[UiText.DETAIL_LIBRARY_COUNT], strings.libraryCount(d.libraryCount))
        }

        DetailCard("Java") {
            DetailLine(
                strings[UiText.DETAIL_REQUIRED_JAVA],
                strings.requiredJavaLine(
                    d.requiredJavaMajor,
                    d.javaComponent,
                    GameJavaRules.requiredMajor(instance.gameVersion),
                ),
            )
            DetailLine(strings[UiText.DETAIL_JAVA_CURRENT], javaPath.ifBlank { strings.androidDetailJavaNotSet })
            OutlinedTextField(
                value = javaPath,
                onValueChange = { javaPath = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.androidDetailJavaPathLabel) },
                singleLine = true,
            )
            Text(
                strings.androidDetailJavaNoRuntimeNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DetailCard(strings[UiText.DETAIL_MEMORY_TITLE]) {
            OutlinedTextField(
                value = memoryText,
                onValueChange = { memoryText = it },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(strings.androidDetailMemoryMaxLabel(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB))
                },
                singleLine = true,
            )
            OutlinedTextField(
                value = jvmArgsText,
                onValueChange = { jvmArgsText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.androidDetailJvmArgsLabel) },
                minLines = 2,
            )
            OutlinedTextField(
                value = gameArgsText,
                onValueChange = { gameArgsText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings[UiText.DETAIL_GAME_ARGS_LABEL]) },
                minLines = 2,
            )
            Text(
                if (instance.memoryFollowsDefault) {
                    strings.androidDetailMemoryFollowNote(Instance.effectiveMemoryMb(instance, defaultMemoryMb))
                } else {
                    strings.androidDetailMemoryDesktopOnlyNote
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 放在「占了多少地方」之前：先看能不能跑，再看占多大。与桌面端同一个顺序。
        DetailCard(strings[UiText.DETAIL_INTEGRITY_TITLE]) {
            Text(
                strings[UiText.DETAIL_INTEGRITY_HINT],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (integrity == null && !integrityChecking) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.MD),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    OutlinedButton(
                        onClick = { checkIntegrity(verifyHashes = true) },
                        enabled = !repairing,
                    ) { Text(strings[UiText.DETAIL_CHECK_SHA1]) }
                    OutlinedButton(
                        onClick = { checkIntegrity(verifyHashes = false) },
                        enabled = !repairing,
                    ) { Text(strings[UiText.DETAIL_CHECK_FAST]) }
                }
            }
            if (integrityChecking) {
                val (done, total) = integrityProgress
                Text(
                    strings.integrityChecking(done, total),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            integrity?.let { report ->
                DetailLine(strings[UiText.DETAIL_MANIFEST_ENTRIES], strings.androidDetailFileCount(report.totalFiles))
                DetailLine(strings[UiText.DETAIL_VERDICT], report.summary(strings))
                if (!report.healthy) {
                    DetailLine(strings[UiText.DETAIL_MISSING_FILES], strings.installedCount(report.missing.size))
                    DetailLine(strings[UiText.DETAIL_BROKEN_FILES], strings.installedCount(report.broken.size))
                    if (report.missingBytes > 0L) {
                        DetailLine(strings[UiText.DETAIL_TO_REPAIR], fmtBytes(report.missingBytes))
                    }
                    // 只列前几个：几百条的时候全列出来会把页面撑爆，
                    // 而用户真正要的是「点补齐」。
                    report.problems.take(5).forEach { file ->
                        DetailLine(
                            if (file.state == IntegrityState.MISSING) {
                                strings[UiText.DETAIL_STATE_MISSING]
                            } else {
                                strings[UiText.DETAIL_STATE_BROKEN]
                            },
                            file.target.text,
                        )
                    }
                    if (report.problems.size > 5) {
                        Text(
                            strings.moreProblems(report.problems.size - 5),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!report.hashesChecked) {
                    Text(
                        strings[UiText.DETAIL_SIZE_ONLY_WARNING],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                report.warnings.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                    if (!report.healthy) {
                        Button(
                            onClick = { repairIntegrity() },
                            enabled = !repairing && !integrityChecking,
                        ) {
                            Text(
                                if (repairing) {
                                    strings[UiText.DETAIL_REPAIRING]
                                } else {
                                    strings.repairButton(report.problemFiles)
                                },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { integrity = null; repairText = "" },
                        enabled = !repairing && !integrityChecking,
                    ) { Text(strings[UiText.DETAIL_CLEAR_RESULT]) }
                }
                if (repairText.isNotBlank()) {
                    Text(
                        repairText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        DetailCard(strings[UiText.DETAIL_DISK_USAGE_TITLE]) {
            d.dirs.forEach { DirLine(it) }
            Text(
                strings.androidDetailDiskTotal(fmtBytes(d.totalBytes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 存档放在「删掉这个实例」之前：删实例时默认保不保留存档，得先知道自己有没有存档。
        DetailCard(strings[UiText.DETAIL_SAVES_AND_BACKUPS]) {
            Text(
                strings.androidDetailSavesHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { showSaves = true }) { Text(strings.androidDetailOpenSaves) }
        }

        if (d.warnings.isNotEmpty()) {
            DetailCard(strings[UiText.DETAIL_ATTENTION]) {
                d.warnings.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // 删除放在最下面，且不是那个主按钮：这是唯一会真的删掉磁盘文件的地方，
        // 手滑点到的代价比「多滑一屏」大得多。
        DetailCard(strings.androidDetailDeleteCardTitle) {
            Text(
                strings.androidDetailDeleteNote(d.versionDir.text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { prepareDelete() },
                enabled = !deleting && !saving,
            ) { Text(if (deleting) strings[UiText.DETAIL_DELETING] else strings.androidDetailDeleteButton) }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
            Button(onClick = { save() }, enabled = !saving) {
                Text(if (saving) strings[UiText.DETAIL_SAVING] else strings[UiText.DETAIL_SAVE])
            }
            if (notice.isNotBlank()) {
                Text(
                    notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    deletePlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { if (!deleting) deletePlan = null },
            title = { Text(strings.androidDetailDeleteTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    if (!plan.deletable) {
                        Text(plan.refusalReason, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(plan.versionDir.text, style = MaterialTheme.typography.bodySmall)
                        Text(
                            strings.fileCountLine(plan.fileCount, fmtBytes(plan.totalBytes)),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (plan.hasSaves) {
                            Text(
                                strings.savesInDeleteLine(
                                    plan.savesFileCount,
                                    fmtBytes(plan.savesBytes),
                                    deleteSavesToo,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = deleteSavesToo,
                                    onCheckedChange = { deleteSavesToo = it },
                                    enabled = !deleting,
                                )
                                Text(strings.androidDetailDeleteSavesToo, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(
                            strings.androidDetailDeleteWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                if (plan.deletable) {
                    Button(onClick = { confirmDelete() }, enabled = !deleting) {
                        Text(if (deleting) strings[UiText.DETAIL_DELETING] else strings[UiText.DETAIL_DELETE])
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!deleting) deletePlan = null }, enabled = !deleting) {
                Text(strings[UiText.DETAIL_CANCEL])
            }
            },
        )
    }
}

@Composable
private fun DetailCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

/** 手机屏窄，标签固定 96dp（按比例分会让「客户端 jar」这类词挤成竖排）。 */
@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DirLine(usage: DirUsage) {
    val strings = LocalUiStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
        Text(
            usage.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(
            strings.dirUsageLine(usage.exists, usage.fileCount, fmtBytes(usage.bytes)),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
    }
}
