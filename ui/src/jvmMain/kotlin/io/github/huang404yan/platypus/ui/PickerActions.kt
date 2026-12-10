package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.system.FilePickers
import io.github.huang404yan.platypus.core.contract.system.STAGE_PICK_DIRECTORY
import io.github.huang404yan.platypus.core.contract.system.STAGE_PICK_OPEN_FILE
import io.github.huang404yan.platypus.core.contract.system.STAGE_PICK_SAVE_FILE
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File

// 「挑一个目录 / 挑一个文件 / 挑保存位置」在界面上的三个入口。
//
// 改造前这三件事在 ui 里有四份实现（DirectoryPicker 一份、FileDialogs 两份、
// ModpackSection 里一份 AWT FileDialog），各自配一遍 JFileChooser、各自决定
// 点取消返回什么、各自决定失败要不要说话。收进 FilePickers 之后，界面只剩
// 「拿后端那一份、成功填进输入框、失败说一句」。
//
// 为什么这三个函数都带 onFailure 回调而不是返回 Outcome：调用点全是
// 「选好了就填进这个 var」，把 Outcome 摊在每处又会长出十四份 when。
// 这里替它们摊平：成功给回 FsPath、失败把话交给调用点的那一格提示、取消什么都不做。

/**
 * 后端没装配时的那句原因。
 *
 * 只在预览与测试里会走到：生产装配（DesktopServices）一定会给一份。
 */
private fun noPickers(stage: String, what: String, strings: UiStrings): Outcome<FsPath> =
    Outcome.Failed(
        FailureReason(
            stage = stage,
            message = strings.pickUnavailable(what),
            hint = strings[UiText.PICK_UNAVAILABLE_HINT],
        ),
    )

/**
 * 把一次选择的结果摊成界面要的两件事：成功返回路径，失败交给 [onFailure]。
 *
 * 取消**不算失败**：用户按了取消就是不想选，界面上不该冒出任何红字。
 * 这一条是这次收口最想钉住的约定 —— 改造前取消统一返回 null，与「对话框打不开」
 * 共用同一个返回值，于是两种情况都静默，后者成了没人知道的功能缺失。
 */
private fun settle(done: Outcome<FsPath>, onFailure: (String) -> Unit): FsPath? = when (done) {
    is Outcome.Ok -> done.value
    is Outcome.Failed -> {
        onFailure(describeFailure(done.reason.message, done.reason.hint))
        null
    }
    Outcome.Cancelled -> null
}

/**
 * 导出 / 导入这类动作的默认落脚点：有桌面就落到桌面，没有就落到用户主目录。
 *
 * 为什么值得单独一个函数：改造前这句话在 `ExportPanel` 与 `SavesPanel` 里各写了一遍，
 * 两处都靠 `System.getProperty("user.home")` 拼 `Desktop` 再判存在 —— 一模一样的四行。
 * 桌面不存在时（服务器、精简系统、某些 Linux 桌面）退回主目录，总比让选择窗口
 * 从随机的上一次位置弹出来强。
 */
internal fun desktopStartDir(): FsPath {
    val home = File(System.getProperty("user.home").orEmpty().ifBlank { "." })
    val desktop = File(home, "Desktop")
    return if (desktop.isDirectory) desktop.toFsPath() else home.toFsPath()
}

/** 让用户挑一个目录。取消返回 null 且不说话；失败把原因交给 [onFailure]。 */
internal fun pickDirectory(
    pickers: FilePickers?,
    title: String,
    initial: String? = null,
    strings: UiStrings = UiStringsZhCn,
    onFailure: (String) -> Unit = {},
): FsPath? = settle(
    pickers?.pickDirectory(title, initial)
        ?: noPickers(STAGE_PICK_DIRECTORY, strings[UiText.PICK_ACTION_DIR], strings),
    onFailure,
)

/**
 * 让用户挑一个已存在的文件。
 *
 * [extensions] 为空不过滤；非空时只列这些后缀（不带点）。过滤只是建议，
 * 用户可以把后缀改掉，所以调用方仍要自己校验拿回来的东西。
 */
internal fun pickOpenFile(
    pickers: FilePickers?,
    title: String,
    extensions: List<String> = emptyList(),
    startDir: FsPath? = null,
    strings: UiStrings = UiStringsZhCn,
    onFailure: (String) -> Unit = {},
): FsPath? = settle(
    pickers?.pickOpenFile(title, extensions, startDir)
        ?: noPickers(STAGE_PICK_OPEN_FILE, strings[UiText.PICK_ACTION_FILE], strings),
    onFailure,
)

/**
 * 让用户挑一个保存位置。
 *
 * 返回值的后缀不保证对（用户可以在对话框里改名），补后缀是调用方的事。
 */
internal fun pickSaveFile(
    pickers: FilePickers?,
    title: String,
    suggestedName: String = "",
    extension: String = "",
    startDir: FsPath? = null,
    strings: UiStrings = UiStringsZhCn,
    onFailure: (String) -> Unit = {},
): FsPath? = settle(
    pickers?.pickSaveFile(title, suggestedName, extension, startDir)
        ?: noPickers(STAGE_PICK_SAVE_FILE, strings[UiText.PICK_ACTION_SAVE], strings),
    onFailure,
)
/**
 * 路径最后一段的名字。选完文件要说一句「正在导入 xxx.zip」，而
 * FsPath 只有整段文字，切最后一段是纯文本操作，不该为它去碰平台层。
 */
internal fun FsPath.childName(): String = text.trimEnd('/').substringAfterLast('/')
