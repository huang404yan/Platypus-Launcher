package io.github.huang404yan.platypus.core.contract.fs

// 契约层的纯路径函数：只有字符串运算，零 IO、零平台知识。
//
// 为什么是顶层扩展而不是单例：`checkContractBoundaries` 第 2 条禁 `contract/` 下
// 出现单例声明（docs/67 §1.6 铁律 4）。顶层函数是替代品，调用点写
// `path.child("mods")` 比拿单例转发一层还短一截。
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

/**
 * 规范路径的入口。**只有字符串运算，不碰盘**（docs/71 §六 E1）。
 *
 * 规则与 `java.io.File#getAbsolutePath` 一致：抹掉两侧空白与引号，
 * 空串原样返回空串（「没填」和「填错了」是两件事，由调用方分辨），
 * 相对路径接到 [workingDir] 下面，分隔符一律换成 `/`。
 *
 * 为什么要把工作目录当参数传：契约层拿不到 `user.dir`（那是 `java.lang.System`），
 * 而工作目录在一次进程里是会变的（测试里尤其常见）。谁取、什么时候取，交给调用方。
 *
 * [workingDir] 缺省是空串：**那时相对路径一律按盘根补**，即 `/mc` → `C:/mc`（在 Windows 上）。
 *
 * 为什么要摸盘问一次盘符：`java.io.File("/mc").absolutePath` 在 Windows 上给的是 `C:\mc`，
 * 在 Linux 上是 `/mc`。以前这件事由 `File` 替我们做，搬进契约层之后如果原样留下 `/mc`，
 * 同一段路径在两个平台上就是两种意思，而它后面还要参与 [isInside]、[relativeTo] 这些
 * 纯字符串比较 —— 比较不认盘符，`/mc/a` 与 `C:/mc/a` 会被判成不在同一个地方。
 *
 * 取哪个盘由 [rootDrive] 给：平台层把 `user.dir` 的开头一段递进来，契约层自己不知道盘符。
 * [onWindows] 决定这条规则要不要生效（见 [absoluteText]），默认真按系统判断，测试里可以钉死。
 *
 * 为什么不在这里折掉 `..`：与 [normalized] 同理，折了会让人误以为字符串比较变安全了；
 * 真需要折的时候调用 [FsPath.normalized]。
 */
fun parsePath(
    text: String,
    workingDir: FsPath = FsPath(""),
    rootDrive: String = "",
    onWindows: Boolean = System.getProperty("os.name")?.contains("Windows", ignoreCase = true) ?: false,
): FsPath {
    val cleaned = text.trim().trim('"')
    if (cleaned.isEmpty()) return FsPath("")
    return FsPath(absoluteText(cleaned, workingDir.text, rootDrive, onWindows))
}

/** [parsePath] 的伴生：先接到 [workingDir] 下面再走一遍同样的规则。 */
fun FsPath.childPath(
    name: String,
    workingDir: FsPath,
    rootDrive: String = "",
    onWindows: Boolean = System.getProperty("os.name")?.contains("Windows", ignoreCase = true) ?: false,
): FsPath = parsePath(text + SEPARATOR + name, workingDir, rootDrive, onWindows)

/** 分隔符换成 `/`，只做这一件事。 */
private fun normalizeSeparators(text: String): String = text.replace('\\', SEPARATOR)

/**
 * 抄 `java.io.File.getAbsolutePath` 的规则，纯字符串：
 * 已经绝对（以 `/` 或 `\` 开头，或带盘符 `X:`）就只换分隔符；
 * 否则接在 [workingDir] 后面。**不折 `..`**，也不去问系统当前目录。
 *
 * 唯一多出来的一条：Windows 上只写了盘根（`/mc`）要补成 [rootDrive] + `/mc`。
 * 在 Windows 上这是 [java.io.File.isAbsolute] 为假、`File.absolutePath` 会补成「当前盘」的东西；
 * 一旦放着不管，`File("/mc/x").toFsPath()` 已经是 `D:/mc/x`，而 `parsePath("/mc/x")` 还是 `/mc/x`，
 * 同一段路径两种写法在 [isInside]、[relativeTo] 这些纯字符串比较里就会被判成两个地方。
 */
internal fun absoluteText(
    text: String,
    workingDir: String,
    rootDrive: String = "",
    // 默认就在参数上算，不另开一个 = 参数以外的地方：这两个值必须同源，
    // 分开写就会出现「工作目录是 D: 而盘根是 C:」这种本不该存在的组合。
    onWindows: Boolean = System.getProperty("os.name")?.contains("Windows", ignoreCase = true) ?: false,
): String {
    val slashed = normalizeSeparators(text)
    if (slashed.startsWith(SEPARATOR)) {
        // 只有盘根、没写盘符的时候：Windows 上 File 会补成「当前盘」，POSIX 上就是字面意思。
        return if (onWindows) drivePrefix(rootDrive) + slashed else slashed
    }
    if (slashed.length >= 2 && slashed[1] == ':' && slashed[0].isLetter()) return slashed
    val base = normalizeSeparators(workingDir).trimEnd(SEPARATOR)
    if (base.isEmpty()) {
        val drive = if (onWindows) drivePrefix(rootDrive) else ""
        return if (drive.isEmpty()) slashed else drive + SEPARATOR + slashed
    }
    return base + SEPARATOR + slashed
}

/**
 * [rootDrive] 认的是「盘符 + 冒号」，`C:`、`C:` 都行，大小写统一成大写。
 * 别的形状（`C`、`CD:`）一律当空处理 —— 宁可返回 `/mc` 也不拼出一个 `foo/mc`
 * 这种既不是绝对、也不算相对的怪路径。
 */
private fun drivePrefix(rootDrive: String): String {
    val raw = rootDrive.trim().take(2).uppercase()
    return if (raw.length == 2 && raw[1] == ':' && raw[0].isLetter()) raw else ""
}
