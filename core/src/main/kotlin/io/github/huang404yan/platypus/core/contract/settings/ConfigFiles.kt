package io.github.huang404yan.platypus.core.contract.settings

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent

/**
 * 启动器自己那几个配置文件在哪儿。
 *
 * 为什么要有它：这几个文件名的拼法以前在 core 里各写了一份（设置、实例、服务端、账号几个
 * 仓库各一个 `defaultFile` / `defaultIndexFile`），端上还额外用 `LocalFiles.parsePath` 手拼
 * 一遍。拼法只要有一份跟着改了（比如把 `platypus` 换成别的目录名），就会出现
 * 「设置存进 A、界面去 B 找」这种各说各话的故障，而且单看任何一个仓库都发现不了。
 *
 * 它只算字符串：不碰盘、不建目录、不判断存在。所以它能待在契约层。
 *
 * **这些文件必须在同一个目录下**（`<根>/platypus`）：它们之间是「同一份启动器数据」的关系，
 * 分开列会让「租一个根」这件事变成好几个参数，调用方迟早传错一个。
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
    /**
     * 版本清单缓存：`<根>/platypus/manifest-cache.json`。
     *
     * 存的是原始清单 JSON 原文，联网拉失败时拿它顶上，顺便省掉一次几 MB 的重复请求。
     * 它跟着启动器数据目录走（便携模式在启动器目录、常规模式在游戏目录），
     * 换盘时和另外几个文件一起搬，不用单独交代。
     */
    val manifestCache: FsPath,
    /** 模组更新记录：`<根>/platypus/mod-updates.json`，用来回滚到更新前的版本。 */
    val modUpdates: FsPath,
    /** 启动耗时记录：`<根>/platypus/launch-history.json`，每实例保留最近若干条。 */
    val launchHistory: FsPath,
) {
    /** 这些文件所在的目录。界面要显示「数据在哪儿」时用它，省得再拼一遍。 */
    val directory: FsPath get() = settings.parent ?: settings

    companion object {
        /** 启动器数据目录名。改名要连着老版本的迁移一起做，不只是改这一个常量。 */
        const val DIR_NAME = "platypus"

        /** 给定「启动器数据根」，一次算齐所有文件。 */
        fun under(root: FsPath): ConfigFiles {
            val dir = root.child(DIR_NAME)
            return ConfigFiles(
                settings = dir.child("settings.json"),
                instances = dir.child("instances.json"),
                servers = dir.child("servers.json"),
                accounts = dir.child("accounts.json"),
                manifestCache = dir.child("manifest-cache.json"),
                modUpdates = dir.child("mod-updates.json"),
                launchHistory = dir.child("launch-history.json"),
            )
        }
    }
}
