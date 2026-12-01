package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.runtime.JavaDiagnosis

/**
 * 诊断卡上那句计数：问题几条、提醒几处、正常几条。
 *
 * 单独抽出来是为了能被单测覆盖 —— 这句话是用户扫一眼就下判断的地方，
 * 少报一类（比如只报问题不报提醒）会让人以为「没有红字就万事大吉」。
 */
internal fun javaDiagnosisCounts(report: JavaDiagnosis.Report): String {
    val parts = mutableListOf<String>()
    val problems = report.findings.count { it.level == JavaDiagnosis.Level.PROBLEM }
    val warnings = report.findings.count { it.level == JavaDiagnosis.Level.WARN }
    val ok = report.findings.count { it.level == JavaDiagnosis.Level.OK }
    if (problems > 0) parts += "问题 " + problems
    if (warnings > 0) parts += "提醒 " + warnings
    if (ok > 0) parts += "正常 " + ok
    if (parts.isEmpty()) return "还没探测到任何 Java。"
    return parts.joinToString(" · ")
}
