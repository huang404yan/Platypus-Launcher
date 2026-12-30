package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.server.persistServerRegistry
import io.github.huang404yan.platypus.core.engine.server.loadServerRegistry
import io.github.huang404yan.platypus.core.engine.server.ServerRunner
import io.github.huang404yan.platypus.core.engine.server.ServerPhase
import io.github.huang404yan.platypus.core.engine.server.ServerState
import io.github.huang404yan.platypus.core.engine.server.ServerInstallRunner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.install.ServerEntry
import io.github.huang404yan.platypus.core.engine.install.ServerKind
import io.github.huang404yan.platypus.core.engine.install.ServerLoader
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerPageRunnerTest {
    private val strings = UiStringsZhCn
    private val manifest = VersionManifest(
        versions = listOf(ManifestVersion(id = "1.21.4", type = "release", releaseTime = "2026-01-01T00:00:00Z")),
    )

    @Test
    fun 假实现的状态能驱动页面并接收取消() {
        val runner = FakeServerInstallRunner().apply {
            show(ServerState(phase = ServerPhase.Running, message = "准备中"))
        }
        val scene = render(runner)
        try {
            assertTrue(scene.hasText(strings[UiText.SERVER_STATUS_RUNNING]))
            assertTrue(scene.hasText("准备中"))
            assertFalse(scene.hasText(strings[UiText.SERVER_START_DOWNLOAD]))
            scene.click(strings[UiText.SERVER_CANCEL])
            assertEquals(1, runner.cancelCount)
        } finally {
            scene.close()
        }
    }

    @Test
    fun 点击版本和开始下载会交给假实现启动() {
        val runner = FakeServerInstallRunner()
        val scene = render(runner)
        try {
            scene.click("1.21.4")
            scene.click(strings[UiText.SERVER_START_DOWNLOAD])

            assertEquals(1, runner.starts.size)
            val call = runner.starts.single()
            assertEquals("1.21.4", call.versionId)
            assertEquals(ServerKind.VANILLA, call.loader.kind)
            assertNull(call.javaPath)
            assertEquals(strings, call.strings)
        } finally {
            scene.close()
        }
    }

    @Test
    fun 输入校验的提示走假实现而不是进程级单例() {
        val runner = FakeServerInstallRunner()
        val scene = render(runner)
        try {
            scene.click(strings[UiText.SERVER_START_DOWNLOAD])

            assertTrue(runner.starts.isEmpty())
            assertEquals(listOf(strings[UiText.SERVER_HINT_NO_VERSION]), runner.hints)
        } finally {
            scene.close()
        }
    }

    // 编译期守卫：override 继承接口默认参数；下面的直接调用故意省略 javaPath 与 strings，从不执行。
    @Suppress("unused")
    private fun directServerRunnerStartUsesInheritedDefaults() {
        ServerRunner.start(
            targetDir = FsPath("C:/platypus-server-test"),
            versionId = "1.21.4",
            loader = ServerLoader.Vanilla,
            memoryMb = 1024,
            manifest = null,
        )
    }

    private fun render(runner: ServerInstallRunner): ImageComposeScene {
        val scene = ImageComposeScene(width = 1280, height = 1800, density = Density(1f)) {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    ServerPageContent(
                        initialGameRoot = "C:/platypus-server-test",
                        backend = null,
                        serverInstallRunner = runner,
                        initialManifest = manifest,
                    )
                }
            }
        }
        try {
            scene.render(FRAME_NANOS)
        } catch (failure: Throwable) {
            scene.close()
            throw failure
        }
        return scene
    }

    private fun ImageComposeScene.click(text: String) {
        val node = nodesWithText(text).firstOrNull() ?: error("找不到文字: " + text)
        val at = node.boundsInRoot.center
        sendPointerEvent(eventType = PointerEventType.Move, position = at)
        sendPointerEvent(eventType = PointerEventType.Press, position = at, button = PointerButton.Primary)
        sendPointerEvent(eventType = PointerEventType.Release, position = at, button = PointerButton.Primary)
        render(FRAME_NANOS * 2)
        render(FRAME_NANOS * 3)
    }

    private fun ImageComposeScene.hasText(text: String): Boolean = nodesWithText(text).isNotEmpty()

    private fun ImageComposeScene.nodesWithText(text: String): List<SemanticsNode> =
        semanticsOwners.flatMap { it.unmergedRootSemanticsNode.allNodes() }
            .filter { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
            }

    private fun SemanticsNode.allNodes(): List<SemanticsNode> = buildList {
        fun visit(node: SemanticsNode) {
            add(node)
            node.children.forEach(::visit)
        }
        visit(this@allNodes)
    }

    private data class StartCall(
        val targetDir: FsPath,
        val versionId: String,
        val loader: ServerLoader,
        val memoryMb: Int,
        val manifest: VersionManifest?,
        val javaPath: String?,
        val strings: UiStrings,
    )

    private class FakeServerInstallRunner : ServerInstallRunner {
        private val mutableState = MutableStateFlow(ServerState())
        override val state: StateFlow<ServerState> = mutableState
        val starts = mutableListOf<StartCall>()
        val hints = mutableListOf<String>()
        var cancelCount = 0

        fun show(value: ServerState) {
            mutableState.value = value
        }

        override fun start(
            targetDir: FsPath,
            versionId: String,
            loader: ServerLoader,
            memoryMb: Int,
            manifest: VersionManifest?,
            javaPath: String?,
            strings: UiStrings,
            preferences: DownloadPreferences,
            registry: ServerRepository?,
        ) {
            starts += StartCall(targetDir, versionId, loader, memoryMb, manifest, javaPath, strings)
        }

        override fun cancel() {
            cancelCount += 1
        }

        override fun hint(text: String) {
            hints += text
        }
    }

    @Test
    fun 服务端登记读取成功返回条目() = runBlocking {
        val repo = FakeServerRegistryRepository()
        val entry = ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")
        repo.items = listOf(entry)
        val loaded = loadServerRegistry(repo)
        assertTrue(loaded is Outcome.Ok)
        assertEquals(listOf(entry), loaded.value)
    }

    @Test
    fun 服务端登记读取普通异常返回失败并保留原因() = runBlocking {
        val repo = FakeServerRegistryRepository()
        repo.listFailure = IOException("disk broken")
        val loaded = loadServerRegistry(repo)
        val failed = loaded as? Outcome.Failed ?: error("expected Failed, got $loaded")
        assertEquals("disk broken", failed.reason.message)
        assertTrue(failed.reason.stage.isNotBlank())
    }

    @Test
    fun 服务端登记读取取消原样重抛() = runBlocking {
        val repo = FakeServerRegistryRepository()
        repo.listFailure = CancellationException("registry-list-cancelled")
        val thrown = assertFailsWith<CancellationException> { loadServerRegistry(repo) }
        assertEquals("registry-list-cancelled", thrown.message)
    }

    @Test
    fun 服务端登记保存返回失败不丢原因() = runBlocking {
        val repo = FakeServerRegistryRepository()
        repo.saveResult = Outcome.Failed(FailureReason(stage = "save", message = "disk full", hint = "free space"))
        val entry = ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")
        val done = persistServerRegistry(repo, entry)
        val failed = done as? Outcome.Failed ?: error("expected Failed, got $done")
        assertEquals("disk full", failed.reason.message)
        assertEquals("free space", failed.reason.hint)
    }

    @Test
    fun 服务端登记保存返回取消透传() = runBlocking {
        val repo = FakeServerRegistryRepository()
        repo.saveResult = Outcome.Cancelled
        val entry = ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")
        assertEquals(Outcome.Cancelled, persistServerRegistry(repo, entry))
    }

    @Test
    fun 服务端登记保存普通异常返回失败() = runBlocking {
        val repo = FakeServerRegistryRepository()
        repo.saveFailure = IOException("write broken")
        val entry = ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")
        val done = persistServerRegistry(repo, entry)
        val failed = done as? Outcome.Failed ?: error("expected Failed, got $done")
        assertEquals("write broken", failed.reason.message)
    }

    @Test
    fun 服务端登记保存取消原样重抛() = runBlocking {
        val repo = FakeServerRegistryRepository()
        repo.saveFailure = CancellationException("registry-save-cancelled")
        val entry = ServerEntry(id = "s1", name = "服", gameVersion = "1.21.4", directory = "D:/mc/server")
        val thrown = assertFailsWith<CancellationException> { persistServerRegistry(repo, entry) }
        assertEquals("registry-save-cancelled", thrown.message)
    }

    private companion object {
        const val FRAME_NANOS = 16_666_667L
    }
}

private class FakeServerRegistryRepository : ServerRepository {
    var items: List<ServerEntry> = emptyList()
    var listFailure: Throwable? = null
    var saveFailure: Throwable? = null
    var saveResult: Outcome<Unit>? = null
    val saved = mutableListOf<ServerEntry>()

    override suspend fun list(): List<ServerEntry> {
        listFailure?.let { throw it }
        return items
    }

    override suspend fun save(entry: ServerEntry): Outcome<Unit> {
        saveFailure?.let { throw it }
        saved += entry
        return saveResult ?: Outcome.Ok(Unit)
    }

    override suspend fun remove(id: String): Outcome<Unit> = Outcome.Ok(Unit)
}
