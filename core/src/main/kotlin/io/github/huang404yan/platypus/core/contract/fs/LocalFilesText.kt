package io.github.huang404yan.platypus.core.contract.fs

/**
 * 文件系统失败时说给用户听的话。
 *
 * 为什么单独一份、而不是直接用 `UiStrings`：`platform/` 层不能 import `engine/`
 * （docs/67 §1.6 边界铁律的反向同样成立，`UiStrings` 就在 `engine/i18n` 里）。
 * 所以这里只留一份纯数据契约，具体是中文还是英文由端上注入。
 *
 * 为什么不做成每个函数一个 `strings` 参数：`LocalFiles` 有 1490 个调用点，
 * 逐点传参等于把整个仓库改一遍，且九成调用点根本不显示这句话。
 *
 * 默认是中文，见 `platform/fs/ZhCnLocalFilesText` 与 `platform/fs/FileTextProvider`。
 */
interface LocalFilesText {

    fun pathNotReadable(path: String): String

    fun dirNotListable(path: String): String

    fun fileNotReadable(path: String): String

    fun fileNotReadableDenied(path: String): String

    fun fileNotWritable(path: String): String

    fun fileNotWritableDenied(path: String): String

    fun dirNotCreatable(path: String): String

    fun dirNotCreatableFileThere(path: String): String

    fun dirNotCreatableDenied(path: String): String

    fun targetDirNotCreatable(path: String): String

    fun dirNotEmpty(path: String): String

    fun notDeletable(path: String): String

    fun notDeletableDenied(path: String): String

    fun moveTargetBlocked(path: String): String

    fun notMovable(from: String, to: String): String

    fun notMovableDenied(from: String): String

    fun notCopyable(from: String, to: String): String

    fun notCopyableDenied(from: String): String

    /** `copyTree` 顶层那一句，只有源路径。 */
    fun notCopyableFrom(path: String): String

    /** `copyTree` 顶层那一句，只有源路径。 */
    fun notCopyableDeniedFrom(path: String): String

    fun writeInterrupted(path: String): String

    fun pathNotWritableDenied(path: String): String

    fun digestFailed(path: String): String

    fun unknownDigestAlgorithm(algorithm: String): String

    fun notResolvable(path: String): String

    fun notResolvableDenied(path: String): String

    fun renameTaken(path: String): String

    fun renameFailed(from: String, to: String): String

    fun renameDenied(from: String): String

    fun fileMissing(path: String): String

    /** `copyTree` 的 `onFailed` 拿到的 reason：读不了的源路径。 */
    fun copyReadDenied(path: String): String

    /** 把「怎么了」与「该怎么办」拼成一句；括号与标点按语言换。 */
    fun assembleLine(message: String, hint: String?): String

    val fileMissingHint: String

    val hintRenameRetry: String

    val hintClearTarget: String

    val hintPermission: String

    val hintRead: String

    val hintWrite: String

    val hintWriteDir: String

    val hintDeleteBusy: String

    val hintDeleteNotEmpty: String

    val hintBusy: String

    /** `copyTree` 逐项失败时，`IOException.message` 为 null 的兜底。 */
    val copyFailedFallback: String

    /** `copyTree` 建目录失败时给 `onFailed` 的 reason。 */
    val copyDirFailed: String

    /** `copyTree` 撞 `SecurityException` 时给 `onFailed` 的 reason。 */
    val copyDenied: String

    /** 失败结果里的「在哪一步」，会显示给用户。 */
    val stageStat: String

    val stageList: String

    val stageRead: String

    val stageWrite: String

    val stageMakeDir: String

    val stageDelete: String

    val stageMove: String

    val stageCopy: String

    val stageWriteStream: String

    val stageDigest: String

    val stageResolve: String
}
