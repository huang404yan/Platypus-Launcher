package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.diagnosis.NetworkDiagnosis
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 网络诊断卡片标题下面那行计数。
 *
 * 与 Java 诊断那张卡同一套写法：三档各数一遍，只把非零的拼出来，中间用「·」隔开。
 * 一个都还没测时不给「0 · 0 · 0」这种空壳，直接说还没测过 —— 那句话要和
 * [NetworkDiagnosis.Report.headline] 一致，不然卡片上会出现两种说法。
 */
internal fun networkDiagnosisCounts(
    report: NetworkDiagnosis.Report,
    strings: UiStrings = UiStringsZhCn,
): String {
    if (report.findings.isEmpty()) return strings[UiText.NET_COUNTS_UNTESTED]
    val ok = report.findings.count { it.level == NetworkDiagnosis.Level.OK }
    return strings.networkCounts(report.problems.size, report.warnings.size, ok)
}

/**
 * 把诊断结果摊成可以贴出去的行。
 *
 * 「复制诊断信息」那段文字里要塞的正是这几行：用户来问「为什么下载不动」时，
 * 别人看到「piston-meta 解析到 2 个地址 · 走了 1200 毫秒」「请求会走系统代理 127.0.0.1:7890」
 * 就能直接指出问题，不用再问一轮。
 *
 * 没测过时返回空列表而不是一行「还没测」：那段文字是给别人看的，
 * 没测过就不该出现网络这一节。
 */
internal fun networkDiagnosisLines(
    report: NetworkDiagnosis.Report,
    strings: UiStrings = UiStringsZhCn,
): List<String> {
    if (report.findings.isEmpty()) return emptyList()
    val out = mutableListOf(
        strings.networkLinesHeader(strings.networkLineLabel(report.problems.size, report.warnings.size)),
    )
    report.findings.forEach { finding ->
        out += strings.networkFindingLine(levelText(finding.level, strings), finding.title, finding.detail)
    }
    return out
}

/** 三档的名字。界面与诊断文本共用，避免一处写「问题」一处写「错误」。 */
internal fun levelText(
    level: NetworkDiagnosis.Level,
    strings: UiStrings = UiStringsZhCn,
): String = strings[when (level) {
    NetworkDiagnosis.Level.PROBLEM -> UiText.NET_LEVEL_PROBLEM
    NetworkDiagnosis.Level.WARN -> UiText.NET_LEVEL_WARN
    NetworkDiagnosis.Level.OK -> UiText.NET_LEVEL_OK
}]
