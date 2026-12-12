package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.fs.LocalFilesText

/** 中文那一份。也是 [FileTextProvider] 在端上装之前用的默认值。 */
object ZhCnLocalFilesText : LocalFilesText {

    override fun pathNotReadable(path: String): String = "没权限看这个路径：" + path

    override fun dirNotListable(path: String): String = "没权限列这个目录：" + path

    override fun fileNotReadable(path: String): String = "读不出这个文件：" + path

    override fun fileNotReadableDenied(path: String): String = "没权限读这个文件：" + path

    override fun fileNotWritable(path: String): String = "写不进这个文件：" + path

    override fun fileNotWritableDenied(path: String): String = "没权限写这个文件：" + path

    override fun dirNotCreatable(path: String): String = "建不出目录：" + path

    override fun dirNotCreatableFileThere(path: String): String = "这个位置上已经有个文件，建不出目录：" + path

    override fun dirNotCreatableDenied(path: String): String = "没权限建这个目录：" + path

    override fun targetDirNotCreatable(path: String): String = "建不出目标目录：" + path

    override fun dirNotEmpty(path: String): String = "这个目录里还有东西，不能直接删：" + path

    override fun notDeletable(path: String): String = "删不掉：" + path

    override fun notDeletableDenied(path: String): String = "没权限删这个路径：" + path

    override fun moveTargetBlocked(path: String): String = "目标目录里还有东西，不能直接盖掉：" + path

    override fun notMovable(from: String, to: String): String = "搬不动：" + from + " → " + to

    override fun notMovableDenied(from: String): String = "没权限搬这个路径：" + from

    override fun notCopyable(from: String, to: String): String = "复制不动：" + from + " → " + to

    override fun notCopyableDenied(from: String): String = "没权限复制这个路径：" + from

    override fun notCopyableFrom(path: String): String = "复制不动：" + path

    override fun notCopyableDeniedFrom(path: String): String = "没权限复制：" + path

    override fun writeInterrupted(path: String): String = "写一半失败了：" + path

    override fun pathNotWritableDenied(path: String): String = "没权限写这个路径：" + path

    override fun digestFailed(path: String): String = "算不出这个文件的摘要：" + path

    override fun unknownDigestAlgorithm(algorithm: String): String = "不认识的摘要算法：" + algorithm

    override fun notResolvable(path: String): String = "解析不了这个路径：" + path

    override fun notResolvableDenied(path: String): String = "没权限解析这个路径：" + path

    override fun renameTaken(path: String): String = "目标名字都被占了，改不了名：" + path

    override fun renameFailed(from: String, to: String): String = "改名失败：" + from + " → " + to

    override fun renameDenied(from: String): String = "没权限改这个路径的名字：" + from

    override fun fileMissing(path: String): String = "找不到这个文件：" + path

    override fun copyReadDenied(path: String): String = "没权限读：" + path

    override fun assembleLine(message: String, hint: String?): String =
        message + (hint?.let { "（" + it + "）" } ?: "")

    override val fileMissingHint: String = "它可能已经被删了，或者落在别的目录里。"

    override val hintRenameRetry: String = "换个名字再来一次。"

    override val hintClearTarget: String = "换个名字，或者先把目标那棵目录清掉。"

    override val hintPermission: String = "这个路径被系统或安全软件挡着，换个位置，或者把占着它的程序关掉。"

    override val hintRead: String = "文件可能正被别的程序写着，等它写完再试；也可能是盘掉了。"

    override val hintWrite: String = "磁盘可能满了，或者文件被别的程序占着。"

    override val hintWriteDir: String = "看看这个路径能不能写，或者换一个位置。"

    override val hintDeleteBusy: String = "可能被别的程序占着（游戏、资源管理器、杀毒软件），关掉再试。"

    override val hintDeleteNotEmpty: String =
        "要删整棵树得由调用方按自己的顺序来（哪些先删、只读的怎么办、要不要先备份）。"

    override val hintBusy: String = "多半是被占用着（游戏、资源管理器、杀毒软件），关掉占着它的程序再试。"

    override val copyFailedFallback: String = "复制失败"

    override val copyDirFailed: String = "建不了目录"

    override val copyDenied: String = "没有权限"

    override val stageStat: String = "查看路径"

    override val stageList: String = "列目录"

    override val stageRead: String = "读文件"

    override val stageWrite: String = "写文件"

    override val stageMakeDir: String = "建目录"

    override val stageDelete: String = "删文件"

    override val stageMove: String = "搬文件"

    override val stageCopy: String = "复制文件"

    override val stageWriteStream: String = "写入文件"

    override val stageDigest: String = "算摘要"

    override val stageResolve: String = "解析路径"
}
