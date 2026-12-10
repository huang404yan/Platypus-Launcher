package io.github.huang404yan.platypus.launcher.preview

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.system.STAGE_COPY_TEXT
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_DIRECTORY
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_FILE
import io.github.huang404yan.platypus.core.contract.system.STAGE_OPEN_URL
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 安卓端唯一的「交给系统去做」实现，与桌面端的 [io.github.huang404yan.platypus.desktop.system.DesktopSystemShell]
 * 是同一张契约的两份实现。
 *
 * 动手前这里也是手写四份：`AccountPage` 里两处内联 [Intent]、`MainActivity` 的 `openGuideUrl`、
 * `UpdateSection` 的 `openInBrowser`；剪贴板另有一份被十五处调用。四份各自判断、各自拼一句失败文案 ——
 * 与桌面端收编前的十二份是同一个毛病，只是规则面（`checkSystemShellAccess`）以前只扫 java.awt。
 *
 * 四个方法里只有两个在安卓上真做得到：
 * - `openUrl` → [Intent.ACTION_VIEW]，与桌面 `Desktop.browse` 对位。
 * - `copyText` → [ClipboardManager]，与桌面 `Toolkit.systemClipboard` 对位。
 * - `openDirectory` / `openFile` → 安卓上没有文件管理器可以调。`file://` 的 Intent 从 7.0 起直接抛
 *   [android.os.FileUriExposedException]，要分享得先给 [androidx.core.content.FileProvider] 配一条路径，
 *   为「把用户送到某个文件夹」这件事不值当。所以这两个方法返回说得清的失败，界面上原本就
 *   没有它们的按钮（`ServerPage` / `SavesScreen` 早就把「打开目录」换成了「复制路径」）。
 *
 * 这里不缓存任何东西：不持有 Activity，不持有剪贴板；与桌面那份同理，建一次就能一直用。
 */
internal class AndroidSystemShell(
    private val context: Context,
    private val strings: UiStrings = UiStringsZhCn,
) : SystemShell {

    override fun openDirectory(dir: FsPath): Outcome<Unit> =
        noFileManager(STAGE_OPEN_DIRECTORY, strings[UiText.SHELL_ACTION_OPEN_DIR], dir)

    override fun openFile(path: FsPath): Outcome<Unit> =
        noFileManager(STAGE_OPEN_FILE, strings[UiText.SHELL_ACTION_OPEN_FILE], path)

    override fun openUrl(url: String): Outcome<Unit> {
        val text = url.trim()
        if (text.isEmpty()) {
            return Outcome.Failed(FailureReason(STAGE_OPEN_URL, strings.androidShellNoUrl, hint = null))
        }
        // 与桌面端同一条规矩：只放行 http / https。这里的网址一半来自远端（更新说明、仓库地址、
        // 下载页），把自定义协议原样丢给系统，等于让一个字符串决定这台手机打开什么。
        val scheme = text.substringBefore(':', "").lowercase()
        if (scheme != "http" && scheme != "https") {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_OPEN_URL,
                    message = strings.androidShellSchemeBlocked(text),
                    hint = strings.androidShellSchemeHint,
                ),
            )
        }
        return try {
            // 加 NEW_TASK：Compose 的 LocalContext 在 Activity 里就是它本身，但不假设这一点，
            // 预览或服务里拿到的可能是 Application。
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(text)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            Outcome.Ok(Unit)
        } catch (e: ActivityNotFoundException) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_OPEN_URL,
                    message = strings.androidShellNoBrowser,
                    cause = e,
                    hint = strings.androidShellCopyUrlHint(text),
                ),
            )
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_OPEN_URL,
                    message = strings.androidShellBrowserFailed(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.androidShellCopyUrlHint(text),
                ),
            )
        }
    }

    override fun copyText(text: String): Outcome<Unit> {
        val manager = try {
            context.getSystemService(ClipboardManager::class.java)
        } catch (e: Exception) {
            null
        } ?: return Outcome.Failed(
            FailureReason(
                stage = STAGE_COPY_TEXT,
                message = strings.androidShellNoClipboard,
                hint = strings.androidShellSelectAndCopyHint,
            ),
        )
        return try {
            // 标签用包名而不是写死一句提示：用户翻系统剪贴板历史时，一眼能看出这段是从哪来的。
            manager.setPrimaryClip(ClipData.newPlainText(context.packageName, text))
            Outcome.Ok(Unit)
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = STAGE_COPY_TEXT,
                    message = strings.androidShellClipboardFailed,
                    cause = e,
                    hint = strings.androidShellSelectAndCopyHint,
                ),
            )
        }
    }

    /**
     * 安卓上做不到的那两件事，共用同一句原因。
     *
     * 路径仍写进 message：用户要的是「那东西在哪」，打不开也得让他看见路径，
     * 所以 hint 只说下一步该怎么办。
     */
    private fun noFileManager(stage: String, what: String, path: FsPath): Outcome<Unit> =
        Outcome.Failed(
            FailureReason(
                stage = stage,
                message = strings.androidShellNoFileManager(what, path.text),
                hint = strings.androidShellCopyPathHint,
            ),
        )
}
