package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.mod.ModProject
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ModUpdateUiOrderTest {
    private fun entry(name: String) = ModEntry(fileName = name, path = name, sizeBytes = 1L)
    private fun update(name: String, current: String? = "1.0", latest: String? = "2.0"): ModUpdateResult {
        val lookup = current?.let { ModVersionLookup(sha1 = "sha-$name", projectId = "p-$name", versionNumber = it, fileName = name) }
        val file = latest?.let { ModVersionFile(projectSlug = "p-$name", versionNumber = it, fileName = "new-$name", url = "https://example.invalid/$name") }
        return ModUpdateResult(fileName = name, sha1 = "sha-$name", lookup = lookup, latest = file, project = ModProject(slug = "p-$name", title = name))
    }

    @Test
    fun `待更新项稳定置顶且其他状态保持原相对顺序`() {
        val entries = listOf(entry("a.jar"), entry("b.jar"), entry("c.jar"), entry("d.jar"), entry("e.jar"), entry("f.jar"))
        val updates = listOf(
            update("a.jar", current = "2.0", latest = "2.0"),
            update("b.jar"),
            update("c.jar", latest = null),
            update("d.jar", current = null),
            update("e.jar"),
            update("f.jar", latest = null),
        )
        val ordered = ModUpdateHistory.prioritizeUpdatable(entries, updates)
        assertEquals(listOf("b.jar", "e.jar", "a.jar", "c.jar", "d.jar", "f.jar"), ordered.map { it.fileName })
        assertEquals(setOf("b.jar", "e.jar"), ModUpdateHistory.updatableFiles(updates))
    }

    @Test
    fun `没有更新清单或没有可更新项时顺序不变`() {
        val entries = listOf(entry("a.jar"), entry("b.jar"))
        assertSame(entries, ModUpdateHistory.prioritizeUpdatable(entries, emptyList()))
        val none = listOf(update("a.jar", current = "2.0", latest = "2.0"), update("b.jar", latest = null))
        assertEquals(entries, ModUpdateHistory.prioritizeUpdatable(entries, none))
    }

    @Test
    fun `冲突涉及文件包含已发生冲突两端但不把未安装的潜在目标标进去`() {
        val present = ModConflict("embeddium.jar", "Embeddium", "rubidium", otherFile = "rubidium.jar", otherTitle = "Rubidium")
        val potential = ModConflict("old-mod.jar", "Old", "something", otherFile = null, otherTitle = "Something")
        val report = ModConflictReport(conflicts = listOf(present, potential, present.copy(sourceFile = "other.jar")), scanned = 3, recognized = 3)
        assertEquals(setOf("embeddium.jar", "rubidium.jar", "old-mod.jar", "other.jar"), ModConflictChecker.involvedFiles(report))
    }
}
