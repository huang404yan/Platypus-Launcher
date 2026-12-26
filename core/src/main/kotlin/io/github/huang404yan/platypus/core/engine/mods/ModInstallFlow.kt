package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.InstalledModFile
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModInstallRequest
import io.github.huang404yan.platypus.core.contract.mod.ModInstallResult
import io.github.huang404yan.platypus.core.contract.mod.ModInstaller
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 「挑了一个版本，然后装」的完整结果。
 *
 * 为什么要把挑中的那个文件一并带出来：界面装完一个模组后要立刻知道它声明了哪些前置
 * 与可选依赖，好把依赖树展开。这两张表在 [ModVersionFile] 上，而 [ModInstallResult]
 * 只记「哪些文件落盘了」——不带出来，界面就得自己再查一遍版本列表，等于把挑选规则
 * 复制到界面里。
 */
data class ModInstallOutcome(
    /** 挑中的那个文件（依赖表在这上面）。 */
    val chosen: ModVersionFile,
    /** 契约层的安装结果：装上的、跳过的、失败的。 */
    val result: ModInstallResult,
) {
    /** 这次真的落到盘上的那一份（新装的优先，其次本来就在的）。 */
    val installed: InstalledModFile? get() = result.present.firstOrNull()

    /** 这个模组声明的前置 project_id。装完要拿它展开依赖树。 */
    val requiredDependencies: List<String> get() = chosen.requiredDependencies

    /** 作者标成可选的那些 project_id：不装也能跑，只在卡片上提示一句。 */
    val optionalDependencies: List<String> get() = chosen.optionalDependencies

    /** 一个都没失败。 */
    val complete: Boolean get() = result.complete
}

/**
 * 「装一个模组」这件事的完整流程：先查版本、挑一个、再装。
 *
 * 为什么单独有这一层：[ModSource] 只查、[ModInstaller] 只装，两边都不知道「哪个版本算合适」。
 * 此前这段判断藏在老 `ModInstaller.install` 里，界面调一次就顺带查了版本 —— 结果是
 * 依赖求解那条路（`ModDependencyResolver`）自己又查了一次，两处的挑选规则迟早会分叉。
 * 现在「挑版本」只有 [ModrinthMeta.pickBest] 一处，流程也只在这里走一遍。
 *
 * 三个依赖都从构造参数进来，单测塞假的就能把「查不到版本」「装失败」这些分支走完。
 */
class ModInstallFlow(
    private val preferences: DownloadPreferences = DownloadPreferences(),
    private val source: ModSource = ModrinthSource(),
    private val installer: ModInstaller = ModInstallEngine(preferences = preferences),
    private val pick: (List<ModVersionFile>) -> ModVersionFile? = { ModrinthMeta.pickBest(it) },
) {

    /**
     * 给 [slug] 挑一个适配当前游戏版本与加载器的文件，然后装进 [instanceDir]。
     *
     * 因为 [pick] 是可注入的，单测里可以直接给「最新的那个」，不必造真实响应。
     */
    suspend fun installBest(
        instanceDir: GameDir,
        slug: String,
        gameVersion: String?,
        loader: LoaderKind,
        strings: UiStrings = UiStringsZhCn,
        onProgress: (ModInstallProgress) -> Unit = {},
    ): Outcome<ModInstallOutcome> {
        val versions = when (val found = source.versionsOf(slug, gameVersion, loader)) {
            is Outcome.Ok -> found.value
            is Outcome.Failed -> return Outcome.Failed(found.reason)
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        if (versions.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = strings.modInstallStagePick,
                    message = strings.modInstallNoMatchingVersion(slug, describe(gameVersion, loader, strings)),
                    hint = strings.modInstallNoMatchingHint,
                ),
            )
        }
        val best = pick(versions)
            ?: return Outcome.Failed(
                FailureReason(
                    stage = strings.modInstallStagePick,
                    message = strings.modInstallNoUsableFile(slug, versions.size),
                    hint = strings.modInstallNoUsableHint,
                ),
            )
        return when (val done = installer.install(
            ModInstallRequest(instanceDir = instanceDir, files = listOf(best)),
            onProgress,
        )) {
            is Outcome.Ok -> Outcome.Ok(ModInstallOutcome(chosen = best, result = done.value))
            is Outcome.Failed -> done
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /**
     * 已经挑好具体文件时走这里（依赖树里每一层都是这种情况：版本早在求解阶段定下了）。
     *
     * 与 [installBest] 分开而不合并成一个「可空文件」的参数：两者只有一处相同（都要经过
     * [ModInstaller]），前面那一半（查版本、挑版本）完全不同。合起来会变成
     * `file: ModVersionFile? = null` 这种「传了就走 A 不传就走 B」的口子。
     */
    suspend fun installFile(
        instanceDir: GameDir,
        file: ModVersionFile,
        onProgress: (ModInstallProgress) -> Unit = {},
    ): Outcome<ModInstallResult> = installer.install(
        ModInstallRequest(instanceDir = instanceDir, files = listOf(file)),
        onProgress,
    )

    private fun describe(gameVersion: String?, loader: LoaderKind, strings: UiStrings): String {
        val version = gameVersion?.takeIf { it.isNotBlank() } ?: strings.modInstallAnyGameVersion
        val name = ModrinthMeta.loaderName(loader) ?: strings[UiText.INSTANCE_LOADER_VANILLA]
        return version + " / " + name
    }
}
