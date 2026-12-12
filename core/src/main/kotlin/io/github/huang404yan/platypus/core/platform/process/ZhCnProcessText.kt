package io.github.huang404yan.platypus.core.platform.process

import io.github.huang404yan.platypus.core.contract.process.ProcessText

/** 中文那一份。也是 [ProcessTextProvider] 在端上装之前用的默认值。 */
object ZhCnProcessText : ProcessText {

    override val stageStartProcess: String = "启动外部程序"

    override val stageRunProcess: String = "运行外部程序"

    override val noCommand: String = "没有可执行的命令"

    override fun workingDirMissing(path: String): String = "工作目录不存在：" + path

    override val workingDirMissingHint: String = "这个目录可能被删了，或者换了位置。"

    override fun startFailed(detail: String): String = "起不来：" + detail

    override val startFailedHint: String = "确认这个文件还在、有执行权限；被杀毒软件拦下也会是这样。"

    override fun runTimeout(duration: String): String =
        "超过 " + duration + "没跑完，已强制结束。"

    override val runTimeoutHint: String = "先确认它是不是在等一个界面上的确认，或者干脆换个网络再试。"

    override fun durationMinutes(minutes: Long): String = minutes.toString() + " 分钟"

    override fun durationSeconds(seconds: Long): String = seconds.toString() + " 秒"
}
