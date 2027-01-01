package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** 一条冲突里可以一键停用的一侧：只带停哪个文件与它在按钮上叫什么。 */
data class ModConflictDisableOption(
    val fileName: String,
    val title: String,
)

/** 缺前置那一项对应的「已装但停用」的前置：只带启用哪个文件与它在按钮上叫什么。 */
data class ModDependencyEnable(
    val fileName: String,
    val title: String,
)

/** 缺前置一键补装的结果：求解计划、没排进来的项，以及真正走过安装流程后的成败明细。 */
data class MissingDependenciesFix(
    val plan: DependencyPlan,
    val skipped: List<SkippedDependency> = emptyList(),
    val install: DependencyInstallOutcome? = null,
) {
    /** 装上或本来就在的同名文件（安装器会跳过不重下）。 */
    val installed: List<PlannedMod> get() = install?.installed.orEmpty()

    /** 没装上的项与原因。 */
    val failed: List<FailedMod> get() = install?.failed.orEmpty()
}

/**
 * 模组冲突 / 缺前置的一键处理。
 *
 * 界面不自己拼动作：冲突能停哪一侧、缺的前置怎么展开与怎么装，两端走同一份。
 */
object ModQuickFix {

    private const val STAGE_MISSING_INSTALL = "mod-missing-install"
    private const val STAGE_DEP_UPGRADE = "mod-dependency-upgrade"

    /**
     * 这条冲突能停用的本地文件。
     *
     * 只有两边都确实装着才给选项；作者提到但没装的那一侧没有可停用的文件，不出按钮。
     */
    fun disableOptions(conflict: ModConflict): List<ModConflictDisableOption> {
        if (!conflict.present) return emptyList()
        val source = conflict.sourceFile.trim()
        val other = conflict.otherFile?.trim().orEmpty()
        return buildList {
            if (source.isNotEmpty()) {
                add(ModConflictDisableOption(source, conflict.sourceTitle.takeIf { it.isNotBlank() } ?: source))
            }
            if (other.isNotEmpty() && other != source) {
                add(
                    ModConflictDisableOption(
                        fileName = other,
                        title = conflict.otherTitle?.takeIf { it.isNotBlank() } ?: other,
                    ),
                )
            }
        }
    }

    /** 停用冲突里的一侧：沿用“.jar 改名成 .jar.disabled”，不删文件。 */
    fun disableConflict(
        modsDir: FsPath,
        option: ModConflictDisableOption,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<FsPath> = ModFileOps.setEnabled(modsDir, option.fileName, false, strings)

    /**
     * 这条缺前置在禁用清单里的现成文件。
     *
     * 前置其实装在 mods 目录里、只是被停用了（x.jar.disabled 这类名字）时，该「一键启用」
     * 而不是重新下载。找不到（确实没装）返回 null，界面走补装前置那条路。
     * 只认 modId 与 dependencyId 忽略大小写的精确命中：拿文件名猜匹配会认错。
     */
    fun enableOptionFor(modsDir: FsPath, issue: ModCompatibilityIssue): ModDependencyEnable? {
        if (issue.kind != ModCompatibilityIssueKind.MISSING_DEPENDENCY) return null
        val id = issue.dependencyId.trim()
        if (id.isEmpty()) return null
        return ModCompatibility.scanDisabled(modsDir)
            .firstOrNull { it.modId.equals(id, ignoreCase = true) }
            ?.let { ModDependencyEnable(fileName = it.file, title = it.title.ifBlank { it.file }) }
    }

    /** 启用被停用的前置：沿用 ModFileOps 的改名规则，改回 .jar 就会被加载。 */
    fun enableDisabled(
        modsDir: FsPath,
        fileName: String,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<FsPath> = ModFileOps.setEnabled(modsDir, fileName, true, strings)

    /** 把一次补装结果说成一句完整的话：装上的、没装上的、跳过的分别列出来，两端共用同一套措辞。 */
    fun describeFix(fix: MissingDependenciesFix, strings: UiStrings = UiStringsZhCn): String {
        val parts = mutableListOf<String>()
        if (fix.installed.isNotEmpty()) {
            parts += strings.modsDepsInstalled(
                fix.installed.size,
                fix.installed.joinToString(strings.listSeparator()) { it.title },
            )
        }
        if (fix.failed.isNotEmpty()) {
            parts += strings.modsDepsInstallFailed(
                fix.failed.joinToString(strings.listSeparator()) { it.mod.title + " — " + it.reason },
            )
        }
        if (fix.skipped.isNotEmpty()) {
            parts += strings.modMissingSkipped(
                fix.skipped.joinToString(strings.listSeparator()) { it.reason },
            )
        }
        return parts.joinToString(" ")
    }

    /**
     * 把缺的前置当成根，展开整棵依赖树并交给现有安装流程。
     *
     * 求解阶段排不进来的（查版本失败、没有适配文件、已经装过）记在 [MissingDependenciesFix.skipped]，
     * 安装阶段逐项成败记在 [MissingDependenciesFix.install]，不合并成一句“装完了”。
     * 取消原样上抛；其余异常收成 [Outcome.Failed]，交给界面显示原因。
     */
    suspend fun installMissing(
        gameDir: FsPath,
        dependencyIds: List<String>,
        gameVersion: String?,
        loader: LoaderKind,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onStep: (String) -> Unit = {},
        onProgress: (ModInstallProgress) -> Unit = {},
        source: ModDependencySource = ModrinthDependencySource(gameVersion, loader, ModrinthSource(strings)),
        installedProjectIds: suspend (FsPath) -> Set<String> = { ModDependencyResolver.installedProjectIds(it, strings) },
        flow: ModInstallFlow = ModInstallFlow(preferences = preferences),
    ): Outcome<MissingDependenciesFix> {
        val ids = dependencyIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) {
            return Outcome.Ok(MissingDependenciesFix(plan = DependencyPlan(mods = emptyList())))
        }
        return try {
            val modsDir = ModScanner.modsDir(gameDir)
            val installedIds = installedProjectIds(modsDir)
            val rootIds = ids.map { id -> source.resolveSlug(id).trim().ifBlank { id } }.distinct()
            val (roots, rootSkipped) = ModDependencyResolver.rootsOf(rootIds, source, onStep, strings)
            val alreadyInstalled = mutableListOf<SkippedDependency>()
            val freshRoots = roots.filter { root ->
                val rootId = root.projectId.orEmpty()
                val installed = rootId.isNotBlank() && rootId in installedIds
                if (installed) {
                    alreadyInstalled += SkippedDependency(
                        projectId = rootId,
                        title = root.title,
                        reason = strings.modsDepAlreadyInstalled(),
                    )
                }
                !installed
            }
            if (freshRoots.isEmpty()) {
                return Outcome.Ok(
                    MissingDependenciesFix(
                        plan = DependencyPlan(mods = emptyList()),
                        skipped = rootSkipped + alreadyInstalled,
                    ),
                )
            }
            val plan = ModDependencyResolver.solve(freshRoots, installedIds, source, onStep, strings)
            val skipped = rootSkipped + alreadyInstalled + plan.skipped
            if (plan.mods.isEmpty()) {
                return Outcome.Ok(MissingDependenciesFix(plan = plan, skipped = skipped))
            }
            val outcome = ModDependencyResolver.install(
                gameDir = gameDir,
                plan = plan,
                onStep = onStep,
                onProgress = onProgress,
                strings = strings,
                preferences = preferences,
                installOne = { mod ->
                    when (val done = flow.installFile(GameDir(gameDir.text), mod.file, onProgress)) {
                        is Outcome.Ok -> {
                            // 安装器把下载失败记进结果而不是抛出来；这里翻回异常，外层才能逐个记失败。
                            val failure = done.value.failed.firstOrNull()
                            if (failure != null) throw IOException(failure.reason)
                        }
                        is Outcome.Failed -> throw IOException(done.reason.message)
                        Outcome.Cancelled -> throw CancellationException(strings.modsInstallCancelled(mod.file.fileName))
                    }
                },
            )
            Outcome.Ok(MissingDependenciesFix(plan = plan, skipped = skipped, install = outcome))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_MISSING_INSTALL,
                    message = e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: "error"),
                    cause = e,
                ),
            )
        }
    }

    /**
     * 版本不符的一键升级：把已装的旧版本换成满足 [requiredRange] 的最新版本。
     *
     * 不能直接复用 [installMissing]：它把已装的根一律跳过（防止同一份库装两遍），
     * 而版本不符要的正是换掉旧包。这里走更新事务：装新包（避开同名）→ 旧包改名停用 →
     * 写更新记录，任一步失败都退回原样。候选版本新的在前，取第一个落在范围内的。
     */
    suspend fun upgradeDependency(
        gameDir: FsPath,
        dependencyId: String,
        requiredRange: String,
        gameVersion: String?,
        loader: LoaderKind,
        instanceDir: String,
        historyFile: FsPath? = null,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onStep: (String) -> Unit = {},
        source: ModDependencySource = ModrinthDependencySource(gameVersion, loader, ModrinthSource(strings)),
        flow: ModInstallFlow = ModInstallFlow(preferences = preferences),
        nowMillis: () -> Long = { System.currentTimeMillis() },
    ): Outcome<ModUpdateRecord> {
        val id = dependencyId.trim()
        if (id.isEmpty()) {
            return Outcome.Failed(FailureReason(STAGE_DEP_UPGRADE, strings.modsDepUpgradeOldMissing()))
        }
        return try {
            val modsDir = ModScanner.modsDir(gameDir)
            val old = ModCompatibility.scan(modsDir)
                .firstOrNull { it.modId.equals(id, ignoreCase = true) }
                ?: return Outcome.Failed(FailureReason(STAGE_DEP_UPGRADE, strings.modsDepUpgradeOldMissing()))
            onStep(strings[UiText.MODS_DEP_RESOLVING])
            val slug = source.resolveSlug(id).trim().ifBlank { id }
            val versions = when (val found = source.versionsOf(slug)) {
                is Outcome.Ok -> found.value
                is Outcome.Failed -> return Outcome.Failed(FailureReason(STAGE_DEP_UPGRADE, found.reason.message))
                Outcome.Cancelled -> throw CancellationException(strings.modrinthRequestCancelled)
            }
            val latest = versions.firstOrNull {
                ModCompatibility.versionSatisfies(it.versionNumber, requiredRange) == true
            } ?: return Outcome.Failed(FailureReason(STAGE_DEP_UPGRADE, strings.modsDepNoVersionInRange(requiredRange)))
            ModUpdateTransaction.installUpdate(
                flow = flow,
                gameDir = gameDir,
                old = ModUpdateResult(fileName = old.file, sha1 = ""),
                latest = latest,
                title = old.title.ifBlank { id },
                instanceDir = instanceDir,
                historyFile = historyFile,
                strings = strings,
                nowMillis = nowMillis,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_DEP_UPGRADE,
                    message = e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: "error"),
                    cause = e,
                ),
            )
        }
    }
}
