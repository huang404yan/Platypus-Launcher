package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.runtime.JavaDiagnosis
import io.github.huang404yan.platypus.core.engine.runtime.JavaDiagnosis.Finding
import io.github.huang404yan.platypus.core.engine.runtime.JavaDiagnosis.Level
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 诊断卡那句计数的口径。
 *
 * 三档都要报：只报问题的话，一条「位数不对」的提醒会被当成没事，用户接着去查别的地方。
 */
class JavaDiagnosisTextTest {

    private fun report(vararg levels: Level): JavaDiagnosis.Report =
        JavaDiagnosis.Report(levels.map { Finding(it, "t", "d") })

    @Test
    fun countsAllThreeLevels() {
        val text = javaDiagnosisCounts(report(Level.PROBLEM, Level.WARN, Level.OK, Level.OK))
        assertEquals("问题 1 · 提醒 1 · 正常 2", text)
    }

    @Test
    fun zeroLevelsAreNotPrinted() {
        assertEquals("正常 1", javaDiagnosisCounts(report(Level.OK)))
        assertEquals("问题 1", javaDiagnosisCounts(report(Level.PROBLEM)))
        assertEquals("提醒 2", javaDiagnosisCounts(report(Level.WARN, Level.WARN)))
    }

    @Test
    fun emptyReportSaysSo() {
        assertEquals("还没探测到任何 Java。", javaDiagnosisCounts(JavaDiagnosis.Report(emptyList())))
    }

    @Test
    fun problemComesFirst() {
        val text = javaDiagnosisCounts(report(Level.OK, Level.WARN, Level.PROBLEM))
        assertEquals("问题 1 · 提醒 1 · 正常 1", text)
    }
}
