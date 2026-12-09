package io.github.huang404yan.platypus.core.engine.diagnosis

import io.github.huang404yan.platypus.core.contract.net.HostResolution
import io.github.huang404yan.platypus.core.contract.net.ProxyInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NetworkDiagnosisTest {

    private fun ok(host: String, millis: Long = 20L) =
        HostResolution(host, listOf("1.2.3.4", "5.6.7.8"), millis)

    private fun bad(host: String) = HostResolution(host, emptyList(), 0L)

    private fun direct() = ProxyInfo(ProxyInfo.Kind.DIRECT)

    @Test
    fun nothingTestedGivesNoFindings() {
        val report = NetworkDiagnosis.inspect(emptyList(), direct())
        assertEquals(0, report.findings.size)
        assertTrue(report.healthy)
        assertEquals("还没测过，先点一下开始诊断。", report.headline())
    }

    @Test
    fun oneResolvedHostAndDirectProxyAreBothOk() {
        val report = NetworkDiagnosis.inspect(listOf(ok("a.com")), direct())
        assertEquals(2, report.findings.size)
        assertEquals(0, report.problems.size)
        assertEquals(0, report.warnings.size)
        assertEquals("网络这块没问题。", report.headline())
    }

    @Test
    fun allHostsFailingIsOneProblemNotThree() {
        val report = NetworkDiagnosis.inspect(
            listOf(bad("a.com"), bad("b.com")),
            direct(),
        )
        assertEquals(1, report.problems.size)
        assertEquals("所有域名都解析不出来", report.problems.first().title)
        // 两个失败域名各补一句「和其它域名一起失败的」，不再各报一条问题。
        assertEquals(2, report.warnings.size)
        assertFalse(report.healthy)
    }

    @Test
    fun partialFailureNamesTheOneThatFailed() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com"), bad("b.com")),
            direct(),
        )
        assertEquals(1, report.problems.size)
        assertEquals("b.com 解析不出来", report.problems.first().title)
        assertTrue(report.problems.first().detail.contains("别的域名能解析"))
    }

    @Test
    fun resolvedHostsAreListedWithAddressCount() {
        val report = NetworkDiagnosis.inspect(listOf(ok("a.com")), direct())
        val line = report.findings.first { it.level == NetworkDiagnosis.Level.OK }
        assertEquals("a.com 解析到 2 个地址", line.title)
        assertTrue(line.detail.contains("1.2.3.4"))
        assertTrue(line.detail.contains("20"))
    }

    @Test
    fun slowResolveIsAWarning() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com", millis = NetworkDiagnosis.SLOW_RESOLVE_MILLIS + 1)),
            direct(),
        )
        assertTrue(report.warnings.any { it.title.contains("解析偏慢") })
    }

    @Test
    fun exactlyAtTheThresholdIsNotSlow() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com", millis = NetworkDiagnosis.SLOW_RESOLVE_MILLIS)),
            direct(),
        )
        assertEquals(0, report.warnings.size)
    }

    @Test
    fun httpProxyIsAWarningThatNamesTheAddress() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com")),
            ProxyInfo(ProxyInfo.Kind.HTTP, "127.0.0.1:7890"),
        )
        val line = report.warnings.single()
        assertTrue(line.title.contains("127.0.0.1:7890"))
        assertTrue(line.title.contains("代理"))
    }

    @Test
    fun socksProxyIsAlsoAWarning() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com")),
            ProxyInfo(ProxyInfo.Kind.SOCKS, "127.0.0.1:1080"),
        )
        assertEquals(1, report.warnings.size)
    }

    @Test
    fun unknownProxyIsAWarningEvenWithNoAddress() {
        val report = NetworkDiagnosis.inspect(listOf(ok("a.com")), ProxyInfo(ProxyInfo.Kind.UNKNOWN))
        assertEquals("代理设置读不出来", report.warnings.single().title)
    }

    @Test
    fun untestedHostsAreCounted() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com")),
            direct(),
            dnsHosts = listOf("a.com", "b.com", "c.com"),
        )
        val line = report.warnings.single()
        assertEquals("有 2 个域名没测到", line.title)
        assertTrue(line.detail.contains("b.com"))
        assertTrue(line.detail.contains("c.com"))
    }

    @Test
    fun problemsComeBeforeWarningsAndOk() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com"), bad("b.com")),
            ProxyInfo(ProxyInfo.Kind.HTTP, "127.0.0.1:7890"),
        )
        val levels = report.findings.map { it.level }
        assertEquals(NetworkDiagnosis.Level.PROBLEM, levels.first())
        assertEquals(NetworkDiagnosis.Level.OK, levels.last())
    }

    @Test
    fun headlineCountsProblemsNotWarnings() {
        val report = NetworkDiagnosis.inspect(
            listOf(ok("a.com"), bad("b.com")),
            direct(),
        )
        assertEquals("有 1 个问题要先解决。", report.headline())
    }

    @Test
    fun defaultHostsAreTheThreeDownloadPaths() {
        assertEquals(3, NetworkDiagnosis.DEFAULT_HOSTS.size)
        assertTrue(NetworkDiagnosis.DEFAULT_HOSTS.contains("piston-meta.mojang.com"))
    }
}