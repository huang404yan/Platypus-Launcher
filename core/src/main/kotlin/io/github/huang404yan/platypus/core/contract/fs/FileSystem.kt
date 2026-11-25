package io.github.huang404yan.platypus.core.contract.fs

import io.github.huang404yan.platypus.core.contract.Outcome

/**
 * 碰本地文件系统的能力。
 *
 * 为什么要在契约层有这一条：改这次之前，core 里有 250 处 `File(...)` 构造、82 个文件
 * `import java.io.File`，写操作 165 次。同一个动作写了 12 份（先写临时文件再改名），
 * 「在不在我之内」写了 7 份且语义各不相同（docs/69 §零）。收成一条接口之后，
 * engine 里只剩「算路径、决定要不要写」，碰盘的只有 platform 里那一个实现。
 *
 * 四条约定：
 * 1. **不抛异常**。读不了、写不了、盘满、没权限，一律 [Outcome.Failed]，
 *    理由写在 [io.github.huang404yan.platypus.core.contract.FailureReason] 里。
 * 2. **取消要冒出去**。`CancellationException` 原样往上抛，不要包成 [Outcome.Cancelled]。
 * 3. **「不存在」不是失败**。[stat] 会用 [PathKind.MISSING] 回答，[Outcome.Failed] 只表示
 *    「连问都问不了」（没权限、盘掉了）。把「不存在」当失败，调用方每处都要多判一次。
 * 4. **路径一律 [FsPath]**。这个接口自己不接受、也不返回 `java.io.File`。
 *
 * 为什么连写一起收（而不是只读）：只读接口会让 82 个文件的 `import java.io.File` 一个都
 * 删不掉 —— 写操作 165 次还得自己 new `File`，docs/67 §1.6 铁律 2 立刻形同虚设。
 * 为什么是一个接口而不是读/写两个：现在读写的实现是同一个类，拆两个只多一个注入参数。
 */
interface FileSystem {

    /** 这个平台比路径时要不要忽略大小写。Windows 为 true。纯字符串判断的默认值从这取。 */
    val caseInsensitive: Boolean

    /**
     * 一次回答三件：存在吗、是什么、多大。
     *
     * 为什么不用 `exists` + `isFile` + `length` 三个方法：那是三次碰盘，中间被别的进程
     * 删掉就会得到自相矛盾的答案（`exists` 说有、`length` 抛异常）。
     */
    suspend fun stat(path: FsPath): Outcome<PathStat>

    /**
     * 列出**一层**目录项，不递归。
     *
     * 为什么不做递归：遍历策略（要不要跳过大目录、要不要算总大小、遇到符号链接怎么办）
     * 是业务，属 engine。platform 替它做决定，就等于把一个策略写死在全仓。
     * 目录不存在时返 `Outcome.Ok(emptyList())` —— 与「读不了」分开。
     */
    suspend fun list(dir: FsPath): Outcome<List<PathEntry>>

    suspend fun readText(path: FsPath): Outcome<String>

    suspend fun readBytes(path: FsPath): Outcome<ByteArray>

    /** 写文本（UTF-8）。父目录不存在时自己建。**不是原子的**，要原子用 [writeAtomically]。 */
    suspend fun writeText(path: FsPath, text: String): Outcome<Unit>

    /** 同上，写字节。 */
    suspend fun writeBytes(path: FsPath, bytes: ByteArray): Outcome<Unit>

    /**
     * 同目录写临时文件，再整体换上。**失败时原文件不动。**
     *
     * 这一个方法替掉现在 core 里 12 份各写一遍的「先写临时文件再改名」，
     * 顺带修掉它们共同的 bug：`File.renameTo` 在 Windows 上目标已存在时返回 false，
     * 于是那些文件**第一次写是原子的，从第二次起全退化成直接覆盖**（docs/69 §零）。
     *
     * @param keepPrevious 要不要在覆盖前留一份 `<name>.bak`。设置、账号这类要留；
     *   缓存类不要。
     */
    suspend fun writeAtomically(path: FsPath, bytes: ByteArray, keepPrevious: Boolean = false): Outcome<Unit>

    /** 建目录（含中间层）。已经存在算成功。 */
    suspend fun makeDirs(dir: FsPath): Outcome<Unit>

    /** 删一个文件或一个**空**目录。要删整棵树由调用方自己按业务顺序走。 */
    suspend fun delete(path: FsPath): Outcome<Unit>

    /**
     * 搬移 / 改名。`replace = true` 时目标存在也覆盖（Windows 上走 `REPLACE_EXISTING`）。
     *
     * 与 [writeAtomically] 的分工：这里不带「写完再换」的语义，一次搬一个已经存在的路径用。
     */
    suspend fun move(from: FsPath, to: FsPath, replace: Boolean = false): Outcome<Unit>

    /**
     * 复制。返回复制了多少字节。
     *
     * [onProgress] 存在是因为进度要显示 —— 一个几 GB 的整合包复制能跑几十秒。
     * 不做流式接口：全仓真正需要块级读的只有算指纹与下载分片写两处，
     * 前者 [digest] 就够，后者在 platform 内部闭环（docs/69 Q3）。
     */
    suspend fun copy(
        from: FsPath,
        to: FsPath,
        onProgress: (copied: Long, total: Long) -> Unit = { _, _ -> },
    ): Outcome<Long>

    /** 算摘要，默认 SHA-1（Mojang 与 Modrinth 都用它）。返小写十六进制。 */
    suspend fun digest(path: FsPath, algorithm: String = "SHA-1"): Outcome<String>

    /**
     * 真去解析符号链接与 `..`。**安全判断用它，别的别用** —— 网络盘上慢。
     *
     * 路径不存在时返 `Outcome.Ok`，值是把能解析的部分解析完的结果。
     */
    suspend fun resolve(path: FsPath): Outcome<FsPath>

    /**
     * [resolve] 之后比较，防符号链接绕过。删除、覆盖、搬移**前**的安全检查用它。
     *
     * 与 [FsPath.isInside] 的分工（docs/69 §五）：那个是纯字符串，用于目标还不存在的
     * 预检（zip 条目要写到哪）；这一个真碰盘，用于会写会删的那一步。
     *
     * **越界一律返 false，不抛也不跳过。** 怎么办是调用方的业务。
     */
    suspend fun isInside(child: FsPath, parent: FsPath): Outcome<Boolean>
}

/** 一个路径是什么。 */
enum class PathKind {
    FILE,
    DIRECTORY,
    MISSING,

    /** 存在，但既不是文件也不是目录（设备、断掉的链接）。 */
    OTHER,
}

/**
 * [FileSystem.stat] 的答案。
 *
 * [bytes] 对目录是 0（不递归算大小 —— 那是 [FileSystem.list] 之上的业务）。
 */
data class PathStat(
    val path: FsPath,
    val kind: PathKind,
    val bytes: Long = 0L,
    val lastModified: Long = 0L,
) {
    val exists: Boolean get() = kind != PathKind.MISSING
    val isFile: Boolean get() = kind == PathKind.FILE
    val isDirectory: Boolean get() = kind == PathKind.DIRECTORY
}

/**
 * [FileSystem.list] 的一项。`name` 只是最后一段，不含目录。
 *
 * 为什么 [bytes] 与 [lastModified] 跟 [PathStat] 一样由 `list` 一并给出：列目录之后
 * 最常见的两件事就是「按大小排序」和「按时间排序」（存档、崩溃报告、日志都是后者）。
 * 分开就得对每一项再 stat 一次 —— 那正是 [PathStat] 注释里说的「中间被删就自相矛盾」。
 * `listFiles()` 拿到的 `File` 对象本来就在手上，多读一个属性不额外走一趟。
 */
data class PathEntry(
    val name: String,
    val kind: PathKind,
    val bytes: Long = 0L,
    val lastModified: Long = 0L,
)