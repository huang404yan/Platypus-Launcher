package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.ServerLoader
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import kotlinx.coroutines.flow.StateFlow

/**
 * 服务端下载/安装这条链的窄入口。
 *
 * 页面只认这份状态与动作；真实实现由桌面组合根装配，测试可以注入假实现。
 */
interface ServerInstallRunner {
    val state: StateFlow<ServerState>

    fun start(
        targetDir: FsPath,
        versionId: String,
        loader: ServerLoader,
        memoryMb: Int,
        manifest: VersionManifest?,
        javaPath: String? = null,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        /**
         * 装完后自动登记的仓库。给了就在下载任务里落盘（用户已经切走也照落）；
         * 2026-12-26 BF-09：以前靠 ServerPage 的组合效应登记，人不在那页就登记不上。
         */
        registry: ServerRepository? = null,
    )

    fun cancel()

    /** 输入校验没过时只改一句话，不动阶段。 */
    fun hint(text: String)
}

/** 桌面默认实现：仍是进程级的 [ServerRunner]；测试应从组合根或页面参数注入假实现。 */
fun defaultServerInstallRunner(): ServerInstallRunner = ServerRunner
