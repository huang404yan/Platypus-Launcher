package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 一个游戏目录现在的样子：在不在、`versions/` 下有几个版本。
 *
 * [path] 是原样传进来的那个路径，不归一化 —— 调用方要拿它跟用户输入比对、
 * 或者把它减去某个前缀再显示，改过一个字符就对不上了。
 */
data class GameDirProbe(
    val path: FsPath,
    val exists: Boolean,
    val versions: Int,
) {
    /** 一句能直接显示的话。 */
    fun summary(strings: UiStrings = UiStringsZhCn): String =
        if (exists) strings.gameDirVersions(versions) else strings.gameDirAbsent
}

/**
 * 探一探游戏目录，给设置页与诊断页用。
 *
 * 这里只是把两次读盘（在不在、`versions/` 里几项）收在一处。端上不许直接调
 * [LocalFiles]，而「这个游戏目录现在什么样」这句话在设置页与诊断页都要说，
 * 两边各写一遍就会各说各的。
 */
object GameDirs {

    /** `versions` 这一层的名字，与 [InstanceLayouts.VERSIONS_DIR_NAME] 同一件事。 */
    private const val VERSIONS = "versions"

    /** 探一个目录。目录不在时 [GameDirProbe.versions] 是 0，不代表「有 0 个版本」。 */
    fun probe(dir: FsPath): GameDirProbe = GameDirProbe(
        path = dir,
        exists = LocalFiles.isDirectory(dir),
        versions = LocalFiles.childrenOrEmpty(dir.child(VERSIONS)).size,
    )

    /** 只问在不在 —— 比 [probe] 少读一次 `versions/`。 */
    fun exists(dir: FsPath): Boolean = LocalFiles.isDirectory(dir)

    /**
     * 安卓端该看一眼的那几个目录，顺序与选目录时用的清单一致。
     *
     * 诊断页拿它逐行念出来。顺序不能自己另排一套：用户看到的「第几个候选」
     * 与「启动器实际会选哪一个」对不上，就会以为规则变了。
     */
    fun androidCandidates(storageRoot: FsPath): List<GameDirProbe> {
        val paths = listOf(GameRoots.androidDefaultGame(storageRoot)) +
            GameRoots.androidLegacyGameDirs(storageRoot) +
            listOf(storageRoot.child(".platypus"))
        return paths.map(::probe)
    }
}
