package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.math.BigInteger

/** 一个模组声明的前置依赖及其可接受的版本范围。 */
data class ModDependencyConstraint(
    val dependencyId: String,
    val range: String,
)

/** 从模组元数据里读出来的身份与前置依赖。 */
data class InstalledModMetadata(
    val file: String,
    val modId: String,
    val title: String,
    val version: String?,
    val depends: List<ModDependencyConstraint>,
)

enum class ModCompatibilityIssueKind { MISSING_DEPENDENCY, VERSION_MISMATCH }

data class ModCompatibilityIssue(
    val kind: ModCompatibilityIssueKind,
    val requiredByModId: String,
    val requiredByTitle: String,
    val requiredByFile: String,
    val dependencyId: String,
    val requiredRange: String,
    val installedVersion: String? = null,
    val installedFile: String? = null,
)

data class ModCompatibilityReport(
    val checked: Int = 0,
    val issues: List<ModCompatibilityIssue> = emptyList(),
) {
    val compatible: Boolean get() = issues.isEmpty()
}

/** 读本地模组的依赖版本约束，比对已装版本。只读，不下载。 */
object ModCompatibility {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val PLATFORM_IDS = setOf(
        "minecraft", "java", "fabricloader", "fabric-loader", "forge", "neoforge",
        "quilt_loader", "quiltloader", "quilt_base",
    )

    private val NON_REQUIRED_TYPES = setOf("optional", "incompatible", "discouraged", "embedded")

    fun check(modsDir: FsPath): ModCompatibilityReport {
        val mods = scan(modsDir)
        val byId = mods.groupBy { it.modId.lowercase() }
        val issues = mutableListOf<ModCompatibilityIssue>()
        for (owner in mods) {
            for (dep in owner.depends) {
                val present = byId[dep.dependencyId.lowercase()].orEmpty()
                if (present.isEmpty()) {
                    issues += ModCompatibilityIssue(
                        kind = ModCompatibilityIssueKind.MISSING_DEPENDENCY,
                        requiredByModId = owner.modId,
                        requiredByTitle = owner.title,
                        requiredByFile = owner.file,
                        dependencyId = dep.dependencyId,
                        requiredRange = dep.range,
                    )
                    continue
                }
                val results = present.map { installed ->
                    val version = installed.version?.trim().orEmpty()
                    if (version.isEmpty() || version.contains("\${") || dep.range.isBlank()) null
                    else versionSatisfies(version, dep.range)
                }
                if (results.any { it == null || it == true }) continue
                val installed = present.first()
                issues += ModCompatibilityIssue(
                    kind = ModCompatibilityIssueKind.VERSION_MISMATCH,
                    requiredByModId = owner.modId,
                    requiredByTitle = owner.title,
                    requiredByFile = owner.file,
                    dependencyId = dep.dependencyId,
                    requiredRange = dep.range,
                    installedVersion = installed.version,
                    installedFile = installed.file,
                )
            }
        }
        return ModCompatibilityReport(mods.size, issues)
    }

    /** 把目标模组换成 newVersion 后，看其它已装模组对它的反向约束还接不接受。 */
    fun predictUpdate(
        modsDir: FsPath,
        targetFileName: String,
        newVersion: String,
        newFileName: String = targetFileName,
    ): ModCompatibilityReport {
        val mods = scan(modsDir)
        val target = mods.firstOrNull { it.file == targetFileName } ?: return ModCompatibilityReport(mods.size)
        if (newVersion.isBlank() || newVersion.contains("\${")) return ModCompatibilityReport(mods.size)
        val issues = mutableListOf<ModCompatibilityIssue>()
        for (owner in mods) {
            if (owner.file == targetFileName) continue
            for (dep in owner.depends) {
                if (!dep.dependencyId.equals(target.modId, ignoreCase = true)) continue
                val ok = versionSatisfies(newVersion.trim(), dep.range) ?: continue
                if (ok) continue
                issues += ModCompatibilityIssue(
                    kind = ModCompatibilityIssueKind.VERSION_MISMATCH,
                    requiredByModId = owner.modId,
                    requiredByTitle = owner.title,
                    requiredByFile = owner.file,
                    dependencyId = target.modId,
                    requiredRange = dep.range,
                    installedVersion = newVersion.trim(),
                    installedFile = newFileName,
                )
            }
        }
        return ModCompatibilityReport(mods.size, issues)
    }

    /** 列出 mods 目录下启用的 jar 及其元数据。读不了的包跳过，不因为一个坏包让整轮检查失败。 */
    fun scan(modsDir: FsPath): List<InstalledModMetadata> =
        LocalFiles.childrenOrEmpty(modsDir)
            .filter { LocalFiles.isFile(it) && it.name.endsWith(".jar", ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
            .mapNotNull { readMetadata(it) }

    /**
     * 列出 mods 目录下被停用的 jar 及其元数据。
     *
     * [scan] 只认启用的 .jar，停用的（x.jar.disabled 等尾巴，见 [ModFileOps.isDisabledName]）
     * 读不到 —— 但「缺前置」其实常常只是前置被停用了，界面要能认出这种情况给「一键启用」。
     * 与 [scan] 同样只读：读不了的包跳过。
     */
    fun scanDisabled(modsDir: FsPath): List<InstalledModMetadata> =
        LocalFiles.childrenOrEmpty(modsDir)
            .filter { LocalFiles.isFile(it) && ModFileOps.isDisabledName(it.name) }
            .sortedBy { it.name.lowercase() }
            .mapNotNull { readDisabledMetadata(it) }

    fun readMetadata(file: FsPath): InstalledModMetadata? {
        if (!LocalFiles.isFile(file) || !file.name.endsWith(".jar", ignoreCase = true)) return null
        return readZipMetadata(file)
    }

    /** 停用文件的元数据。文件名不带 .jar 尾巴，[readMetadata] 认不出，走这里。 */
    internal fun readDisabledMetadata(file: FsPath): InstalledModMetadata? {
        if (!LocalFiles.isFile(file) || !ModFileOps.isDisabledName(file.name)) return null
        return readZipMetadata(file)
    }

    private fun readZipMetadata(file: FsPath): InstalledModMetadata? {
        val zip = LocalFiles.openZipReader(file) ?: return null
        return runCatching {
            zip.use { reader ->
                reader.readText("fabric.mod.json")?.let { text ->
                    runCatching { parseFabric(file.name, text) }.getOrNull()?.let { return@use it }
                }
                val manifest = reader.readText("META-INF/MANIFEST.MF")
                val forgeText = reader.readText("META-INF/neoforge.mods.toml")
                    ?: reader.readText("META-INF/mods.toml")
                if (forgeText != null) {
                    runCatching { parseForge(file.name, forgeText, manifest) }.getOrNull()
                } else null
            }
        }.getOrNull()
    }

    internal fun parseFabric(fileName: String, text: String): InstalledModMetadata? {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val id = root["id"]?.let { (it as? JsonPrimitive)?.contentOrNull }?.trim().orEmpty()
        if (id.isEmpty()) return null
        val name = root["name"]?.let { (it as? JsonPrimitive)?.contentOrNull }?.trim().orEmpty().ifEmpty { id }
        val version = root["version"]?.let { (it as? JsonPrimitive)?.contentOrNull }?.trim()?.takeIf { it.isNotEmpty() }
        val depends = mutableListOf<ModDependencyConstraint>()
        val deps = root["depends"] as? JsonObject
        if (deps != null) {
            for ((depId, element) in deps) {
                if (depId.isBlank() || depId in PLATFORM_IDS || depId.equals(id, ignoreCase = true)) continue
                val range = when (element) {
                    is JsonPrimitive -> element.contentOrNull.orEmpty()
                    is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.joinToString(" || ")
                    else -> ""
                }.trim()
                if (range.isNotEmpty()) depends += ModDependencyConstraint(depId, range)
            }
        }
        return InstalledModMetadata(fileName, id, name, version, depends)
    }

    internal fun parseForge(fileName: String, text: String, manifest: String? = null): InstalledModMetadata? {
        val modsBlock = Regex("(?ms)^\\s*\\[\\[\\s*mods\\s*\\]\\]\\s*\\n(.*?)(?=\\n\\s*\\[\\[|\\z)")
            .find(text)?.groupValues?.get(1) ?: text
        val id = tomlString(modsBlock, "modId")?.trim().orEmpty()
        if (id.isEmpty()) return null
        val name = tomlString(modsBlock, "displayName")?.trim().orEmpty().ifEmpty { id }
        val rawVersion = tomlString(modsBlock, "version")?.trim().orEmpty()
        val version = when {
            rawVersion.isEmpty() || rawVersion.contains("\${") -> manifestVersion(manifest)
            else -> rawVersion
        }
        val depends = mutableListOf<ModDependencyConstraint>()
        val sections = Regex("(?m)^\\s*\\[\\[\\s*dependencies\\.[^.\\]\\s]+\\s*\\]\\]\\s*$").findAll(text).toList()
        for ((index, match) in sections.withIndex()) {
            val start = match.range.last + 1
            val end = if (index + 1 < sections.size) sections[index + 1].range.first else text.length
            val block = text.substring(start, end)
            val depId = tomlString(block, "modId")?.trim().orEmpty()
            if (depId.isEmpty() || depId in PLATFORM_IDS || depId.equals(id, ignoreCase = true)) continue
            val mandatory = tomlString(block, "mandatory")?.trim()?.lowercase()
            val type = tomlString(block, "type")?.trim()?.lowercase()
            if (mandatory == "false" || type in NON_REQUIRED_TYPES) continue
            val side = tomlString(block, "side")?.trim()?.uppercase()
            if (side == "SERVER") continue
            var range = tomlString(block, "versionRange")?.trim().orEmpty()
            if (range.isEmpty()) range = "*"
            if (range.contains("\${")) continue
            depends += ModDependencyConstraint(depId, range)
        }
        return InstalledModMetadata(fileName, id, name, version, depends)
    }

    private fun manifestVersion(manifest: String?): String? {
        if (manifest == null) return null
        return Regex("(?mi)^Implementation-Version:\\s*(.+?)\\s*$").find(manifest)
            ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun tomlString(block: String, key: String): String? {
        val match = Regex("(?m)^\\s*" + Regex.escape(key) + "\\s*=\\s*(.*)$").find(block) ?: return null
        val raw = stripComment(match.groupValues[1]).trim()
        return raw.removeSurrounding("\"").removeSurrounding("'")
    }

    private fun stripComment(value: String): String {
        var quote: Char? = null
        for (i in value.indices) {
            val c = value[i]
            if ((c == '"' || c == '\'') && (quote == null || quote == c)) {
                quote = if (quote == null) c else null
            } else if (c == '#' && quote == null) {
                return value.substring(0, i)
            }
        }
        return value
    }

    /** 版本是否落在 range 里；null 表示版本或范围有无法判断的写法，调用方应跳过而不是报不兼容。 */
    fun versionSatisfies(version: String, range: String): Boolean? {
        val ver = version.trim()
        val expr = range.trim()
        if (ver.isEmpty() || ver.contains("\${")) return null
        if (expr.isEmpty()) return null
        if (expr == "*" || expr.equals("x", ignoreCase = true)) return true
        val orParts = expr.split("||").map { it.trim() }.filter { it.isNotEmpty() }
        if (orParts.size > 1) {
            var unknown = false
            for (part in orParts) {
                when (satisfiesConjunction(ver, part)) {
                    true -> return true
                    null -> unknown = true
                    false -> {}
                }
            }
            return if (unknown) null else false
        }
        return satisfiesConjunction(ver, expr)
    }

    private fun satisfiesConjunction(version: String, expr: String): Boolean? {
        val text = expr.trim()
        if (text.contains("\${")) return null
        if (text == "*" || text.equals("x", ignoreCase = true)) return true
        if (text.startsWith("[") || text.startsWith("(")) return satisfiesMaven(version, text)
        var unknown = false
        for (token in text.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            val result = if (token.startsWith("[") || token.startsWith("(")) satisfiesMaven(version, token)
            else satisfiesFabricToken(version, token)
            when (result) {
                false -> return false
                null -> unknown = true
                true -> {}
            }
        }
        return if (unknown) null else true
    }

    private fun satisfiesMaven(version: String, text: String): Boolean? {
        val t = text.trim()
        if (t.length < 2) return null
        val first = t.first()
        val last = t.last()
        if (first != '[' && first != '(') return null
        if (last != ']' && last != ')') return null
        val parts = t.substring(1, t.length - 1).split(",").map { it.trim() }
        if (parts.size == 1) {
            if (first != '[' || last != ']') return null
            val v = parts[0]
            if (v.isEmpty()) return null
            return compare(version, v)?.let { it == 0 }
        }
        if (parts.size != 2) return null
        val lower = parts[0]
        val upper = parts[1]
        if (lower.isEmpty() && upper.isEmpty()) return null
        if (lower.isNotEmpty()) {
            val c = compare(version, lower) ?: return null
            if (first == '[') { if (c < 0) return false } else if (c <= 0) return false
        }
        if (upper.isNotEmpty()) {
            val c = compare(version, upper) ?: return null
            if (last == ']') { if (c > 0) return false } else if (c >= 0) return false
        }
        return true
    }

    private fun satisfiesFabricToken(version: String, token: String): Boolean? {
        val match = Regex("^(>=|<=|==|!=|=|>|<|~|\\^)?\\s*(.*)$").find(token) ?: return null
        val op = match.groupValues[1]
        val target = match.groupValues[2].trim()
        if (target.isEmpty()) return null
        if (target == "*" || target.equals("x", ignoreCase = true) || target.equals("X")) return true
        if (target.contains("*") || target.contains(".x", ignoreCase = true) || target.contains(".X")) {
            val parts = target.split(".")
            val prefix = mutableListOf<Int>()
            var wildcard = false
            for (p in parts) {
                if (p == "*" || p.equals("x", ignoreCase = true)) { wildcard = true; break }
                val n = p.toIntOrNull() ?: return null
                prefix += n
            }
            if (!wildcard || prefix.isEmpty()) return null
            val lower = prefix.joinToString(".")
            val upper = bump(prefix, prefix.size - 1)
            val lowerOk = compare(version, lower)?.let { it >= 0 } ?: return null
            val upperOk = compare(version, upper)?.let { it < 0 } ?: return null
            return lowerOk && upperOk
        }
        if (target.split('.').any { it.equals("x", ignoreCase = true) }) return null
        return when (op) {
            ">=" -> compare(version, target)?.let { it >= 0 }
            ">" -> compare(version, target)?.let { it > 0 }
            "<=" -> compare(version, target)?.let { it <= 0 }
            "<" -> compare(version, target)?.let { it < 0 }
            "!=" -> compare(version, target)?.let { it != 0 }
            "=" , "==", "" -> compare(version, target)?.let { it == 0 }
            "~" -> {
                val parts = numericParts(target) ?: return null
                val bumpIndex = if (parts.size >= 2) 1 else 0
                val lowerOk = compare(version, target)?.let { it >= 0 } ?: return null
                val upperOk = compare(version, bump(parts, bumpIndex))?.let { it < 0 } ?: return null
                lowerOk && upperOk
            }
            "^" -> {
                val parts = numericParts(target) ?: return null
                val firstNonZero = parts.indexOfFirst { it != 0 }
                val bumpIndex = if (firstNonZero >= 0) firstNonZero else parts.size - 1
                val lowerOk = compare(version, target)?.let { it >= 0 } ?: return null
                val upperOk = compare(version, bump(parts, bumpIndex))?.let { it < 0 } ?: return null
                lowerOk && upperOk
            }
            else -> null
        }
    }

    private fun numericParts(target: String): List<Int>? {
        val core = target.substringBefore('-').substringBefore('+').substringBefore(' ').trim()
        if (core.isEmpty()) return null
        val parts = core.split(".").map { it.toIntOrNull() ?: return null }
        return parts.ifEmpty { null }
    }

    private fun bump(parts: List<Int>, index: Int): String {
        val copy = parts.toMutableList()
        copy[index] = copy[index] + 1
        return copy.take(index + 1).joinToString(".")
    }

    private sealed interface Token {
        data class Num(val value: BigInteger) : Token
        data class Word(val value: String) : Token
    }

    private val WORD_RANK = mapOf(
        "snapshot" to 0, "alpha" to 1, "a" to 1, "beta" to 2, "b" to 2,
        "milestone" to 3, "m" to 3, "rc" to 4, "cr" to 4, "pre" to 4,
        "release" to 5, "final" to 5, "ga" to 5,
    )

    private fun tokenize(version: String): List<Token>? {
        var s = version.trim().lowercase().substringBefore('+')
        if (s.startsWith("v") && s.length > 1 && s[1].isDigit()) s = s.substring(1)
        if (s.isEmpty()) return null
        val tokens = mutableListOf<Token>()
        for (part in s.split(Regex("[._\\-+\\s]+"))) {
            if (part.isEmpty()) continue
            for (m in Regex("[0-9]+|[^0-9]+").findAll(part)) {
                val text = m.value
                if (text[0].isDigit()) tokens += Token.Num(BigInteger(text)) else tokens += Token.Word(text)
            }
        }
        return tokens.ifEmpty { null }
    }

    private fun compare(left: String, right: String): Int? {
        val a = tokenize(left) ?: return null
        val b = tokenize(right) ?: return null
        var i = 0
        var j = 0
        while (i < a.size && j < b.size) {
            val x = a[i]
            val y = b[j]
            val c = when {
                x is Token.Num && y is Token.Num -> x.value.compareTo(y.value)
                x is Token.Word && y is Token.Word -> compareWords(x.value, y.value)
                x is Token.Num -> 1
                else -> -1
            }
            if (c != 0) return c
            i++
            j++
        }
        if (i < a.size) return trailing(a.subList(i, a.size))
        if (j < b.size) return -trailing(b.subList(j, b.size))
        return 0
    }

    private fun compareWords(x: String, y: String): Int {
        val rx = WORD_RANK[x]
        val ry = WORD_RANK[y]
        if (rx != null && ry != null) return rx.compareTo(ry)
        return x.compareTo(y)
    }

    private fun trailing(tokens: List<Token>): Int {
        for (t in tokens) {
            when (t) {
                is Token.Word -> return -1
                is Token.Num -> if (t.value != BigInteger.ZERO) return 1
            }
        }
        return 0
    }
}
