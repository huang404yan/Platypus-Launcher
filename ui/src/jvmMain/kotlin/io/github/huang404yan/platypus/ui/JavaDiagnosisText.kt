package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.runtime.JavaDiagnosis

/**
 * 诊断卡上那句计数：问题几条、提醒几处、正常几条。
 *
 * 单独抽出来是为了能被单测覆盖 —— 这句话是用户扫一眼就下判断的地方，
 * 少报一类（比如只报问题不报提醒）会让人以为「没有红字就万事大吉」。
 */
internal fun javaDiagnosisCounts(
    report: JavaDiagnosis.Report,
    strings: UiStrings = UiStringsZhCn,
): String = strings.javaCounts(
    problems = report.findings.count { it.level == JavaDiagnosis.Level.PROBLEM },
    warnings = report.findings.count { it.level == JavaDiagnosis.Level.WARN },
    ok = report.findings.count { it.level == JavaDiagnosis.Level.OK },
)
