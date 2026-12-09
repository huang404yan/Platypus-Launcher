package io.github.huang404yan.platypus.core.engine.runtime

import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.runtime.JavaDiagnosis.Level
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Java 环境诊断的判据。
 *
 * 每条用例都对着一种真实会遇到的坏状态：装了两份却都在、路径被挪走、32 位 Java 塞进 64 位系统、
 * 实例要 Java 21 而本机只有 17。诊断页要做的就是把这些当场说清楚。
 */
class JavaDiagnosisTest {

    private val never: (String) -> Boolean = { false }
    private val always: (String) -> Boolean = { true }

    private fun runtime(
        major: Int,
        path: String = "C:/java/bin/java.exe",
        managed: Boolean = false,
        bits: Int? = 64,
    ): JavaRuntime = JavaRuntime(path = path, majorVersion = major, bits = bits, managed = managed)

    @Test
    fun emptyListIsAProblem() {
        val report = JavaDiagnosis.inspect(emptyList(), exists = never)
        assertEquals(1, report.findings.size)
        assertEquals(Level.PROBLEM, report.findings.first().level)
        assertTrue(report.findings.first().title.contains("一个"))
        assertFalse(report.healthy)
    }

    @Test
    fun healthyRuntimeProducesOneOkLine() {
        val report = JavaDiagnosis.inspect(listOf(runtime(21)), exists = always, hostArch = "amd64")
        assertEquals(1, report.findings.size)
        assertEquals(Level.OK, report.findings.first().level)
        assertEquals("没发现问题。", report.headline())
        assertTrue(report.healthy)
    }

    @Test
    fun missingFileIsAProblemAndSkipsTheRest() {
        val report = JavaDiagnosis.inspect(listOf(runtime(21)), exists = never, hostArch = "amd64")
        assertEquals(1, report.findings.size)
        assertEquals(Level.PROBLEM, report.findings.first().level)
        assertTrue(report.findings.first().title.contains("指不到文件"))
    }

    @Test
    fun managedButOutsideTheManagedRootIsAWarning() {
        val root = FsPath("D:/launcher/java")
        val report = JavaDiagnosis.inspect(
            listOf(runtime(21, path = "C:/other/bin/java.exe", managed = true)),
            runtimeRoots = listOf(root),
            exists = always,
            hostArch = "amd64",
        )
        assertEquals(1, report.findings.size)
        assertEquals(Level.WARN, report.findings.first().level)
        assertTrue(report.findings.first().title.contains("托管"))
    }

    @Test
    fun managedInsideTheManagedRootIsQuiet() {
        val root = FsPath("D:/launcher/java")
        val path = root.child("jdk21").child("bin").child("java.exe").text
        val report = JavaDiagnosis.inspect(
            listOf(runtime(21, path = path, managed = true)),
            runtimeRoots = listOf(root),
            exists = always,
            hostArch = "amd64",
        )
        assertEquals(1, report.findings.size)
        assertEquals(Level.OK, report.findings.first().level)
    }

    @Test
    fun bitnessMismatchIsAWarning() {
        val report = JavaDiagnosis.inspect(
            listOf(runtime(21, bits = 32)),
            exists = always,
            hostArch = "amd64",
        )
        assertEquals(1, report.findings.size)
        assertEquals(Level.WARN, report.findings.first().level)
        assertTrue(report.findings.first().title.contains("32 位"))
    }

    @Test
    fun blankHostArchSkipsTheBitnessCheck() {
        val report = JavaDiagnosis.inspect(listOf(runtime(21, bits = 32)), exists = always)
        assertEquals(1, report.findings.size)
        assertEquals(Level.OK, report.findings.first().level)
    }

    @Test
    fun eachMissingRequiredMajorIsReportedSeparately() {
        val report = JavaDiagnosis.inspect(
            listOf(runtime(17)),
            requiredMajors = listOf(17, 21, 21, 8),
            exists = always,
            hostArch = "amd64",
        )
        val titles = report.findings.filter { it.level == Level.PROBLEM }.map { it.title }
        assertEquals(2, titles.size)
        assertTrue(titles.contains("缺少 Java 21"))
        assertTrue(titles.contains("缺少 Java 8"))
    }

    @Test
    fun duplicatedMajorIsSaidOutLoud() {
        val report = JavaDiagnosis.inspect(
            listOf(runtime(21, path = "C:/a/bin/java.exe"), runtime(21, path = "C:/b/bin/java.exe")),
            exists = always,
            hostArch = "amd64",
        )
        val ok = report.findings.filter { it.level == Level.OK }
        assertEquals(1, ok.size)
        assertTrue(ok.first().title.contains("2 份"))
    }

    @Test
    fun problemsComeBeforeWarningsAndOk() {
        val report = JavaDiagnosis.inspect(
            listOf(runtime(17, bits = 32), runtime(21, path = "C:/gone/bin/java.exe")),
            requiredMajors = listOf(8),
            exists = { it != "C:/gone/bin/java.exe" },
            hostArch = "amd64",
        )
        val levels = report.findings.map { it.level }
        assertEquals(levels.sortedByDescending { it.ordinal }, levels)
        assertEquals(Level.PROBLEM, levels.first())
    }

    @Test
    fun headlineCountsProblemsNotWarnings() {
        val report = JavaDiagnosis.inspect(
            listOf(runtime(17, bits = 32)),
            requiredMajors = listOf(21),
            exists = always,
            hostArch = "amd64",
        )
        assertEquals("有 1 个问题要先解决。", report.headline())
        assertEquals(1, report.warnings.size)
        assertEquals(1, report.problems.size)
    }

    @Test
    fun nonPositiveRequiredMajorIsIgnored() {
        val report = JavaDiagnosis.inspect(
            listOf(runtime(21)),
            requiredMajors = listOf(0, -1),
            exists = always,
            hostArch = "amd64",
        )
        assertEquals(1, report.findings.size)
        assertEquals(Level.OK, report.findings.first().level)
    }
}
