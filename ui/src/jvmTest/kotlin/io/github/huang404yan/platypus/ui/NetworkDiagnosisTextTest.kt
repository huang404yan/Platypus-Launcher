package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.net.HostResolution
import io.github.huang404yan.platypus.core.contract.net.ProxyInfo
import io.github.huang404yan.platypus.core.engine.diagnosis.NetworkDiagnosis
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NetworkDiagnosisTextTest {

    private fun report(
        resolutions: List<HostResolution> = listOf(HostResolution("a.com", listOf("1.2.3.4"), 20L)),
        proxy: ProxyInfo = ProxyInfo(ProxyInfo.Kind.DIRECT),
        dnsHosts: List<String> = emptyList(),
    ) = NetworkDiagnosis.inspect(resolutions, proxy, dnsHosts)

    @Test
    fun countsAllThreeLevels() {
        val r = report(
            resolutions = listOf(
                HostResolution("a.com", listOf("1.2.3.4"), 20L),
                HostResolution("b.com", emptyList(), 0L),
            ),
            proxy = ProxyInfo(ProxyInfo.Kind.HTTP, "127.0.0.1:7890"),
        )
        val text = networkDiagnosisCounts(r)
        assertTrue(text.contains("问题 1"), text)
        assertTrue(text.contains("提醒 1"), text)
        assertTrue(text.contains("正常 1"), text)
    }

    @Test
    fun zeroLevelsAreNotPrinted() {
        val text = networkDiagnosisCounts(report())
        assertTrue(!text.contains("问题"), text)
        assertTrue(!text.contains("提醒"), text)
        assertEquals("正常 2", text)
    }

    @Test
    fun nothingMeasuredSaysSo() {
        val r = report(resolutions = emptyList())
        assertEquals("还没测过。", networkDiagnosisCounts(r))
    }

    @Test
    fun linesAreEmptyWhenNothingWasMeasured() {
        assertTrue(networkDiagnosisLines(report(resolutions = emptyList())).isEmpty())
    }

    @Test
    fun linesStartWithOneSummaryLineThenEachFinding() {
        val r = report()
        val lines = networkDiagnosisLines(r)
        assertEquals("网络：正常", lines.first())
        assertEquals(1 + r.findings.size, lines.size)
        assertTrue(lines[1].startsWith("网络 · "))
    }

    @Test
    fun summaryLineSaysHowManyProblems() {
        val r = report(
            resolutions = listOf(
                HostResolution("a.com", listOf("1.2.3.4"), 20L),
                HostResolution("b.com", emptyList(), 0L),
            ),
        )
        assertEquals("网络：有 1 个问题", networkDiagnosisLines(r).first())
    }

    @Test
    fun levelNamesAreStableChinese() {
        assertEquals("问题", levelText(NetworkDiagnosis.Level.PROBLEM))
        assertEquals("提醒", levelText(NetworkDiagnosis.Level.WARN))
        assertEquals("正常", levelText(NetworkDiagnosis.Level.OK))
    }

    @Test
    fun englishUsesItsOwnSeparatorsAndPlurals() {
        val r = report(
            resolutions = listOf(
                HostResolution("a.com", listOf("1.2.3.4"), 20L),
                HostResolution("b.com", emptyList(), 0L),
                HostResolution("c.com", emptyList(), 0L),
            ),
        )
        assertEquals("2 problems · 2 passing checks", networkDiagnosisCounts(r, UiStringsEnUs))
        val lines = networkDiagnosisLines(r, UiStringsEnUs)
        assertEquals("Network: 2 problems", lines.first())
        assertTrue(lines[1].contains(" · ") , lines[1])
        assertEquals("Problem", levelText(NetworkDiagnosis.Level.PROBLEM, UiStringsEnUs))
        assertEquals("OK", levelText(NetworkDiagnosis.Level.OK, UiStringsEnUs))
        assertEquals("2 passing checks", networkDiagnosisCounts(report(), UiStringsEnUs))
        assertEquals("Not tested yet.", networkDiagnosisCounts(report(resolutions = emptyList()), UiStringsEnUs))
    }
}