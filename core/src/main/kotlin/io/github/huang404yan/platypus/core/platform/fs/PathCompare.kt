package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import java.io.File

/**
 * 「这两个路径什么关系」的**同步**版本：解析符号链接与 `..` 之后才比。
 *
 * 为什么要这一份（docs/69 §五）：改这次之前，「在不在我之内」在 core 里有 7 份实现，
 * 语义各不相同 —— 有的先 canonical、有的只 absoluteFile.normalize()、有的连 `..` 都不处理；
 * 大小写一半忽略一半敏感。结果是同一件事在 zip 解压里被拦下、在删目录那里放过去。
 *
 * 为什么是同步而不是走 [io.github.huang404yan.platypus.core.contract.fs.FileSystem.isInside]：
 * 用到它的这几处（[io.github.huang404yan.platypus.core.engine.instance.InstanceDeleter]、
 * [io.github.huang404yan.platypus.core.engine.instance.SpaceAnalyzer]、
 * [io.github.huang404yan.platypus.core.engine.instance.GameRootCopier]）都是**同步函数**，而且本来就在
 * IO 线程上跑（调用方切好了）。把它们全改成 suspend 要牵动上面三层调用点，换不来任何东西。
 * 契约层那条 suspend 版本仍是对外的正门，这一份是它底下的同一套判据。
 *
 * 两条使用规矩（与 [io.github.huang404yan.platypus.core.contract.fs.FsPath] 的分工）：
 * 1. 只要这一步会真的写盘或删盘，用这里（解析后比较）；
 * 2. 只是预检、展示、算相对路径，用 [io.github.huang404yan.platypus.core.contract.fs.FsPath]
 *    那几个纯字符串扩展 —— 网络盘上 canonical 很慢。
 *
 * **越界一律返 false，不抛也不跳过。** 怎么办是调用方的业务。
 */
object PathCompare {

    /** 这个平台比路径要不要忽略大小写。Windows 为 true。 */
    val caseInsensitive: Boolean =
        (System.getProperty("os.name") ?: "").lowercase().contains("windows")

    /**
     * 解析成规范路径。解析不动（盘掉了、没权限）时退回绝对路径 ——
     * 调用方要的是「尽可能准的一条路径」，不是「解析失败就整件事失败」。
     */
    fun resolve(file: File): File = runCatching { file.canonicalFile }.getOrDefault(file.absoluteFile)

    /** [resolve] 的 [FsPath] 版本。业务代码里已经没有 `File` 了，这一层只是转手。 */
    fun resolve(path: FsPath): FsPath = FsPath(resolvedText(File(path.text)))

    /** 同上，但给成 `/` 分隔的字符串，方便直接当 Map/Set 的键（[resolvedText] 的调用方就是这么用的）。 */
    fun resolvedText(file: File): String = resolve(file).path.replace('\\', '/')

    /** 是不是同一个路径。[ignoreCase] 默认跟平台走。 */
    fun sameAs(a: File, b: File, ignoreCase: Boolean = caseInsensitive): Boolean {
        val left = resolvedText(a)
        val right = resolvedText(b)
        return left.equals(right, ignoreCase = ignoreCase)
    }

    /** [isInside] 的 [FsPath] 版本。 */
    fun isInside(child: FsPath, parent: FsPath, ignoreCase: Boolean = caseInsensitive): Boolean =
        isInside(File(child.text), File(parent.text), ignoreCase)

    /** [sameAs] 的 [FsPath] 版本。 */
    fun sameAs(a: FsPath, b: FsPath, ignoreCase: Boolean = caseInsensitive): Boolean =
        sameAs(File(a.text), File(b.text), ignoreCase)

    /** [relativeText] 的 [FsPath] 版本。 */
    fun relativeText(root: FsPath, file: FsPath, ignoreCase: Boolean = caseInsensitive): String? =
        relativeText(File(root.text), File(file.text), ignoreCase)

    /** [child] 在不在 [parent] 之内，**含相等**。 */
    fun isInside(child: File, parent: File, ignoreCase: Boolean = caseInsensitive): Boolean {
        val base = resolvedText(parent).trimEnd('/')
        val self = resolvedText(child)
        if (base.isEmpty()) return false
        return self.equals(base, ignoreCase = ignoreCase) ||
            self.startsWith(base + "/", ignoreCase = ignoreCase)
    }

    /**
     * [file] 相对 [root] 的路径，`/` 分隔；在 [root] 里就是它自己时返空串，不在里面返 null。
     *
     * 与 [isInside] 的区别只在返回值形状：要拼路径用它，只要个是非用它。
     */
    fun relativeText(root: File, file: File, ignoreCase: Boolean = caseInsensitive): String? {
        val base = resolvedText(root).trimEnd('/')
        val self = resolvedText(file)
        if (self.equals(base, ignoreCase = ignoreCase)) return ""
        val prefix = base + "/"
        if (!self.startsWith(prefix, ignoreCase = ignoreCase)) return null
        return self.substring(prefix.length)
    }
}
