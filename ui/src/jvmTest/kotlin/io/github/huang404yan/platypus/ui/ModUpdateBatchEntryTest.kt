package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModProject
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceBatchOps
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.mods.InstanceMods
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateChecker
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 界面批量检查更新入口（InstancePage.batchCheckUpdates → InstanceBatchOps.checkUpdates）
 * 与并发版 ModUpdateChecker 的衔接：每个实例只发一次批量哈希查询，结果照旧按实例汇总。
 */
class ModUpdateBatchEntryTest {

    @Test
    fun `批量检查更新入口经并发检查器按实例汇总`() = runBlocking<Unit> {
        val root = Files.createTempDirectory("platypus-ui-batch-check").toFile()
        try {
            fun makeInstance(id: String, jarName: String, text: String): Pair<Instance, String> {
                val instanceDir = File(root, "versions/$id")
                val modsDir = File(instanceDir, "mods").apply { mkdirs() }
                val jar = File(modsDir, jarName).apply { writeText(text, Charsets.UTF_8) }
                val sha1 = ModUpdateChecker.sha1Of(jar.toFsPath())
                val instance = Instance(
                    id = id,
                    name = "实例 $id",
                    gameVersion = "1.20.1",
                    loader = LoaderKind.FABRIC,
                    directory = instanceDir.absolutePath,
                )
                return instance to sha1
            }

            val (first, shaFirst) = makeInstance("a", "sodium-1.0.jar", "alpha")
            val (second, shaSecond) = makeInstance("b", "lithium-2.0.jar", "beta")
            val postBodies = CopyOnWriteArrayList<String>()
            val versionCalls = CopyOnWriteArrayList<String>()
            val source = object : ModSource {
                override suspend fun search(query: ModQuery): Outcome<List<ModProject>> = Outcome.Ok(emptyList())
                override suspend fun versionsOf(slug: String, gameVersion: String?, loader: LoaderKind): Outcome<List<ModVersionFile>> {
                    versionCalls += slug
                    val version = "2.0.0"
                    return Outcome.Ok(listOf(ModVersionFile(slug, version, "$slug-$version.jar", "https://example.invalid/$slug-$version.jar")))
                }
                override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> =
                    Outcome.Ok(ids.associateWith { id ->
                        if (id == "projA") ModProject("sodium", "Sodium", projectId = id)
                        else ModProject("lithium", "Lithium", projectId = id)
                    })
            }
            val strings = UiStringsZhCn
            val report = InstanceBatchOps.checkUpdates(
                instances = listOf(first, second),
                strings = strings,
                check = { instance ->
                    ModUpdateChecker.check(
                        modsDir = InstanceMods.modsDirOf(instance),
                        gameVersion = instance.gameVersion,
                        loader = instance.loader,
                        strings = strings,
                        source = source,
                        postJson = { _, body, _ ->
                            postBodies += body
                            if (body.contains(shaFirst)) {
                                "{\"$shaFirst\":{\"project_id\":\"projA\",\"version_number\":\"1.0.0\",\"files\":[{\"primary\":true,\"filename\":\"sodium-1.0.jar\"}]}}"
                            } else {
                                "{\"$shaSecond\":{\"project_id\":\"projB\",\"version_number\":\"2.0.0\",\"files\":[{\"primary\":true,\"filename\":\"lithium-2.0.jar\"}]}}"
                            }
                        },
                        concurrency = 2,
                    )
                },
            )
            assertEquals(2, report.succeeded.size)
            assertTrue(report.failed.isEmpty())
            assertEquals(strings.batchCheckUpdatesDone(1), report.succeeded[0].message)
            assertEquals(strings.batchCheckUpdatesDone(0), report.succeeded[1].message)
            assertEquals(2, postBodies.size, "每个实例的多个 sha1 只发一次 /version_files 请求")
            assertEquals(listOf("lithium", "sodium"), versionCalls.sorted())
        } finally {
            root.deleteRecursively()
        }
    }
}
