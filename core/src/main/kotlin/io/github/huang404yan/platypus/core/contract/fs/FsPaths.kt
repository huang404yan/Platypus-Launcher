package io.github.huang404yan.platypus.core.contract.fs

// 契约层的纯路径函数：只有字符串运算，零 IO、零平台知识。
//
// 为什么是顶层扩展而不是 `object FsPaths`：`checkContractBoundaries` 第 2 条正则禁
// `contract/` 下出现 `object`（docs/67 §1.6 铁律 4）。顶层扩展是替代品，调用点写
// `path.child("mods")` 比 `FsPaths.child(path, "mods")` 还短一截。
//
// `ignoreCase` 为什么是参数而不是自动判断：契约层拿不到平台信息 ——
// `System.getProperty("os.name")` 是 `java.lang`，同样不许进契约。
// 真的需要「按本平台的习惯比大小写」时，调用方从 `FileSystem.caseInsensitive` 取。

private const val SEPARATOR = '/'

/** 末尾补一段。`name` 可以是多层（`"a/b"`），不做校验。 */
fun FsPath.child(name: String): FsPath {
    if (name.isEmpty()) return this
    val base = text.trimEnd(SEPARATOR)
    if (base.isEmpty()) return FsPath(SEPARATOR + name)
    return FsPath(base + SEPARATOR + name)
}

/** 同一个父目录下的另一个名字。没有父目录（`/` 或空）时返 null。 */
fun FsPath.sibling(name: String): FsPath? = parent?.child(name)

/** 上一级。`C:/a/b` → `C:/a`，`C:/a` → `C:/`，`/a` → `/`，`/` 与空串返 null。 */
val FsPath.parent: FsPath?
    get() {
        val text = this.text.trimEnd(SEPARATOR)
        if (text.isEmpty()) return null
        val cut = text.lastIndexOf(SEPARATOR)
        if (cut < 0) return null
        val head = text.substring(0, cut)
        if (head.isEmpty()) return FsPath(SEPARATOR.toString())
        if (head.endsWith(':')) return FsPath(head + SEPARATOR)
        return FsPath(head)
    }

/** 最后一段。`C:/a/b.jar` → `b.jar`；`C:/` → 空串。 */
val FsPath.name: String
    get() {
        val text = this.text.trimEnd(SEPARATOR)
        val cut = text.lastIndexOf(SEPARATOR)
        if (cut < 0) return if (isDriveOnly(text)) "" else text
        return text.substring(cut + 1)
    }

/** `C:` 只是盘符，不是名字。`extension` 与 `name` 都要把它当空的。 */
private fun isDriveOnly(text: String): Boolean =
    text.length == 2 && text[1] == ':' && text[0].isLetter()

/** 小写扩展名，不含点。没有扩展名或者是隐藏文件名（`.gitignore`）时返空串。 */
val FsPath.extension: String
    get() {
        val name = this.name
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) return ""
        return name.substring(dot + 1).lowercase()
    }

/**
 * 合并重复的 `/`、去掉末尾 `/`。**不碰 `..`，这是有意的**（docs/69 §二）：
 * 折叠会让人误以为「字符串版 isInside 安全了」，其实符号链接照样能绕过去；
 * 我们自己的代码本来也不生成带 `..` 的路径，真出现就是 bug，该暴露而不是被悄悄吃掉。
 */
fun FsPath.normalized(): FsPath {
    val raw = text.replace('\\', SEPARATOR)
    if (raw.isEmpty()) return this
    val absolute = raw.startsWith(SEPARATOR)
    val parts = raw.split(SEPARATOR).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return FsPath(if (absolute) SEPARATOR.toString() else "")
    val joined = parts.joinToString(SEPARATOR.toString())
    return FsPath(if (absolute) SEPARATOR + joined else joined)
}

/**
 * 相对 [root] 的路径，`/` 分隔。**在 [root] 里就是自己时返空串**，不在里面返 null。
 *
 * 与 [isInside] 的区别只在返回值形状：要拼路径用它，只要个是非用它。
 */
fun FsPath.relativeTo(root: FsPath, ignoreCase: Boolean = false): String? {
    val base = root.normalized().text
    val self = normalized().text
    if (sameAs(root, ignoreCase)) return ""
    val prefix = if (base.endsWith(SEPARATOR)) base else base + SEPARATOR
    val inside = if (ignoreCase) self.startsWith(prefix, ignoreCase = true) else self.startsWith(prefix)
    if (!inside) return null
    return self.substring(prefix.length)
}

/**
 * 纯字符串的「在不在 [parent] 之内」，**含相等**。
 *
 * 只做字符串判断，不碰盘，所以**防不住符号链接**。规则（docs/69 §五）：
 * 只是预检、展示、算相对路径用它；**只要这一步会真的写盘或删盘，用 `FileSystem.isInside`**。
 */
fun FsPath.isInside(parent: FsPath, ignoreCase: Boolean = false): Boolean {
    if (sameAs(parent, ignoreCase)) return true
    val base = parent.normalized().text.trimEnd(SEPARATOR)
    val self = normalized().text
    if (base.isEmpty()) return false
    val prefix = base + SEPARATOR
    return if (ignoreCase) self.startsWith(prefix, ignoreCase = true) else self.startsWith(prefix)
}

/** 是不是同一个路径。纯字符串比较，不解析符号链接。 */
fun FsPath.sameAs(other: FsPath, ignoreCase: Boolean = false): Boolean =
    if (ignoreCase) {
        normalized().text.equals(other.normalized().text, ignoreCase = true)
    } else {
        normalized().text == other.normalized().text
    }

/**
 * zip 条目名 → 安全的相对路径。规则沿用 `saves/Saves.kt:484 safeZipPath` 那份最严的：
 * `\` → `/`、去前导 `/`、空白拒、含 `:` 拒（盘符）、任一段 `..` 拒、`.` 段丢弃。
 *
 * **返回 `String` 而不是 [FsPath]**：它还没拼到根上，不是绝对路径。
 *
 * 越界一律返 null，调用方自己决定怎么办（跳过并计数 / 报错）。
 */
fun relativeOrNull(raw: String): String? {
    val normalized = raw.replace('\\', SEPARATOR).trimStart(SEPARATOR)
    if (normalized.isBlank()) return null
    if (normalized.contains(':')) return null
    val parts = normalized.split(SEPARATOR).filter { it.isNotBlank() && it != "." }
    if (parts.isEmpty()) return null
    if (parts.any { it == ".." }) return null
    return parts.joinToString(SEPARATOR.toString())
}