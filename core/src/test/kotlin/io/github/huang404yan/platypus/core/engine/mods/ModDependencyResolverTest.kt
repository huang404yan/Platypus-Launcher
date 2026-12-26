package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ModDependencyResolverTest {

    private fun tempDir(name: String): File =
        Files.createTempDirectory("platypus-deps-" + name).toFile().also { it.deleteOnExit() }

    private fun project(id: String, slug: String, title: String = slug) =
        ModProject(slug = slug, title = title, description = "", author = null, downloads = 0L, projectId = id)

    private fun file(
        slug: String,
        version: String = "1.0",
        deps: List<String> = emptyList(),
        optional: List<String> = emptyList(),
        incompatible: List<String> = emptyList(),
        embedded: List<String> = emptyList(),
    ) =
        ModVersionFile(
            projectSlug = slug,
            versionNumber = version,
            fileName = slug + "-" + version + ".jar",
            url = "https://example.invalid/" + slug + "-" + version + ".jar",
            sha1 = "a".repeat(40),
            size = 10L,
            releaseType = "release",
            requiredDependencies = deps,
            optionalDependencies = optional,
            incompatibleDependencies = incompatible,
            embeddedDependencies = embedded,
        )

    /**
     * 假的 Modrinth。
     *
     * 单个依赖树最多查三四次，用假实现能把「查不到 / 抛异常 / 没适配版本」这些
     * 真实网络里很难稳定复现的分支都测到。
     */
    private class FakeSource(
        private val projects: Map<String, ModProject>,
        private val versions: Map<String, List<ModVersionFile>>,
    ) : ModDependencySource {
        val projectCalls = mutableListOf<List<String>>()
        val versionCalls = mutableListOf<String>()
        var failProjects = false
        var cancelProjects = false
        var failVersionsFor: Set<String> = emptySet()
        var cancelVersionsFor: Set<String> = emptySet()

        override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> {
            projectCalls += ids
            if (cancelProjects) return Outcome.Cancelled
            if (failProjects) return Outcome.Failed(FailureReason("test", "连不上 Modrinth"))
            return Outcome.Ok(projects.filterKeys { it in ids })
        }

        override suspend fun versionsOf(slug: String): Outcome<List<ModVersionFile>> {
            versionCalls += slug
            if (slug in cancelVersionsFor) return Outcome.Cancelled
            if (slug in failVersionsFor) return Outcome.Failed(FailureReason("test", "读 " + slug + " 失败"))
            return Outcome.Ok(versions[slug].orEmpty())
        }
    }

    @Test
    fun `没有前置模组时计划里只有根`() {
        val source = FakeSource(
            projects = mapOf("P1" to project("P1", "sodium", "Sodium")),
            versions = mapOf("sodium" to listOf(file("sodium"))),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium"))),
                source = source,
            )
        }
        assertEquals(1, plan.mods.size)
        assertEquals(0, plan.mods[0].depth)
        assertEquals(0, plan.dependencyCount)
        assertTrue(plan.skipped.isEmpty())
        assertTrue(source.versionCalls.isEmpty(), "根版本已经由调用方挑好，不该再查一次")
    }

    @Test
    fun `一层前置会被展开并挑出可装的文件`() {
        val source = FakeSource(
            projects = mapOf("P1" to project("P1", "sodium"), "P2" to project("P2", "fabric-api", "Fabric API")),
            versions = mapOf(
                "sodium" to listOf(file("sodium", deps = listOf("P2"))),
                "fabric-api" to listOf(file("fabric-api", "0.92.0")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(2, plan.mods.size)
        assertEquals("fabric-api", plan.mods[1].slug)
        assertEquals(1, plan.mods[1].depth)
        assertEquals("0.92.0", plan.mods[1].file.versionNumber)
        assertEquals(listOf("Sodium"), plan.mods[1].requiredBy)
        assertEquals(1, plan.dependencyCount)
    }

    @Test
    fun `前置的前置也会被展开`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "iris"),
                "P2" to project("P2", "sodium", "Sodium"),
                "P3" to project("P3", "fabric-api", "Fabric API"),
            ),
            versions = mapOf(
                "sodium" to listOf(file("sodium", deps = listOf("P3"))),
                "fabric-api" to listOf(file("fabric-api")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "iris", "Iris", file("iris", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(listOf("iris", "sodium", "fabric-api"), plan.mods.map { it.slug })
        assertEquals(listOf(0, 1, 2), plan.mods.map { it.depth })
        assertEquals(listOf("Iris"), plan.mods[1].requiredBy)
        assertEquals(listOf("Sodium"), plan.mods[2].requiredBy)
    }

    @Test
    fun `同一个前置被两个模组需要时只排一次并记下两个来源`() {
        val source = FakeSource(
            projects = mapOf("P2" to project("P2", "fabric-api", "Fabric API")),
            versions = mapOf("fabric-api" to listOf(file("fabric-api"))),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(
                    DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2"))),
                    DependencyRoot("P3", "iris", "Iris", file("iris", deps = listOf("P2"))),
                ),
                source = source,
            )
        }
        assertEquals(listOf("sodium", "iris", "fabric-api"), plan.mods.map { it.slug })
        assertEquals(listOf("Sodium", "Iris"), plan.mods[2].requiredBy)
        assertEquals(1, plan.mods.count { it.slug == "fabric-api" })
    }

    @Test
    fun `依赖成环时能停下来`() {
        // A 依赖 B，B 又依赖 A —— 真实生态里作者互相引用是有的，解不出来不能死循环
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "a-mod", "A"),
                "P2" to project("P2", "b-mod", "B"),
            ),
            versions = mapOf(
                "b-mod" to listOf(file("b-mod", deps = listOf("P1"))),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "a-mod", "A", file("a-mod", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(listOf("a-mod", "b-mod"), plan.mods.map { it.slug })
        assertTrue(source.versionCalls.none { it == "a-mod" }, "根不该被当成依赖再查一遍版本")
    }

    @Test
    fun `已经装过的前置会被跳过并说明原因`() {
        val source = FakeSource(
            projects = mapOf("P2" to project("P2", "fabric-api", "Fabric API")),
            versions = mapOf("fabric-api" to listOf(file("fabric-api"))),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                installedProjectIds = setOf("P2"),
                source = source,
            )
        }
        assertEquals(1, plan.mods.size)
        assertEquals(1, plan.skipped.size)
        assertEquals("Fabric API", plan.skipped[0].title)
        assertTrue(plan.skipped[0].reason.contains("已经装了"), plan.skipped[0].reason)
        assertTrue(source.versionCalls.isEmpty())
    }

    @Test
    fun `查版本抛异常时记下来但不中断整棵树`() {
        val source = FakeSource(
            projects = mapOf(
                "P2" to project("P2", "bad-lib", "Bad"),
                "P3" to project("P3", "good-lib", "Good"),
            ),
            versions = mapOf("good-lib" to listOf(file("good-lib"))),
        )
        source.failVersionsFor = setOf("bad-lib")
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(
                    DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2", "P3"))),
                ),
                source = source,
            )
        }
        assertEquals(listOf("sodium", "good-lib"), plan.mods.map { it.slug })
        assertEquals(1, plan.skipped.size)
        assertTrue(plan.skipped[0].reason.startsWith("查版本失败"), plan.skipped[0].reason)
    }

    @Test
    fun `没有适配版本的前置会进 skipped`() {
        val source = FakeSource(
            projects = mapOf("P2" to project("P2", "old-lib", "Old")),
            versions = emptyMap(),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(1, plan.mods.size)
        assertEquals(1, plan.skipped.size)
        assertTrue(plan.skipped[0].reason.contains("没有适配"), plan.skipped[0].reason)
    }

    @Test
    fun `查不到项目时退回 project_id 当 slug 继续试`() {
        // projects 接口偶尔会漏（比如项目刚被作者删了或刚发布），此时不能直接放弃
        val source = FakeSource(projects = emptyMap(), versions = mapOf("P2" to listOf(file("P2"))))
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(listOf("sodium", "P2"), plan.mods.map { it.slug })
        assertTrue(source.versionCalls.contains("P2"))
    }

    @Test
    fun `项目查询整体失败时不会崩`() {
        val source = FakeSource(
            projects = mapOf("P2" to project("P2", "fabric-api")),
            versions = mapOf("P2" to listOf(file("P2"))),
        )
        source.failProjects = true
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                source = source,
            )
        }
        // 查不到项目名就退回 id，装还是能装
        assertEquals(listOf("sodium", "P2"), plan.mods.map { it.slug })
    }

    @Test
    fun `深度超过上限时停止展开`() {
        val chain = (1..12).map { "P" + it }
        val projects = chain.associateWith { id -> project(id, "mod" + id.drop(1)) }
        val versions = mutableMapOf<String, List<ModVersionFile>>()
        for (i in 1 until chain.size) {
            // modN 依赖 modN+1，一路串下去
            versions["mod" + (i + 1)] = listOf(
                file("mod" + (i + 1), deps = if (i + 2 <= chain.size) listOf("P" + (i + 2)) else emptyList()),
            )
        }
        val source = FakeSource(projects, versions)
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "mod1", "Mod1", file("mod1", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(ModDependencyResolver.MAX_DEPTH + 1, plan.mods.size)
        assertTrue(plan.warnings.any { it.contains("层") }, plan.warnings.toString())
    }

    @Test
    fun `个数超过上限时不再展开`() {
        val ids = (1..80).map { "P" + it }
        val projects = ids.associateWith { id -> project(id, "mod" + id.drop(1)) }
        val versions = ids.drop(1).associate { id -> "mod" + id.drop(1) to listOf(file("mod" + id.drop(1))) }
        val source = FakeSource(projects, versions)
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "mod1", "Mod1", file("mod1", deps = ids.drop(1)))),
                source = source,
            )
        }
        assertTrue(plan.mods.size <= ModDependencyResolver.MAX_MODS, plan.mods.size.toString())
        assertTrue(plan.warnings.any { it.contains("超过") }, plan.warnings.toString())
    }

    @Test
    fun `安装中途失败不影响后面的模组`() {
        val dir = tempDir("install")
        val plan = DependencyPlan(
            mods = listOf(
                PlannedMod("P1", "a", "A", file("a"), 0),
                PlannedMod("P2", "b", "B", file("b"), 1),
                PlannedMod("P3", "c", "C", file("c"), 1),
            ),
        )
        val outcome = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.install(dir.toFsPath(), plan) { mod ->
                if (mod.slug == "b") throw IOException("下载失败：404")
            }
        }
        assertEquals(listOf("a", "c"), outcome.installed.map { it.slug })
        assertEquals(1, outcome.failed.size)
        assertEquals("b", outcome.failed[0].mod.slug)
        assertTrue(outcome.failed[0].reason.contains("404"), outcome.failed[0].reason)
        assertTrue(!outcome.complete)
    }

    @Test
    fun `全部成功时 complete 为真`() {
        val dir = tempDir("install-ok")
        val plan = DependencyPlan(mods = listOf(PlannedMod("P1", "a", "A", file("a"), 0)))
        val outcome = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.install(dir.toFsPath(), plan) { }
        }
        assertEquals(1, outcome.installed.size)
        assertTrue(outcome.complete)
    }

    @Test
    fun `安装时按顺序报进度`() {
        val dir = tempDir("install-steps")
        val steps = mutableListOf<String>()
        val plan = DependencyPlan(
            mods = listOf(
                PlannedMod("P1", "a", "A", file("a"), 0),
                PlannedMod("P2", "b", "B", file("b"), 1),
            ),
        )
        kotlinx.coroutines.runBlocking {
            ModDependencyResolver.install(dir.toFsPath(), plan, onStep = { steps += it }) { }
        }
        assertEquals(2, steps.size)
        assertTrue(steps[0].contains("1/2"), steps[0])
        assertTrue(steps[1].contains("2/2"), steps[1])
    }

    @Test
    fun `空白依赖不会把字符串拼坏`() {
        // 界面上「谁需要它」直接拼在提示行里，空值会变成「（需要：）」
        val plan = DependencyPlan(mods = listOf(PlannedMod("P1", "a", "A", file("a"), 0, emptyList())))
        assertTrue(plan.mods[0].requiredBy.isEmpty())
    }

    @Test
    fun `一串 project_id 能变成挑好文件的根`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "sodium", "Sodium"),
                "P3" to project("P3", "fabric-api", "Fabric API"),
            ),
            versions = mapOf(
                "sodium" to listOf(file("sodium")),
                "fabric-api" to listOf(file("fabric-api")),
            ),
        )
        val (roots, skipped) = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.rootsOf(listOf("P1", "P3"), source)
        }
        assertEquals(listOf("sodium", "fabric-api"), roots.map { it.slug })
        assertEquals(listOf("Sodium", "Fabric API"), roots.map { it.title })
        assertEquals("P1", roots[0].projectId)
        assertEquals("sodium-1.0.jar", roots[0].file.fileName)
        assertTrue(skipped.isEmpty())
    }

    @Test
    fun `查不到项目时退回 project_id 当 slug`() {
        // 依赖表给的是 project_id，但 /project/{id}/version 也认 id，所以查不到元数据也该继续试
        val source = FakeSource(
            projects = emptyMap(),
            versions = mapOf("P9" to listOf(file("P9"))),
        )
        val (roots, skipped) = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.rootsOf(listOf("P9"), source)
        }
        assertEquals(listOf("P9"), roots.map { it.slug })
        assertEquals(listOf("P9"), source.versionCalls)
        assertTrue(skipped.isEmpty())
    }

    @Test
    fun `没有适配版本的根会进 skipped 而不是消失`() {
        val source = FakeSource(
            projects = mapOf("P1" to project("P1", "sodium", "Sodium")),
            versions = emptyMap(),
        )
        val (roots, skipped) = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.rootsOf(listOf("P1"), source)
        }
        assertTrue(roots.isEmpty())
        assertEquals(1, skipped.size)
        assertEquals("Sodium", skipped[0].title)
        assertTrue(skipped[0].reason.contains("没有适配"), skipped[0].reason)
    }

    @Test
    fun `同一个根查版本失败不影响后面那个`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "sodium", "Sodium"),
                "P2" to project("P2", "iris", "Iris"),
            ),
            versions = mapOf("iris" to listOf(file("iris"))),
        )
        source.failVersionsFor = setOf("sodium")
        val (roots, skipped) = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.rootsOf(listOf("P1", "P2"), source)
        }
        assertEquals(listOf("iris"), roots.map { it.slug })
        assertEquals(1, skipped.size)
        assertEquals("Sodium", skipped[0].title)
        assertTrue(skipped[0].reason.contains("查版本失败"), skipped[0].reason)
    }

    @Test
    fun `重复的 project_id 只查一次`() {
        val source = FakeSource(
            projects = mapOf("P1" to project("P1", "sodium", "Sodium")),
            versions = mapOf("sodium" to listOf(file("sodium"))),
        )
        val (roots, _) = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.rootsOf(listOf("P1", " P1 ", "", "P1"), source)
        }
        assertEquals(1, roots.size)
        assertEquals(1, source.versionCalls.size)
    }

    @Test
    fun `空清单不会去联网`() {
        val source = FakeSource(projects = emptyMap(), versions = emptyMap())
        val (roots, skipped) = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.rootsOf(listOf("", "  "), source)
        }
        assertTrue(roots.isEmpty())
        assertTrue(skipped.isEmpty())
        assertTrue(source.projectCalls.isEmpty())
    }

    @Test
    fun `rootsOf 的结果能直接拿去展开依赖树`() {
        // 「装完还缺前置」那条路就是：pendingDeps → rootsOf → solve → install
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "sodium", "Sodium"),
                "P2" to project("P2", "fabric-api", "Fabric API"),
            ),
            versions = mapOf(
                "sodium" to listOf(file("sodium", deps = listOf("P2"))),
                "fabric-api" to listOf(file("fabric-api")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            val (roots, _) = ModDependencyResolver.rootsOf(listOf("P1"), source)
            ModDependencyResolver.solve(roots, source = source)
        }
        assertEquals(listOf("sodium", "fabric-api"), plan.mods.map { it.slug })
        assertEquals(listOf(0, 1), plan.mods.map { it.depth })
        assertEquals(1, plan.dependencyCount)
    }

    @Test
    fun `不兼容声明只提示，既不进计划也不算跳过`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "embeddium", "Embeddium"),
                "P2" to project("P2", "rubidium", "Rubidium"),
            ),
            versions = mapOf("embeddium" to listOf(file("embeddium", incompatible = listOf("P2")))),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "embeddium", "Embeddium", file("embeddium", incompatible = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(1, plan.mods.size, "不兼容的那个不能被排进安装计划")
        assertEquals(emptyList(), plan.skipped, "它不缺，不该占「跳过」的位置")
        assertEquals(1, plan.blocking.size)
        val blocking = plan.blocking.single()
        assertEquals("P2", blocking.projectId)
        assertEquals("Rubidium", blocking.title, "要变成人话，不是一串 id")
        assertEquals(listOf("Embeddium"), blocking.declaredBy)
        assertEquals(false, blocking.present)
        assertEquals(false, blocking.planned)
    }

    @Test
    fun `已经装着的和这次要装的不兼容分开标`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "a", "A"),
                "P2" to project("P2", "b", "B"),
                "P3" to project("P3", "c", "C"),
                "P4" to project("P4", "d", "D"),
            ),
            versions = mapOf(
                "a" to listOf(file("a")),
                "d" to listOf(file("d", deps = listOf("P2"), incompatible = listOf("P3", "P4"))),
            ),
        )
        // A 与 D 都是根，一次展开两棵
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(
                    DependencyRoot("P1", "a", "A", file("a")),
                    DependencyRoot("P4", "d", "D", file("d", deps = listOf("P2"), incompatible = listOf("P3"))),
                ),
                // B 已经装在实例里了
                installedProjectIds = setOf("P2"),
                source = source,
            )
        }
        assertEquals(1, plan.blocking.size, "只有 D 声明了不兼容")
        val blocking = plan.blocking.single()
        assertEquals("P3", blocking.projectId)
        assertEquals(false, blocking.present, "C 没装也不是这次要装的，只是预防性提醒")
        assertEquals(false, blocking.planned)
    }

    @Test
    fun `内嵌依赖只提示不用另装`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "packed", "Packed Mod"),
                "P2" to project("P2", "library", "Some Library"),
            ),
            versions = mapOf("packed" to listOf(file("packed", embedded = listOf("P2")))),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "packed", "Packed Mod", file("packed", embedded = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(1, plan.mods.size, "内置的不装")
        assertEquals(emptyList(), plan.skipped, "内置的不算缺")
        val embedded = plan.embedded.single()
        assertEquals("P2", embedded.projectId)
        assertEquals("Some Library", embedded.title)
        assertEquals(listOf("Packed Mod"), embedded.bundledBy)
        assertEquals(false, embedded.present)
    }

    @Test
    fun `已经单独装了的库又被打包时会被标出来`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "packed", "Packed Mod"),
                "P2" to project("P2", "library", "Some Library"),
            ),
            versions = mapOf("packed" to listOf(file("packed", embedded = listOf("P2")))),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "packed", "Packed Mod", file("packed", embedded = listOf("P2")))),
                installedProjectIds = setOf("P2"),
                source = source,
            )
        }
        assertTrue(plan.embedded.single().present, "它已经在 mods/ 里躺着，跟 jar 内打包的那份重复")
    }

    @Test
    fun `内置的那个如果本来就在必需树里就不再提示`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "a", "A"),
                "P2" to project("P2", "b", "B"),
            ),
            versions = mapOf(
                "a" to listOf(file("a", deps = listOf("P2"), embedded = listOf("P2"))),
                "b" to listOf(file("b")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "a", "A", file("a", deps = listOf("P2"), embedded = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(2, plan.mods.size, "必需树里照常展开")
        assertEquals(emptyList(), plan.embedded, "已经要装了，再写一句「已内置」只会让人以为冲突")
    }

    @Test
    fun `只看一个模组时四类提示都能单独拿到`() {
        val source = FakeSource(
            projects = mapOf(
                "P2" to project("P2", "library", "Library"),
                "P3" to project("P3", "suggested", "Suggested"),
                "P4" to project("P4", "enemy", "Enemy"),
            ),
            versions = mapOf("suggested" to listOf(file("suggested"))),
        )
        val root = file(
            "solo",
            optional = listOf("P3"),
            incompatible = listOf("P4"),
            embedded = listOf("P2"),
        )
        val plan = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.inspectRoot(root = root, title = "Solo", source = source)
        }
        assertEquals(emptyList(), plan.mods, "没有前置时不该凭空造一个安装计划")
        assertEquals(1, plan.optional.size)
        assertEquals("Suggested", plan.optional.single().title)
        assertEquals(1, plan.blocking.size)
        assertEquals("Enemy", plan.blocking.single().title)
        assertEquals(1, plan.embedded.size)
        assertEquals("Library", plan.embedded.single().title)
    }

    @Test
    fun `可选依赖只列出来，不排进安装计划`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "iris", "Iris Shaders"),
                "P2" to project("P2", "sodium", "Sodium"),
            ),
            versions = mapOf(
                "iris" to listOf(file("iris", optional = listOf("P2"))),
                "sodium" to listOf(file("sodium")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            val (roots, _) = ModDependencyResolver.rootsOf(listOf("P1"), source)
            ModDependencyResolver.solve(roots, source = source)
        }
        // mods 里只有根 —— 可选依赖一旦混进来，「一次装齐」会把它一起下掉
        assertEquals(listOf("iris"), plan.mods.map { it.slug })
        assertEquals(listOf("sodium"), plan.optional.map { it.slug })
        assertEquals("Iris Shaders", plan.optional.single().suggestedBy)
        assertEquals("1.0", plan.optional.single().file.versionNumber)
    }

    @Test
    fun `可选依赖不再往下展开`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "iris", "Iris Shaders"),
                "P2" to project("P2", "sodium", "Sodium"),
                "P3" to project("P3", "fabric-api", "Fabric API"),
            ),
            versions = mapOf(
                "iris" to listOf(file("iris", optional = listOf("P2"))),
                "sodium" to listOf(file("sodium", deps = listOf("P3"))),
                "fabric-api" to listOf(file("fabric-api")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            val (roots, _) = ModDependencyResolver.rootsOf(listOf("P1"), source)
            ModDependencyResolver.solve(roots, source = source)
        }
        // 可选依赖自己的前置不跟进来：那等于把「可选」当「必需」用
        assertEquals(listOf("iris"), plan.mods.map { it.slug })
        assertEquals(listOf("sodium"), plan.optional.map { it.slug })
    }

    @Test
    fun `已经在必需树里的可选依赖不再重复列`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "iris", "Iris Shaders"),
                "P2" to project("P2", "sodium", "Sodium"),
            ),
            versions = mapOf(
                "iris" to listOf(file("iris", deps = listOf("P2"), optional = listOf("P2"))),
                "sodium" to listOf(file("sodium")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            val (roots, _) = ModDependencyResolver.rootsOf(listOf("P1"), source)
            ModDependencyResolver.solve(roots, source = source)
        }
        assertEquals(listOf("iris", "sodium"), plan.mods.map { it.slug })
        assertTrue(plan.optional.isEmpty(), "必需树里已经排了，不该再列一遍")
    }

    @Test
    fun `可选依赖查不到版本时静默略过不占跳过区`() {
        val source = FakeSource(
            projects = mapOf("P1" to project("P1", "iris", "Iris Shaders")),
            versions = mapOf("iris" to listOf(file("iris", optional = listOf("P9")))),
        )
        val plan = kotlinx.coroutines.runBlocking {
            val (roots, _) = ModDependencyResolver.rootsOf(listOf("P1"), source)
            ModDependencyResolver.solve(roots, source = source)
        }
        assertEquals(listOf("iris"), plan.mods.map { it.slug })
        assertTrue(plan.optional.isEmpty())
        // 可选依赖本来就能不装，不该占「跳过」的位置让人以为装错了
        assertTrue(plan.skipped.isEmpty())
    }

    @Test
    fun `已经装过的可选依赖不再提示`() {
        val source = FakeSource(
            projects = mapOf(
                "P1" to project("P1", "iris", "Iris Shaders"),
                "P2" to project("P2", "sodium", "Sodium"),
            ),
            versions = mapOf(
                "iris" to listOf(file("iris", optional = listOf("P2"))),
                "sodium" to listOf(file("sodium")),
            ),
        )
        val plan = kotlinx.coroutines.runBlocking {
            val (roots, _) = ModDependencyResolver.rootsOf(listOf("P1"), source)
            ModDependencyResolver.solve(roots, installedProjectIds = setOf("P2"), source = source)
        }
        assertEquals(listOf("iris"), plan.mods.map { it.slug })
        assertTrue(plan.optional.isEmpty(), "已经装了的不该再劝一次")
    }

    @Test
    fun `没有必需前置时也能单独提示可选依赖`() {
        // 「装完一个只标了 optional 的模组」那条路：没有根可展开，但提示不能丢
        val source = FakeSource(
            projects = mapOf("P2" to project("P2", "sodium", "Sodium")),
            versions = mapOf("sodium" to listOf(file("sodium"))),
        )
        val optional = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.suggestOptional("Iris Shaders", listOf("P2"), source)
        }
        assertEquals(listOf("sodium"), optional.map { it.slug })
        assertEquals("Sodium", optional.single().title)
        assertEquals("Iris Shaders", optional.single().suggestedBy)
    }

    @Test
    fun `单独提示可选依赖时也会跳过已经装过的`() {
        val source = FakeSource(
            projects = mapOf("P2" to project("P2", "sodium", "Sodium")),
            versions = mapOf("sodium" to listOf(file("sodium"))),
        )
        val optional = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.suggestOptional(
                rootTitle = "Iris Shaders",
                projectIds = listOf("P2"),
                source = source,
                installedProjectIds = setOf("P2"),
            )
        }
        assertTrue(optional.isEmpty())
    }

    @Test
    fun `单独提示可选依赖时能限个数`() {
        // 一个模组挂四十个可选依赖时，卡片不能撑成一屏
        val ids = (1..40).map { "P" + it }
        val source = FakeSource(
            projects = ids.associateWith { project(it, "mod" + it, "Mod " + it) },
            versions = ids.associate { "mod" + it to listOf(file("mod" + it)) },
        )
        val optional = kotlinx.coroutines.runBlocking {
            ModDependencyResolver.suggestOptional("Root", ids, source)
        }
        assertEquals(ModDependencyResolver.MAX_OPTIONAL, optional.size)
    }

    @Test
    fun `必需树查项目名被取消时原样上抛`() = kotlinx.coroutines.runBlocking {
        val source = FakeSource(projects = emptyMap(), versions = emptyMap()).also { it.cancelProjects = true }
        val thrown = assertFailsWith<CancellationException> {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(UiStringsZhCn.modrinthRequestCancelled, thrown.message)
    }

    @Test
    fun `依赖查询取消沿用传入语言的取消文案`() = kotlinx.coroutines.runBlocking {
        val source = FakeSource(projects = emptyMap(), versions = emptyMap()).also { it.cancelProjects = true }
        val thrown = assertFailsWith<CancellationException> {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                source = source,
                strings = UiStringsEnUs,
            )
        }
        assertEquals(UiStringsEnUs.modrinthRequestCancelled, thrown.message)
    }

    @Test
    fun `冲突声明查项目名被取消时原样上抛`() {
        kotlinx.coroutines.runBlocking {
            val source = FakeSource(projects = emptyMap(), versions = emptyMap()).also { it.cancelProjects = true }
            assertFailsWith<CancellationException> {
                ModDependencyResolver.solve(
                    roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", incompatible = listOf("P9")))),
                    source = source,
                )
            }
        }
    }

    @Test
    fun `内置依赖查项目名被取消时原样上抛`() {
        kotlinx.coroutines.runBlocking {
            val source = FakeSource(projects = emptyMap(), versions = emptyMap()).also { it.cancelProjects = true }
            assertFailsWith<CancellationException> {
                ModDependencyResolver.solve(
                    roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", embedded = listOf("P9")))),
                    source = source,
                )
            }
        }
    }

    @Test
    fun `可选依赖查项目名被取消时原样上抛`() {
        kotlinx.coroutines.runBlocking {
            val source = FakeSource(projects = emptyMap(), versions = emptyMap()).also { it.cancelProjects = true }
            assertFailsWith<CancellationException> {
                ModDependencyResolver.suggestOptional("Root", listOf("P2"), source)
            }
        }
    }

    @Test
    fun `补齐根时项目查询被取消时原样上抛`() {
        kotlinx.coroutines.runBlocking {
            val source = FakeSource(projects = emptyMap(), versions = emptyMap()).also { it.cancelProjects = true }
            assertFailsWith<CancellationException> { ModDependencyResolver.rootsOf(listOf("P2"), source) }
        }
    }

    @Test
    fun `必需树的版本查询被取消时不会记成跳过`() = kotlinx.coroutines.runBlocking {
        val source = FakeSource(
            projects = mapOf("P2" to project("P2", "bad-lib", "Bad")),
            versions = emptyMap(),
        ).also { it.cancelVersionsFor = setOf("bad-lib") }
        val thrown = assertFailsWith<CancellationException> {
            ModDependencyResolver.solve(
                roots = listOf(DependencyRoot("P1", "sodium", "Sodium", file("sodium", deps = listOf("P2")))),
                source = source,
            )
        }
        assertEquals(UiStringsZhCn.modrinthRequestCancelled, thrown.message)
    }

    @Test
    fun `可选依赖查版本被取消时原样上抛`() {
        kotlinx.coroutines.runBlocking {
            val source = FakeSource(
                projects = mapOf("P2" to project("P2", "sodium", "Sodium")),
                versions = emptyMap(),
            ).also { it.cancelVersionsFor = setOf("sodium") }
            assertFailsWith<CancellationException> {
                ModDependencyResolver.suggestOptional("Root", listOf("P2"), source)
            }
        }
    }

    @Test
    fun `补齐根时版本查询被取消时原样上抛`() {
        kotlinx.coroutines.runBlocking {
            val source = FakeSource(
                projects = mapOf("P2" to project("P2", "sodium", "Sodium")),
                versions = emptyMap(),
            ).also { it.cancelVersionsFor = setOf("sodium") }
            assertFailsWith<CancellationException> { ModDependencyResolver.rootsOf(listOf("P2"), source) }
        }
    }

    @Test
    fun `已装查询的哈希阶段被取消不会当成没有 jar`() = kotlinx.coroutines.runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            ModDependencyResolver.installedProjectIdsFor(
                jars = emptyList(),
                hashAll = { throw CancellationException("哈希被取消") },
                postJson = { _, _ -> error("不该走到网络") },
            )
        }
        assertEquals("哈希被取消", thrown.message)
    }

    @Test
    fun `已装查询的哈希阶段普通失败仍降级为空集合`() = kotlinx.coroutines.runBlocking {
        val ids = ModDependencyResolver.installedProjectIdsFor(
            jars = emptyList(),
            hashAll = { throw IOException("读不了 jar") },
            postJson = { _, _ -> error("不该走到网络") },
        )
        assertTrue(ids.isEmpty())
    }

    @Test
    fun `已装查询的反查阶段被取消不会当成没有已装`() = kotlinx.coroutines.runBlocking {
        val thrown = assertFailsWith<CancellationException> {
            ModDependencyResolver.installedProjectIdsFor(
                jars = emptyList(),
                hashAll = { listOf(local("a.jar", "abc")) },
                postJson = { _, _ -> throw CancellationException("反查被取消") },
            )
        }
        assertEquals("反查被取消", thrown.message)
    }

    @Test
    fun `已装查询的反查阶段普通失败仍降级为空集合`() = kotlinx.coroutines.runBlocking {
        val ids = ModDependencyResolver.installedProjectIdsFor(
            jars = emptyList(),
            hashAll = { listOf(local("a.jar", "abc")) },
            postJson = { _, _ -> throw IOException("反查失败") },
        )
        assertTrue(ids.isEmpty())
    }

    @Test
    fun `已装查询正常路径返回反查命中的项目`() = kotlinx.coroutines.runBlocking {
        val ids = ModDependencyResolver.installedProjectIdsFor(
            jars = emptyList(),
            hashAll = { listOf(local("a.jar", "abc")) },
            postJson = { _, _ ->
                "{\"abc\":{\"project_id\":\"proj1\",\"version_number\":\"1.0\"," +
                    "\"files\":[{\"primary\":true,\"filename\":\"a.jar\"}]}}"
            },
        )
        assertEquals(setOf("proj1"), ids)
    }

    private fun local(name: String, sha: String) = LocalModFile(name, fsPathOf(name), sha)
}
