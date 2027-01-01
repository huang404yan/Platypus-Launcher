package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 一次「这个实例该落在哪个版本目录」的决定。
 *
 * 为什么要有它：装一次游戏、导入一次整合包、复制一次实例，三处都要回答同一个问题 ——
 * 目标目录已经在了，是覆盖、是另起一个名字、还是干脆不装。以前这个判断散在调用点里
 * （canDuplicate + nextFreeId + duplicate + copyIndex 四个调用挤在同一个 if 块），
 * 换个入口就得重抄一遍，抄漏一个就出现「两个实例挤在同一套 mods/ 里」。
 *
 * [copied] 为真表示磁盘上真的多了一份目录，[copyIndex] 是那份的序号（列表里显示成「(2)」）。
 */
data class Allocation(
    val versionId: String,
    val dir: FsPath,
    val copyIndex: Int? = null,
) {
    val copied: Boolean get() = copyIndex != null
}

/**
 * 决定一次安装/复制落在哪个版本目录，需要时真的复制出来。
 *
 * 与 [InstanceDuplicator] 的分工：那个只提供「能不能复制」「下一个空 id 是什么」「把目录复制成另一份」
 * 这些零件；要不要复制、复制完叫什么，是这里的决定。调用点只该问 [allocate]，不该自己拼这几个零件。
 */
object InstanceAllocator {

    /** 复制不出来时卡住的阶段名。给 `FailureReason.stage` 用。 */
    const val STAGE_ALLOCATE: String = "分配实例目录"

    /** `versions/<versionId>`。与 [InstanceDuplicator] 里的私有版本一致，这里公开给调用点算路径。 */
    fun versionDir(gameRoot: FsPath, versionId: String): FsPath =
        gameRoot.child(InstanceLayouts.VERSIONS_DIR_NAME).child(versionId)

    /** 磁盘上现有的版本目录名。给「动手之前先拍个快照」用，见 [allocate] 的 existedBefore。 */
    fun versionIdsOnDisk(gameRoot: FsPath): Set<String> =
        LocalFiles.childrenOrEmpty(gameRoot.child(InstanceLayouts.VERSIONS_DIR_NAME))
            .filter { LocalFiles.isDirectory(it) }
            .map { it.name }
            .toSet()

    /**
     * 决定 [desiredId] 这次该落在哪儿。
     *
     * [keepExisting] 为假时一律不复制，原样返回目标目录 ——「照着原来那个位置再装一遍」是加载器安装器
     * 本来的覆盖语义，只有明确要求「别动已有的那份」时才另起一个目录。
     *
     * [existedBefore] 是「这个目录在我动手之前就在吗」。安装流程必须先拍快照再传进来：
     * 装的过程本身会写出 `<id>.json`，到这一步再去问磁盘，答案永远是「在」，于是每次安装都白复制一份。
     * 传 null 表示就按此刻磁盘上的情况判断，适合「没有中间过程」的调用（复制实例、手工导入）。
     *
     * 目录不存在、或那个目录其实不是版本目录（没有 `<id>.json`）时也不复制：
     * 没有可复制的东西，复制出来只会是个空壳。
     *
     * @param strings 界面语言。
     * @param onCopyDirChosen 已经选好要复制到的目标目录、但还没开始复制时回调；调用方借此登记归属，
     *   避免复制到一半被别的任务的清理删掉。
     * @throws IllegalStateException 需要复制但复制失败（见 [InstanceDuplicator.duplicate]）。
     */
    fun allocate(
        gameRoot: FsPath,
        desiredId: String,
        keepExisting: Boolean,
        existedBefore: Boolean? = null,
        strings: UiStrings = UiStringsZhCn,
        onCopyDirChosen: (FsPath) -> Unit = {},
    ): Allocation = withInstanceAllocationLock(gameRoot) {
        val dir = versionDir(gameRoot, desiredId)
        val present = existedBefore ?: LocalFiles.exists(dir)
        val needsCopy = keepExisting && present && InstanceDuplicator.canDuplicate(gameRoot, desiredId)
        if (!needsCopy) {
            Allocation(versionId = desiredId, dir = dir, copyIndex = null)
        } else {
            // 挑空位与创建必须在同一把锁里：两个并发任务都看到 _2 空着就会复制进同一个目录。
            val newId = InstanceDuplicator.nextFreeId(gameRoot, desiredId)
            val copyDir = versionDir(gameRoot, newId)
            onCopyDirChosen(copyDir)
            val copied = InstanceDuplicator.duplicate(gameRoot, desiredId, newId, strings)
            Allocation(
                versionId = newId,
                dir = copied,
                copyIndex = InstanceDuplicator.copyIndex(newId),
            )
        }
    }
}