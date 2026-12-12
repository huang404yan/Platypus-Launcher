package io.github.huang404yan.platypus.core.engine.packs

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * 光影包、资源包还是数据包。
 *
 * 三者在磁盘上只差一个目录名，读元数据的方式却不完全一样：资源包与数据包都有 `pack.mcmeta`
 * （里面写着显示名与 pack_format），光影包没有统一清单，认它的办法是看 zip 里有没有
 * `shaders/`。这层差异藏在 [PackScanner] 里，界面上几个标签页走同一套代码。
 *
 * 数据包为什么能跟资源包共用扫描器：原版把数据包放进存档的 `datapacks/`，装进游戏目录的
 * `datapacks/` 也能被所有存档看到（1.16 起），两者的 zip 结构与 `pack.mcmeta` 完全一致。
 *
 * [dirName] 是游戏自己认的目录名，写死成常量，不让调用点各写各的。
 */
enum class PackKind(val dirName: String, val label: String, val projectType: String) {
    /** Iris / OptiFine 的光影，落在 `shaderpacks/`。 */
    SHADER("shaderpacks", "shader pack", "shader"),

    /** 原版资源包，落在 `resourcepacks/`。 */
    RESOURCE_PACK("resourcepacks", "resource pack", "resourcepack"),

    /** 数据包：改合成表、世界生成、战利品表那类，落在 `datapacks/`。 */
    DATAPACK("datapacks", "data pack", "datapack"),
    ;

    /** 界面上给人看的名字，跟着界面语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        SHADER -> strings[UiText.PACKS_KIND_SHADER]
        RESOURCE_PACK -> strings[UiText.PACKS_KIND_RESOURCE]
        DATAPACK -> strings[UiText.PACKS_KIND_DATAPACK]
    }
}

/**
 * 一个光影包或资源包。
 *
 * 元数据读不到不算错误 —— 用户从群里拿到的 zip 常常没有 pack.mcmeta，游戏也可能照样认，
 * 所以只把原因写进 [problem]，条目照样列出来，让人自己决定删不删。
 *
 * [path] 是**字符串**而不是 [FsPath]：界面拿它当列表 key、当图片缓存的依赖项，
 * 换个类型只多一圈 `.text`，换不来任何安全。
 */
data class PackEntry(
    val fileName: String,
    val path: String,
    val sizeBytes: Long,
    /** 是不是目录形态的包（游戏也认没压缩的文件夹）。 */
    val isDirectory: Boolean = false,
    /** 资源包从 pack.mcmeta 的 description 取；光影没有清单，退回文件名。 */
    val displayName: String? = null,
    /** 资源包的 pack_format（1.20.1 是 15）；光影为 null。 */
    val packFormat: Int? = null,
    /** 结尾是 .zip（或目录）才算启用；.zip.disabled 之类是用户手动停用的。 */
    val enabled: Boolean = true,
    /** 读不出元数据、或者文件看着不对时的说明；正常包为 null。 */
    val problem: String? = null,
) {
    /** 界面上优先显示人类可读的名字。 */
    val title: String
        get() = displayName?.takeIf { it.isNotBlank() }
            ?: fileName.let { if (it.endsWith(".zip", ignoreCase = true)) it.dropLast(4) else it }
}

data class PackScanResult(
    val dir: FsPath,
    val kind: PackKind,
    val exists: Boolean,
    /** 已启用的（.zip 或目录）。 */
    val packs: List<PackEntry> = emptyList(),
    /** 被用户手动停用的（.zip.disabled 等），只列不加载。 */
    val disabled: List<PackEntry> = emptyList(),
    val warnings: List<String> = emptyList(),
) {
    val totalCount: Int get() = packs.size + disabled.size
}

/**
 * 扫描 `<实例目录>/shaderpacks`、`resourcepacks` 或 `datapacks`。
 *
 * 目录位置和 mods/ 一样：隔离之后游戏是被 `--gameDir <实例目录>` 起来的，
 * 所以光影、资源包与数据包也要放在实例目录下，每个实例一份，互不影响。
 *
 * 只读、不写盘、不联网。为什么要打开 zip 而不是只看文件名：光影包的文件名
 * 常常是 `ComplementaryReimagined_r5.9.3.zip` 这种，用户分不清哪个是哪个；
 * 资源包更是连显示名都写在 pack.mcmeta 里（多半还带 § 颜色码）。
 */
object PackScanner {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** 停用的尾巴，顺序先长后短，避免 `.zip` 被提前剥掉。 */
    private val DISABLED_SUFFIXES = listOf(".zip.disabled", ".zip.bak", ".disabled")

    /** 包目录的位置：`<实例目录>/<shaderpacks|resourcepacks>`。 */
    fun dirOf(kind: PackKind, instanceDir: FsPath): FsPath = instanceDir.child(kind.dirName)

    fun isDisabledName(fileName: String): Boolean =
        DISABLED_SUFFIXES.any { fileName.endsWith(it, ignoreCase = true) }

    fun scan(kind: PackKind, instanceDir: FsPath, strings: UiStrings = UiStringsZhCn): PackScanResult {
        val dir = dirOf(kind, instanceDir)
        if (!LocalFiles.isDirectory(dir)) {
            return PackScanResult(dir = dir, kind = kind, exists = false)
        }
        val warnings = mutableListOf<String>()
        val enabled = mutableListOf<PackEntry>()
        val disabled = mutableListOf<PackEntry>()

        // 只扫一层：游戏也只认这几个目录里的直接子项，子目录里有什么与它无关
        val files = LocalFiles.childrenOrEmpty(dir).sortedBy { it.name.lowercase() }
        for (file in files) {
            val name = file.name
            val isDisabled = isDisabledName(name)
            val isFile = LocalFiles.isFile(file)
            val isDir = LocalFiles.isDirectory(file)
            // 停用名的尾巴把 .zip 顶掉了，光看 endsWith(".zip") 会把它们当成噪声跳过
            val isZip = isFile && (name.endsWith(".zip", ignoreCase = true) || isDisabled)
            if (!isZip && !isDir) {
                // 说明.txt / .DS_Store 这类不列，免得清单被噪声淹没
                if (!name.startsWith(".") && !name.endsWith(".txt", ignoreCase = true)) {
                    warnings += strings.packSkipNotZip(name)
                }
                continue
            }
            val entry = describe(kind, file, enabled = !isDisabled, strings = strings)
            if (isDisabled) disabled += entry else enabled += entry
        }
        return PackScanResult(dir, kind, exists = true, packs = enabled, disabled = disabled, warnings = warnings)
    }

    /** 读一个包的信息。任何异常都折成 [PackEntry.problem]，绝不抛。 */
    fun describe(
        kind: PackKind,
        file: FsPath,
        enabled: Boolean = true,
        strings: UiStrings = UiStringsZhCn,
    ): PackEntry {
        val isDirectory = LocalFiles.isDirectory(file)
        val base = PackEntry(
            fileName = file.name,
            path = file.text,
            sizeBytes = if (isDirectory) LocalFiles.measure(file).bytes else LocalFiles.lengthOrZero(file),
            isDirectory = isDirectory,
            enabled = enabled,
        )
        val meta = runCatching { readMeta(kind, file, isDirectory) }.getOrNull()
            ?: return base.copy(problem = problemFor(kind, strings))
        return base.copy(displayName = meta.displayName, packFormat = meta.packFormat)
    }

    private data class Meta(val displayName: String?, val packFormat: Int?)

    /**
     * 资源包读 pack.mcmeta；光影看有没有 shaders/。
     *
     * 两种包都可能是文件夹形态（用户自己解压的），所以这里对 [FsPath] 分两条路走，
     * 但对外只暴露一个 [Meta]。
     */
    private fun readMeta(kind: PackKind, file: FsPath, isDirectory: Boolean): Meta? = when (kind) {
        PackKind.RESOURCE_PACK, PackKind.DATAPACK -> readPackMcmeta(file, isDirectory)
        PackKind.SHADER -> if (hasShadersDir(file, isDirectory)) Meta(null, null) else null
    }

    private fun readPackMcmeta(file: FsPath, isDirectory: Boolean): Meta? {
        val text = if (isDirectory) {
            val meta = file.child("pack.mcmeta")
            if (!LocalFiles.isFile(meta)) null else (LocalFiles.readText(meta) as? Outcome.Ok)?.value
        } else {
            val reader = LocalFiles.openZipReader(file) ?: return null
            reader.use { it.readText("pack.mcmeta") }
        } ?: return null
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val pack = root["pack"] as? JsonObject
        val description = pack?.let { stringOf(it, "description") }?.let { stripFormatting(it) }
        // 新版格式把范围写在 supported_formats 里，pack_format 可能缺失；取不到就退回下界
        val format = pack?.let { intOf(it, "pack_format") }
            ?: (pack?.get("supported_formats") as? JsonObject)?.let { intOf(it, "min_inclusive") }
        return Meta(description, format)
    }

    private fun hasShadersDir(file: FsPath, isDirectory: Boolean): Boolean {
        if (isDirectory) return LocalFiles.isDirectory(file.child("shaders"))
        val reader = LocalFiles.openZipReader(file) ?: return false
        return reader.use { zip ->
            // 只认根目录的 shaders/：Iris 就是这么找的，套了一层文件夹的包游戏也不认。
            // 空目录在 zip 里只留一条 `shaders/`，所以目录条目也要认。
            zip.contains("shaders/") || zip.entries().any { it.name.startsWith("shaders/") }
        }
    }

    private fun problemFor(kind: PackKind, strings: UiStrings): String = when (kind) {
        PackKind.SHADER -> strings.packProblemNoShaders
        PackKind.RESOURCE_PACK -> strings.packProblemNoMcmetaResourcePack
        PackKind.DATAPACK -> strings.packProblemNoMcmetaDatapack
    }

    /**
     * 去掉 § 颜色码。
     *
     * 资源包的 description 基本都是 `§a■ 1.11.2 BASE§8\n■ By FreshLX` 这种，直接显示会
     * 在前端变成方块；这里只做文本清理，不改文件。
     */
    fun stripFormatting(text: String): String =
        text.replace(Regex("§."), "")
            .replace(Regex("[\r\n]+"), " ")
            .replace("\u00a0", " ")
            .trim()

    private fun stringOf(root: JsonObject, key: String): String? =
        (root[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    private fun intOf(root: JsonObject, key: String): Int? =
        (root[key] as? JsonPrimitive)?.content?.trim()?.toIntOrNull()
}
