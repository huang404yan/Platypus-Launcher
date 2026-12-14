package io.github.huang404yan.platypus.core.platform.system

import io.github.huang404yan.platypus.core.contract.system.ShellText

/** 英文那一份。由端上在语言生效处经 [ShellTextProvider.install] 装上。 */
object EnUsShellText : ShellText {

    override val whatOpenDirectory: String = "open the folder"

    override val whatOpenFile: String = "open the file"

    override val whatOpenUrl: String = "open the browser"

    override val whatCopyText: String = "copy to the clipboard"

    override fun dirGone(path: String): String = "That folder is gone: " + path

    override val dirGoneHint: String =
        "It may have been deleted or moved. Refresh the list and try again; " +
            "you can also copy the path out first."

    override fun openDirectoryHint(path: String): String =
        "The path is " + path + "; you can paste it into the address bar."

    override fun fileGone(path: String): String = "That file is gone: " + path

    override val fileGoneHint: String =
        "It may have been deleted or moved. Refresh and try again."

    override fun openFileHint(path: String): String =
        "The path is " + path + "; you can open it by hand."

    override val noUrl: String = "There is no address to open."

    override fun schemeBlocked(url: String): String =
        "Only http / https addresses are opened automatically: " + url

    override val schemeHint: String = "Copy it into the browser by hand."

    override fun badUrl(url: String): String = "That address is not valid: " + url

    override fun browseHint(url: String): String =
        "Copy the address into the browser by hand: " + url

    override val clipboardBusy: String = "Another program is holding the clipboard, so nothing was copied."

    override val clipboardHint: String = "Select the text and press Ctrl+C."

    override fun failed(what: String, detail: String): String =
        "This machine could not " + what + ": " + detail

    override fun unsupported(what: String): String =
        "This machine cannot " + what + " automatically."

    override val pickDirectoryConfirm: String = "Use this folder"

    override val noPath: String = "The chooser closed without returning a path."

    override val noPathHint: String =
        "Try again; if it keeps happening, type the path into the field instead."

    override fun pickerUnavailable(detail: String): String =
        "This machine cannot show a file chooser: " + detail

    override val pickerUnavailableHint: String =
        "Type the path into the field instead; the result is the same."

    override fun filterLabel(extensions: String): String = extensions + " files"
}
