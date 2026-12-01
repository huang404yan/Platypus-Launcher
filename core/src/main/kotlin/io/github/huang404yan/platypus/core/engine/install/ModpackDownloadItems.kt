package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.modpack.ModpackFile
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf

/**
 * 把整合包清单里的一条 [ModpackFile] 变成下载器认识的 [DownloadItem]。
 *
 * 收成一处是因为「导入时下这些文件」和「导入后补没下齐的那几个」必须落下**同一个目标路径**。
 * 两处各拼一遍的话，只要有一处把 [ModpackFile.path] 的处理写歪（比如少了 child 拼前缀），
 * 补件就会把文件放到别的地方，用户看到「补齐了」但游戏还是缺。
 */
object ModpackDownloadItems {

    /** 清单 → 下载项，目标固定在 [instanceDir] 下，路径原样用清单里的相对路径。 */
    fun of(instanceDir: FsPath, files: List<ModpackFile>): List<DownloadItem> =
        files.map { file ->
            DownloadItem(
                url = file.url,
                target = instanceDir.child(file.path).text,
                sha1 = file.sha1,
                size = file.size,
                mirrors = file.mirrors,
            )
        }

    /**
     * 串行预建所有目标目录。
     *
     * 串行而不是让下载器里 16 个并发各 mkdirs：多线程同时建同一个目录会撞竞态，
     * 而这里提前一次建好，下载途中就没有 mkdir 这回事了（与 VanillaInstaller 同因）。
     */
    fun prepareDirs(items: List<DownloadItem>) {
        items.mapNotNull { fsPathOf(it.target).parent }.distinct().forEach { LocalFiles.makeDirs(it) }
    }
}
