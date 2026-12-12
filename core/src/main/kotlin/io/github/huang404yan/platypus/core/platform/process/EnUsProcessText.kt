package io.github.huang404yan.platypus.core.platform.process

import io.github.huang404yan.platypus.core.contract.process.ProcessText

/** 英文那一份。由端上在语言生效处经 [ProcessTextProvider.install] 装上。 */
object EnUsProcessText : ProcessText {

    override val stageStartProcess: String = "Start the program"

    override val stageRunProcess: String = "Run the program"

    override val noCommand: String = "There is no command to run"

    override fun workingDirMissing(path: String): String = "The working folder does not exist: " + path

    override val workingDirMissingHint: String = "The folder may have been deleted or moved."

    override fun startFailed(detail: String): String = "Could not start it: " + detail

    override val startFailedHint: String =
        "Check that the file is still there and is allowed to run; an antivirus block looks like this too."

    override fun runTimeout(duration: String): String =
        "It did not finish within " + duration + " and was stopped."

    override val runTimeoutHint: String =
        "Check whether it is waiting for a confirmation on screen, or try another network."

    override fun durationMinutes(minutes: Long): String = minutes.toString() + " min"

    override fun durationSeconds(seconds: Long): String = seconds.toString() + " s"
}
