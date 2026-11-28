package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.InstalledModFile
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModInstallRequest
import io.github.huang404yan.platypus.core.contract.mod.ModInstallResult
import io.github.huang404yan.platypus.core.contract.mod.ModInstaller
import io.github.huang404yan.platypus.core.contract.mod.ModProject
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * [ModInstallFlow] 的单测。
 *
 * 来源与安装器都是假的，所以这里既不联网也不碰盘：要验的是「挑版本失败怎么说」
 * 与「挑中了之后有没有把依赖表带出来」这两件界面真正依赖的事。
 */
class ModInstallFlowTest {

    /** 只会回答 [versions] 的来源；记下被问了几次，好断言「不该查时确实没查」。 */
    private class FakeSource(private val versions: Outcome<List<ModVersionFile>>) : ModSource {
        var asked = 0

        override suspend fun search(query: ModQuery): Outcome<List<ModProject>> = Outcome.Ok(emptyList())

        override suspend fun versionsOf(
            slug: String,
            gameVersion: String?,
            loader: LoaderKind,
        ): Outcome<List<ModVersionFile>> {
            asked++
            return versions
        }

        override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> =
            Outcome.Ok(emptyMap())
    }

    /** 只记下被要求装了什么，返回一个固定的成功结果。 */
    private class FakeInstaller : ModInstaller {
        val requests = mutableListOf<ModInstallRequest>()
        var cancelInstead = false

        override suspend fun install(
            request: ModInstallRequest,
            onProgress: (ModInstallProgress) -> Unit,
        ): Outcome<ModInstallResult> {
            if (cancelInstead) throw CancellationException("用户点了取消")
            requests += request
            val done = request.files.map {
                InstalledModFile(it.projectSlug, it.fileName, it.versionNumber, "/mods/" + it.fileName)
            }
            return Outcome.Ok(ModInstallResult(installed = done))
        }
    }

    private fun file(
        slug: String = "sodium",
        version: String = "1.0",
        fileName: String = "sodium-1.0.jar",
        required: List<String> = emptyList(),
        optional: List<String> = emptyList(),
    ) = ModVersionFile(
        projectSlug = slug,
        versionNumber = version,
        fileName = fileName,
        url = "https://example.invalid/" + fileName,
        requiredDependencies = required,
        optionalDependencies = optional,
    )

    private fun flow(
        source: ModSource,
        installer: ModInstaller = FakeInstaller(),
        pick: (List<ModVersionFile>) -> ModVersionFile? = { it.firstOrNull() },
    ) = ModInstallFlow(source = source, installer = installer, pick = pick)

    @Test
    fun `挑中的版本会被装进去`() = runBlocking<Unit> {
        val installer = FakeInstaller()
        val chosen = file()
        val result = flow(FakeSource(Outcome.Ok(listOf(chosen))), installer)
            .installBest(GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC)

        val outcome = (result as? Outcome.Ok<*>)?.value
        assertNotNull(outcome, "期望 Ok，实际是 " + result)
        assertEquals(1, installer.requests.size)
        assertEquals("sodium-1.0.jar", installer.requests[0].files.single().fileName)
    }

    @Test
    fun `装完把依赖表带出来`() = runBlocking<Unit> {
        // 界面装完要立刻展开前置树，依赖表在挑中的那个文件上，不在安装结果里
        val chosen = file(required = listOf("P1", "P2"), optional = listOf("P9"))
        val result = flow(FakeSource(Outcome.Ok(listOf(chosen)))).installBest(
            GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC,
        )

        val outcome = result as Outcome.Ok<ModInstallOutcome>
        assertEquals(listOf("P1", "P2"), outcome.value.requiredDependencies)
        assertEquals(listOf("P9"), outcome.value.optionalDependencies)
        assertEquals("sodium-1.0.jar", outcome.value.installed?.fileName)
        assertTrue(outcome.value.complete)
    }

    @Test
    fun `没有适配版本时给一句能读的原因且不去安装`() = runBlocking<Unit> {
        val installer = FakeInstaller()
        val result = flow(FakeSource(Outcome.Ok(emptyList())), installer).installBest(
            GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC,
        )

        val failed = result as? Outcome.Failed
        assertNotNull(failed, "期望 Failed，实际是 " + result)
        assertEquals("挑选版本", failed.reason.stage)
        assertTrue(failed.reason.message.contains("sodium"), failed.reason.message)
        assertTrue(failed.reason.message.contains("1.20.1"), "原因里要有游戏版本：" + failed.reason.message)
        assertNotNull(failed.reason.hint)
        assertTrue(installer.requests.isEmpty(), "没挑出文件就不该去装")
    }

    @Test
    fun `加载器用原版时原因里写原版而不是 null`() = runBlocking<Unit> {
        val result = flow(FakeSource(Outcome.Ok(emptyList())))
            .installBest(GameDir("/game"), "sodium", null, LoaderKind.VANILLA)

        val message = (result as Outcome.Failed).reason.message
        assertTrue(message.contains("任意游戏版本"), message)
        assertTrue(!message.contains("null"), "不该把 null 拼进给人看的话里：" + message)
    }

    @Test
    fun `挑不出可用文件时说清是文件不可用`() = runBlocking<Unit> {
        val installer = FakeInstaller()
        val result = flow(
            FakeSource(Outcome.Ok(listOf(file(), file(fileName = "other.jar")))),
            installer,
            pick = { null },
        ).installBest(GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC)

        val failed = result as? Outcome.Failed
        assertNotNull(failed, "期望 Failed，实际是 " + result)
        assertEquals("挑选版本", failed.reason.stage)
        assertTrue(failed.reason.message.contains("2"), "要说清查到了几个文件：" + failed.reason.message)
        assertTrue(installer.requests.isEmpty())
    }

    @Test
    fun `来源出错时原样透传原因`() = runBlocking<Unit> {
        val reason = FailureReason(stage = "查询版本", message = "连接被重置", hint = "检查网络")
        val installer = FakeInstaller()
        val result = flow(FakeSource(Outcome.Failed(reason)), installer).installBest(
            GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC,
        )

        val failed = result as? Outcome.Failed
        assertNotNull(failed)
        assertEquals("连接被重置", failed.reason.message)
        assertEquals("查询版本", failed.reason.stage)
        assertTrue(installer.requests.isEmpty())
    }

    @Test
    fun `来源被取消时也原样返回取消`() = runBlocking<Unit> {
        // 来源返回 Cancelled（而不是抛）时，流程不该顺手把它算成失败
        val result = flow(FakeSource(Outcome.Cancelled)).installBest(
            GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC,
        )

        assertTrue(result is Outcome.Cancelled, "期望 Cancelled，实际是 " + result)
    }

    @Test
    fun `装到一半被取消时原样抛出去`() = runBlocking<Unit> {
        val installer = FakeInstaller().apply { cancelInstead = true }
        try {
            flow(FakeSource(Outcome.Ok(listOf(file()))), installer).installBest(
                GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC,
            )
            fail("取消必须冒出来，不能包成 Outcome")
        } catch (e: CancellationException) {
            assertEquals("用户点了取消", e.message)
        }
    }

    @Test
    fun `已经挑好文件时不去查版本`() = runBlocking<Unit> {
        val source = FakeSource(Outcome.Ok(listOf(file())))
        val installer = FakeInstaller()
        val result = flow(source, installer).installFile(GameDir("/game"), file(version = "2.0"))

        assertEquals(0, source.asked, "依赖树里版本早就定好了，不该再查一次")
        assertEquals("2.0", installer.requests.single().files.single().versionNumber)
        assertTrue(result is Outcome.Ok)
    }

    @Test
    fun `装完一份都没落地时 installed 为空`() = runBlocking<Unit> {
        val installer = object : ModInstaller {
            override suspend fun install(
                request: ModInstallRequest,
                onProgress: (ModInstallProgress) -> Unit,
            ): Outcome<ModInstallResult> = Outcome.Ok(
                ModInstallResult(
                    installed = emptyList(),
                    failed = listOf(
                        io.github.huang404yan.platypus.core.contract.mod.ModInstallFailure(
                            "sodium", "sodium-1.0.jar", "下载失败：404",
                        ),
                    ),
                ),
            )
        }
        val result = flow(FakeSource(Outcome.Ok(listOf(file()))), installer).installBest(
            GameDir("/game"), "sodium", "1.20.1", LoaderKind.FABRIC,
        )

        val outcome = (result as Outcome.Ok<ModInstallOutcome>).value
        assertNull(outcome.installed, "一份都没成时不该硬报一个路径")
        assertTrue(!outcome.complete)
    }
}
