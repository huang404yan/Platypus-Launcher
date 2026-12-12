package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 复制一个实例时，除了版本壳还要不要带上它自己的数据。
 *
 * 版本壳（`<id>.json` 与 `<id>.jar`）永远会带 —— 不带就只是个空目录。这个枚举回答的是
 * 「mods/、saves/ 这些跟不跟着走」：整合包里装好的一堆模组想开个新档试，就得带 mods；
 * 只想在同一个版本上多开一个干净实例，就什么都别带。
 */
enum class InstanceCopyScope {
    /** 只带版本壳。新实例的 mods/、saves/ 全是空的。 */
    VERSION_ONLY,

    /** 带版本壳与存档。模组不带 —— 想换个模组组合又不想丢存档时用这个。 */
    WITH_SAVES,

    /** 带版本壳与全部游戏数据（存档、模组、配置、资源包、光影）。 */
    WITH_DATA,
    ;

    /** 界面上给人看的名字，跟着界面语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        VERSION_ONLY -> strings[UiText.COPY_SCOPE_VERSION_ONLY_LABEL]
        WITH_SAVES -> strings[UiText.COPY_SCOPE_WITH_SAVES_LABEL]
        WITH_DATA -> strings[UiText.COPY_SCOPE_WITH_DATA_LABEL]
    }

    /** 名字下面那行说明，跟着界面语言走。 */
    fun detailOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        VERSION_ONLY -> strings[UiText.COPY_SCOPE_VERSION_ONLY_DETAIL]
        WITH_SAVES -> strings[UiText.COPY_SCOPE_WITH_SAVES_DETAIL]
        WITH_DATA -> strings[UiText.COPY_SCOPE_WITH_DATA_DETAIL]
    }
}

/** 一次复制的结果。 */
data class InstanceCopyResult(
    /** 新实例的版本 id，也就是新目录名。 */
    val versionId: String,
    /** 新实例的版本目录 `<gameRoot>/versions/<新 id>`。 */
    val dir: FsPath,
    /** 照源实例改好 id 与目录的那条记录，交给调用方去 InstanceRepository.save。 */
    val instance: Instance,
    /** 这次一共拷了多少个文件、多少字节。 */
    val files: Int,
    val bytes: Long,
    /** 目标里已经有、于是跳过的文件数。 */
    val skipped: Int,
    /** 没拷成的文件数。大于 0 时这次复制不算干净，界面要如实说。 */
    val failed: Int,
    /** 这次跟着带走的子目录名，按 [InstanceCopyScope] 决定的顺序。 */
    val extras: List<String>,
)

/**
 * 把一个已登记的实例复制成另一个实例。
 *
 * 与 [InstanceDuplicator] 的分工：那个只认版本壳、只负责「把 versions/<a> 复制成 versions/<b>」，
 * 而且用 IllegalStateException 报错 —— 它是给安装流程内部用的零件。这里是给界面按的那一下用的：
 * 收 [Instance]、自己挑一个没被占用的新 id、按 [InstanceCopyScope] 决定带不带子目录，
 * 全程返 [Outcome]，取消与失败分开。
 *
 * 目标目录永远是新的一份：同名的目录已经存在时自动往后找 `_2`、`_3`，绝不覆盖。
 */
object InstanceCopier {

    /** 带数据时要一起走的子目录。日志与崩溃报告不在此列 —— 那是上一个实例的历史，带过去只会误导。 */
    private val DATA_DIRS = listOf("saves", "mods", "config", "resourcepacks", "shaderpacks")

    /** 这个作用域要带哪些子目录。 */
    fun dirsOf(scope: InstanceCopyScope): List<String> = when (scope) {
        InstanceCopyScope.VERSION_ONLY -> emptyList()
        InstanceCopyScope.WITH_SAVES -> listOf("saves")
        InstanceCopyScope.WITH_DATA -> DATA_DIRS
    }

    /**
     * 复制 [instance]，返回新实例的记录与目录。
     *
     * [newId] 留空时按 [InstanceDuplicator.nextFreeId] 自己挑（`<原名>_2`、`_3`…）。
     * 给了就用给的，但仍会被改成不冲突的那个 —— 界面上那个输入框只是「我想叫这个名字」的意愿，
     * 撞名时不能因为用户没改就拒绝复制。
     *
     * [strings] 界面语言。
     * [onProgress] 收的是「已经拷了几个文件、多少字节」，跨子目录累加。
     */
    fun copy(
        instance: Instance,
        scope: InstanceCopyScope = InstanceCopyScope.VERSION_ONLY,
        newId: String = "",
        strings: UiStrings = UiStringsZhCn,
        onProgress: (files: Int, bytes: Long) -> Unit = { _, _ -> },
    ): Outcome<InstanceCopyResult> {
        val layout = InstanceLayouts.of(instance)
        val sourceId = layout.versionDir.name
        if (!InstanceDuplicator.canDuplicate(layout.gameRoot, sourceId)) {
            return Outcome.Failed(
                FailureReason(
                    stage = strings.instanceCopyStage,
                    message = strings.instanceCopyMissingVersionJson(sourceId),
                    hint = strings.instanceCopyMissingVersionJsonHint,
                ),
            )
        }

        val wanted = newId.trim().ifBlank { sourceId }
        val targetId = InstanceDuplicator.nextFreeId(layout.gameRoot, wanted)

        // duplicate 是安装流程内部的零件，用 IllegalStateException 报错；这里是用户点出来的动作，
        // 得转成 Outcome 才能让「复制不了」和「用户取消」在界面上分开说。
        val targetDir = try {
            InstanceDuplicator.duplicate(layout.gameRoot, sourceId, targetId, strings)
        } catch (e: IllegalStateException) {
            return Outcome.Failed(
                FailureReason(
                    stage = strings.instanceCopyStage,
                    message = e.message ?: strings.instanceCopyFailed,
                    cause = e,
                    hint = strings.instanceCopyFailedHint,
                ),
            )
        }

        var files = 0
        var bytes = 0L
        var skipped = 0
        var failed = 0
        val extras = mutableListOf<String>()
        for (name in dirsOf(scope)) {
            val from = layout.gameDir.child(name)
            if (!LocalFiles.isDirectory(from)) continue
            val total = LocalFiles.copyTree(
                from = from,
                to = targetDir.child(name),
                // 新目录刚建出来，理论上不会撞；留着 true 是防同一个目录被别的程序同时写。
                skipExisting = true,
                onProgress = { done, size -> onProgress(files + done, bytes + size) },
            )
            when (total) {
                is Outcome.Ok -> {
                    files += total.value.files
                    bytes += total.value.bytes
                    skipped += total.value.skipped
                    failed += total.value.failed
                    extras += name
                }
                is Outcome.Failed -> return Outcome.Failed(
                    FailureReason(
                        stage = strings.instanceCopyStage,
                        message = total.reason.message,
                        cause = total.reason.cause,
                        hint = total.reason.hint,
                    ),
                )
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        }

        // 新实例继承源的启动参数与内存，但登记状态、游玩时间、置顶要清掉：
        // 它是另一份东西，不该顶着源实例的记录出现在列表里。
        val made = instance.copy(
            id = targetId,
            name = targetId,
            directory = targetDir.text,
            registered = false,
            createdAt = 0,
            lastPlayedAt = 0,
            pinned = false,
            // 锁不跟过去：复制品是一件新东西，用户没有对它上过锁。
            locked = false,
            // 备注跟着清零：它是写给原来那一份的（「试 TACZ 的，崩了就删」），
            // 复制品没有那段历史。留着的话两张卡上顶着同一句话，用户分不清哪个是哪个。
            note = "",
        )
        return Outcome.Ok(
            InstanceCopyResult(
                versionId = targetId,
                dir = targetDir,
                instance = made,
                files = files,
                bytes = bytes,
                skipped = skipped,
                failed = failed,
                extras = extras,
            ),
        )
    }
}
