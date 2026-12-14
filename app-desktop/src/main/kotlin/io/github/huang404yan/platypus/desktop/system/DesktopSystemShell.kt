package io.github.huang404yan.platypus.desktop.system

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.system.STAGE_COPY_TEXT
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_DIRECTORY
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_FILE
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_URL
import io.github.huang404yan.platypus.core.contract.system.ShellText
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.system.ShellTextProvider
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI

/**
 * 桌面端唯一的「交给操作系统去做」实现。
 *
 * 为什么收在一处：动手前界面上这三件事手写了十二份（八处 `java.awt.Desktop` + 四份剪贴板），
 * 每份都要自己判断「这台机器支不支持」、自己拼一句失败文案。用户能感觉到的后果是
 * 「同一个动作在不同页面上的说法不一样」，排查时的后果是「改了文案要改八处」。
 *
 * 这里没有状态：不缓存 `Desktop`，不持有窗口，建一次就能一直用（与 `JvmProcess` 同理）。
 */
class DesktopSystemShell : SystemShell {

    /** 话术跟着界面语言走，不跟这个对象走 —— 它由 DesktopServices 在建界面之前就造好。 */
    private val wording: ShellText get() = ShellTextProvider.text

    override fun openDirectory(dir: FsPath): Outcome<Unit> {
        val target = dir.toFile()
        // 传进来的是文件时打开它所在的目录 —— 界面上「打开所在文件夹」这类按钮传的就是文件，
        // 用户要的是「到那儿去」，不是「用默认程序打开它」。
        val folder = if (target.isDirectory) target else target.parentFile ?: target
        if (!folder.exists()) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_OPEN_DIRECTORY,
                    message = wording.dirGone(dir.text),
                    hint = wording.dirGoneHint,
                ),
            )
        }
        return runCatchingDesktop(
            stage = STAGE_OPEN_DIRECTORY,
            what = wording.whatOpenDirectory,
            hint = wording.openDirectoryHint(folder.absolutePath),
        ) { desktop ->
            if (!desktop.isSupported(Desktop.Action.OPEN)) return@runCatchingDesktop false
            desktop.open(folder)
            true
        }
    }

    override fun openFile(path: FsPath): Outcome<Unit> {
        val target = path.toFile()
        if (!target.exists()) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_OPEN_FILE,
                    message = wording.fileGone(path.text),
                    hint = wording.fileGoneHint,
                ),
            )
        }
        if (!target.isFile) {
            // 传进来的是目录：交给 openDirectory 那条路，别在这里猜用户想开哪个程序。
            return openDirectory(path)
        }
        return runCatchingDesktop(
            stage = STAGE_OPEN_FILE,
            what = wording.whatOpenFile,
            hint = wording.openFileHint(target.absolutePath),
        ) { desktop ->
            if (!desktop.isSupported(Desktop.Action.OPEN)) return@runCatchingDesktop false
            desktop.open(target)
            true
        }
    }

    override fun openUrl(url: String): Outcome<Unit> {
        val text = url.trim()
        if (text.isEmpty()) {
            return Outcome.Failed(
                FailureReason(STAGE_OPEN_URL, wording.noUrl, hint = null),
            )
        }
        // 只放行 http / https。这里的网址一半来自远端（更新说明、仓库地址、下载页），
        // 把 file: / 自定义协议原样交给系统，等于让一个字符串决定本机执行什么。
        val scheme = text.substringBefore(':', "").lowercase()
        if (scheme != "http" && scheme != "https") {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_OPEN_URL,
                    message = wording.schemeBlocked(text),
                    hint = wording.schemeHint,
                ),
            )
        }
        val uri = try {
            URI(text)
        } catch (e: Exception) {
            return Outcome.Failed(
                FailureReason(STAGE_OPEN_URL, wording.badUrl(text), cause = e, hint = wording.schemeHint),
            )
        }
        return runCatchingDesktop(
            stage = STAGE_OPEN_URL,
            what = wording.whatOpenUrl,
            hint = wording.browseHint(text),
        ) { desktop ->
            if (!desktop.isSupported(Desktop.Action.BROWSE)) return@runCatchingDesktop false
            desktop.browse(uri)
            true
        }
    }

    override fun copyText(text: String): Outcome<Unit> {
        // Windows 上剪贴板被别的程序占着是常事，占用通常只持续几十毫秒，
        // 所以这里连着试几次。注意这不是契约里说的「不重试」——那条说的是
        // 「打不开就别换一种方式硬开」，而这里是同一件事的瞬时争用。
        var last: Exception? = null
        repeat(3) { attempt ->
            try {
                Toolkit.getDefaultToolkit().systemClipboard
                    .setContents(StringSelection(text), null)
                return Outcome.Ok(Unit)
            } catch (e: Exception) {
                last = e
                if (attempt < 2) runCatching { Thread.sleep(30L) }
            }
        }
        return Outcome.Failed(
            FailureReason(
                stage = STAGE_COPY_TEXT,
                message = wording.clipboardBusy,
                cause = last,
                hint = wording.clipboardHint,
            ),
        )
    }

    /**
     * 把「先问支不支持，再调，最后把异常变成一句人话」这件事收一次。
     *
     * [Desktop.isDesktopSupported] 在无头会话、远程桌面、精简版系统上是 false；
     * 就算支持，具体 [Desktop.Action] 也可能不支持（比如没装浏览器时的 BROWSE）。
     * 这两层都要判，否则 `getDesktop()` 直接抛 `UnsupportedOperationException`，
     * 而用户看到的是按钮点了没反应。
     *
     * [block] 返回 false 表示「这台机器做不到这件事」，与抛异常区分开：
     * 前者是确定的能力缺失，后者往往带一句系统原话，值得放进 cause 里。
     */
    private inline fun runCatchingDesktop(
        stage: String,
        what: String,
        hint: String,
        block: (Desktop) -> Boolean,
    ): Outcome<Unit> {
        val desktop = try {
            if (!Desktop.isDesktopSupported()) return unsupported(stage, what, hint)
            Desktop.getDesktop()
        } catch (e: Exception) {
            return Outcome.Failed(FailureReason(stage, wording.failed(what, readable(e)), cause = e, hint = hint))
        }
        val done = try {
            block(desktop)
        } catch (e: Exception) {
            return Outcome.Failed(FailureReason(stage, wording.failed(what, readable(e)), cause = e, hint = hint))
        }
        return if (done) Outcome.Ok(Unit) else unsupported(stage, what, hint)
    }

    private fun unsupported(stage: String, what: String, hint: String): Outcome<Unit> =
        Outcome.Failed(
            FailureReason(
                stage = stage,
                message = wording.unsupported(what),
                hint = hint,
            ),
        )

    private fun readable(e: Exception): String = e.message ?: e.javaClass.simpleName
}
