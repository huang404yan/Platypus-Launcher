package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.InstalledModFile
import io.github.huang404yan.platypus.core.contract.mod.ModInstallFailure
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModInstallRequest
import io.github.huang404yan.platypus.core.contract.mod.ModInstallResult
import io.github.huang404yan.platypus.core.contract.mod.ModInstaller
import io.github.huang404yan.platypus.core.contract.mod.ModProject
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.engine.download.DownloadFailure
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.Downloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModQuickFixTest {

    private lateinit var root: File

    @BeforeTest
    fun setUp() {
        root = Files.createTempDirectory("platypus-quickfix-").toFile()
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun conflict(
        sourceFile: String = "embeddium.jar",
        sourceTitle: String = "Embeddium",
        otherFile: String? = "rubidium.jar",
        otherTitle: String? = "Rubidium",
        mutual: Boolean = false,
    ) = ModConflict(
        sourceFile = sourceFile,
        sourceTitle = sourceTitle,
        otherProjectId = "4ZqxOvjD",
        otherFile = otherFile,
        otherTitle = otherTitle,
        mutual = mutual,
    )

    private fun file(
        slug: String,
        version: String = "1.0",
        deps: List<String> = emptyList(),
        sha1: String? = "a".repeat(40),
    ) = ModVersionFile(
        projectSlug = slug,
        versionNumber = version,
        fileName = slug + "-" + version + ".jar",
        url = "https://example.invalid/" + slug + "-" + version + ".jar",
        sha1 = sha1,
        size = 10L,
        releaseType = "release",
        requiredDependencies = deps,
    )

    private fun project(id: String, slug: String, title: String = slug) =
        ModProject(slug = slug, title = title, description = "", author = null, downloads = 0L, projectId = id)

    private class FakeDependencySource(
        private val projects: Map<String, ModProject> = emptyMap(),
        private val versions: Map<String, List<ModVersionFile>> = emptyMap(),
        private val versionsOutcome: Outcome<List<ModVersionFile>>? = null,
        private val slugAliases: Map<String, String> = emptyMap(),
    ) : ModDependencySource {
        val projectCalls = mutableListOf<List<String>>()
        val versionCalls = mutableListOf<String>()

        override suspend fun resolveSlug(modId: String): String = slugAliases[modId] ?: modId

        override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> {
            projectCalls += ids
            return Outcome.Ok(projects.filterKeys { it in ids })
        }

        override suspend fun versionsOf(slug: String): Outcome<List<ModVersionFile>> {
            versionCalls += slug
            versionsOutcome?.let { return it }
            return Outcome.Ok(versions[slug].orEmpty())
        }
    }

    private class DummyModSource : ModSource {
        override suspend fun search(query: ModQuery) = Outcome.Ok(emptyList<ModProject>())
        override suspend fun versionsOf(slug: String, gameVersion: String?, loader: LoaderKind) =
            Outcome.Ok(emptyList<ModVersionFile>())
        override suspend fun projects(ids: List<String>) = Outcome.Ok(emptyMap<String, ModProject>())
    }

    private class RecordingInstaller(
        private val failSlugs: Set<String> = emptySet(),
        private val failedResults: Map<String, String> = emptyMap(),
    ) : ModInstaller {
        val requests = mutableListOf<ModInstallRequest>()

        override suspend fun install(
            request: ModInstallRequest,
            onProgress: (ModInstallProgress) -> Unit,
        ): Outcome<ModInstallResult> {
            requests += request
            val file = request.files.single()
            val slug = file.projectSlug
            val failedReason = failedResults[slug]
            if (failedReason != null) {
                return Outcome.Ok(
                    ModInstallResult(
                        installed = emptyList(),
                        failed = listOf(ModInstallFailure(slug, file.fileName, failedReason)),
                    ),
                )
            }
            if (slug in failSlugs) {
                return Outcome.Ok(
                    ModInstallResult(
                        installed = emptyList(),
                        failed = listOf(ModInstallFailure(slug, file.fileName, "下载失败：404")),
                    ),
                )
            }
            return Outcome.Ok(
                ModInstallResult(
                    installed = listOf(InstalledModFile(slug, file.fileName, file.versionNumber, "/mods/" + file.fileName)),
                ),
            )
        }
    }

    private class FakeDownloader(
        private val body: String = "jar-bytes",
        private val failure: String? = null,
    ) : Downloader {
        val requested = mutableListOf<DownloadItem>()

        override suspend fun download(
            items: List<DownloadItem>,
            onProgress: (DownloadProgress) -> Unit,
        ): DownloadReport {
            requested += items
            if (failure != null) {
                return DownloadReport(succeeded = 0, failures = items.map { DownloadFailure(it, failure) })
            }
            for (item in items) {
                File(item.target).apply { parentFile?.mkdirs() }.writeText(body)
            }
            return DownloadReport(succeeded = items.size, failures = emptyList())
        }
    }

    private fun installFlow(installer: ModInstaller) =
        ModInstallFlow(preferences = DownloadPreferences(), source = DummyModSource(), installer = installer)

    private fun ok(result: Outcome<MissingDependenciesFix>): MissingDependenciesFix {
        val value = (result as? Outcome.Ok)?.value
        assertNotNull(value, "期望 Ok，实际是 " + result)
        return value
    }

    @Test
    fun `停用选项只给两边都装着的冲突并按各自名字命名`() {
        val options = ModQuickFix.disableOptions(conflict(mutual = true))
        assertEquals(2, options.size)
        assertEquals("embeddium.jar", options[0].fileName)
        assertEquals("Embeddium", options[0].title)
        assertEquals("rubidium.jar", options[1].fileName)
        assertEquals("Rubidium", options[1].title)
    }

    @Test
    fun `作者点名但对面没装时不给停用选项`() {
        val options = ModQuickFix.disableOptions(conflict(otherFile = null, otherTitle = "Rubidium"))
        assertTrue(options.isEmpty(), "没装的一侧没有能停用的文件，不该出按钮：" + options)
    }

    @Test
    fun `对面没有显示名时按钮退回文件名，同一文件只出一次`() {
        val noTitle = ModQuickFix.disableOptions(conflict(otherTitle = ""))
        assertEquals("rubidium.jar", noTitle[1].title)

        val same = ModQuickFix.disableOptions(conflict(sourceFile = "same.jar", otherFile = "same.jar"))
        assertEquals(listOf("same.jar"), same.map { it.fileName })
    }

    @Test
    fun `停用冲突一侧把 jar 改名为 disabled 且内容不变`() {
        val dir = File(root, "mods").apply { mkdirs() }
        val jar = File(dir, "embeddium.jar").apply { writeText("原始字节") }
        val option = ModQuickFix.disableOptions(conflict()).first()

        val done = ModQuickFix.disableConflict(dir.toFsPath(), option, UiStringsZhCn)

        assertTrue(done is Outcome.Ok, "停用失败：$done")
        assertTrue(!jar.exists(), "原名不该再留着")
        val disabled = File(dir, "embeddium.jar.disabled")
        assertTrue(disabled.isFile, "应改名为 .jar.disabled")
        assertEquals("原始字节", disabled.readText(), "内容不能变")
    }

    /** 造一个带 fabric.mod.json 的真 zip：enableOptionFor 要从里面读元数据，普通文本文件读不出。 */
    private fun writeJar(file: File, vararg entries: Pair<String, String>): File {
        file.parentFile?.mkdirs()
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return file
    }

    private fun fabricJson(id: String, name: String? = null): String =
        buildString {
            append("{\"schemaVersion\":1,\"id\":\"")
            append(id)
            append("\"")
            if (name != null) {
                append(",\"name\":\"")
                append(name)
                append("\"")
            }
            append("}")
        }

    private fun missingDependencyIssue(dependencyId: String) = ModCompatibilityIssue(
        kind = ModCompatibilityIssueKind.MISSING_DEPENDENCY,
        requiredByModId = "iris",
        requiredByTitle = "Iris",
        requiredByFile = "iris-1.8.0.jar",
        dependencyId = dependencyId,
        requiredRange = ">=0.5.0",
    )

    @Test
    fun `enableOptionFor 命中停用的前置并忽略依赖 id 大小写`() {
        val modsDir = File(root, "mods-hit").apply { mkdirs() }
        writeJar(File(modsDir, "sodium-0.5.13.jar.disabled"), "fabric.mod.json" to fabricJson("sodium", "Sodium"))

        val option = ModQuickFix.enableOptionFor(modsDir.toFsPath(), missingDependencyIssue("Sodium"))

        assertNotNull(option, "前置只是被停用了，应给出「启用它」选项")
        assertEquals("sodium-0.5.13.jar.disabled", option.fileName)
        assertEquals("Sodium", option.title)
    }

    @Test
    fun `enableOptionFor 真没装或版本不匹配时返回 null`() {
        val modsDir = File(root, "mods-miss").apply { mkdirs() }
        writeJar(File(modsDir, "sodium-0.5.13.jar.disabled"), "fabric.mod.json" to fabricJson("sodium", "Sodium"))

        assertNull(ModQuickFix.enableOptionFor(modsDir.toFsPath(), missingDependencyIssue("not-installed")))

        val mismatch = missingDependencyIssue("sodium").copy(
            kind = ModCompatibilityIssueKind.VERSION_MISMATCH,
            installedVersion = "0.4.0",
        )
        assertNull(ModQuickFix.enableOptionFor(modsDir.toFsPath(), mismatch))
    }

    @Test
    fun `enableDisabled 把停用的前置改回 jar 且 scan 能看到它`() {
        val modsDir = File(root, "mods-enable").apply { mkdirs() }
        val disabled = writeJar(File(modsDir, "sodium-0.5.13.jar.disabled"), "fabric.mod.json" to fabricJson("sodium", "Sodium"))

        val done = ModQuickFix.enableDisabled(modsDir.toFsPath(), "sodium-0.5.13.jar.disabled", UiStringsZhCn)

        assertTrue(done is Outcome.Ok, "启用失败：$done")
        assertTrue(File(modsDir, "sodium-0.5.13.jar").isFile, "启用后 .jar 要在原位")
        assertFalse(disabled.isFile, "停用名不该再留着")
        assertTrue(ModCompatibility.scan(modsDir.toFsPath()).any { it.modId == "sodium" }, "启用后 scan 要认得出它")
    }

    @Test
    fun `停用冲突一侧时目标名已存在则失败且两份文件都保留`() {
        val dir = File(root, "mods").apply { mkdirs() }
        val jar = File(dir, "embeddium.jar").apply { writeText("启用中的") }
        val disabled = File(dir, "embeddium.jar.disabled").apply { writeText("已经停用的另一份") }
        val option = ModQuickFix.disableOptions(conflict()).first()

        val done = ModQuickFix.disableConflict(dir.toFsPath(), option, UiStringsZhCn)

        assertTrue(done is Outcome.Failed, "目标已存在时必须失败：$done")
        assertEquals("启用中的", jar.readText())
        assertEquals("已经停用的另一份", disabled.readText())
    }

    @Test
    fun `补装前置按 rootsOf solve install 的顺序展开整棵树`() = runBlocking<Unit> {
        val source = FakeDependencySource(
            projects = mapOf(
                "P1" to project("P1", "sodium", "Sodium"),
                "P2" to project("P2", "fabric-api", "Fabric API"),
            ),
            versions = mapOf(
                "sodium" to listOf(file("sodium", deps = listOf("P2"))),
                "fabric-api" to listOf(file("fabric-api")),
            ),
        )
        val installer = RecordingInstaller()
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("P1"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { emptySet() },
                source = source,
                flow = installFlow(installer),
            ),
        )

        assertEquals(listOf("sodium", "fabric-api"), fix.plan.mods.map { it.slug })
        assertEquals(listOf(0, 1), fix.plan.mods.map { it.depth })
        assertContentEquals(
            listOf("sodium-1.0.jar", "fabric-api-1.0.jar"),
            installer.requests.map { it.files.single().fileName },
        )
        assertEquals(listOf("sodium", "fabric-api"), fix.installed.map { it.slug })
        assertTrue(fix.failed.isEmpty())
        assertTrue(fix.skipped.isEmpty())
    }

    @Test
    fun `补装前置时已经装过的传递前置跳过不再装`() = runBlocking<Unit> {
        val source = FakeDependencySource(
            projects = mapOf(
                "P1" to project("P1", "sodium", "Sodium"),
                "P2" to project("P2", "fabric-api", "Fabric API"),
            ),
            versions = mapOf(
                "sodium" to listOf(file("sodium", deps = listOf("P2"))),
                "fabric-api" to listOf(file("fabric-api")),
            ),
        )
        val installer = RecordingInstaller()
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("P1"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { setOf("P2") },
                source = source,
                flow = installFlow(installer),
            ),
        )

        assertEquals(listOf("sodium"), fix.plan.mods.map { it.slug })
        assertEquals(listOf("sodium-1.0.jar"), installer.requests.map { it.files.single().fileName })
        assertEquals(listOf("P2"), fix.skipped.map { it.projectId })
        assertEquals(UiStringsZhCn.modsDepAlreadyInstalled(), fix.skipped.single().reason)
    }

    @Test
    fun `根本身已经在已装集合里时不再重复装`() = runBlocking<Unit> {
        val source = FakeDependencySource(
            projects = mapOf("P1" to project("P1", "sodium", "Sodium")),
            versions = mapOf("sodium" to listOf(file("sodium"))),
        )
        val installer = RecordingInstaller()
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("P1"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { setOf("P1") },
                source = source,
                flow = installFlow(installer),
            ),
        )

        assertTrue(fix.plan.mods.isEmpty())
        assertNull(fix.install, "没有可装的项时不该走安装流程")
        assertTrue(installer.requests.isEmpty())
        assertEquals(UiStringsZhCn.modsDepAlreadyInstalled(), fix.skipped.single().reason)
    }

    @Test
    fun `下载失败的项如实记进 failed 且不连累后面的前置`() = runBlocking<Unit> {
        val source = FakeDependencySource(
            projects = mapOf(
                "P1" to project("P1", "sodium", "Sodium"),
                "P2" to project("P2", "fabric-api", "Fabric API"),
            ),
            versions = mapOf(
                "sodium" to listOf(file("sodium", deps = listOf("P2"))),
                "fabric-api" to listOf(file("fabric-api")),
            ),
        )
        val installer = RecordingInstaller(failedResults = mapOf("sodium" to "连接被重置"))
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("P1"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { emptySet() },
                source = source,
                flow = installFlow(installer),
            ),
        )

        assertEquals(listOf("fabric-api"), fix.installed.map { it.slug })
        assertEquals(listOf("sodium"), fix.failed.map { it.mod.slug })
        assertEquals("连接被重置", fix.failed.single().reason)
        assertEquals(2, installer.requests.size, "前面失败不该拦住后面的前置")
    }

    @Test
    fun `同名且内容一致的文件已在 mods 里时不重下并算补装成功`() = runBlocking<Unit> {
        val instanceDir = File(root, "instance").apply { mkdirs() }
        val mods = File(instanceDir, "mods").apply { mkdirs() }
        File(mods, "sodium-1.0.jar").writeText("已存在的同内容")
        val source = FakeDependencySource(
            projects = mapOf("P1" to project("P1", "sodium", "Sodium")),
            versions = mapOf("sodium" to listOf(file("sodium", version = "1.0", sha1 = "abc123"))),
        )
        val downloader = FakeDownloader()
        val engine = ModInstallEngine(
            preferences = DownloadPreferences(),
            downloader = downloader,
            hashOf = { "abc123" },
            dirOf = { dir -> fsPathOf(dir.path) },
        )
        val gameDir = instanceDir.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("P1"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { emptySet() },
                source = source,
                flow = ModInstallFlow(preferences = DownloadPreferences(), source = DummyModSource(), installer = engine),
            ),
        )

        assertTrue(downloader.requested.isEmpty(), "同名同内容不该重下")
        assertEquals(listOf("sodium"), fix.installed.map { it.slug })
        assertTrue(fix.failed.isEmpty())
        assertEquals("已存在的同内容", File(mods, "sodium-1.0.jar").readText())
    }

    @Test
    fun `ModInstallFlow 下载失败时不会把该项记成补装成功`() = runBlocking<Unit> {
        val instanceDir = File(root, "instance").apply { mkdirs() }
        val source = FakeDependencySource(
            projects = mapOf("P1" to project("P1", "sodium", "Sodium")),
            versions = mapOf("sodium" to listOf(file("sodium", sha1 = "abc123"))),
        )
        val engine = ModInstallEngine(
            preferences = DownloadPreferences(),
            downloader = FakeDownloader(failure = "连接被重置"),
            hashOf = { "abc123" },
            dirOf = { dir -> fsPathOf(dir.path) },
        )

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = instanceDir.toFsPath(),
                dependencyIds = listOf("P1"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { emptySet() },
                source = source,
                flow = ModInstallFlow(preferences = DownloadPreferences(), source = DummyModSource(), installer = engine),
            ),
        )

        assertTrue(fix.installed.isEmpty(), "下载失败不能算装上")
        assertEquals(listOf("sodium"), fix.failed.map { it.mod.slug })
        assertTrue(fix.failed.single().reason.contains("连接被重置"), fix.failed.single().reason)
    }

    @Test
    fun `补装前置查不到适配版本时把原因写进 skipped`() = runBlocking<Unit> {
        val source = FakeDependencySource(versions = emptyMap())
        val installer = RecordingInstaller()
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("ghost"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { emptySet() },
                source = source,
                flow = installFlow(installer),
            ),
        )

        assertTrue(fix.plan.mods.isEmpty())
        assertNull(fix.install)
        assertTrue(installer.requests.isEmpty())
        assertEquals(UiStringsZhCn.modsDepNoMatchingFile(), fix.skipped.single().reason)
    }

    @Test
    fun `缺前置的 modId 与 slug 不同时先解析到项目 slug 再展开`() = runBlocking<Unit> {
        val source = FakeDependencySource(
            projects = mapOf("P1" to project("P1", "architectury-api", "Architectury API")),
            versions = mapOf("architectury-api" to listOf(file("architectury-api"))),
            slugAliases = mapOf("architectury" to "architectury-api"),
        )
        val installer = RecordingInstaller()
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("architectury"),
                gameVersion = "1.20.1",
                loader = LoaderKind.FABRIC,
                installedProjectIds = { emptySet() },
                source = source,
                flow = installFlow(installer),
            ),
        )

        assertEquals(listOf("architectury-api"), source.versionCalls)
        assertEquals(listOf("architectury-api"), fix.plan.mods.map { it.slug })
        assertEquals(listOf("architectury-api-1.0.jar"), installer.requests.map { it.files.single().fileName })
    }

    @Test
    fun `Modrinth 来源把与 slug 不同的 modId 解析到唯一前缀项目，查不到则原样返回`() = runBlocking<Unit> {
        val source = object : ModSource {
            override suspend fun search(query: ModQuery): Outcome<List<ModProject>> = Outcome.Ok(
                listOf(
                    project("arch", "architectury-api", "Architectury API"),
                    project("other", "other-mod", "Other"),
                ),
            )
            override suspend fun versionsOf(slug: String, gameVersion: String?, loader: LoaderKind) =
                Outcome.Ok(emptyList<ModVersionFile>())
            override suspend fun projects(ids: List<String>) = Outcome.Ok(emptyMap<String, ModProject>())
        }
        val resolver = ModrinthDependencySource("1.20.1", LoaderKind.FABRIC, source)

        assertEquals("architectury-api", resolver.resolveSlug("architectury"))
        assertEquals("architectury-api", resolver.resolveSlug("architectury-api"))
        assertEquals("unknown-mod", resolver.resolveSlug("unknown-mod"))
    }

    @Test
    fun `补装前置的依赖查询被取消时原样上抛`() {
        runBlocking<Unit> {
            val source = FakeDependencySource(versionsOutcome = Outcome.Cancelled)
            val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()
            val thrown = assertFailsWith<CancellationException> {
                ModQuickFix.installMissing(
                    gameDir = gameDir,
                    dependencyIds = listOf("sodium"),
                    gameVersion = "1.20.1",
                    loader = LoaderKind.FABRIC,
                    installedProjectIds = { emptySet() },
                    source = source,
                    flow = installFlow(RecordingInstaller()),
                )
            }
            assertEquals(UiStringsZhCn.modrinthRequestCancelled, thrown.message)
        }
    }

    @Test
    fun `空的前置清单不发请求也不安装`() = runBlocking<Unit> {
        val source = FakeDependencySource()
        val installer = RecordingInstaller()
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()

        val fix = ok(
            ModQuickFix.installMissing(
                gameDir = gameDir,
                dependencyIds = listOf("", "   "),
                gameVersion = null,
                loader = LoaderKind.VANILLA,
                installedProjectIds = { error("空清单不该去查已装") },
                source = source,
                flow = installFlow(installer),
            ),
        )

        assertTrue(fix.plan.mods.isEmpty())
        assertTrue(fix.skipped.isEmpty())
        assertTrue(fix.install == null)
        assertTrue(source.projectCalls.isEmpty())
        assertTrue(source.versionCalls.isEmpty())
        assertTrue(installer.requests.isEmpty())
    }

    @Test
    fun `补装前置的普通异常收成 Failed 并带上阶段`() = runBlocking<Unit> {
        val gameDir = File(root, "instance").apply { mkdirs() }.toFsPath()
        val done = ModQuickFix.installMissing(
            gameDir = gameDir,
            dependencyIds = listOf("sodium"),
            gameVersion = "1.20.1",
            loader = LoaderKind.FABRIC,
            installedProjectIds = { throw IllegalStateException("已装清单读不出来") },
            source = FakeDependencySource(),
            flow = installFlow(RecordingInstaller()),
        )
        val failed = assertIs<Outcome.Failed>(done)
        assertEquals("mod-missing-install", failed.reason.stage)
        assertEquals("已装清单读不出来", failed.reason.message)
    }

    @Test
    fun `describeFix 用当前语言分别列出装上的、失败的与跳过的`() {
        val installed = PlannedMod("P1", "sodium", "Sodium", file("sodium"), 0)
        val missing = PlannedMod("P2", "fabric-api", "Fabric API", file("fabric-api"), 1)
        val plan = DependencyPlan(mods = listOf(installed, missing))
        val fix = MissingDependenciesFix(
            plan = plan,
            skipped = listOf(SkippedDependency("P9", "Lithium", "Lithium 已装过")),
            install = DependencyInstallOutcome(
                plan = plan,
                installed = listOf(installed),
                failed = listOf(FailedMod(missing, "连接被重置")),
            ),
        )

        val zh = ModQuickFix.describeFix(fix, UiStringsZhCn)
        assertTrue(zh.contains(UiStringsZhCn.modsDepsInstalled(1, "Sodium")), zh)
        assertTrue(zh.contains(UiStringsZhCn.modsDepsInstallFailed("Fabric API — 连接被重置")), zh)
        assertTrue(zh.contains(UiStringsZhCn.modMissingSkipped("Lithium 已装过")), zh)

        val en = ModQuickFix.describeFix(fix, UiStringsEnUs)
        assertTrue(en.contains("Installed 1: Sodium."), en)
        assertTrue(en.contains("Installing dependencies failed: Fabric API — 连接被重置"), en)
        assertTrue(en.contains("Skipped: Lithium 已装过"), en)
    }

    @Test
    fun `新增冲突与补装文案中英文齐全`() {
        assertEquals("停用 Embeddium", UiStringsZhCn.modConflictDisable("Embeddium"))
        assertEquals("Disable Embeddium", UiStringsEnUs.modConflictDisable("Embeddium"))
        assertTrue(UiStringsZhCn.modConflictDisableFailed("Embeddium", "文件被占用").contains("停用 Embeddium 失败"))
        assertTrue(UiStringsEnUs.modConflictDisableFailed("Embeddium", "busy").contains("Could not disable Embeddium"))
        assertEquals("补装前置", UiStringsZhCn[UiText.MOD_LAUNCH_INSTALL_MISSING])
        assertEquals("Install dependencies", UiStringsEnUs[UiText.MOD_LAUNCH_INSTALL_MISSING])
        assertEquals("跳过：Lithium 已装过", UiStringsZhCn.modMissingSkipped("Lithium 已装过"))
        assertEquals("Skipped: already installed", UiStringsEnUs.modMissingSkipped("already installed"))
    }

    @Test
    fun `版本不符升级把旧版停用并装上满足范围的最新版本`() = runBlocking<Unit> {
        val gameDir = File(root, "instance-upgrade").apply { mkdirs() }
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        writeJar(
            File(modsDir, "simplebedrockmodel-2.0.0.jar"),
            "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"name\":\"Simple Bedrock Model\",\"version\":\"2.0.0\"}",
        )
        val source = FakeDependencySource(
            versions = mapOf(
                "simplebedrockmodel" to listOf(
                    file("simplebedrockmodel", version = "2.5.1"),
                    file("simplebedrockmodel", version = "2.4.0"),
                ),
            ),
        )
        val installer = object : ModInstaller {
            val requests = mutableListOf<ModInstallRequest>()
            override suspend fun install(
                request: ModInstallRequest,
                onProgress: (ModInstallProgress) -> Unit,
            ): Outcome<ModInstallResult> {
                requests += request
                val f = request.files.single()
                writeJar(
                    File(modsDir, f.fileName),
                    "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"version\":\"" + f.versionNumber + "\"}",
                )
                return Outcome.Ok(
                    ModInstallResult(
                        installed = listOf(InstalledModFile(f.projectSlug, f.fileName, f.versionNumber, "/mods/" + f.fileName)),
                    ),
                )
            }
        }

        val done = ModQuickFix.upgradeDependency(
            gameDir = gameDir.toFsPath(),
            dependencyId = "simplebedrockmodel",
            requiredRange = "[2.5.1,)",
            gameVersion = "1.20.1",
            loader = LoaderKind.FABRIC,
            instanceDir = gameDir.absolutePath,
            source = source,
            flow = installFlow(installer),
        )

        val record = (done as? Outcome.Ok<ModUpdateRecord>)?.value
        assertNotNull(record, "期望 Ok，实际是 " + done)
        assertEquals("2.5.1", record.toVersion)
        assertEquals("simplebedrockmodel-2.5.1.jar", record.toFile)
        assertTrue(File(modsDir, "simplebedrockmodel-2.5.1.jar").isFile, "新版要落盘")
        assertTrue(File(modsDir, "simplebedrockmodel-2.0.0.jar.disabled").isFile, "旧版要停用而不是删掉")
        assertEquals("2.5.1", ModCompatibility.scan(modsDir.toFsPath()).single().version)
    }

    @Test
    fun `版本不符升级没有满足范围的候选时失败且旧版原样保留`() = runBlocking<Unit> {
        val gameDir = File(root, "instance-upgrade-none").apply { mkdirs() }
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        writeJar(
            File(modsDir, "simplebedrockmodel-2.0.0.jar"),
            "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"version\":\"2.0.0\"}",
        )
        val source = FakeDependencySource(
            versions = mapOf(
                "simplebedrockmodel" to listOf(file("simplebedrockmodel", version = "2.4.0")),
            ),
        )
        val installer = RecordingInstaller()

        val done = ModQuickFix.upgradeDependency(
            gameDir = gameDir.toFsPath(),
            dependencyId = "simplebedrockmodel",
            requiredRange = "[2.5.1,)",
            gameVersion = "1.20.1",
            loader = LoaderKind.FABRIC,
            instanceDir = gameDir.absolutePath,
            source = source,
            flow = installFlow(installer),
        )

        assertTrue(done is Outcome.Failed, "没有满足范围的版本时应失败：" + done)
        assertTrue(File(modsDir, "simplebedrockmodel-2.0.0.jar").isFile, "旧版要原样保留")
        assertTrue(installer.requests.isEmpty(), "失败前不该下载任何东西")
    }

    @Test
    fun `版本不符升级详细结果在无满足范围时给出可用版本与下载页`() = runBlocking<Unit> {
        val gameDir = File(root, "instance-upgrade-offer").apply { mkdirs() }
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        writeJar(
            File(modsDir, "simplebedrockmodel-2.0.0.jar"),
            "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"name\":\"Simple Bedrock Model\",\"version\":\"2.0.0\"}",
        )
        val source = FakeDependencySource(
            versions = mapOf(
                "simplebedrockmodel" to listOf(
                    file("simplebedrockmodel", version = "2.4.0"),
                    file("simplebedrockmodel", version = "2.3.1", sha1 = null),
                ),
            ),
        )
        val installer = RecordingInstaller()

        val done = ModQuickFix.upgradeDependencyDetailed(
            gameDir = gameDir.toFsPath(),
            dependencyId = "simplebedrockmodel",
            requiredRange = "[2.5.1,)",
            gameVersion = "1.20.1",
            loader = LoaderKind.FABRIC,
            instanceDir = gameDir.absolutePath,
            source = source,
            flow = installFlow(installer),
        )

        val result = assertIs<Outcome.Ok<DependencyUpgradeResult>>(done).value
        val offer = assertIs<DependencyUpgradeResult.NoMatchingVersion>(result).offer
        assertEquals("simplebedrockmodel", offer.dependencyId)
        assertEquals("Simple Bedrock Model", offer.title)
        assertEquals("2.0.0", offer.currentVersion)
        assertEquals("[2.5.1,)", offer.requiredRange)
        assertEquals(listOf("2.4.0", "2.3.1"), offer.availableVersions.map { it.versionNumber })
        assertEquals(listOf("release", "release"), offer.availableVersions.map { it.releaseType })
        assertEquals("simplebedrockmodel-2.4.0.jar", offer.availableVersions[0].fileName)
        assertEquals("https://example.invalid/simplebedrockmodel-2.4.0.jar", offer.availableVersions[0].downloadUrl)
        assertEquals(2, offer.totalAvailable)
        assertFalse(offer.truncated)
        assertEquals("https://modrinth.com/mod/simplebedrockmodel/versions", offer.versionsUrl)
        assertTrue(File(modsDir, "simplebedrockmodel-2.0.0.jar").isFile, "没有可装版本时旧版要原样保留")
        assertTrue(installer.requests.isEmpty(), "没有可装版本时一个文件都不该下载")

        val zh = ModQuickFix.describeUpgradeOffer(offer, UiStringsZhCn)
        val en = ModQuickFix.describeUpgradeOffer(offer, UiStringsEnUs)
        assertTrue(zh.contains("[2.5.1,)") && zh.contains("2.4.0") && zh.contains(offer.versionsUrl), zh)
        assertTrue(en.contains("[2.5.1,)") && en.contains("2.4.0") && en.contains(offer.versionsUrl), en)
        assertTrue(zh != en)
    }

    @Test
    fun `版本不符升级没有可用版本时也给出版本页地址`() = runBlocking<Unit> {
        val gameDir = File(root, "instance-upgrade-empty").apply { mkdirs() }
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        writeJar(
            File(modsDir, "simplebedrockmodel-2.0.0.jar"),
            "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"name\":\"Simple Bedrock Model\",\"version\":\"2.0.0\"}",
        )
        val source = FakeDependencySource(versions = mapOf("simplebedrockmodel" to emptyList()))

        val done = ModQuickFix.upgradeDependencyDetailed(
            gameDir = gameDir.toFsPath(),
            dependencyId = "simplebedrockmodel",
            requiredRange = "[2.5.1,)",
            gameVersion = "1.20.1",
            loader = LoaderKind.FABRIC,
            instanceDir = gameDir.absolutePath,
            source = source,
            flow = installFlow(RecordingInstaller()),
        )

        val result = assertIs<Outcome.Ok<DependencyUpgradeResult>>(done).value
        val offer = assertIs<DependencyUpgradeResult.NoMatchingVersion>(result).offer
        assertTrue(offer.availableVersions.isEmpty())
        assertEquals(0, offer.totalAvailable)
        assertEquals("https://modrinth.com/mod/simplebedrockmodel/versions", offer.versionsUrl)
        val text = ModQuickFix.describeUpgradeOffer(offer, UiStringsZhCn)
        assertTrue(text.contains("[2.5.1,)") && text.contains(offer.versionsUrl), text)
    }

    @Test
    fun `版本不符升级查不到版本列表时失败并指路到 Modrinth 版本页`() = runBlocking<Unit> {
        val gameDir = File(root, "instance-upgrade-source-fail").apply { mkdirs() }
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        writeJar(
            File(modsDir, "simplebedrockmodel-2.0.0.jar"),
            "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"name\":\"Simple Bedrock Model\",\"version\":\"2.0.0\"}",
        )
        val failedSource = object : ModDependencySource {
            override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> = Outcome.Ok(emptyMap())
            override suspend fun versionsOf(slug: String): Outcome<List<ModVersionFile>> =
                Outcome.Failed(io.github.huang404yan.platypus.core.contract.FailureReason("versions", "版本接口挂了"))
        }

        val done = ModQuickFix.upgradeDependencyDetailed(
            gameDir = gameDir.toFsPath(),
            dependencyId = "simplebedrockmodel",
            requiredRange = "[2.5.1,)",
            gameVersion = "1.20.1",
            loader = LoaderKind.FABRIC,
            instanceDir = gameDir.absolutePath,
            source = failedSource,
            flow = installFlow(RecordingInstaller()),
        )

        val failed = assertIs<Outcome.Failed>(done)
        assertEquals("版本接口挂了", failed.reason.message)
        assertTrue(failed.reason.hint.orEmpty().contains("[2.5.1,)"), failed.reason.hint.orEmpty())
        assertTrue(failed.reason.hint.orEmpty().contains("https://modrinth.com/mod/simplebedrockmodel/versions"), failed.reason.hint.orEmpty())
        assertTrue(File(modsDir, "simplebedrockmodel-2.0.0.jar").isFile)
    }

    @Test
    fun `版本不符升级有满足范围版本时跳过不满足的候选并走安装事务`() = runBlocking<Unit> {
        val gameDir = File(root, "instance-upgrade-skip").apply { mkdirs() }
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        writeJar(
            File(modsDir, "simplebedrockmodel-2.0.0.jar"),
            "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"name\":\"Simple Bedrock Model\",\"version\":\"2.0.0\"}",
        )
        val source = FakeDependencySource(
            versions = mapOf(
                "simplebedrockmodel" to listOf(
                    file("simplebedrockmodel", version = "2.4.0"),
                    file("simplebedrockmodel", version = "2.5.1"),
                ),
            ),
        )
        val installer = object : ModInstaller {
            val requests = mutableListOf<ModInstallRequest>()
            override suspend fun install(
                request: ModInstallRequest,
                onProgress: (ModInstallProgress) -> Unit,
            ): Outcome<ModInstallResult> {
                requests += request
                val f = request.files.single()
                writeJar(
                    File(modsDir, f.fileName),
                    "fabric.mod.json" to "{\"schemaVersion\":1,\"id\":\"simplebedrockmodel\",\"version\":\"" + f.versionNumber + "\"}",
                )
                return Outcome.Ok(
                    ModInstallResult(
                        installed = listOf(InstalledModFile(f.projectSlug, f.fileName, f.versionNumber, "/mods/" + f.fileName)),
                    ),
                )
            }
        }

        val done = ModQuickFix.upgradeDependencyDetailed(
            gameDir = gameDir.toFsPath(),
            dependencyId = "simplebedrockmodel",
            requiredRange = "[2.5.1,)",
            gameVersion = "1.20.1",
            loader = LoaderKind.FABRIC,
            instanceDir = gameDir.absolutePath,
            source = source,
            flow = installFlow(installer),
        )

        val result = assertIs<Outcome.Ok<DependencyUpgradeResult>>(done).value
        val record = assertIs<DependencyUpgradeResult.Installed>(result).record
        assertEquals("2.5.1", record.toVersion)
        assertEquals(listOf("2.5.1"), installer.requests.map { it.files.single().versionNumber })
        assertTrue(File(modsDir, "simplebedrockmodel-2.5.1.jar").isFile)
        assertTrue(File(modsDir, "simplebedrockmodel-2.0.0.jar.disabled").isFile)
    }
}
