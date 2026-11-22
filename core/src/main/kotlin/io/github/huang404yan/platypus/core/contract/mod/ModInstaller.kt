package io.github.huang404yan.platypus.core.contract.mod

import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome

/**
 * 安装过程卡在哪一步。
 *
 * 与界面上的步骤名一一对应 —— [label] 会被直接写进进度条和失败原因里，
 * 所以它是给人读的短句，不是 `STEP_03`。
 *
 * 实现里现在有一个 `ModInstallStep`，形状几乎一样。没有合并成一个，是因为
 * 阶段 1 只加契约、不动现有代码；阶段 3 把实现接进这个接口时，删掉旧的那个。
 */
enum class ModInstallStage(val label: String) {
    DOWNLOAD("下载模组"),
    VERIFY("校验文件"),
    PLACE("放进 mods 目录"),
}

/**
 * 一次安装的进度快照。
 *
 * [done] / [total] 是字节数，不是文件数 —— 一个模组几百 KB 到几十 MB，
 * 按文件数算的话进度条会在 0% 卡到最后一下才跳到 100%。
 * 体积未知时（服务器没给 `Content-Length`）[total] 为 0，界面要按「不确定进度」画，
 * 不要拿 [done] 除以一个假的 1 装作 100%。
 */
data class ModInstallProgress(
    val stage: ModInstallStage,
    val detail: String,
    val done: Long = 0L,
    val total: Long = 0L,
) {
    /** 0..1。[total] 为 0 时返回 0，调用方应改看 [known]。 */
    val fraction: Float
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f

    /** 这次进度是不是可信 —— 分母是不是真的知道。 */
    val known: Boolean get() = total > 0
}

/**
 * 要装什么。
 *
 * 一次可以带好几个文件，因为界面上的「一次装齐前置」本来就是这批文件一起下。
 * 单装一个就是 [files] 只有一个元素 —— 不为「单装」和「装一堆」各开一个方法：
 * 那样两边的失败处理、进度回调、覆盖判断迟早会写歪成两份。
 *
 * 「自动挑最合适的版本」不在这里做。挑版本要先 [ModSource.versionsOf] 再按发布日期、
 * 发布类型（release / beta）排序，那是**挑选策略**，跟「把文件装进去」是两件事。
 * 混进来的后果是安装器要懂网络与排序，单测也跟着要搭桩服务器。
 *
 * @param overwrite 同名文件已存在时是否覆盖。默认 false：已存在且 sha1 对得上就直接跳过、
 *   不重下（用户重复点安装是常事，重下几十 MB 没有意义）。
 */
data class ModInstallRequest(
    val instanceDir: GameDir,
    val files: List<ModVersionFile>,
    val overwrite: Boolean = false,
)

/** 装进去的一个文件。 */
data class InstalledModFile(
    val slug: String,
    val fileName: String,
    val version: String,
    /** 落盘后的绝对路径。契约层不持有 `File`，需要句柄由 platform 层去换。 */
    val path: String,
    val bytes: Long = 0L,
)

/** 一个没装上的文件，以及为什么。 */
data class ModInstallFailure(
    val slug: String,
    val fileName: String,
    val reason: String,
)

/**
 * 这一批的结果。
 *
 * 部分失败也返回 `Ok`：装一棵依赖树时，一个前置被作者撤了不该让其余九个白装。
 * 「成功了几个」和「一个都没成」由 [complete] / [installed] 区分，不靠抛异常。
 * 只有「连开始都做不到」（目录建不出来、参数不成立）才走 [Outcome.Failed]。
 */
data class ModInstallResult(
    val installed: List<InstalledModFile>,
    /** 已经在、校验也对得上，没有重下的那些。 */
    val skipped: List<InstalledModFile> = emptyList(),
    val failed: List<ModInstallFailure> = emptyList(),
) {
    /** 一个都没失败。界面可以直接说「装齐了」。 */
    val complete: Boolean get() = failed.isEmpty()

    /** 这批里现在确实在磁盘上的（新装的 + 本来就在的）。 */
    val present: List<InstalledModFile> get() = installed + skipped
}

/**
 * 把模组文件装进某个实例。
 *
 * 它只管「下载 → 校验 → 落到 mods/」这三件，**不管**搜索（那是 [ModSource]）、
 * 也不管依赖展开（那是求解器，它只消费 [ModVersionFile.requiredDependencies]）。
 * 一个接口只描述一件事 —— 合起来的话，「为什么没装上」就又要靠读实现才知道
 * 是网络挂了、版本不对、还是依赖没齐。
 */
interface ModInstaller {

    /**
     * 装 [request] 里的这批文件。
     *
     * 取消：让 `CancellationException` 冒出去，**不要**返回 [Outcome.Cancelled]。
     * 协程的取消信号必须一路向上，包成返回值就变成「取消成功了，但没人停止」。
     */
    suspend fun install(
        request: ModInstallRequest,
        onProgress: (ModInstallProgress) -> Unit = {},
    ): Outcome<ModInstallResult>
}
