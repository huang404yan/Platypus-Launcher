package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 改文件名与删文件这两件「用户以前得自己去资源管理器做的事」。
 *
 * 启停机制沿用 Minecraft 生态的老规矩：**看得见 `.jar` 才加载，改名就不加载**。
 * 停用 = 把 `x.jar` 改成 `x.jar.disabled`；启用 = 改回来。这里不发明新机制，
 * 因为用户从别的启动器搬过来的 mods 目录里本来就全是这种命名。
 *
 * 为什么放在 core：安卓端也要用同一套规则，改名与删除这两个动作在 [LocalFiles] 里
 * 两端是同一份实现。
 *
 * 失败一律是 [Outcome.Failed]，不抛异常：这两件事都是点一下就立刻要出结果的，
 * 调用方要的是「没改成，因为文件被游戏占着」这一句人话，不是一个要 catch 的异常。
 * 「本来就没有」「改了也等于没改」都不算失败，是 `Outcome.Ok`。
 */
object ModFileOps {

    /** 认得的「停用」尾巴，顺序有意义：先长后短，避免 `.jar` 被提前剥掉。 */
    private val DISABLED_SUFFIXES = listOf(".jar.disabled", ".jar.bak", ".disabled")

    /** 失败原因里的「卡在哪一步」，会直接显示给用户。 */
    private const val STAGE_RENAME = "rename"
    private const val STAGE_DELETE = "delete"

    /** 这个文件名是不是被停用的。与 [ModScanner] 的判定保持一致。 */
    fun isDisabledName(fileName: String): Boolean =
        DISABLED_SUFFIXES.any { fileName.endsWith(it, ignoreCase = true) }

    /**
     * 启用 / 停用。返回改好之后的新路径。
     *
     * 只改名字、不移动目录、不碰内容：改错了再点一次就改回来。目标名已存在时失败，
     * 不覆盖 —— 覆盖会让一个模组无声消失。
     *
     * 判据是 [LocalFiles.isFile] 而不是 exists：一个叫 `x.jar` 的**目录**不该被当成模组。
     */
    fun setEnabled(
        modsDir: FsPath,
        fileName: String,
        enabled: Boolean,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<FsPath> {
        val source = modsDir.child(fileName)
        if (!LocalFiles.isFile(source)) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_RENAME,
                    message = strings.fileOpsMissing(source.text),
                    hint = strings.fileOpsMissingHint,
                ),
            )
        }
        val targetName = if (enabled) enabledName(fileName) else disabledName(fileName)
        if (targetName == fileName) return Outcome.Ok(source)
        val target = modsDir.child(targetName)
        if (LocalFiles.exists(target)) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_RENAME,
                    message = strings.fileOpsTargetExists(targetName),
                    hint = strings.fileOpsTargetExistsHint(targetName),
                ),
            )
        }
        return when (val moved = LocalFiles.move(source, target)) {
            is Outcome.Ok -> Outcome.Ok(target)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = STAGE_RENAME,
                    message = strings.fileOpsRenameFailed(fileName, targetName),
                    cause = moved.reason.cause,
                    hint = strings.fileOpsBusyHint,
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /**
     * 删一个模组。
     *
     * 文件本来就不在时返回 `Ok(false)` 而不是失败：点了删除才发现已经没有了，
     * 结果与「删掉了」对用户是同一件事，界面照样刷新清单。
     */
    fun delete(
        modsDir: FsPath,
        fileName: String,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<Boolean> {
        val target = modsDir.child(fileName)
        if (!LocalFiles.exists(target)) return Outcome.Ok(false)
        return when (val done = LocalFiles.delete(target)) {
            is Outcome.Ok -> Outcome.Ok(true)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = STAGE_DELETE,
                    message = strings.fileOpsDeleteFailed(target.text),
                    cause = done.reason.cause,
                    hint = strings.fileOpsBusyHint,
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /** `x.jar.disabled` → `x.jar`；认不出尾巴时原样返回。 */
    fun enabledName(fileName: String): String {
        for (suffix in DISABLED_SUFFIXES) {
            if (fileName.endsWith(suffix, ignoreCase = true)) {
                val base = fileName.dropLast(suffix.length)
                // .disabled 这种尾巴本身就代替了 .jar，补回来才加载得到
                return if (base.endsWith(".jar", ignoreCase = true)) base else base + ".jar"
            }
        }
        return fileName
    }

    /** `x.jar` → `x.jar.disabled`；已经带停用尾巴或不是 .jar 时原样返回。 */
    fun disabledName(fileName: String): String {
        if (isDisabledName(fileName)) return fileName
        if (!fileName.endsWith(".jar", ignoreCase = true)) return fileName
        return fileName + ".disabled"
    }
}
