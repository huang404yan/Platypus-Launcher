package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.normalized

/**
 * 「这个服务端目录里的开服脚本，用户确认过吗」。
 *
 * 外来整合包、别人发来的目录会自带 start.bat / run.sh，点「开服」就被原样执行——
 * 这条注入面在同类启动器上出过真实事故（Prism Launcher GHSA-g7mw-q872-w63w）。
 * 所以每个目录**第一次**经界面启动前，界面先弹一次确认，把脚本路径与文件摘要摆给
 * 用户看；确认过的目录（按 [keyOf] 的规范化路径记）之后不再打扰。
 *
 * 为什么只是纯字符串函数、不碰盘也不管持久化：弹不弹窗、确认完写到哪里，是界面与
 * 设置存储的事（桌面端写进 LauncherSettings.confirmedServerDirs）。这里只负责
 * 「换种写法还认不认得出是同一个目录」——反斜杠与 / 混用、末尾斜杠、引号包路径，
 * 都必须落到同一个键上，否则用户明明确认过还会再弹。
 */
object ServerScriptConsent {

    /** 目录的确认键：去空白与引号、统一 / 分隔、合并重复斜杠、去掉末尾斜杠。 */
    fun keyOf(dir: String): String = FsPath(dir.trim().trim('"').trim()).normalized().text

    /** 没确认过 = 要弹。confirmedDirs 里的键都来自 [keyOf]。 */
    fun needsConfirm(dir: String, confirmedDirs: Collection<String>): Boolean =
        keyOf(dir) !in confirmedDirs

    /** 确认完之后的集合：加入这一条，去重、保持原有顺序。 */
    fun confirmedKeys(dir: String, confirmedDirs: Collection<String>): List<String> =
        (confirmedDirs + keyOf(dir)).distinct()
}
