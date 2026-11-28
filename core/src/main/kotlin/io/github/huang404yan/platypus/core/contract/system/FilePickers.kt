package io.github.huang404yan.platypus.core.contract.system

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath

/**
 * 让用户挑一个路径：选目录、选一个已存在的文件、选一个要保存到哪。
 *
 * 为什么要有它：改这次之前，选东西这件事在界面上有三份实现 ——
 * `DirectoryPicker.pickDirectory`、`FileDialogs.chooseSaveFile`、
 * `FileDialogs.chooseOpenFile`，每一份都自己从头配一遍 `JFileChooser`：
 * 自己设 `UIManager.setLookAndFeel`（三次）、自己设 `fileSelectionMode`、
 * 自己判断「给的起始目录还能不能用」、自己决定点取消返回什么。
 * 而整合包那个入口又是第四份写法 —— 它换成了 AWT 的 `FileDialog`。
 *
 * 于是同一件事长出两种行为：选整合包弹的是系统原生窗口（按钮是英文），
 * 选目录弹的是 Swing 的（按钮是中文）。用户不会知道这是两个组件，
 * 只会觉得「有的窗口中文、有的窗口英文」。
 *
 * 三条约定与 [SystemShell] 一致：**不抛异常**（做不到就是 [Outcome.Failed]）、
 * **不重试**、**用户点取消不是失败**（返回 [Outcome.Cancelled]，界面什么都不用说）。
 *
 * 关于「取消算不算失败」这一条，值得单独说：改造前的实现把取消写成 `null`，
 * 与「对话框打不开」共用同一个返回值，调用点于是两者都不提示 —— 前者是对的，
 * 后者是在用户的机器上少了一个功能却没人知道。分成 [Outcome.Cancelled] 与
 * [Outcome.Failed] 之后，前者保持沉默、后者能说一句。
 *
 * **这张接口是桌面线的形状，不要为了让两端看起来一样而改它。** 桌面端的
 * 文件选择器是模态阻塞的（调完才有结果），所以这里是同步方法；安卓端选文件走
 * `ActivityResultLauncher`，天然异步，届时该另立一个 `suspend` 版本，而不是把
 * 这张同步接口改成异步 —— 那会把九个「选完就填进输入框」的调用点全推倒。
 * 安卓端目前没有任何选文件的代码，不存在兼容负担。
 */
interface FilePickers {

    /**
     * 选一个目录。
     *
     * [initial] 是输入框里现在的文字，可以是空串；指向已有目录就从那里开始，
     * 指向文件则退到它的父目录，两者都不是就不设起始位置。
     */
    fun pickDirectory(title: String, initial: String? = null): Outcome<FsPath>

    /**
     * 选一个已存在的文件。
     *
     * [extensions] 为空不过滤；非空时只列这些后缀（不带点）。过滤只是建议 ——
     * 用户可以自己把后缀改掉，所以调用方仍要校验拿回来的东西。
     */
    fun pickOpenFile(
        title: String,
        extensions: List<String> = emptyList(),
        startDir: FsPath? = null,
    ): Outcome<FsPath>

    /**
     * 选一个「保存到哪」。
     *
     * 返回值的后缀不保证对：用户可以在对话框里把文件名改成 `xxx.txt`。
     * 补后缀是调用方的事，这里不替它改 —— 悄悄改名比让它自己补更容易让用户困惑。
     */
    fun pickSaveFile(
        title: String,
        suggestedName: String = "",
        extension: String = "",
        startDir: FsPath? = null,
    ): Outcome<FsPath>
}

/** 选目录失败时用的步骤名。界面直接显示它，所以写成给人看的词。 */
const val STAGE_PICK_DIRECTORY: String = "选目录"

/** 选文件失败时用的步骤名。 */
const val STAGE_PICK_OPEN_FILE: String = "选文件"

/** 选保存位置失败时用的步骤名。 */
const val STAGE_PICK_SAVE_FILE: String = "选保存位置"
