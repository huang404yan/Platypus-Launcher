package io.github.huang404yan.platypus.launcher.preview

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiagnosticTaskFailuresTest {

    @Test
    fun emptySaysNone() {
        val section = taskFailureSection(emptyList(), UiStringsZhCn)
        assertEquals("最近任务失败", section.title)
        assertEquals(1, section.rows.size)
        assertEquals("无", section.rows.single().value)
    }

    @Test
    fun listsNewestFirstWithStageMessageCauseAndHint() {
        val section = taskFailureSection(
            listOf(
                TaskFailure(
                    kind = TaskKind.JAVA,
                    title = "Java 21",
                    stage = "下载",
                    message = "连不上",
                    cause = "java.net.SocketTimeoutException: Read timed out",
                    hint = "检查网络后重试",
                    atMillis = 1_700_000_000_000L,
                ),
                TaskFailure(kind = TaskKind.GRAPHICS, title = "渲染器", stage = "安装", message = "缺文件"),
            ),
            UiStringsZhCn,
        )
        assertEquals(2, section.rows.size)
        assertTrue(section.rows[0].label.contains("渲染器"), section.rows[0].label)
        assertTrue(section.rows[0].label.contains("安装"), section.rows[0].label)
        val older = section.rows[1]
        assertTrue(older.label.contains("Java 21"), older.label)
        assertTrue(older.label.contains("下载"), older.label)
        assertEquals("连不上 · java.net.SocketTimeoutException: Read timed out · 检查网络后重试", older.value)
    }

    @Test
    fun englishUsesEnglishSectionAndLabels() {
        val section = taskFailureSection(
            listOf(
                TaskFailure(
                    kind = TaskKind.JAVA,
                    title = "Pack",
                    stage = "Install",
                    message = "boom",
                    atMillis = 1_700_000_000_000L,
                ),
            ),
            UiStringsEnUs,
        )
        assertEquals("Recent task failures", section.title)
        assertTrue(section.rows.single().label.contains("Java"), section.rows.single().label)
        assertTrue(section.rows.single().label.contains("Pack"), section.rows.single().label)
    }

    @Test
    fun toTextIncludesTaskFailureSection() {
        val section = taskFailureSection(
            listOf(
                TaskFailure(
                    kind = TaskKind.JAVA,
                    title = "Java 21",
                    stage = "下载",
                    message = "连不上",
                    atMillis = 1_700_000_000_000L,
                ),
            ),
            UiStringsZhCn,
        )
        val text = Diagnostics.toText(listOf(section), UiStringsZhCn)
        assertTrue(text.contains("[最近任务失败]"), text)
        assertTrue(text.contains("Java 21"), text)
        assertTrue(text.contains("连不上"), text)
    }

    @Test
    fun freshFailuresReplaceStaleSectionAtCopyTime() {
        val stale = DiagnosticSection(stringsTitle(), listOf(DiagnosticRow(stringsTitle(), "无")))
        val other = DiagnosticSection("App", listOf(DiagnosticRow("version", "1")))
        val failure = TaskFailure(
            kind = TaskKind.JAVA,
            title = "Java 21",
            stage = "下载",
            message = "连不上",
            atMillis = 1_700_000_000_000L,
        )
        val fresh = withFreshTaskFailures(listOf(other, stale), listOf(failure), UiStringsZhCn)
        assertEquals(listOf("App", "最近任务失败"), fresh.map { it.title })
        assertTrue(fresh[1].rows.any { it.value.contains("连不上") }, fresh[1].rows.toString())
        assertTrue(fresh[1].rows.none { it.value == "无" }, fresh[1].rows.toString())
    }

    @Test
    fun freshFailuresAppendSectionWhenOldSnapshotHadNone() {
        val other = DiagnosticSection("App", listOf(DiagnosticRow("version", "1")))
        val fresh = withFreshTaskFailures(listOf(other), emptyList(), UiStringsZhCn)
        assertEquals(listOf("App", "最近任务失败"), fresh.map { it.title })
        assertEquals("无", fresh[1].rows.single().value)
    }

    private fun stringsTitle(): String = UiStringsZhCn.androidDiagSectionTaskFailures
}
