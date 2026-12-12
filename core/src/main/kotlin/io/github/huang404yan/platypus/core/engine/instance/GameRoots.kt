package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 安卓端把游戏目录放在哪儿。
 *
 * 以前默认写死 `/sdcard/.minecraft`，与别的启动器（PojavLauncher、FCL）共用同一个
 * 隐藏目录。三个后果：① 两个启动器互相踩同一份 `versions/`；② 以点开头的目录在
 * 文件管理器里默认不显示，想拷个存档出来得先开「显示隐藏文件」；③ 用户分不清
 * 「这个文件夹是鸭嘴兽的」还是「这是游戏本身的」。
 *
 * 现在默认落在 `/sdcard/Platypus/game`：一层看得见的顶层目录，卸载启动器不会删它
 * （外部存储不随应用卸载清空），世界因此不跟着启动器一起消失。这一点是刻意保留的 ——
 * 存档是用户的，不是启动器的。
 *
 * **老目录不静默搬家。** 已经在 `/sdcard/.minecraft` 里攒了实例、存档、模组的人，
 * 启动器一升级就把他的游戏目录换掉，等于让他以为全丢了。所以：老目录存在就继续用，
 * 新目录只在「什么都没装过」时启用。想合并到新目录由用户自己决定，见设置页那一条。
 */
object GameRoots {

    /** 启动器在外部存储上的顶层目录名。与包名解耦：改名不该动用户的文件夹。 */
    const val ANDROID_HOME = "Platypus"

    /** 顶层目录下放游戏数据的那一层。将来 java/、logs/ 之类也归在这一层下面。 */
    const val GAME_SUBDIR = "game"

    /** 启动器自己的顶层目录。 */
    fun androidHome(storageRoot: FsPath): FsPath = storageRoot.child(ANDROID_HOME)

    /** 新装用户默认用这个目录。 */
    fun androidDefaultGame(storageRoot: FsPath): FsPath = androidHome(storageRoot).child(GAME_SUBDIR)

    /**
     * 老版本或别的启动器留下的游戏目录，按「离得近的先看」排。
     *
     * 前两个是鸭嘴兽以前写死的；后两个是 PojavLauncher 的位置 —— 用户从它迁过来时，
     * 直接指过去就能接着玩，不必先拿文件管理器搬一遍。
     */
    fun androidLegacyGameDirs(storageRoot: FsPath): List<FsPath> = listOf(
        storageRoot.child(".minecraft"),
        storageRoot.child("minecraft"),
        storageRoot.child("games").child("PojavLauncher").child(".minecraft"),
        storageRoot.child("Android").child("data").child("net.kdt.pojavlaunch").child("files").child(".minecraft"),
    )

    /**
     * 选一个游戏目录：老目录里有一个存在就沿用最近的，一个都没有就用新目录。
     *
     * [exists] 可注入，单测里不必真建目录。传的是「这个路径像个已存在的游戏目录」这一判断，
     * 默认就是 [LocalFiles.isDirectory]。
     */
    fun androidGameDir(
        storageRoot: FsPath,
        exists: (FsPath) -> Boolean = { LocalFiles.isDirectory(it) },
    ): FsPath = androidLegacyGameDirs(storageRoot).firstOrNull(exists) ?: androidDefaultGame(storageRoot)

    /**
     * 这个目录是不是我们自己那套（`<storage>/Platypus/game`）。
     *
     * 界面用它决定要不要提「老目录还在，要不要合并过来」这类话。
     */
    fun isOurAndroidDir(storageRoot: FsPath, gameDir: FsPath): Boolean =
        // 只做纯字符串归一，**不碰盘**：parsePath 会转绝对路径，在 Windows 上给
        // `/storage/emulated/0/...` 这种安卓路径前面补一个盘符，两个都补也就不相等了。
        gameDir.normalized() == androidDefaultGame(storageRoot).normalized()

    /**
     * 用户手里这个游戏目录属于哪种来源，用来在设置页说一句实话。
     *
     * 不猜「谁建的这个目录」，只看路径形状：认得出就报认得出的，认不出就说认不出。
     */
    enum class AndroidSource {
        OUR_HOME,
        LEGACY_DOT_MINECRAFT,
        LEGACY_MINECRAFT,
        POJAV,
        CUSTOM,
        ;

        /** 界面上给人看的名字，跟着界面语言走。 */
        fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
            OUR_HOME -> strings.gameSourceOurHome
            LEGACY_DOT_MINECRAFT -> strings.gameSourceLegacyDotMinecraft
            LEGACY_MINECRAFT -> strings.gameSourceLegacyMinecraft
            POJAV -> strings.gameSourcePojav
            CUSTOM -> strings.gameSourceCustom
        }
    }

    fun androidSourceOf(storageRoot: FsPath, gameDir: FsPath): AndroidSource {
        val path = LocalFiles.parsePath(gameDir.text).normalized()
        if (path == LocalFiles.parsePath(androidDefaultGame(storageRoot).text).normalized()) return AndroidSource.OUR_HOME
        val legacy = androidLegacyGameDirs(storageRoot).map { LocalFiles.parsePath(it.text).normalized() }
        return when (path) {
            legacy.getOrNull(0) -> AndroidSource.LEGACY_DOT_MINECRAFT
            legacy.getOrNull(1) -> AndroidSource.LEGACY_MINECRAFT
            legacy.getOrNull(2), legacy.getOrNull(3) -> AndroidSource.POJAV
            else -> AndroidSource.CUSTOM
        }
    }
}
