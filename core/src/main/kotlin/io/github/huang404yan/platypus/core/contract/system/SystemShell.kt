package io.github.huang404yan.platypus.core.contract.system

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath

/**
 * 把一件小事交给操作系统去做：打开一个文件夹、用系统默认程序打开一个文件、
 * 用默认浏览器打开一个网址、把一段文字放进剪贴板。
 *
 * 为什么要有它：改这次之前，这四件事在界面上被手写了十二份 ——
 * 八处 `java.awt.Desktop`（打开目录四份、打开文件一份、打开浏览器三份且其中两份逐字相同）、
 * 四份剪贴板。每一份都得自己记得同一串前置判断：
 *
 * 1. **先问支不支持，再调。** `Desktop.isDesktopSupported()` 在无头环境、远程会话、
 *    部分精简版系统上是 false，直接 `getDesktop()` 会抛 `UnsupportedOperationException`。
 *    少判这一下，用户看到的是一个没有任何提示的死按钮。
 * 2. **打不开不是错误，只是这件事没成。** 用户的机器上可能根本没装浏览器、没有文件管理器，
 *    也可能是个纯命令行会话。界面该把路径或网址留在屏幕上让他手动复制，而不是弹红框。
 * 3. **不抛异常。** 上面那些 API 抛的东西五花八门（`IOException`、`UnsupportedOperationException`、
 *    `HeadlessException`、`SecurityException`），每个调用点都包一次 `runCatching` 就等于
 *    每个调用点都要自己决定失败怎么说 —— 于是文案有了七八种写法。
 *
 * 三条约定与 [io.github.huang404yan.platypus.core.contract.process.ProcessHost] 一致：
 * **不抛异常**（做不到就是 [Outcome.Failed]，带一句给人读的原因）、
 * **不重试**（打不开就是打不开，换不换方式由调用方决定）、
 * **取消原样冒出去**（这里是同步能力，正常不会出现取消）。
 *
 * 为什么放在契约层而不是界面里各写一份：这三件事都是「平台才知道怎么做」的事，
 * 与 [io.github.huang404yan.platypus.core.contract.process.ProcessHost]、
 * [io.github.huang404yan.platypus.core.contract.http.Http] 同一类。安卓端没有 `java.awt`，
 * 它将来要走 `Intent.ACTION_VIEW` / `ClipboardManager` 自己实现一份；只要接口在这里，
 * 界面代码一行都不用改。
 *
 * 实现的唯一要求在 `platform` 的另一侧（桌面端是 `app-desktop`）：**只能有一份**。
 * 两个实现并存的话，「从实例页能打开、从存档页打不开」这种问题会变成偶发。
 */
interface SystemShell {

    /**
     * 在系统文件管理器里打开这个目录。
     *
     * 目录不存在、或这台机器没有文件管理器时返回 [Outcome.Failed]，调用方把 [FsPath.text]
     * 留在界面上让用户自己找 —— 那是唯一还能帮上忙的做法。
     */
    fun openDirectory(dir: FsPath): Outcome<Unit>

    /**
     * 用系统默认程序打开这个文件（目前只有「看开服脚本」一处用）。
     *
     * 与 [openDirectory] 分开而不是靠「传目录就开目录、传文件就开文件」自动判断：
     * 这两件事在系统上走的是同一个 API、但用户看到的结果完全不同 ——
     * 一个跳出文件管理器窗口，一个是把文件交给关联程序执行。猜错了就是在用户机器上
     * 跑一个他没打算运行的东西。
     */
    fun openFile(path: FsPath): Outcome<Unit>

    /**
     * 用系统默认浏览器打开这个网址。
     *
     * 只认 http / https：别的协议交出去等于把任意命令的执行权让给一个字符串，
     * 而这里的网址有一半来自远端（更新说明、下载页）。不认识的协议返回 [Outcome.Failed]。
     */
    fun openUrl(url: String): Outcome<Unit>

    /**
     * 把文字放进系统剪贴板。
     *
     * 空串也照收 —— 「复制一个空目录」是调用方的事，这里只负责把给的东西放进去。
     * 剪贴板被别的程序占着（Windows 上很常见）时返回 [Outcome.Failed]，调用方提示用户手动选中。
     */
    fun copyText(text: String): Outcome<Unit>
}

/** 打开文件夹失败时用的步骤名。界面直接显示它，所以写成给人看的词。 */
const val STAGE_OPEN_DIRECTORY: String = "打开文件夹"

/** 打开文件失败时用的步骤名。 */
const val STAGE_OPEN_FILE: String = "打开文件"

/** 打开浏览器失败时用的步骤名。 */
const val STAGE_OPEN_URL: String = "打开浏览器"

/** 复制到剪贴板失败时用的步骤名。 */
const val STAGE_COPY_TEXT: String = "复制到剪贴板"
