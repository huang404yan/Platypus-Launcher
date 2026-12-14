package io.github.huang404yan.platypus.core.engine.task

import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 任务种类在界面上的名字。
 *
 * 只在调用方没给标题时兜底（[TaskKind] 要进日志，名字不能跟着语言走）。
 * 枚举构造参数带不了默认值，所以语种只能在调用时现取，与 InstallStep / LauncherTheme 同一个先例。
 */
fun TaskKind.labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
    TaskKind.ONE_CLICK -> strings.taskKindOneClick
    TaskKind.MODPACK -> strings.taskKindModpack
    TaskKind.SERVER -> strings.taskKindServer
    TaskKind.JAVA -> strings.taskKindJava
    TaskKind.GRAPHICS -> strings.taskKindGraphics
    TaskKind.INSTANCE_COPY -> strings.taskKindInstanceCopy
    TaskKind.OTHER -> strings.taskKindOther
}
