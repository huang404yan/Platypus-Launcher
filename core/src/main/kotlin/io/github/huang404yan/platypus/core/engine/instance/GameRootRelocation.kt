package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.PathCompare

/**
 * 把整个数据目录换到另一块盘。
 *
 * 与 [GameRootCopier] 的关系：那个负责「把这棵树抄过去」，这个负责「抄之前先问清楚能不能抄、
 * 抄完对不对得上」。分开的理由是前者是通用工具（安卓也在用），后者带着一整套前置判据 ——
 * 目标在源里面会把复制出来的东西再复制一遍、目标盘装不下会抄到一半失败、目标已经有东西时
 * 覆盖等于删了用户另一份数据。这些判据要是塞进 [GameRootCopier.copy]，每个调用方都得背一遍。
 *
 * **只复制，不删原件。** 搬家这类操作失手一次就是几十 G 的存档；复制是加法，出错了原件还在。
 * 用户确认新位置能进游戏之后再自己删旧的 —— 界面负责把这句说清楚，不替用户动手。
 */
object GameRootRelocation {

    /** 失败原因里「卡在哪一步」，这句会直接给用户看。 */
    const val STAGE_PLAN: String = "检查能不能搬"
    const val STAGE_COPY: String = "搬迁数据目录"
    const val STAGE_VERIFY: String = "核对搬迁结果"

    /**
     * 搬之前先算一遍：多大、装不装得下、有没有硬拦的理由。
     *
     * [blockers] 非空表示不能搬，每一条都是一句人话；为空时 [files] / [bytes] 是这次要复制的量。
     * [targetFreeBytes] 读不出来时是 -1，这时不拿它做拦阻判断（宁可让用户试一次，也不编一个数）。
     */
    data class Plan(
        val from: FsPath,
        val to: FsPath,
        val files: Int = 0,
        val bytes: Long = 0L,
        val targetFreeBytes: Long = -1L,
        val blockers: List<String> = emptyList(),
    ) {
        val ok: Boolean get() = blockers.isEmpty()
    }

    /**
     * 一次搬迁的结果。
     *
     * [verified] 为 true 表示目标目录的文件数与字节数都和源对得上。为 false 时 [failures] 里有原因；
     * 无论哪种情况**源目录都还在**，用户可以原路退回。
     */
    data class Result(
        val from: FsPath,
        val to: FsPath,
        val files: Int = 0,
        val bytes: Long = 0L,
        val skipped: Int = 0,
        val verified: Boolean = false,
        val failures: List<String> = emptyList(),
    ) {
        val ok: Boolean get() = failures.isEmpty() && verified
    }

    /**
     * 这个位置能不能当新家。
     *
     * 允许目标不存在（那就新建），也允许存在但是空目录；有东西就拦下 —— 「覆盖」等于替用户删了
     * 他另一份数据，而搬家本身就是「我怕丢东西」才会做的操作。
     */
    fun plan(from: FsPath, to: FsPath, strings: UiStrings = UiStringsZhCn): Plan {
        val source = LocalFiles.parsePath(from.text)
        val target = LocalFiles.parsePath(to.text)
        val blockers = mutableListOf<String>()
        if (!LocalFiles.isDirectory(source)) {
            blockers += strings.relocateBlockerNoSource(source.text)
        }
        if (PathCompare.sameAs(source, target)) {
            blockers += strings[UiText.SETTINGS_RELOCATE_BLOCKER_SAME_PATH]
        }
        if (PathCompare.isInside(target, source)) {
            blockers += strings[UiText.SETTINGS_RELOCATE_BLOCKER_TARGET_INSIDE_SOURCE]
        }
        if (PathCompare.isInside(source, target)) {
            blockers += strings[UiText.SETTINGS_RELOCATE_BLOCKER_SOURCE_INSIDE_TARGET]
        }
        if (LocalFiles.exists(target)) {
            if (!LocalFiles.isDirectory(target)) {
                blockers += strings[UiText.SETTINGS_RELOCATE_BLOCKER_TARGET_IS_FILE]
            } else if (LocalFiles.childrenOrEmpty(target).isNotEmpty()) {
                blockers += strings[UiText.SETTINGS_RELOCATE_BLOCKER_NOT_EMPTY]
            }
        }
        val measured = if (LocalFiles.isDirectory(source)) {
            LocalFiles.measure(source)
        } else {
            null
        }
        val files = measured?.files ?: 0
        val bytes = measured?.bytes ?: 0L
        val free = if (blockers.isEmpty()) LocalFiles.usableSpaceAt(target) else -1L
        // 留 5% 余量：目录开销、文件系统块大小、以及搬迁期间游戏可能还在写日志。
        if (free >= 0 && bytes > 0 && bytes + bytes / 20 > free) {
            blockers += strings.relocateBlockerNoSpace(mbText(bytes), mbText(free))
        }
        return Plan(source, target, files, bytes, free, blockers)
    }

    /**
     * 搬：先 [plan]，通过了才复制，复制完核对一遍。
     *
     * 返回值里 [Result.verified] 为 false 时也只是「没核对上」，源目录一个字没动；
     * 用户可以回去看一眼再决定要不要重试。
     */
    fun relocate(
        from: FsPath,
        to: FsPath,
        strings: UiStrings = UiStringsZhCn,
        onProgress: (Int, Long) -> Unit = { _, _ -> },
    ): Outcome<Result> {
        val prepared = plan(from, to, strings)
        if (!prepared.ok) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_PLAN,
                    message = prepared.blockers.first(),
                    hint = if (prepared.blockers.size > 1) {
                        strings.relocateMoreProblems(
                            prepared.blockers.size - 1,
                            prepared.blockers.drop(1).joinToString(strings.relocateListSeparator()),
                        )
                    } else {
                        strings[UiText.SETTINGS_RELOCATE_HINT_RETRY]
                    },
                ),
            )
        }
        when (val made = LocalFiles.makeDirs(prepared.to)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = STAGE_COPY,
                    message = strings.relocateCannotCreate(made.reason.message),
                    hint = strings[UiText.SETTINGS_RELOCATE_HINT_CANNOT_CREATE],
                ),
            )
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val copied = GameRootCopier.copy(prepared.from, prepared.to, strings, onProgress)
        val result = Result(
            from = prepared.from,
            to = prepared.to,
            files = copied.files,
            bytes = copied.bytes,
            skipped = copied.skipped,
            failures = copied.failures,
        )
        if (!copied.ok) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_COPY,
                    message = strings.relocateCopyFailed(copied.failures.size, copied.failures.first()),
                    hint = strings[UiText.SETTINGS_RELOCATE_HINT_COPY_FAILED],
                ),
            )
        }
        val verified = verify(prepared.from, prepared.to)
        return Outcome.Ok(result.copy(verified = verified));
    }

    /**
     * 两个目录对不对得上：文件数与总字节都要相等。
     *
     * 只比这两个数而不是逐文件比哈希：搬家的失败模式是「少复制了一部分」，
     * 而这个模式一定会改掉这两个数之一；逐文件哈希在几十 G 的目录上要跑很久。
     */
    fun verify(from: FsPath, to: FsPath): Boolean {
        if (!LocalFiles.isDirectory(to)) return false
        val a = LocalFiles.measure(LocalFiles.parsePath(from.text))
        val b = LocalFiles.measure(LocalFiles.parsePath(to.text))
        return a.files == b.files && a.bytes == b.bytes
    }

    /**
     * 把一个绝对路径从旧根改写为新根；不在旧根里就返回 null。
     *
     * 纯字符串，不碰盘 —— 搬迁完成后要改的那一堆路径（默认游戏目录、每个实例的 directory、
     * 每个服务端的 directory）都靠它，而它们必须能在没有盘的情况下单独测。
     */
    fun relocatePathText(oldRoot: String, newRoot: String, path: String): String? {
        val oldText = oldRoot.trim().trim('"')
        val newText = newRoot.trim().trim('"')
        val raw = path.trim()
        if (oldText.isBlank() || newText.isBlank() || raw.isBlank()) return null
        val relative = PathCompare.relativeText(LocalFiles.parsePath(oldText), LocalFiles.parsePath(raw))
            ?: return null
        // 已经在新根里了就原样返回：搬迁之后重复调用不该一次次往后拼。
        if (relative.isEmpty()) return newText
        return newText.trimEnd('/', '\\') + "/" + relative
    }

    /** 把一批实例的目录改写到新根；不在旧根里的原样留着（它们本来在别的盘）。 */
    fun relocateInstances(oldRoot: String, newRoot: String, instances: List<Instance>): List<Instance> =
        instances.map { instance ->
            val moved = relocatePathText(oldRoot, newRoot, instance.directory) ?: return@map instance
            instance.copy(directory = moved)
        }

    /** 给界面用的一行字节数：小于 1 GB 用 MB，再大用 GB。 */
    fun mbText(bytes: Long): String {
        if (bytes <= 0) return "0 MB"
        val gb = bytes / 1024.0 / 1024.0 / 1024.0
        return if (gb >= 1.0) {
            String.format(java.util.Locale.ROOT, "%.1f GB", gb)
        } else {
            String.format(java.util.Locale.ROOT, "%.0f MB", bytes / 1024.0 / 1024.0)
        }
    }
}
