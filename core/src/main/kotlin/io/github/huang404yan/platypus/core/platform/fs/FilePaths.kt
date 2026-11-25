package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import java.io.File

// `File` 与 `FsPath` 的互转。
//
// 放在 platform 层是有意的（docs/69 §七）：路径契约只认 `FsPath`，但仓里还有大量
// 老接口收 `File`。双轨期间两边都得能转，转换点集中在这一处，P4 结束时归零。
//
// `toFsPath` 用 `absolutePath` 而不是 `canonicalPath`：绝不为了转个类型去碰盘，
// 符号链接要不要解析是业务各自的事（[PathCompare] 那边管）。

/** `File` → [FsPath]，一律 `/` 分隔的绝对路径。纯字符串，不做 IO。 */
fun File.toFsPath(): FsPath = FsPath(absolutePath.replace('\\', '/'))

/** [FsPath] → `File`。只在要交给 JDK 那套 API 的地方用。 */
fun FsPath.toFile(): File = File(text)
