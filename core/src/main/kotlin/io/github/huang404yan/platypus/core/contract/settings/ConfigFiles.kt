package io.github.huang404yan.platypus.core.contract.settings

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent

/**
 * 启动器自己那几个配置文件在哪儿。
 *
 * 为什么要有它：这四个文件名的拼法以前在 core 里各写了四份（设置、实例、服务端、账号四个
 * 仓库各一个 `defaultFile` / `defaultIndexFile`），端上还额外用 `LocalFiles.parsePath` 手拼
 * 一遍。四份拼法只要有一份跟着改了（比如把 `platypus` 换成别的目录名），就会出现
 * 「设置存进 A、界面去 B 找」这种各说各话的故障，而且单看任何一个仓库都发现不了。
 *
 * 它只算字符串：不碰盘、不建目录、不判断存在。所以它能待在契约层。
 *
 * **四个文件必须在同一个目录下**（`<根>/platypus`）：它们之间是「同一份启动器数据」的关系，
 * 分开列会让「租一个根」这件事变成四个参数，调用方迟早传错一个。
 */
data class ConfigFiles(
    /** 设置：`<根>/platypus/settings.json`。 */
    val settings: FsPath,
    /** 实例清单：`<根>/platypus/instances.json`。 */
    val instances: FsPath,
    /** 服务端清单：`<根>/platypus/servers.json`。 */
    val servers: FsPath,
    /** 正版账号清单：`<根>/platypus/accounts.json`。 */
    val accounts: FsPath,
) {
    /** 这四个文件所在的目录。界面要显示「数据在哪儿」时用它，省得再拼一遍。 */
    val directory: FsPath get() = settings.parent ?: settings

    companion object {
        /** 启动器数据目录名。改名要连着老版本的迁移一起做，不只是改这一个常量。 */
        const val DIR_NAME = "platypus"

        /** 给定「启动器数据根」，一次算齐四个文件。 */
        fun under(root: FsPath): ConfigFiles {
            val dir = root.child(DIR_NAME)
            return ConfigFiles(
                settings = dir.child("settings.json"),
                instances = dir.child("instances.json"),
                servers = dir.child("servers.json"),
                accounts = dir.child("accounts.json"),
            )
        }
    }
}
