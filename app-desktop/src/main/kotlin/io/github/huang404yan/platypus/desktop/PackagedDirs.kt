package io.github.huang404yan.platypus.desktop

import java.io.File
import java.nio.file.Files

/**
 * 给包内的 app / runtime 目录补上 Windows 隐藏属性：解压或装好后的第一次启动就看不见它们，
 * 少一次手滑删改的机会。只改属性、不改路径（jpackage 的 $APPDIR 解析不看属性），启动不受影响。
 * 隐藏属性不进 zip，每次解压都会丢，所以每次启动都补一遍；非 Windows 或没权限时静默跳过。
 */
internal fun hidePackagedDirs(
    root: File?,
    isWindows: Boolean = System.getProperty("os.name")?.contains("Windows", ignoreCase = true) == true,
): Boolean {
    if (!isWindows || root == null) return false
    var changed = false
    for (name in listOf("app", "runtime")) {
        val dir = File(root, name)
        if (!dir.isDirectory) continue
        runCatching {
            Files.setAttribute(dir.toPath(), "dos:hidden", true)
            changed = true
        }
    }
    return changed
}
