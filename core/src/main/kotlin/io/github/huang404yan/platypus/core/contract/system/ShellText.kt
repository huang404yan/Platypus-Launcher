package io.github.huang404yan.platypus.core.contract.system

/**
 * 交给操作系统做事失败、以及弹文件选择窗口失败时说给用户听的话。
 *
 * 为什么单独一份、而不是直接用 `UiStrings`：`platform/` 层不能 import `engine/`
 * （docs/67 §1.6 边界铁律，`UiStrings` 就在 `engine/i18n` 里）。所以这里只留一份纯数据契约，
 * 具体是中文还是英文由端上注入。
 *
 * 默认是中文，见 [io.github.huang404yan.platypus.core.platform.system.ZhCnShellText]
 * 与 [io.github.huang404yan.platypus.core.platform.system.ShellTextProvider]。
 */
interface ShellText {

    /** 「打开文件夹」这个动作的名字，会拼进下面两句。 */
    val whatOpenDirectory: String

    /** 「打开文件」同上。 */
    val whatOpenFile: String

    /** 「打开浏览器」同上。 */
    val whatOpenUrl: String

    /** 「复制到剪贴板」同上。 */
    val whatCopyText: String

    /** 要打开的目录不在了。 */
    fun dirGone(path: String): String

    /** 目录不在了的建议那一行。 */
    val dirGoneHint: String

    /** 打不开目录时把路径念一遍，好让人手工粘。 */
    fun openDirectoryHint(path: String): String

    /** 要打开的文件不在了。 */
    fun fileGone(path: String): String

    /** 文件不在了的建议那一行。 */
    val fileGoneHint: String

    /** 打不开文件时把路径念一遍。 */
    fun openFileHint(path: String): String

    /** 没给网址就点了「打开浏览器」。 */
    val noUrl: String

    /** 只放行 http / https。 */
    fun schemeBlocked(url: String): String

    /** 协议不对时建议手抄。 */
    val schemeHint: String

    /** 地址过不了 [java.net.URI]。 */
    fun badUrl(url: String): String

    /** 浏览器起不来时把地址念一遍。 */
    fun browseHint(url: String): String

    /** 剪贴板被别的程序占着。 */
    val clipboardBusy: String

    /** 剪贴板失败时让他手抄。 */
    val clipboardHint: String

    /** 系统调用抛了异常。[what] 是上面四个动作名之一，[detail] 是系统原话或异常类名。 */
    fun failed(what: String, detail: String): String

    /** 这台机器压根不支持这个动作（无头会话、远程桌面、精简版系统）。 */
    fun unsupported(what: String): String

    /** 选目录窗口上那个确认按钮。 */
    val pickDirectoryConfirm: String

    /** 窗口关掉了却没给回路径。 */
    val noPath: String

    /** 同上，建议那一行。 */
    val noPathHint: String

    /** 这台机器弹不出选择窗口。[detail] 是异常原话或类名。 */
    fun pickerUnavailable(detail: String): String

    /** 弹不出窗口时让他直接在输入框里填。 */
    val pickerUnavailableHint: String

    /** 文件类型过滤器的标签，[extensions] 是已拼好的「PNG / JPG」。 */
    fun filterLabel(extensions: String): String
}
