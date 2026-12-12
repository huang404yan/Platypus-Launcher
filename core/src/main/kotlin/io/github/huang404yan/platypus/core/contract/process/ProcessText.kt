package io.github.huang404yan.platypus.core.contract.process

/**
 * 起进程与等进程失败时说给用户听的话。
 *
 * 为什么单独一份、而不是直接用 `UiStrings`：`platform/` 层不能 import `engine/`
 * （docs/67 §1.6 边界铁律）。所以这里只留一份纯数据契约，具体是中文还是英文由端上注入。
 *
 * 默认是中文，见 [io.github.huang404yan.platypus.core.platform.process.ZhCnProcessText]
 * 与 [io.github.huang404yan.platypus.core.platform.process.ProcessTextProvider]。
 */
interface ProcessText {

    /** 起不来时用的步骤名。界面直接显示它，所以写成给人看的词。 */
    val stageStartProcess: String

    /** 命令跑完但超时、或中途被强杀时用的步骤名。 */
    val stageRunProcess: String

    /** 收到一条空命令。 */
    val noCommand: String

    /** 指定的工作目录不存在。 */
    fun workingDirMissing(path: String): String

    val workingDirMissingHint: String

    /** 进程起不来。[detail] 是系统原话或异常类名。 */
    fun startFailed(detail: String): String

    val startFailedHint: String

    /** 等超时了，已经强制结束。[duration] 是 [durationMinutes] 或 [durationSeconds] 的结果。 */
    fun runTimeout(duration: String): String

    val runTimeoutHint: String

    fun durationMinutes(minutes: Long): String

    fun durationSeconds(seconds: Long): String
}
