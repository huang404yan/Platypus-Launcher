package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.launch.LaunchArguments
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 一次启动用到的目录集合。
 *
 * P1 之前这里只有 `DesktopGameRuntime` 内部才知道，而且是错的：`--gameDir` 被指回
 * `<gameRoot>`，于是所有实例共用同一份 `saves/`、`mods/`、`options.txt`。
 * 现在把它搬进 core，桌面端与安卓端用同一套算法，也能单测。
 *
 * @param versionDir 版本目录 `<gameRoot>/versions/<id>`，也是实例的自包含目录
 * @param gameDir 传给 `--gameDir` 的目录。隔离时等于 [versionDir]：
 *   存档、模组、配置、日志、截图全部落在这个实例自己下面；不隔离时等于 [gameRoot]，
 *   和同目录下其他版本共用一份（见 [Instance.isolated]）
 * @param gameRoot 含 `versions/`、`libraries/`、`assets/` 的那一层，多个实例共享
 * @param librariesDir 库目录（共享，放在 gameRoot 下）
 * @param assetsDir 资源目录（共享，放在 gameRoot 下）
 * @param nativesDir 原生库解压目录（按实例分，见 [LaunchArguments.nativesDirFor]）
 */
data class InstanceLayout(
    val versionDir: FsPath,
    val gameDir: FsPath,
    val gameRoot: FsPath,
    val librariesDir: FsPath,
    val assetsDir: FsPath,
    val nativesDir: FsPath,
)

/**
 * 由实例信息推算目录布局。
 *
 * 唯一的真源是 [Instance.directory]（`<gameRoot>/versions/<id>`）。不上「实例表里另存一个
 * gameDir」的路：多一个字段就多一处可能不一致，而 `versions/<id>` 已经是既成事实。
 */
object InstanceLayouts {

    /** 标准布局下 `versions` 这一层的名字。 */
    const val VERSIONS_DIR_NAME = "versions"

    /**
     * 设置页那一格「新建实例默认开隔离」在进程里的镜像。
     *
     * 为什么要一个全局量：真正读隔离开关的是 [of]（[InstanceLayout] 由它算 gameDir），
     * 而它有三十多个调用点散在 core / 桌面 / 安卓 / 测试里。把「跟随默认」的判断放在
     * 这一个函数里，调用点一行都不用动；设置值由界面在读设置时灌进来（桌面在 App.kt
     * 的启动块里，安卓在 MainActivity 起 JVM 前），照 [io.github.huang404yan.platypus.core.engine.download.DownloadPreference]
     * 的老套路。默认 true 不改老行为。
     */
    @Volatile
    var defaultIsolated: Boolean = true

    /** 这个实例最终该不该隔离：标了「跟随默认」的读 [defaultIsolated]，其余读自己存的。 */
    fun effectiveIsolated(instance: Instance): Boolean =
        if (instance.isolatedFollowsDefault) defaultIsolated else instance.isolated

    fun of(instance: Instance): InstanceLayout =
        of(LocalFiles.parsePath(instance.directory), isolated = effectiveIsolated(instance))

    fun of(versionDir: FsPath, isolated: Boolean = true): InstanceLayout {
        val dir = LocalFiles.parsePath(versionDir.text)
        val root = gameRootOf(dir)
        return InstanceLayout(
            versionDir = dir,
            // P1 的核心：默认 --gameDir 指向实例自己的目录，而不是游戏根目录。
            // 但有人拿到的整合包是把 mods/ 平铺在游戏根目录的，那种包一旦隔离就一个模组都看不见
            // （版本目录里干干净净，游戏的 --gameDir 又指进了版本目录）——所以留一个关掉的口子。
            gameDir = if (isolated) dir else root,
            gameRoot = root,
            librariesDir = root.child("libraries"),
            assetsDir = root.child("assets"),
            nativesDir = LaunchArguments.nativesDirFor(dir, dir.name),
        )
    }

    /**
     * 从版本目录反推游戏根目录。
     *
     * 只有父目录确实叫 `versions` 时才往上走两级；否则退回目录自身 —— 宁可把
     * libraries/assets 指到实例目录下（会找不到、启动时报缺库），也不要凭空猜一层
     * 跑到别人的游戏目录去。
     */
    fun gameRootOf(versionDir: FsPath): FsPath {
        val versions = versionDir.parent ?: return versionDir
        if (!versions.name.equals(VERSIONS_DIR_NAME, ignoreCase = true)) return versionDir
        return versions.parent ?: versionDir
    }

    /**
     * 这个目录能不能谈「隔离」。
     *
     * 只有父目录确实叫 `versions` 时才算标准布局：那时 [gameRootOf] 能往上一级拿到
     * 真正的游戏根目录，关掉隔离才有意义。手填 `<gameRoot>/instances/xx` 这种目录
     * 关不关都是同一个地方，界面该把开关藏起来而不是给一个点了没反应的东西。
     */
    fun supportsIsolation(versionDir: FsPath): Boolean {
        val parent = versionDir.parent ?: return false
        return parent.name.equals(VERSIONS_DIR_NAME, ignoreCase = true) && parent.parent != null
    }

    /** 实例之间会互相干扰的那些目录（隔离后应该各自一份）。 */
    fun perInstanceDirs(versionDir: FsPath): List<FsPath> = listOf(
        "mods", "saves", "config", "resourcepacks", "shaderpacks", "screenshots", "logs", "crash-reports",
    ).map { versionDir.child(it) }
}
