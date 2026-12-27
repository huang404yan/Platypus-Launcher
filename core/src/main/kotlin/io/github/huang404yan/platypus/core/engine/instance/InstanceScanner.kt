package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import io.github.huang404yan.platypus.core.contract.Outcome

/** 一次目录扫描的结果。 */
data class ScanResult(
    val root: FsPath,
    val isGameDirectory: Boolean,
    val instances: List<Instance>,
    val warnings: List<String> = emptyList(),
    /**
     * 只被别的版本当作 inheritsFrom 用的原版目录（装加载器时顺带建出来的那些）。
     *
     * 它们仍然在磁盘上、删不得也动不得，只是不当作独立实例列出来。
     * 界面上要解释「为什么装一个 Forge 只多出一条」时可以拿它说话。
     */
    val libraryVersions: List<String> = emptyList(),
    /**
     * `versions/` 下实际存在的目录名，判「登记的实例还在不在盘上」用（见 [pruneMissing]）。
     *
     * 单独带出去而不是让调用方自己再列一遍：这本来就是 scan 已经做过的那次列举。
     * null = 这次没扫到 versions/，[pruneMissing] 见到它就原样放过，不当成「目录全没了」。
     */
    val versionNames: VersionNames? = null,
)

/**
 * 扫描一个 Minecraft 游戏目录，把 versions/ 下的每个版本识别成一个实例。
 *
 * 只读、不写盘、不联网。路径一律用契约层的 [FsPath]，真正碰盘的动作走 [LocalFiles]。
 */
object InstanceScanner {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** 判断目录看起来是不是一个 .minecraft 目录。 */
    fun isGameDirectory(dir: FsPath): Boolean {
        if (!LocalFiles.isDirectory(dir)) return false
        return LocalFiles.isDirectory(dir.child("versions")) ||
            LocalFiles.isDirectory(dir.child("libraries")) ||
            LocalFiles.isDirectory(dir.child("assets"))
    }

    fun scan(root: FsPath, strings: UiStrings = UiStringsZhCn): ScanResult {
        if (!LocalFiles.isDirectory(root)) {
            return ScanResult(root, false, emptyList(), listOf(strings.scanDirMissing(root.text)))
        }
        if (!isGameDirectory(root)) {
            return ScanResult(root, false, emptyList(), listOf(strings.scanNotGameDir(root.text)))
        }

        val warnings = mutableListOf<String>()
        val versionsDir = root.child("versions")
        val parsed = mutableListOf<ParsedVersion>()

        // versions/ 下真实存在的目录名：既拿来遍历，也顺手交给调用方判实例在不在盘上。
        // 一次列举两处用，省掉每个页面各来一遍 stat。
        val versionDirs = if (LocalFiles.isDirectory(versionsDir)) {
            LocalFiles.childrenOrEmpty(versionsDir).filter { LocalFiles.isDirectory(it) }.sortedBy { it.name }
        } else {
            null
        }

        if (versionDirs == null) {
            warnings += strings.scanNoVersionsDir
        } else {
            for (dir in versionDirs) {
                val id = dir.name
                // 正在装的目录不列出来：装到一半的 json 已经在盘上了，
                // 但文件还没下完、加载器还没叠好，提前出现只会让人以为装重了。
                if (InstallMark.isMarked(dir)) continue
                val jsonFile = dir.child(id + ".json")
                if (!LocalFiles.isFile(jsonFile)) {
                    warnings += strings.scanSkipNoJson(id)
                    continue
                }
                val element = (LocalFiles.readText(jsonFile) as? Outcome.Ok)?.let {
                    runCatching { json.parseToJsonElement(it.value).jsonObject }.getOrNull()
                }
                if (element == null) {
                    warnings += strings.scanSkipBadJson(id)
                    continue
                }
                parsed += ParsedVersion(dir, id, element)
            }
        }

        // 装加载器必然会把原版目录建出来（Forge 的 installer 要拿它当父版本），
        // 但那条原版不该在列表里和带加载器的那条并排出现 —— 用户会以为装重了。
        // 判定只认「原版 + 没有任何 inheritsFrom + 恰好被别的版本继承」三件事同时成立，
        // 少一样就照常当独立实例（自己就是加载器版本、或者根本没人继承它）。
        val inheritedTargets = parsed.mapNotNull { it.inheritsFrom }.toSet()
        val libraryVersions = mutableListOf<String>()
        val instances = mutableListOf<Instance>()
        for (version in parsed) {
            val pureVanilla = version.inheritsFrom == null && version.loader == LoaderKind.VANILLA
            if (pureVanilla && version.id in inheritedTargets) {
                libraryVersions += version.id
                continue
            }
            instances += buildInstance(root, version.dir, version.id, version.json, version.loader, version.loaderVersion)
        }

        return ScanResult(
            root = root,
            isGameDirectory = true,
            instances = instances.sortedBy { it.name.lowercase() },
            warnings = warnings,
            libraryVersions = libraryVersions.sorted(),
            versionNames = VersionNames.of(versionDirs),
        )
    }

    /** scan 的中间产物：一个解析过 json 的版本目录。 */
    private class ParsedVersion(val dir: FsPath, val id: String, val json: JsonObject) {
        val inheritsFrom: String? =
            (json["inheritsFrom"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        val loader: LoaderKind
        val loaderVersion: String?

        init {
            val detected = detectLoader(id)
            loader = detected.first
            loaderVersion = detected.second
        }
    }

    private fun buildInstance(
        root: FsPath,
        versionDir: FsPath,
        id: String,
        json: JsonObject,
        loader: LoaderKind,
        loaderVersion: String?,
    ): Instance {
        val inheritsFrom = (json["inheritsFrom"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        // PCL 等启动器会写「合并后」的版本 json（没有 inheritsFrom），通常内嵌 <mc>-<loader> 的版本号。
        // 有 inheritsFrom 就直接用它；没有就从 id 前缀里取，取不到才退回整个 id。
        val gameVersion = inheritsFrom ?: gameVersionFromId(id) ?: id
        return Instance(
            id = id,
            name = id,
            gameVersion = gameVersion,
            loader = loader,
            loaderVersion = loaderVersion,
            directory = versionDir.text,
            // 新扫到的实例默认「跟随全局」内存，别再固定 2G。
            memoryFollowsDefault = true,
        )
    }

    /**
     * 从版本 id 判断加载器。
     * 常见形态：
     *  1.20.1-forge-47.2.0
     *  fabric-loader-0.15.11-1.20.1
     *  quilt-loader-0.23.1-1.20.1
     *  neoforge-20.4.237（游戏版本靠 inheritsFrom）
     *  1.20.1-OptiFine_HD_U_I6
     */
    fun detectLoader(versionId: String): Pair<LoaderKind, String?> {
        // 复制出来的实例目录名带 _2 这样的后缀（见 InstanceDuplicator），先去掉再匹配。
        // 不去的话 fabric / quilt 那两条以 $ 结尾的正则会失配（它们只吃数字和点），
        // 加载器版本会退化成 null；forge / neoforge 的字符集虽然吃后缀，但会把 _2 一起吞进版本号。
        val base = InstanceDuplicator.stripCopySuffix(versionId)
        val lower = base.lowercase()
        return when {
            lower.contains("neoforge") -> LoaderKind.NEOFORGE to matchVersion(base, "neoforge[-_]([0-9][0-9A-Za-z.\\-]*)")
            // quilt-loader-0.23.1-1.20.1（Quilt 官方 profile 的 id）与
            // 1.20.1-quilt-0.24.0（本启动器自己起的名字）两种都认，原因同 Fabric。
            lower.contains("quilt") -> LoaderKind.QUILT to (
                matchVersion(base, "quilt[-_]loader[-_]([0-9][0-9.]*)")
                    ?: matchVersion(base, "quilt[-_]([0-9][0-9.]*)$")
                )
            // 1.12.2-legacyfabric-0.16.14 必须排在 fabric 之前：legacyfabric 这个词里就含 fabric，
            // 顺序反了会被下面那支吃掉，Legacy Fabric 的实例全被当成主线 Fabric。
            lower.contains("legacyfabric") -> LoaderKind.LEGACY_FABRIC to (
                matchVersion(base, "legacyfabric[-_]([0-9][0-9.]*)")
                    ?: matchVersion(base, "fabric[-_]loader[-_]([0-9][0-9.]*)")
                )
            // fabric-loader-0.16.14-1.20.1（Fabric 官方 profile 的 id）与
            // 1.20.1-fabric-0.16.14（本启动器自己起的名字）两种都认。
            lower.contains("fabric") -> LoaderKind.FABRIC to (
                matchVersion(base, "fabric[-_]loader[-_]([0-9][0-9.]*)")
                    ?: matchVersion(base, "fabric[-_]([0-9][0-9.]*)$")
                )
            lower.contains("forge") -> LoaderKind.FORGE to matchVersion(base, "forge[-_]([0-9][0-9A-Za-z.\\-]*)")
            // 1.12.2-LiteLoader1.12.2（LiteLoader 安装器写的 id，版本号紧贴前缀、中间没有分隔符）
            // 只认得出、不提供安装与启动：它的入口靠 tweakClass 叠在 Forge 上，是另一套参数拼装。
            lower.contains("liteloader") -> LoaderKind.LITELOADER to matchVersion(base, "liteloader[-_ ]*([0-9][0-9.]*)")
            lower.contains("optifine") -> LoaderKind.OPTIFINE to null
            else -> LoaderKind.VANILLA to null
        }
    }

    /** 1.20.1-Forge_47.4.28 → 1.20.1；fabric-loader-0.15.11-1.20.1 → 1.20.1；取不到返回 null。 */
    fun gameVersionFromId(versionId: String): String? {
        // 同 detectLoader：先把复制后缀去掉，否则 1.20.1_2 这种会被结尾锚定的那条漏掉。
        val base = InstanceDuplicator.stripCopySuffix(versionId)
        GameVersionRegex.find(base)?.let { return it.groupValues[1] }
        // fabric-loader-0.15.11-1.20.1 / quilt-loader-0.23.1-1.20.1：游戏版本在结尾
        return TrailingGameVersionRegex.find(base)?.groupValues?.get(1)
    }

    private fun matchVersion(text: String, pattern: String): String? {
        return Regex(pattern, RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trimEnd('-')?.ifBlank { null }
    }

    /** 版本 id 开头的游戏版本号：1.20.1、1.21、0.30 之类。 */
    private val GameVersionRegex = Regex("""^(\d+\.\d+(?:\.\d+)?)""")
    private val TrailingGameVersionRegex = Regex("""-(\d+\.\d+(?:\.\d+)?)$""")
}
