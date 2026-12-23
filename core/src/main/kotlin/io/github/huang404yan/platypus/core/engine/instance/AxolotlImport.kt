package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 美西螈启动器以 meta/ 与 profiles/ 分开保存游戏文件和玩家实例；这里只发现并新增兼容版本，不改原实例。 */
object AxolotlImport {
    data class Found(val root: FsPath)

    data class ProfileResult(
        val profile: String,
        val gameVersion: String,
        val imported: Boolean,
        val skippedExisting: Boolean,
        val files: Int,
        val bytes: Long,
        val warnings: List<String>,
    )

    data class ConvertResult(
        val root: FsPath,
        val profiles: List<ProfileResult>,
        val linksCreated: Int,
        val linksAlreadyPresent: Int,
        val warnings: List<String>,
    ) {
        val importedCount: Int get() = profiles.count { it.imported }
        val skippedCount: Int get() = profiles.count { it.skippedExisting }
        val allWarnings: List<String>
            get() = profiles.flatMap { profile -> profile.warnings.map { profile.profile + ": " + it } } + warnings
    }

    fun isAxolotlRoot(dir: FsPath): Boolean =
        LocalFiles.isDirectory(dir.child("meta").child("versions")) &&
            LocalFiles.isDirectory(dir.child("profiles"))

    fun roots(
        env: Map<String, String> = System.getenv(),
        home: String = System.getProperty("user.home").orEmpty(),
        onWindows: Boolean = isWindows(),
    ): List<FsPath> {
        val out = LinkedHashMap<String, FsPath>()
        fun add(path: FsPath) { out.putIfAbsent(path.normalized().text, path) }
        val h = home.trim()
        if (onWindows) {
            val roaming = env["APPDATA"].orEmpty().trim()
            if (roaming.isNotEmpty()) {
                val base = parsePath(roaming, onWindows = true)
                add(base.child("Axolotl"))
                add(base.child("AxolotlLauncher"))
                add(base.child(".axolotl"))
            }
            if (h.isNotEmpty()) {
                val base = parsePath(h, onWindows = true)
                add(base.child("Axolotl"))
                add(base.child("Desktop").child("Axolotl"))
                add(base)
            }
            LocalFiles.fileSystemRoots().forEach { add(it) }
        } else if (h.isNotEmpty()) {
            val base = parsePath(h, onWindows = false)
            add(base.child(".local").child("share").child("Axolotl"))
            add(base.child(".config").child("axolotl"))
            add(base.child("Axolotl"))
            add(base)
        }
        return out.values.toList()
    }

    private val skippedDirs = setOf(
        "windows", "program files", "program files (x86)", "programdata", "\$recycle.bin",
        "system volume information", "recovery", "perflogs", "config.msi", "msocache",
        "node_modules", ".git", ".gradle", ".dsh", ".cache", "appdata",
    )

    fun discover(
        searchRoots: List<FsPath>? = null,
        env: Map<String, String> = System.getenv(),
        home: String = System.getProperty("user.home").orEmpty(),
        onWindows: Boolean = isWindows(),
        maxDepth: Int = 3,
    ): List<Found> {
        val seeds = searchRoots ?: roots(env, home, onWindows)
        val found = LinkedHashMap<String, Found>()
        val seen = HashMap<String, Int>()
        data class Pending(val path: FsPath, val depth: Int)
        for (seed in seeds) {
            val queue = ArrayDeque<Pending>()
            queue.add(Pending(seed, 0))
            while (queue.isNotEmpty()) {
                val item = queue.removeFirst()
                val key = item.path.normalized().text
                val previousDepth = seen[key]
                if (previousDepth != null && previousDepth <= item.depth) continue
                seen[key] = item.depth
                if (!LocalFiles.isDirectory(item.path)) continue
                if (isAxolotlRoot(item.path)) {
                    found.putIfAbsent(item.path.normalized().text, Found(item.path))
                    continue
                }
                if (item.depth >= maxDepth) continue
                val children = LocalFiles.childrenOrEmpty(item.path)
                for (child in children.sortedBy { it.name.lowercase() }) {
                    if (!LocalFiles.isDirectory(child)) continue
                    val lower = child.name.lowercase()
                    if (lower in skippedDirs || lower.startsWith(".")) continue
                    if (LocalFiles.isLink(child)) continue
                    queue.add(Pending(child, item.depth + 1))
                }
            }
        }
        return found.values.toList()
    }

    /** 检查所选目录、它下面的一级子目录，以及隐藏的 .axolotl 子目录；不继续向下遍历。 */
    fun discoverAt(directory: FsPath): List<Found> =
        discover(searchRoots = listOf(directory, directory.child(".axolotl")), maxDepth = 1)

    private val prettyJson = Json { prettyPrint = true; ignoreUnknownKeys = true; isLenient = true }

    fun convert(root: FsPath): Outcome<ConvertResult> {
        if (!isAxolotlRoot(root)) {
            return Outcome.Failed(FailureReason("转换美西螈实例", "目录缺少 meta/versions 或 profiles：" + root.text))
        }
        val warnings = mutableListOf<String>()
        val profilesSource = root.child("profiles")
        val metaVersions = root.child("meta").child("versions")
        val outputRoot = root.child("versions")
        val profileDirs = LocalFiles.childrenOrEmpty(profilesSource)
            .filter { LocalFiles.isDirectory(it) && !it.name.startsWith(".") }
            .sortedBy { it.name.lowercase() }
        if (profileDirs.isEmpty()) warnings += "no profiles found"
        val results = profileDirs.map { profileDir ->
            convertProfile(root, profileDir, metaVersions, outputRoot)
        }
        val links = ensureAssetLinks(root, warnings)
        return Outcome.Ok(ConvertResult(root, results, links.first, links.second, warnings))
    }

    private fun convertProfile(root: FsPath, profileDir: FsPath, metaVersions: FsPath, outputRoot: FsPath): ProfileResult {
        val name = profileDir.name
        val existing = outputRoot.child(name)
        if (LocalFiles.exists(existing) || LocalFiles.isLink(existing)) {
            return ProfileResult(name, "", false, true, 0, 0L, emptyList())
        }
        val warnings = mutableListOf<String>()
        val config = profileDir.child("axolotl_config.json")
        var gameVersion = ""
        val configText = LocalFiles.readText(config)
        if (configText is Outcome.Ok) {
            gameVersion = runCatching {
                val contentSet = prettyJson.parseToJsonElement(configText.value).jsonObject["content_set"]?.jsonObject
                contentSet?.get("game_version")?.jsonPrimitive?.contentOrNull.orEmpty().trim()
            }.getOrElse {
                warnings += "unreadable axolotl_config.json"
                ""
            }
        } else {
            warnings += "missing axolotl_config.json"
        }
        if (gameVersion.isBlank()) gameVersion = name.substringBefore('-').trim()
        if (!safeSegment(gameVersion)) {
            warnings += "invalid game version"
            return ProfileResult(name, gameVersion, false, false, 0, 0L, warnings)
        }
        val sourceVersion = metaVersions.child(gameVersion)
        val sourceJson = sourceVersion.child(gameVersion + ".json")
        val sourceJar = sourceVersion.child(gameVersion + ".jar")
        val rawJson = LocalFiles.readText(sourceJson)
        if (rawJson !is Outcome.Ok) {
            warnings += "missing meta/versions/$gameVersion/$gameVersion.json"
            return ProfileResult(name, gameVersion, false, false, 0, 0L, warnings)
        }
        if (!LocalFiles.isFile(sourceJar)) {
            warnings += "missing meta/versions/$gameVersion/$gameVersion.jar"
            return ProfileResult(name, gameVersion, false, false, 0, 0L, warnings)
        }
        val versionJson = runCatching {
            val original = prettyJson.parseToJsonElement(rawJson.value).jsonObject
            val rewritten = JsonObject(original.toMutableMap().apply { put("id", JsonPrimitive(name)) })
            prettyJson.encodeToString(JsonElement.serializer(), rewritten)
        }.getOrElse {
            warnings += "unreadable meta/versions/$gameVersion/$gameVersion.json"
            return ProfileResult(name, gameVersion, false, false, 0, 0L, warnings)
        }
        val outDir = outputRoot.child(name)
        if (LocalFiles.makeDirs(outputRoot) !is Outcome.Ok || LocalFiles.makeDirs(outDir) !is Outcome.Ok) {
            warnings += "cannot create versions/$name"
            return ProfileResult(name, gameVersion, false, false, 0, 0L, warnings)
        }
        var files = 0
        var bytes = 0L
        fun copyFile(from: FsPath, to: FsPath) {
            when (val copied = LocalFiles.copy(from, to)) {
                is Outcome.Ok -> { files++; bytes += copied.value }
                is Outcome.Failed -> warnings += "copy failed: ${from.text} (${copied.reason.message})"
                Outcome.Cancelled -> warnings += "copy cancelled: ${from.text}"
            }
        }
        fun writeManifest() {
            when (val written = LocalFiles.writeText(outDir.child(name + ".json"), versionJson)) {
                is Outcome.Ok -> files++
                is Outcome.Failed -> warnings += "write failed: versions/$name/$name.json (${written.reason.message})"
                Outcome.Cancelled -> warnings += "write cancelled: versions/$name/$name.json"
            }
        }
        writeManifest()
        copyFile(sourceJar, outDir.child(name + ".jar"))
        val dirs = listOf("saves", "mods", "config", "defaultconfigs", "resourcepacks", "shaderpacks", "datapacks", "schematics")
        for (dirName in dirs) {
            val sourceDir = profileDir.child(dirName)
            if (!LocalFiles.isDirectory(sourceDir)) continue
            when (val copied = LocalFiles.copyTree(sourceDir, outDir.child(dirName))) {
                is Outcome.Ok -> {
                    files += copied.value.files
                    bytes += copied.value.bytes
                    if (copied.value.failed > 0) warnings += "copy failed: $dirName (${copied.value.failed} files)"
                }
                is Outcome.Failed -> warnings += "copy failed: $dirName (${copied.reason.message})"
                Outcome.Cancelled -> warnings += "copy cancelled: $dirName"
            }
        }
        for (fileName in listOf("options.txt", "servers.dat")) {
            val sourceFile = profileDir.child(fileName)
            if (LocalFiles.isFile(sourceFile)) copyFile(sourceFile, outDir.child(fileName))
        }
        return ProfileResult(name, gameVersion, true, false, files, bytes, warnings)
    }

    private fun ensureAssetLinks(root: FsPath, warnings: MutableList<String>): Pair<Int, Int> {
        var created = 0
        var existing = 0
        val pairs = listOf(
            "libraries" to root.child("meta").child("libraries"),
            "assets" to root.child("meta").child("assets"),
        )
        for ((name, target) in pairs) {
            val link = root.child(name)
            if (LocalFiles.isLink(link) || LocalFiles.exists(link)) { existing++; continue }
            if (!LocalFiles.isDirectory(target)) { warnings += "missing link target: meta/$name"; continue }
            val ok = LocalFiles.createDirectoryLink(link, target)
            if (ok && LocalFiles.isDirectory(link)) created++ else warnings += "link failed: $name -> meta/$name"
        }
        return created to existing
    }

    private fun safeSegment(text: String): Boolean =
        text.isNotBlank() && text != "." && text != ".." && '/' !in text && '\\' !in text

    private fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("win")
}
