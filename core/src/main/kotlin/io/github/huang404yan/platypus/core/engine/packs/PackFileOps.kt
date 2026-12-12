package io.github.huang404yan.platypus.core.engine.packs

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 光影 / 资源包的启用、停用、删除。
 *
 * 机制和模组一样是**改文件名**：游戏只认看得见的 `.zip`，所以停用 = 改成
 * `x.zip.disabled`。不用配置文件记状态的理由见 [io.github.huang404yan.platypus.core.engine.mods.ModFileOps]：
 * 用户在资源管理器里也看得见、也能自己改回来。
 *
 * 为什么不复用 [io.github.huang404yan.platypus.core.engine.mods.ModFileOps]：那边把 `.jar` 写死在
 * 名字拼装里（`x.jar` ↔ `x.jar.disabled`），拿它改 `x.zip` 会变成 `x.zip.jar`。
 * 两边的规则几乎一样但后缀不同，复制一份比加参数更不容易改错。
 *
 * 改名一律走 [LocalFiles.move] 而不是 `File.renameTo`：后者在 Windows 上目标已存在时
 * 只返回 false 不抛，且不是原子的。这里先判「目标在不在」再搬，正是为了保住
 * 「不覆盖」这条契约 —— 判完到搬之间被别的程序抢了先，[LocalFiles.move] 会如实报错。
 *
 * 失败一律是 [Outcome.Failed]，不抛异常，理由同 [io.github.huang404yan.platypus.core.engine.mods.ModFileOps]。
 */
object PackFileOps {

    /** 认得的「停用」尾巴，顺序有意义：先长后短，避免 `.zip` 被提前剥掉。 */
    private val DISABLED_SUFFIXES = listOf(".zip.disabled", ".zip.bak", ".disabled")

    private const val STAGE_RENAME = "rename"
    private const val STAGE_DELETE = "delete"

    /** 这个文件名是不是被停用的。与 [PackScanner.isDisabledName] 保持一致。 */
    fun isDisabledName(fileName: String): Boolean =
        DISABLED_SUFFIXES.any { fileName.endsWith(it, ignoreCase = true) }

    /**
     * 启用 / 停用。返回改好之后的新路径。
     *
     * 文件夹形态的包（用户自己解压出来的）不支持停用：游戏对目录只看名字不看后缀，
     * 改名成 `x.disabled` 依然是个目录，照样会被列出。与其假装停用了，不如说清原因。
     */
    fun setEnabled(
        packDir: FsPath,
        fileName: String,
        enabled: Boolean,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<FsPath> {
        val source = packDir.child(fileName)
        if (!LocalFiles.exists(source)) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_RENAME,
                    message = strings.fileOpsMissing(source.text),
                    hint = strings.fileOpsMissingHint,
                ),
            )
        }
        if (LocalFiles.isDirectory(source)) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_RENAME,
                    message = strings.fileOpsFolderNotSupported,
                    hint = strings.fileOpsFolderNotSupportedHint(packDir.name),
                ),
            )
        }
        val targetName = if (enabled) enabledName(fileName) else disabledName(fileName)
        if (targetName == fileName) return Outcome.Ok(source)
        val target = packDir.child(targetName)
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
     * 删一个包。
     *
     * 文件本来就不在时返回 `Ok(false)` 而不是失败，理由同 [io.github.huang404yan.platypus.core.engine.mods.ModFileOps.delete]。
     */
    fun delete(
        packDir: FsPath,
        fileName: String,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<Boolean> {
        val target = packDir.child(fileName)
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

    /** `x.zip.disabled` → `x.zip`；认不出尾巴时原样返回。 */
    fun enabledName(fileName: String): String {
        for (suffix in DISABLED_SUFFIXES) {
            if (fileName.endsWith(suffix, ignoreCase = true)) {
                val base = fileName.dropLast(suffix.length)
                // .disabled 这种尾巴本身就代替了 .zip，补回来才加载得到
                return if (base.endsWith(".zip", ignoreCase = true)) base else base + ".zip"
            }
        }
        return fileName
    }

    /** `x.zip` → `x.zip.disabled`；已经带停用尾巴或不是 .zip 时原样返回。 */
    fun disabledName(fileName: String): String {
        if (isDisabledName(fileName)) return fileName
        if (!fileName.endsWith(".zip", ignoreCase = true)) return fileName
        return fileName + ".disabled"
    }
}
