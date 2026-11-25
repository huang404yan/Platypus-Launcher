package io.github.huang404yan.platypus.core.contract.fs

/**
 * 一个路径。
 *
 * 为什么不是 `java.io.File`：契约层一条铁律是不许出现任何 `java.*`（见 docs/67 §1.6）。
 * 更要紧的是 [File] 把四件事混在一个类型里 —— 既能是目录也能是文件、既能存在也能不存在、
 * 既能相对也能绝对。一个函数要的其实只有其中一种，包成类型之后由签名说了算。
 *
 * 与 [io.github.huang404yan.platypus.core.contract.GameDir] 的关系：那个表达的是
 * 「游戏根目录」这个领域概念，只有装模组链路在用；这里是「任意一个路径」，管其余全部。
 * 两者互转是一行 `FsPath(dir.path)`。
 *
 * [text] 的三条约定（docs/69 §二）：
 * 1. **一律 `/` 分隔**。契约层读不到 [File.separator]（那是 `java.io`），也拿不到 `os.name`；
 *    统一成 `/` 之后，拼路径就是字符串拼接，契约层不需要知道跑在哪个平台。
 *    Windows 上 `File("C:/a/b")` 本来就是合法的。
 * 2. **绝对路径**。相对路径由 [relativeOrNull] 那种返回 `String` 的函数表达，不混进来。
 * 3. **不校验、不做 IO**。这个类型只负责「说得清是什么」，是不是真的存在、建不建得出来，
 *    是 platform 层（`FileSystem`）的事。
 *
 * 为什么没有 `DirPath` / `FilePath` 两个类型：现有 60 多个 data class 字段是 `val x: File`，
 * 其中大量「可能是文件也可能是目录」（zip 包、下载目标、临时产物），而**这部分语义现在
 * 代码本身就没想清楚**。硬分只是把不确定性推进类型里，将来还得再拆一次。详见 docs/69 Q1。
 */
@JvmInline
value class FsPath(val text: String)