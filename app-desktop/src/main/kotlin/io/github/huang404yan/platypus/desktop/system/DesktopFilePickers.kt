package io.github.huang404yan.platypus.desktop.system

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.system.FilePickers
import io.github.huang404yan.platypus.core.contract.system.STAGE_PICK_DIRECTORY
import io.github.huang404yan.platypus.core.contract.system.STAGE_PICK_OPEN_FILE
import io.github.huang404yan.platypus.core.contract.system.STAGE_PICK_SAVE_FILE
import io.github.huang404yan.platypus.core.contract.system.ShellText
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.platform.system.ShellTextProvider
import java.io.File
import javax.swing.JFileChooser
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * 桌面端的文件选择器：一律用 Swing 的 [JFileChooser]。
 *
 * 为什么不用 AWT 的 FileDialog：它在 Windows 上只能选文件、不能选目录
 * （选目录要先选到目录里某个文件再回退一层，反人类），也不能设默认文件名 ——
 * 导出整合包时，建议名就得另找地方塞。它唯一的优点是「看着像系统原生」，
 * 代价是中文系统上按钮也是英文（FileDialog 不吃 UIManager 的外观）。
 *
 * 改造前这两条路各走一半：选目录、选文件用 JFileChooser，选整合包用 FileDialog。
 * 于是同一件事弹出两种窗口 —— 一个中文按钮，一个英文按钮。用户不会知道那是两个
 * 组件，只会觉得「工具在某些地方是半成品」。现在统一到 JFileChooser。
 *
 * 每次弹窗前都重设一次外观：UIManager.setLookAndFeel 是进程级设置，而
 * [io.github.huang404yan.platypus.desktop.Tray] 也往 UIManager 里塞菜单缩进默认值
 * （那份实现里有注释说明为什么）。两边共用同一张全局表，这里重设一次即可 ——
 * 托盘那边每次弹菜单前都会重新压一遍，不怕被这里覆盖。
 *
 * 失败只有一种来源：这台机器弹不出对话框（无头环境、极端精简的运行时）。那种情况
 * 下构造或显示都会抛，折成 [Outcome.Failed]，界面说一句「路径直接填」就让用户手输
 * —— 输入框一直都在。用户点取消不是失败，是 [Outcome.Cancelled]。
 */
class DesktopFilePickers : FilePickers {

    /** 话术跟着界面语言走，不跟这个对象走 —— 它由 DesktopServices 在建界面之前就造好。 */
    private val wording: ShellText get() = ShellTextProvider.text

    override fun pickDirectory(title: String, initial: String?): Outcome<FsPath> =
        show(STAGE_PICK_DIRECTORY, title) { chooser ->
            chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            chooser.isAcceptAllFileFilterUsed = false
            // 输入框里的文字可能是空的、可能带引号（从文件管理器复制来的路径常带），
            // 也可能指向一个已经被删掉的目录 —— 三种都不该让对话框打不开。
            val start = initial?.trim()?.trim(QUOTE)?.takeIf { it.isNotBlank() }?.let(::File)
            if (start != null) {
                // 指向已有目录就从那里开始；指向的是文件时退到它的父目录。
                val dir = if (start.isDirectory) start else start.parentFile
                if (dir != null && dir.isDirectory) chooser.currentDirectory = dir
            }
            chooser.showDialog(null, wording.pickDirectoryConfirm)
        }

    override fun pickOpenFile(title: String, extensions: List<String>, startDir: FsPath?): Outcome<FsPath> =
        show(STAGE_PICK_OPEN_FILE, title) { chooser ->
            chooser.fileSelectionMode = JFileChooser.FILES_ONLY
            chooser.isAcceptAllFileFilterUsed = true
            applyFilter(chooser, extensions)
            moveTo(chooser, startDir)
            chooser.showOpenDialog(null)
        }

    override fun pickSaveFile(
        title: String,
        suggestedName: String,
        extension: String,
        startDir: FsPath?,
    ): Outcome<FsPath> =
        show(STAGE_PICK_SAVE_FILE, title) { chooser ->
            chooser.fileSelectionMode = JFileChooser.FILES_ONLY
            chooser.isAcceptAllFileFilterUsed = true
            applyFilter(chooser, if (extension.isBlank()) emptyList() else listOf(extension))
            moveTo(chooser, startDir)
            // 建议名只影响文件名本身；目录仍由 startDir 决定，
            // 用户最好能看到自己上次存到哪儿。
            if (suggestedName.isNotBlank()) chooser.selectedFile = File(suggestedName)
            chooser.showSaveDialog(null)
        }

    /** 统一的「建、配、显示、折成结果」流程。configure 返回 JFileChooser 的选择结果。 */
    private fun show(stage: String, title: String, configure: (JFileChooser) -> Int): Outcome<FsPath> =
        try {
            runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
            val chooser = JFileChooser()
            chooser.dialogTitle = title
            val choice = configure(chooser)
            if (choice != JFileChooser.APPROVE_OPTION) {
                Outcome.Cancelled
            } else {
                val picked = chooser.selectedFile
                if (picked == null) {
                    Outcome.Failed(
                        FailureReason(
                            stage = stage,
                            message = wording.noPath,
                            hint = wording.noPathHint,
                        ),
                    )
                } else {
                    Outcome.Ok(picked.toFsPath())
                }
            }
        } catch (e: Exception) {
            // 这里就是这条链路的异常边界：Swing 在建窗口这一步抛什么都可能
            // （HeadlessException / UnsupportedOperationException / SecurityException，
            // 以及某些桌面环境下缺类），调用点不该逐层去认。
            Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = wording.pickerUnavailable(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = wording.pickerUnavailableHint,
                ),
            )
        }

    private fun applyFilter(chooser: JFileChooser, extensions: List<String>) {
        val clean = extensions.map { it.trim().removePrefix(".") }.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        val label = wording.filterLabel(clean.joinToString(" / ") { it.uppercase() })
        chooser.fileFilter = FileNameExtensionFilter(label, *clean.toTypedArray())
    }

    private fun moveTo(chooser: JFileChooser, startDir: FsPath?) {
        if (startDir == null) return
        val dir = startDir.toFile()
        if (dir.isDirectory) chooser.currentDirectory = dir
    }

    private companion object {
        /** 从文件管理器复制来的路径常带一层引号，去掉它才认得。 */
        val QUOTE: Char = 34.toChar()
    }
}
