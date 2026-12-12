package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText

/** 英文那一份。由端上在语言生效处经 [FileTextProvider.install] 装上。 */
object EnUsLocalFilesText : LocalFilesText {

    override fun pathNotReadable(path: String): String = "No permission to look at this path: " + path

    override fun dirNotListable(path: String): String = "No permission to list this folder: " + path

    override fun fileNotReadable(path: String): String = "Could not read this file: " + path

    override fun fileNotReadableDenied(path: String): String = "No permission to read this file: " + path

    override fun fileNotWritable(path: String): String = "Could not write this file: " + path

    override fun fileNotWritableDenied(path: String): String = "No permission to write this file: " + path

    override fun dirNotCreatable(path: String): String = "Could not create the folder: " + path

    override fun dirNotCreatableFileThere(path: String): String =
        "A file already sits at this path, so the folder cannot be created: " + path

    override fun dirNotCreatableDenied(path: String): String = "No permission to create this folder: " + path

    override fun targetDirNotCreatable(path: String): String = "Could not create the destination folder: " + path

    override fun dirNotEmpty(path: String): String = "This folder still has things in it and cannot be removed as is: " + path

    override fun notDeletable(path: String): String = "Could not delete: " + path

    override fun notDeletableDenied(path: String): String = "No permission to delete this path: " + path

    override fun moveTargetBlocked(path: String): String =
        "The destination folder still has things in it and cannot be replaced: " + path

    override fun notMovable(from: String, to: String): String = "Could not move: " + from + " → " + to

    override fun notMovableDenied(from: String): String = "No permission to move this path: " + from

    override fun notCopyable(from: String, to: String): String = "Could not copy: " + from + " → " + to

    override fun notCopyableDenied(from: String): String = "No permission to copy this path: " + from

    override fun notCopyableFrom(path: String): String = "Could not copy: " + path

    override fun notCopyableDeniedFrom(path: String): String = "No permission to copy: " + path

    override fun writeInterrupted(path: String): String = "Writing stopped halfway: " + path

    override fun pathNotWritableDenied(path: String): String = "No permission to write this path: " + path

    override fun digestFailed(path: String): String = "Could not compute the checksum of this file: " + path

    override fun unknownDigestAlgorithm(algorithm: String): String = "Unknown checksum algorithm: " + algorithm

    override fun notResolvable(path: String): String = "Could not resolve this path: " + path

    override fun notResolvableDenied(path: String): String = "No permission to resolve this path: " + path

    override fun renameTaken(path: String): String =
        "Every candidate name is taken, so it cannot be renamed: " + path

    override fun renameFailed(from: String, to: String): String = "Rename failed: " + from + " → " + to

    override fun renameDenied(from: String): String = "No permission to rename this path: " + from

    override fun fileMissing(path: String): String = "Could not find this file: " + path

    override fun copyReadDenied(path: String): String = "No permission to read: " + path

    override fun assembleLine(message: String, hint: String?): String =
        message + (hint?.let { " (" + it + ")" } ?: "")

    override val fileMissingHint: String = "It may have been deleted already, or it lives in another folder."

    override val hintRenameRetry: String = "Try another name."

    override val hintClearTarget: String = "Pick another name, or clear the destination folder first."

    override val hintPermission: String =
        "This path is blocked by the system or by security software. Move it somewhere else, or close whatever is holding it."

    override val hintRead: String =
        "Another program may still be writing this file. Wait for it to finish; the drive may also be gone."

    override val hintWrite: String = "The disk may be full, or the file is held open by another program."

    override val hintWriteDir: String = "Check whether this path is writable, or pick another location."

    override val hintDeleteBusy: String =
        "Something may be holding it (the game, Explorer, antivirus). Close it and try again."

    override val hintDeleteNotEmpty: String =
        "Removing a whole tree is up to the caller: which to delete first, what to do with read-only files, whether to back up first."

    override val hintBusy: String =
        "It is most likely held open (the game, Explorer, antivirus). Close whatever holds it and try again."

    override val copyFailedFallback: String = "Copy failed"

    override val copyDirFailed: String = "Could not create the folder"

    override val copyDenied: String = "No permission"

    override val stageStat: String = "Look at the path"

    override val stageList: String = "List the folder"

    override val stageRead: String = "Read the file"

    override val stageWrite: String = "Write the file"

    override val stageMakeDir: String = "Create the folder"

    override val stageDelete: String = "Delete"

    override val stageMove: String = "Move"

    override val stageCopy: String = "Copy"

    override val stageWriteStream: String = "Write the file"

    override val stageDigest: String = "Compute the checksum"

    override val stageResolve: String = "Resolve the path"
}
