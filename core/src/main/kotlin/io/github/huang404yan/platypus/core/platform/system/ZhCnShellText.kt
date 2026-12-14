package io.github.huang404yan.platypus.core.platform.system

import io.github.huang404yan.platypus.core.contract.system.ShellText

/** 中文那一份。也是 [ShellTextProvider] 在端上装之前用的默认值。 */
object ZhCnShellText : ShellText {

    override val whatOpenDirectory: String = "打开文件夹"

    override val whatOpenFile: String = "打开文件"

    override val whatOpenUrl: String = "打开浏览器"

    override val whatCopyText: String = "复制到剪贴板"

    override fun dirGone(path: String): String = "这个目录不在了：" + path

    override val dirGoneHint: String = "可能被删掉或搬走了；刷新一下列表再试。路径可以先复制出来。"

    override fun openDirectoryHint(path: String): String =
        "路径是 " + path + "，可以在地址栏里粘进去。"

    override fun fileGone(path: String): String = "这个文件不在了：" + path

    override val fileGoneHint: String = "可能被删掉或搬走了；刷新一下再试。"

    override fun openFileHint(path: String): String = "路径是 " + path + "，可以手动打开。"

    override val noUrl: String = "没有网址可打开。"

    override fun schemeBlocked(url: String): String = "只自动打开 http / https 的地址：" + url

    override val schemeHint: String = "手动复制到浏览器里。"

    override fun badUrl(url: String): String = "这个地址不成立：" + url

    override fun browseHint(url: String): String = "手动把地址复制到浏览器里：" + url

    override val clipboardBusy: String = "剪贴板这会儿被别人占着，没写进去。"

    override val clipboardHint: String = "手动选中那段文字再按 Ctrl+C。"

    override fun failed(what: String, detail: String): String =
        "这台机器" + what + "失败：" + detail

    override fun unsupported(what: String): String = "这台机器不支持自动" + what + "。"

    override val pickDirectoryConfirm: String = "选这个目录"

    override val noPath: String = "选择窗口关掉了，但没有给回路径。"

    override val noPathHint: String = "重试一次；要还是这样，路径直接在输入框里填。"

    override fun pickerUnavailable(detail: String): String =
        "这台机器弹不出选择窗口：" + detail

    override val pickerUnavailableHint: String = "路径直接在输入框里填，效果一样。"

    override fun filterLabel(extensions: String): String = extensions + " 文件"
}
