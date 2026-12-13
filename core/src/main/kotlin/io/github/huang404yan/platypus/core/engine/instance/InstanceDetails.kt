package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.launch.ResolvedVersion
import io.github.huang404yan.platypus.core.engine.launch.VersionResolver
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 实例目录里某一类文件占了多少地方。
 *
 * 只统计一层目录、不跟着符号链接跳出去：实例目录里放的是存档和模组，
 * 不该因为某个 junction 把整块硬盘扫一遍。
 */
data class DirUsage(
    val label: String,
    val dir: FsPath,
    val exists: Boolean,
    val fileCount: Int = 0,
    val bytes: Long = 0L,
)

/**
 * 实例详情页要显示的一切，全部在这里算好。
 *
 * 为什么放 core 不放界面：这些都是「读磁盘算什么」的纯逻辑，界面上只做排版；
 * 放 core 才有单测能盯着（顺带让安卓端以后也能直接用）。
 */
data class InstanceDetails(
    val instance: Instance,
    val layout: InstanceLayout,
    /** mods / saves / config / logs 这几个按实例分开的目录。 */
    val dirs: List<DirUsage> = emptyList(),
    val versionJsonExists: Boolean = false,
    val clientJarExists: Boolean = false,
    val clientJarBytes: Long = 0L,
    /** 合并继承链之后的 mainClass，空串表示 json 里没写。 */
    val mainClass: String = "",
    val inheritsFrom: String? = null,
    /** 版本 json 声明的 Java 大版本；null 表示 json 里没写。 */
    val requiredJavaMajor: Int? = null,
    val javaComponent: String? = null,
    val libraryCount: Int = 0,
    /** 解析过程中的问题（缺父版本、找不到 client jar 等），原样给界面显示。 */
    val warnings: List<String> = emptyList(),
) {
    val versionDir: FsPath get() = layout.versionDir
    val gameRoot: FsPath get() = layout.gameRoot

    /** 存档 / 模组 / 配置真正落盘的那一层：隔离时是版本目录，不隔离时是游戏根目录。 */
    val gameDir: FsPath get() = layout.gameDir

    /**
     * 这个实例有没有自己的 mods/、saves/。
     *
     * 只看目录而不是只看 [Instance.isolated]：非标准布局（父目录不叫 versions）下
     * 关不关隔离都是同一个目录，那种情况按「没隔离」显示才不误导人。
     */
    val isolated: Boolean get() = layout.gameDir != layout.gameRoot

    /** 实例自己的目录总共占了多少。 */
    val totalBytes: Long get() = dirs.sumOf { it.bytes }
}

/**
 * 读一个实例的详情。
 *
 * 全程不抛异常：版本 json 坏了、目录没了，都变成 [InstanceDetails.warnings]
 * 里的一句话 —— 详情页正是那种「东西坏了才最需要打开看」的页面。
 */
object InstanceDetailsLoader {
    /** 单个目录最多数这么多个文件，防止有人把整个硬盘 junction 进 saves/。 */
    const val MAX_FILES_PER_DIR = 20_000

    /** 目录名本身是路径片段，不能翻；显示名由 [UiStrings.instanceDirLabel] 出。 */
    private val DIR_NAMES = listOf(
        "mods",
        "saves",
        "config",
        "logs",
        "crash-reports",
        "resourcepacks",
        "shaderpacks",
        "screenshots",
    )

    fun load(instance: Instance, strings: UiStrings = UiStringsZhCn): InstanceDetails {
        // 走 of(instance) 而不是 of(versionDir)：关掉隔离的实例要把 --gameDir 的
        // 那份 mods/、saves/ 统计进来，指到版本目录会显示成一片空。
        val layout = InstanceLayouts.of(instance)
        val warnings = mutableListOf<String>()

        val jsonFile = VersionResolver.jsonFile(layout.gameRoot, layout.versionDir.name)
        val versionJsonExists = LocalFiles.isFile(jsonFile)
        var resolved: ResolvedVersion? = null
        if (versionJsonExists) {
            resolved = runCatching { VersionResolver.load(layout.gameRoot, layout.versionDir.name, strings = strings) }
                .onFailure { warnings += strings.instanceDetailsJsonReadFailed(it.message ?: it.toString()) }
                .getOrNull()
            if (resolved == null) warnings += strings.instanceDetailsJsonUnparsable(layout.versionDir.name)
            else warnings += resolved.warnings
        } else {
            warnings += strings.instanceDetailsVersionFileMissing(jsonFile.text)
        }

        val version = resolved?.version
        val jar = resolved?.clientJar ?: VersionResolver.jarFile(layout.gameRoot, layout.versionDir.name)
        val jarExists = LocalFiles.isFile(jar) && LocalFiles.sizeOrZero(jar) > 0L

        return InstanceDetails(
            instance = instance,
            layout = layout,
            dirs = DIR_NAMES.map { name -> usage(strings.instanceDirLabel(name), layout.gameDir.child(name)) },
            versionJsonExists = versionJsonExists,
            clientJarExists = jarExists,
            clientJarBytes = if (jarExists) LocalFiles.sizeOrZero(jar) else 0L,
            mainClass = version?.mainClass.orEmpty(),
            inheritsFrom = version?.inheritsFrom,
            requiredJavaMajor = version?.javaVersion?.majorVersion?.takeIf { it > 0 },
            javaComponent = version?.javaVersion?.component?.takeIf { it.isNotBlank() },
            libraryCount = version?.libraries?.size ?: 0,
            warnings = warnings.distinct(),
        )
    }

    private fun usage(label: String, dir: FsPath): DirUsage {
        if (!LocalFiles.isDirectory(dir)) return DirUsage(label = label, dir = dir, exists = false)
        // 隐藏目录不进去（.mixin.out 之类不是「这个实例占了多大」该算的东西），
        // 这一条以前在这个文件里单独写了一遍遍历，现在由 LocalFiles 统一数。
        val total = LocalFiles.measure(dir, maxFiles = MAX_FILES_PER_DIR) { child -> !child.name.startsWith(".") }
        return DirUsage(label = label, dir = dir, exists = true, fileCount = total.files, bytes = total.bytes)
    }
}
