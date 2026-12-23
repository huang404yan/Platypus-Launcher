package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.mod.InstalledModFile
import io.github.huang404yan.platypus.core.contract.mod.ModInstallFailure
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModInstallRequest
import io.github.huang404yan.platypus.core.contract.mod.ModInstallResult
import io.github.huang404yan.platypus.core.contract.mod.ModInstaller
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModUpdateTransactionTest {

    private lateinit var tempDir: File

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("platypus-mod-update-tx-test").toFile().also { it.deleteOnExit() }
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private class FakeInstaller(
        private val respond: (ModInstallRequest, ModVersionFile) -> Outcome<ModInstallResult>,
    ) : ModInstaller {
        val requests = mutableListOf<ModInstallRequest>()

        override suspend fun install(
            request: ModInstallRequest,
            onProgress: (ModInstallProgress) -> Unit,
        ): Outcome<ModInstallResult> {
            requests += request
            return respond(request, request.files.single())
        }
    }

    private fun newGameDir(name: String): FsPath {
        val root = File(tempDir, name)
        File(root, "mods").mkdirs()
        return root.toFsPath()
    }

    private fun modsDir(gameDir: FsPath): FsPath = gameDir.child("mods")

    private fun namesIn(dir: File): List<String> = dir.listFiles()?.map { it.name }?.sorted().orEmpty()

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

    private fun fabricJson(id: String, version: String, name: String? = null): String {
        val namePart = if (name != null) ",\"name\":" + JsonPrimitive(name) else ""
        return "{\"schemaVersion\":1,\"id\":" + JsonPrimitive(id) +
            ",\"version\":" + JsonPrimitive(version) + namePart + "}"
    }

    private fun writeFabricJar(file: File, id: String, version: String, name: String? = null): File =
        writeJar(file, "fabric.mod.json" to fabricJson(id, version, name))

    private fun fabricTextIn(file: File): String = ZipFile(file).use { zip ->
        val entry = assertNotNull(zip.getEntry("fabric.mod.json"), "jar 里应有 fabric.mod.json：" + file.name)
        zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun jarVersion(file: File): String =
        Json.parseToJsonElement(fabricTextIn(file)).jsonObject.getValue("version").jsonPrimitive.content

    private fun oldResult(fileName: String = "sodium-0.5.13.jar") =
        ModUpdateResult(fileName = fileName, sha1 = "old-sha1")

    private fun latestFile(
        version: String = "0.6.0",
        fileName: String = "sodium-0.5.13.jar",
        slug: String = "sodium",
    ) = ModVersionFile(
        projectSlug = slug,
        versionNumber = version,
        fileName = fileName,
        url = "https://example.invalid/" + version + "/" + slug,
    )

    private fun historyPath(name: String = "mod-update-history.json"): FsPath =
        File(tempDir, name).toFsPath()

    private fun archiveOf(history: FsPath, record: ModUpdateRecord, at: Long): File =
        File(File(history.text).parentFile, "mod-updates-rolled-back/$at-${record.id}/${record.toFile}")

    private fun rollbackArchiveFiles(history: FsPath): List<File> =
        File(File(history.text).parentFile, "mod-updates-rolled-back")
            .walkTopDown().filter { it.isFile }.toList()

    /** 假安装器：成功时把带 [projectSlug]/[versionNumber] 的真实 jar 写进 mods，与真安装引擎落盘结果一致。 */
    private fun writingInstaller(modsDir: FsPath): FakeInstaller = FakeInstaller { _, file ->
        val target = File(modsDir.text, file.fileName)
        writeFabricJar(target, file.projectSlug, file.versionNumber, "Sodium " + file.versionNumber)
        Outcome.Ok(
            ModInstallResult(
                installed = listOf(
                    InstalledModFile(
                        slug = file.projectSlug,
                        fileName = file.fileName,
                        version = file.versionNumber,
                        path = target.absolutePath,
                        bytes = target.length(),
                    ),
                ),
            ),
        )
    }

    private fun okRecord(outcome: Outcome<ModUpdateRecord>): ModUpdateRecord {
        assertTrue(outcome is Outcome.Ok, "应当成功，实际是 $outcome")
        return (outcome as Outcome.Ok).value
    }

    private fun failedReason(outcome: Outcome<*>): FailureReason {
        assertTrue(outcome is Outcome.Failed, "应当失败，实际是 $outcome")
        return (outcome as Outcome.Failed).reason
    }

    private suspend fun installForRollback(
        name: String,
        history: FsPath? = historyPath("history-" + name + ".json"),
    ): Triple<FsPath, ModUpdateRecord, FsPath?> {
        val gameDir = newGameDir(name)
        val modsDir = modsDir(gameDir)
        writeFabricJar(File(modsDir.text, "sodium-0.5.13.jar"), "sodium", "0.5.13", "Sodium")
        val record = okRecord(
            ModUpdateTransaction.installUpdate(
                flow = ModInstallFlow(installer = writingInstaller(modsDir)),
                gameDir = gameDir,
                old = oldResult(),
                latest = latestFile(),
                title = "Sodium",
                instanceDir = "instance-1",
                historyFile = history,
                nowMillis = { 1000L },
                id = "update-1",
            ),
        )
        return Triple(gameDir, record, history)
    }

    @Test
    fun `installNameFor 同名时按版本改名并跳过已占用名字`() {
        val dir = File(tempDir, "naming").apply { mkdirs() }
        val modsDir = dir.toFsPath()
        val sameName = latestFile(version = "0.6.0", fileName = "sodium.jar")
        assertEquals("sodium-0.6.0.jar", ModUpdateTransaction.installNameFor(sameName, "sodium.jar", modsDir))

        File(dir, "sodium-0.6.0.jar").writeText("occupied")
        assertEquals("sodium-0.6.0-2.jar", ModUpdateTransaction.installNameFor(sameName, "sodium.jar", modsDir))

        File(dir, "sodium-0.6.0-2.jar").writeText("occupied")
        assertEquals("sodium-0.6.0-3.jar", ModUpdateTransaction.installNameFor(sameName, "sodium.jar", modsDir))

        val different = latestFile(version = "0.6.1", fileName = "sodium-0.6.1.jar")
        assertEquals("sodium-0.6.1.jar", ModUpdateTransaction.installNameFor(different, "sodium-0.5.13.jar", modsDir))

        val withDir = latestFile(version = "0.6.1", fileName = "  some/dir/sodium-0.6.1-fabric.jar  ")
        assertEquals(
            "sodium-0.6.1-fabric.jar",
            ModUpdateTransaction.installNameFor(withDir, "sodium-0.5.13.jar", modsDir),
        )

        val blankVersion = latestFile(version = "   ", fileName = "sodium.jar")
        assertEquals("sodium-new.jar", ModUpdateTransaction.installNameFor(blankVersion, "sodium.jar", modsDir))

        val oddVersion = latestFile(version = " 0.7.0 beta/rc1 ", fileName = "sodium.jar")
        assertEquals("sodium-0.7.0_beta_rc1.jar", ModUpdateTransaction.installNameFor(oddVersion, "sodium.jar", modsDir))
        assertEquals("occupied", File(dir, "sodium-0.6.0.jar").readText())
        assertFalse(File(dir, "sodium-new.jar").exists())
    }

    @Test
    fun `installNameFor 不同名但已被占用的文件也要避让`() {
        val dir = File(tempDir, "naming-occupied").apply { mkdirs() }
        val modsDir = dir.toFsPath()
        val existing = File(dir, "sodium-0.6.1.jar").apply { writeText("user-file") }
        val latest = latestFile(version = "0.6.1", fileName = "sodium-0.6.1.jar")

        val name = ModUpdateTransaction.installNameFor(latest, "sodium-0.5.13.jar", modsDir)

        assertEquals("sodium-0.5.13-0.6.1.jar", name)
        assertEquals("user-file", existing.readText())
        assertFalse(File(dir, name).exists())
    }

    @Test
    fun `installUpdate 成功时停用旧版新文件落盘并写入历史`() = runBlocking<Unit> {
        val gameDir = newGameDir("happy")
        val modsDir = modsDir(gameDir)
        val oldJar = File(modsDir.text, "sodium-0.5.13.jar")
        writeFabricJar(oldJar, "sodium", "0.5.13", "Sodium")
        val history = historyPath()
        val installer = writingInstaller(modsDir)
        val latest = latestFile(version = "0.6.0", fileName = "sodium-0.5.13.jar")

        val record = okRecord(
            ModUpdateTransaction.installUpdate(
                flow = ModInstallFlow(installer = installer),
                gameDir = gameDir,
                old = oldResult("sodium-0.5.13.jar"),
                latest = latest,
                title = "Sodium",
                instanceDir = "instance-1",
                historyFile = history,
                nowMillis = { 123456789L },
                id = "update-1",
            ),
        )

        assertEquals("update-1", record.id)
        assertEquals("instance-1", record.instanceDir)
        assertEquals("sodium", record.modId)
        assertEquals("Sodium", record.modName)
        assertEquals("0.5.13", record.fromVersion)
        assertEquals("0.6.0", record.toVersion)
        assertEquals("sodium-0.5.13.jar", record.fromFile)
        assertEquals("sodium-0.5.13-0.6.0.jar", record.toFile)
        assertEquals("sodium-0.5.13.jar.disabled", record.oldDisabledFile)
        assertEquals(123456789L, record.updatedAtMillis)
        assertFalse(record.rolledBack)
        assertNull(record.rolledBackAtMillis)

        // 盘上状态：旧版改名停用，新版以生成的名字落盘，内容各自正确。
        assertEquals(
            listOf("sodium-0.5.13-0.6.0.jar", "sodium-0.5.13.jar.disabled"),
            namesIn(File(modsDir.text)),
        )
        assertFalse(oldJar.exists())
        val newJar = File(modsDir.text, "sodium-0.5.13-0.6.0.jar")
        val oldDisabled = File(modsDir.text, "sodium-0.5.13.jar.disabled")
        assertTrue(newJar.isFile)
        assertTrue(oldDisabled.isFile)
        assertEquals("0.6.0", jarVersion(newJar))
        assertEquals("0.5.13", jarVersion(oldDisabled))

        val scanned = ModCompatibility.scan(modsDir)
        assertEquals(1, scanned.size)
        assertEquals("sodium", scanned.single().modId)
        assertEquals("0.6.0", scanned.single().version)

        // 安装请求：请求的是改名后的目标文件，其余字段原样带着。
        assertEquals(1, installer.requests.size)
        val request = installer.requests.single()
        assertEquals(GameDir(gameDir.text), request.instanceDir)
        val requested = request.files.single()
        assertEquals("sodium-0.5.13-0.6.0.jar", requested.fileName)
        assertEquals("0.6.0", requested.versionNumber)
        assertEquals(latest.url, requested.url)
        assertFalse(request.overwrite)

        // 历史：能读回同一条记录，落盘文本里有新旧文件名与旧版备份名。
        assertEquals(listOf(record), ModUpdateHistory.load(history))
        val raw = File(history.text).readText(Charsets.UTF_8)
        assertTrue(raw.contains("sodium-0.5.13.jar.disabled"), "历史文件应记下旧版备份名：" + raw)
        assertTrue(raw.contains("sodium-0.5.13-0.6.0.jar"), "历史文件应记下新文件名：" + raw)
        assertTrue(raw.contains("instance-1"), "历史文件应记下实例：" + raw)
    }

    @Test
    fun `installUpdate 在 installFile 失败时不动旧版也不写历史`() = runBlocking<Unit> {
        val gameDir = newGameDir("flow-failed")
        val modsDir = modsDir(gameDir)
        val oldJar = File(modsDir.text, "sodium-0.5.13.jar")
        writeFabricJar(oldJar, "sodium", "0.5.13", "Sodium")
        val history = historyPath()
        val installer = FakeInstaller { _, _ -> Outcome.Failed(FailureReason("install", "network down")) }
        val outcome = ModUpdateTransaction.installUpdate(
            flow = ModInstallFlow(installer = installer),
            gameDir = gameDir,
            old = oldResult(),
            latest = latestFile(),
            title = "Sodium",
            instanceDir = "instance-1",
            historyFile = history,
        )
        val reason = failedReason(outcome)
        assertEquals("install", reason.stage)
        assertEquals("network down", reason.message)
        assertEquals(1, installer.requests.size)
        assertEquals("sodium-0.5.13-0.6.0.jar", installer.requests.single().files.single().fileName)
        assertEquals(listOf("sodium-0.5.13.jar"), namesIn(File(modsDir.text)))
        assertTrue(oldJar.isFile)
        assertEquals("0.5.13", jarVersion(oldJar))
        assertFalse(File(history.text).exists())
    }

    @Test
    fun `installUpdate 在 installFile 取消时不动旧版也不写历史`() = runBlocking<Unit> {
        val gameDir = newGameDir("flow-cancelled")
        val modsDir = modsDir(gameDir)
        writeFabricJar(File(modsDir.text, "sodium-0.5.13.jar"), "sodium", "0.5.13", "Sodium")
        val history = historyPath()
        val installer = FakeInstaller { _, _ -> Outcome.Cancelled }
        val outcome = ModUpdateTransaction.installUpdate(
            flow = ModInstallFlow(installer = installer),
            gameDir = gameDir,
            old = oldResult(),
            latest = latestFile(),
            title = "Sodium",
            instanceDir = "instance-1",
            historyFile = history,
        )
        assertTrue(outcome is Outcome.Cancelled, "应当原样透传取消，实际是 $outcome")
        assertEquals(1, installer.requests.size)
        assertEquals(listOf("sodium-0.5.13.jar"), namesIn(File(modsDir.text)))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium-0.5.13.jar")))
        assertFalse(File(history.text).exists())
    }

    @Test
    fun `installUpdate 对 Ok 但没装出文件的结果返回失败不动旧版`() = runBlocking<Unit> {
        val gameDir = newGameDir("nothing-installed")
        val modsDir = modsDir(gameDir)
        writeFabricJar(File(modsDir.text, "sodium-0.5.13.jar"), "sodium", "0.5.13", "Sodium")
        val history = historyPath()
        var reply: Outcome<ModInstallResult> = Outcome.Ok(
            ModInstallResult(
                installed = emptyList(),
                failed = listOf(
                    ModInstallFailure(
                        slug = "sodium",
                        fileName = "sodium-0.5.13-0.6.0.jar",
                        reason = "download 404",
                    ),
                ),
            ),
        )
        val installer = FakeInstaller { _, _ -> reply }
        val flow = ModInstallFlow(installer = installer)

        val outcome = ModUpdateTransaction.installUpdate(flow, gameDir, oldResult(), latestFile(), "Sodium", "instance-1", history)
        val reason = failedReason(outcome)
        assertEquals("mod-update", reason.stage)
        assertEquals("download 404", reason.message)
        assertEquals(listOf("sodium-0.5.13.jar"), namesIn(File(modsDir.text)))
        assertFalse(File(history.text).exists())

        reply = Outcome.Ok(ModInstallResult(installed = emptyList()))
        val empty = ModUpdateTransaction.installUpdate(flow, gameDir, oldResult(), latestFile(), "Sodium", "instance-1", history)
        val emptyReason = failedReason(empty)
        assertEquals("mod-update", emptyReason.stage)
        assertTrue(
            emptyReason.message.contains("sodium-0.5.13-0.6.0.jar"),
            "默认失败话术应带上目标文件名：" + emptyReason.message,
        )
        assertEquals(listOf("sodium-0.5.13.jar"), namesIn(File(modsDir.text)))
        assertEquals(2, installer.requests.size)
        assertFalse(File(history.text).exists())
    }

    @Test
    fun `installUpdate 旧版文件不见时删掉刚装的新版并返回失败`() = runBlocking<Unit> {
        val gameDir = newGameDir("old-missing")
        val modsDir = modsDir(gameDir)
        val history = historyPath()
        val installer = writingInstaller(modsDir)
        val outcome = ModUpdateTransaction.installUpdate(
            flow = ModInstallFlow(installer = installer),
            gameDir = gameDir,
            old = oldResult(),
            latest = latestFile(),
            title = "Sodium",
            instanceDir = "instance-1",
            historyFile = history,
            nowMillis = { 1L },
            id = "u-old-missing",
        )
        val reason = failedReason(outcome)
        assertEquals("rename", reason.stage)
        assertTrue(reason.message.isNotBlank())
        assertEquals(1, installer.requests.size)
        assertTrue(
            namesIn(File(modsDir.text)).isEmpty(),
            "新版应被回删，实际剩下：" + namesIn(File(modsDir.text)),
        )
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13.jar.disabled").exists())
        assertFalse(File(history.text).exists())
    }

    @Test
    fun `installUpdate 停用旧版失败时删掉新版且旧版不动`() = runBlocking<Unit> {
        val gameDir = newGameDir("disable-failed")
        val modsDir = modsDir(gameDir)
        val oldJar = File(modsDir.text, "sodium-0.5.13.jar")
        writeFabricJar(oldJar, "sodium", "0.5.13", "Sodium")
        // 旧版要改去的名字已经被占住，setEnabled(false) 会失败。
        File(modsDir.text, "sodium-0.5.13.jar.disabled").writeText("existing blocker")
        val history = historyPath()
        val installer = writingInstaller(modsDir)
        val outcome = ModUpdateTransaction.installUpdate(
            flow = ModInstallFlow(installer = installer),
            gameDir = gameDir,
            old = oldResult(),
            latest = latestFile(),
            title = "Sodium",
            instanceDir = "instance-1",
            historyFile = history,
        )
        val reason = failedReason(outcome)
        assertEquals("rename", reason.stage)
        assertEquals(
            listOf("sodium-0.5.13.jar", "sodium-0.5.13.jar.disabled"),
            namesIn(File(modsDir.text)),
        )
        assertEquals("0.5.13", jarVersion(oldJar))
        assertEquals("existing blocker", File(modsDir.text, "sodium-0.5.13.jar.disabled").readText())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar").exists())
        assertFalse(File(history.text).exists())
        assertEquals(1, installer.requests.size)
    }

    @Test
    fun `installUpdate 历史写失败时恢复旧版并删掉新版`() = runBlocking<Unit> {
        val gameDir = newGameDir("history-fail")
        val modsDir = modsDir(gameDir)
        val oldJar = File(modsDir.text, "sodium-0.5.13.jar")
        writeFabricJar(oldJar, "sodium", "0.5.13", "Sodium")
        val oldBytes = oldJar.readBytes()
        // 历史文件指向一个已存在的目录：读不到记录，原子写往目录上换必失败。
        val historyDir = File(tempDir, "history-is-a-directory").apply { mkdirs() }
        val installer = writingInstaller(modsDir)
        val outcome = ModUpdateTransaction.installUpdate(
            flow = ModInstallFlow(installer = installer),
            gameDir = gameDir,
            old = oldResult(),
            latest = latestFile(),
            title = "Sodium",
            instanceDir = "instance-1",
            historyFile = historyDir.toFsPath(),
        )
        assertTrue(outcome is Outcome.Failed, "历史落盘失败应让更新失败，实际是 $outcome")
        assertEquals(1, installer.requests.size)
        assertEquals(
            listOf("sodium-0.5.13.jar"),
            namesIn(File(modsDir.text)),
            "现场应恢复到只有旧版",
        )
        assertTrue(oldJar.isFile)
        assertEquals("0.5.13", jarVersion(oldJar))
        assertTrue(oldBytes.contentEquals(oldJar.readBytes()), "恢复的旧版应逐字节是原文件")
        assertFalse(File(modsDir.text, "sodium-0.5.13.jar.disabled").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())
        assertTrue(historyDir.isDirectory, "原有目录不能被删掉")
        assertTrue(historyDir.listFiles().isNullOrEmpty())
        assertFalse(File(tempDir, "history-is-a-directory.part").exists(), "scratch 不应残留")
    }

    @Test
    fun `rollback 成功后新版移出 mods 旧版启用并持久化回滚标记`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-ok")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        val result = okRecord(
            ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 222222222L }),
        )
        assertTrue(result.rolledBack)
        assertEquals(222222222L, result.rolledBackAtMillis)
        assertEquals("update-1", result.id)
        assertEquals(record.fromFile, result.fromFile)
        assertEquals(record.toFile, result.toFile)

        assertEquals(
            listOf("sodium-0.5.13.jar"),
            namesIn(File(modsDir.text)),
        )
        val oldJar = File(modsDir.text, "sodium-0.5.13.jar")
        assertTrue(oldJar.isFile)
        assertEquals("0.5.13", jarVersion(oldJar))
        val archived = archiveOf(history, record, 222222222L)
        assertTrue(archived.isFile, "归档里应完整保留新版：$archived")
        assertEquals("0.6.0", jarVersion(archived))
        assertFalse(File(modsDir.text, "sodium-0.5.13.jar.disabled").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())

        val scanned = ModCompatibility.scan(modsDir)
        assertEquals(1, scanned.size)
        assertEquals("sodium", scanned.single().modId)
        assertEquals("0.5.13", scanned.single().version)

        val persisted = ModUpdateHistory.load(history).single()
        assertTrue(persisted.rolledBack)
        assertEquals(222222222L, persisted.rolledBackAtMillis)
        assertEquals(result, persisted)
        val raw = File(history.text).readText(Charsets.UTF_8)
        assertTrue(raw.contains("\"rolledBack\": true"), "落盘历史应写出已回滚：" + raw)
    }

    @Test
    fun `rollback 二次调用返回已回滚且不再改盘`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-twice")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        val first = okRecord(ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 3000L }))
        val listing = namesIn(File(modsDir.text))
        val oldBytes = File(modsDir.text, "sodium-0.5.13.jar").readBytes()
        val historyBefore = File(history.text).readText(Charsets.UTF_8)

        val second = ModUpdateTransaction.rollback(modsDir, first, history, nowMillis = { 4000L })
        val reason = failedReason(second)
        assertEquals("mod-rollback", reason.stage)
        assertEquals(UiStringsZhCn.modRollbackAlreadyDone, reason.message)
        assertEquals(listing, namesIn(File(modsDir.text)))
        assertTrue(oldBytes.contentEquals(File(modsDir.text, "sodium-0.5.13.jar").readBytes()))
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())
        assertEquals("0.6.0", jarVersion(archiveOf(history, record, 3000L)))
        assertEquals(historyBefore, File(history.text).readText(Charsets.UTF_8))
        assertEquals(3000L, ModUpdateHistory.load(history).single().rolledBackAtMillis)
    }

    @Test
    fun `rollback 缺新版时跳过停用新版并恢复旧版`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-new-missing")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        val newJar = File(modsDir.text, record.toFile)
        assertTrue(newJar.delete(), "测试前置：删掉新版文件")
        val outcome = okRecord(ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 5000L }))
        assertTrue(outcome.rolledBack)
        assertEquals(5000L, outcome.rolledBackAtMillis)
        assertEquals(listOf("sodium-0.5.13.jar"), namesIn(File(modsDir.text)))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium-0.5.13.jar")))
        assertFalse(File(modsDir.text, "sodium-0.5.13.jar.disabled").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())
        assertFalse(File(File(history.text).parentFile, "mod-updates-rolled-back").exists(), "缺新版时不应创建归档")
        val persisted = ModUpdateHistory.load(history).single()
        assertTrue(persisted.rolledBack)
        assertEquals(5000L, persisted.rolledBackAtMillis)
    }

    @Test
    fun `同名文件连续更新两次后两次回滚都能恢复旧版`() = runBlocking<Unit> {
        val gameDir = newGameDir("rollback-twice-same-name")
        val modsDir = modsDir(gameDir)
        val history = historyPath("history-twice-same-name.json")
        writeFabricJar(File(modsDir.text, "sodium.jar"), "sodium", "0.5.13", "Sodium")
        val first = okRecord(
            ModUpdateTransaction.installUpdate(
                flow = ModInstallFlow(installer = writingInstaller(modsDir)),
                gameDir = gameDir,
                old = oldResult("sodium.jar"),
                latest = latestFile(version = "0.6.0", fileName = "sodium.jar"),
                title = "Sodium",
                instanceDir = "instance-1",
                historyFile = history,
                nowMillis = { 1000L },
                id = "update-1",
            ),
        )
        assertEquals("sodium-0.6.0.jar", first.toFile)
        assertTrue(File(modsDir.text, "sodium.jar.disabled").isFile)
        val second = okRecord(
            ModUpdateTransaction.installUpdate(
                flow = ModInstallFlow(installer = writingInstaller(modsDir)),
                gameDir = gameDir,
                old = oldResult(first.toFile),
                latest = latestFile(version = "0.7.0", fileName = "sodium.jar"),
                title = "Sodium",
                instanceDir = "instance-1",
                historyFile = history,
                nowMillis = { 2000L },
                id = "update-2",
            ),
        )
        assertFalse(second.toFile == "sodium.jar", "不能装回仍有停用备份占用的原名：${second.toFile}")
        assertFalse(File(modsDir.text, second.toFile + ".disabled").exists())
        val blocked = failedReason(ModUpdateTransaction.rollback(modsDir, first, history, nowMillis = { 2500L }))
        assertEquals("mod-rollback", blocked.stage)
        assertEquals(UiStringsZhCn.modRollbackNewerUpdate, blocked.message)
        assertTrue(File(modsDir.text, first.toFile + ".disabled").isFile)
        assertEquals("0.6.0", jarVersion(File(modsDir.text, first.toFile + ".disabled")))
        assertEquals("0.7.0", jarVersion(File(modsDir.text, second.toFile)))
        assertTrue(ModUpdateHistory.load(history).none { it.rolledBack })
        val backSecond = okRecord(ModUpdateTransaction.rollback(modsDir, second, history, nowMillis = { 3000L }))
        assertTrue(backSecond.rolledBack)
        assertEquals("0.6.0", jarVersion(File(modsDir.text, first.toFile)))
        assertFalse(File(modsDir.text, second.toFile).exists())
        assertFalse(File(modsDir.text, second.toFile + ".disabled").exists())
        assertEquals("0.7.0", jarVersion(archiveOf(history, second, 3000L)))
        assertFalse(archiveOf(history, first, 4000L).exists())
        val backFirst = okRecord(ModUpdateTransaction.rollback(modsDir, first, history, nowMillis = { 4000L }))
        assertTrue(backFirst.rolledBack)
        assertEquals(listOf("sodium.jar"), namesIn(File(modsDir.text)))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium.jar")))
        assertEquals("0.6.0", jarVersion(archiveOf(history, first, 4000L)))
        assertEquals("0.7.0", jarVersion(archiveOf(history, second, 3000L)))
        assertTrue(ModUpdateHistory.load(history).all { it.rolledBack })
    }

    @Test
    fun `installNameFor 也被已有停用备份占用阻止覆盖`() {
        val gameDir = newGameDir("install-name-disabled")
        val modsDir = modsDir(gameDir)
        File(modsDir.text, "sodium.jar.disabled").writeText("old", Charsets.UTF_8)
        val name = ModUpdateTransaction.installNameFor(latestFile(version = "0.7.0", fileName = "sodium.jar"), "sodium-0.6.0.jar", modsDir)
        assertEquals("sodium-0.6.0-0.7.0.jar", name)
        assertEquals("old", File(modsDir.text, "sodium.jar.disabled").readText(Charsets.UTF_8))
    }

    @Test
    fun `rollback 缺旧版备份时报对应文案键且新版保持启用`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-old-missing")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        val backup = File(modsDir.text, record.oldDisabledFile!!)
        assertTrue(backup.delete(), "测试前置：删掉旧版备份")
        val outcome = ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 5000L })
        val reason = failedReason(outcome)
        assertEquals("mod-rollback", reason.stage)
        assertEquals(UiStringsZhCn.modRollbackOldMissing(record.oldDisabledFile!!), reason.message)
        assertEquals(listOf("sodium-0.5.13-0.6.0.jar"), namesIn(File(modsDir.text)))
        assertTrue(File(modsDir.text, record.toFile).isFile)
        assertEquals("0.6.0", jarVersion(File(modsDir.text, record.toFile)))
        assertFalse(File(modsDir.text, "sodium-0.5.13.jar.disabled").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())
        assertFalse(ModUpdateHistory.load(history).single().rolledBack)

        // 旧记录里根本没记备份名：报旧版缺失，文件同样不动。
        val legacy = record.copy(id = "legacy", oldDisabledFile = null)
        val legacyOutcome = ModUpdateTransaction.rollback(modsDir, legacy, history, nowMillis = { 6000L })
        val legacyReason = failedReason(legacyOutcome)
        assertEquals(UiStringsZhCn.modRollbackOldMissing(record.fromFile), legacyReason.message)
        assertEquals(listOf("sodium-0.5.13-0.6.0.jar"), namesIn(File(modsDir.text)))
    }

    @Test
    fun `rollback 在旧版启用失败时把新版恢复为启用状态`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-enable-old-fail")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        // 原先的旧版文件名被另一个文件占住：新版先被停用，再把旧版启用时会撞名。
        val blocker = File(modsDir.text, "sodium-0.5.13.jar").apply { writeText("blocker") }
        val historyBefore = File(history.text).readText(Charsets.UTF_8)
        val outcome = ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 6500L })
        val reason = failedReason(outcome)
        assertEquals("rename", reason.stage)
        assertTrue(reason.message.isNotBlank())
        assertEquals("blocker", blocker.readText(), "占名的文件不能被覆盖")
        assertEquals(
            listOf("sodium-0.5.13-0.6.0.jar", "sodium-0.5.13.jar", "sodium-0.5.13.jar.disabled"),
            namesIn(File(modsDir.text)),
        )
        assertEquals("0.6.0", jarVersion(File(modsDir.text, "sodium-0.5.13-0.6.0.jar")))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium-0.5.13.jar.disabled")))
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())
        assertTrue(rollbackArchiveFiles(history).isEmpty(), "恢复更新后状态时归档里不应留下新版")
        assertEquals(historyBefore, File(history.text).readText(Charsets.UTF_8))
        assertFalse(ModUpdateHistory.load(history).single().rolledBack)
    }

    @Test
    fun `rollback 在 markRolledBack 找不到记录时恢复现场并返回失败`() = runBlocking<Unit> {
        val (gameDir, record, _) = installForRollback("rollback-mark-missing")
        val modsDir = modsDir(gameDir)
        val otherHistory = historyPath("other-history.json")
        val other = ModUpdateRecord(
            id = "other",
            instanceDir = "instance-1",
            modName = "Other",
            fromVersion = "1.0",
            toVersion = "2.0",
            fromFile = "other-1.0.jar",
            toFile = "other-2.0.jar",
            updatedAtMillis = 1L,
        )
        val appended = ModUpdateHistory.append(otherHistory, other)
        assertTrue(appended is Outcome.Ok, "前置：写入另一条记录，实际是 $appended")
        val historyBefore = File(otherHistory.text).readText(Charsets.UTF_8)

        val outcome = ModUpdateTransaction.rollback(modsDir, record, otherHistory, nowMillis = { 7000L })
        val reason = failedReason(outcome)
        assertEquals("history", reason.stage)
        assertTrue(
            reason.message.contains("update record not found: " + record.id),
            "应说明找不到哪条记录：" + reason.message,
        )
        assertEquals(
            listOf("sodium-0.5.13-0.6.0.jar", "sodium-0.5.13.jar.disabled"),
            namesIn(File(modsDir.text)),
            "现场应恢复成更新后的状态",
        )
        assertTrue(File(modsDir.text, "sodium-0.5.13-0.6.0.jar").isFile)
        assertTrue(File(modsDir.text, "sodium-0.5.13.jar.disabled").isFile)
        assertFalse(File(modsDir.text, "sodium-0.5.13.jar").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())
        assertEquals("0.6.0", jarVersion(File(modsDir.text, "sodium-0.5.13-0.6.0.jar")))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium-0.5.13.jar.disabled")))
        assertTrue(rollbackArchiveFiles(otherHistory).isEmpty(), "标记失败后新版应移回 mods")
        assertEquals(historyBefore, File(otherHistory.text).readText(Charsets.UTF_8))
        assertFalse(ModUpdateHistory.load(otherHistory).single().rolledBack)
    }

    @Test
    fun `rollback 在 markRolledBack 写历史失败时恢复现场`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-mark-write-fail")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        val historyFile = File(history.text)
        val historyBefore = historyFile.readText(Charsets.UTF_8)
        // 占住 <历史文件>.part 这个 scratch 路径，让 markRolledBack 的原子写失败。
        val scratchBlocker = File(historyFile.parentFile, historyFile.name + ".part").apply { mkdirs() }

        val outcome = ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 8000L })
        assertTrue(outcome is Outcome.Failed, "历史写不进去时回滚应失败，实际是 $outcome")
        assertEquals(
            listOf("sodium-0.5.13-0.6.0.jar", "sodium-0.5.13.jar.disabled"),
            namesIn(File(modsDir.text)),
            "现场应恢复成更新后的状态",
        )
        assertEquals("0.6.0", jarVersion(File(modsDir.text, "sodium-0.5.13-0.6.0.jar")))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium-0.5.13.jar.disabled")))
        assertFalse(File(modsDir.text, "sodium-0.5.13.jar").exists())
        assertFalse(File(modsDir.text, "sodium-0.5.13-0.6.0.jar.disabled").exists())
        assertEquals(historyBefore, historyFile.readText(Charsets.UTF_8))
        assertFalse(ModUpdateHistory.load(history).single().rolledBack)
        assertNull(ModUpdateHistory.load(history).single().rolledBackAtMillis)
        assertFalse(scratchBlocker.exists(), "空 scratch 目录应被清理")
        assertTrue(rollbackArchiveFiles(history).isEmpty(), "历史写失败后新版应移回 mods")
    }

    @Test
    fun `rollback 在历史文件损坏时先报错且不改盘`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-history-corrupt")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        val historyFile = File(history.text)
        historyFile.writeText("{not-json", Charsets.UTF_8)
        val namesBefore = namesIn(File(modsDir.text))
        val outcome = ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 9000L })
        val reason = failedReason(outcome)
        assertEquals("history", reason.stage)
        assertEquals(namesBefore, namesIn(File(modsDir.text)))
        assertEquals("0.6.0", jarVersion(File(modsDir.text, record.toFile)))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, assertNotNull(record.oldDisabledFile))))
        assertEquals("{not-json", historyFile.readText(Charsets.UTF_8))
        assertTrue(rollbackArchiveFiles(history).isEmpty(), "历史损坏时不应先移动新版")
    }

    @Test
    fun `rollback 在 historyFile 为空时只改盘并返回已标记记录`() = runBlocking<Unit> {
        val (gameDir, record, history) = installForRollback("rollback-no-history", history = null)
        assertNull(history)
        val modsDir = modsDir(gameDir)
        val result = okRecord(ModUpdateTransaction.rollback(modsDir, record, null, nowMillis = { 999L }))
        assertTrue(result.rolledBack)
        assertEquals(999L, result.rolledBackAtMillis)
        assertEquals(listOf("sodium-0.5.13.jar"), namesIn(File(modsDir.text)))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium-0.5.13.jar")))
        val archived = File(gameDir.text, "mod-updates-rolled-back/999-update-1/sodium-0.5.13-0.6.0.jar")
        assertTrue(archived.isFile, "未配置历史文件时归档放在数据目录：$archived")
        assertEquals("0.6.0", jarVersion(archived))
    }

    @Test
    fun `rollback 导入实例在大小写与分隔符不同的目录写法下仍可回滚`() = runBlocking<Unit> {
        val gameDir = newGameDir("rollback-imported-layout")
        val mods = modsDir(gameDir)
        writeFabricJar(File(mods.text, "sodium-0.5.13.jar"), "sodium", "0.5.13", "Sodium")
        val history = historyPath("history-imported.json")
        val importedDir = "C:\\Imported\\Instances\\My Pack\\versions\\1.20.1-fabric-0.16.9"
        val record = okRecord(
            ModUpdateTransaction.installUpdate(
                flow = ModInstallFlow(installer = writingInstaller(mods)),
                gameDir = gameDir,
                old = oldResult(),
                latest = latestFile(),
                title = "Sodium",
                instanceDir = importedDir,
                historyFile = history,
                nowMillis = { 1000L },
                id = "imported-update",
            ),
        )
        val alternate = "c:/imported/instances/my pack/versions/1.20.1-fabric-0.16.9/"
        assertEquals(listOf(record), ModUpdateHistory.load(history, alternate))
        val rolled = okRecord(
            ModUpdateTransaction.rollback(
                modsDir = mods,
                record = record,
                historyFile = history,
                nowMillis = { 2000L },
                instanceDir = alternate,
            ),
        )
        assertTrue(rolled.rolledBack)
        assertEquals("0.5.13", jarVersion(File(mods.text, "sodium-0.5.13.jar")))
        assertEquals(listOf("sodium-0.5.13.jar"), namesIn(File(mods.text)))
        assertEquals("0.6.0", jarVersion(archiveOf(history, record, 2000L)))
    }

    @Test
    fun `rollback 拒绝属于另一实例的记录且不改盘和历史`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-other-instance")
        val history = assertNotNull(nullableHistory)
        val mods = modsDir(gameDir)
        val before = namesIn(File(mods.text))
        val outcome = ModUpdateTransaction.rollback(
            modsDir = mods,
            record = record,
            historyFile = history,
            nowMillis = { 2000L },
            instanceDir = "C:\\Imported\\OtherInstance",
        )
        assertEquals(UiStringsZhCn.modRollbackOtherInstance, failedReason(outcome).message)
        assertEquals(before, namesIn(File(mods.text)))
        assertEquals(false, ModUpdateHistory.load(history).single().rolledBack)
    }

    @Test
    fun `rollback 不能把同 id 的另一目录记录标记为已回滚`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-other-instance-marker")
        val history = assertNotNull(nullableHistory)
        val marked = ModUpdateHistory.markRolledBack(history, record.id, 3000L, "C:\\Imported\\OtherInstance")
        assertTrue(marked is Outcome.Failed)
        assertEquals(false, ModUpdateHistory.load(history).single().rolledBack)
        assertEquals(record.toFile, namesIn(File(modsDir(gameDir).text)).first { it.contains("0.6.0") })
    }

    @Test
    fun `rollback 归档后停用列表不能把新版重新启用覆盖旧版`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-archived-not-reenabled")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        okRecord(ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 1200L }))
        val afterRollback = namesIn(File(modsDir.text))
        assertEquals(listOf("sodium-0.5.13.jar"), afterRollback)

        for (name in listOf(record.toFile, record.toFile + ".disabled")) {
            val retry = ModFileOps.setEnabled(modsDir, name, true)
            assertEquals("rename", failedReason(retry).stage)
        }
        assertEquals(afterRollback, namesIn(File(modsDir.text)), "点启用不能把被归档的新版重新带进 mods")
        assertEquals("0.5.13", jarVersion(File(modsDir.text, "sodium-0.5.13.jar")))
        assertEquals("0.6.0", jarVersion(archiveOf(history, record, 1200L)))
        assertEquals(1200L, ModUpdateHistory.load(history).single().rolledBackAtMillis)
    }

    @Test
    fun `rollback 归档目录被占时返回失败且不改 mods 和历史`() = runBlocking<Unit> {
        val (gameDir, record, nullableHistory) = installForRollback("rollback-archive-blocked")
        val history = assertNotNull(nullableHistory)
        val modsDir = modsDir(gameDir)
        val archiveRoot = File(File(history.text).parentFile, "mod-updates-rolled-back")
        archiveRoot.writeText("blocker", Charsets.UTF_8)
        val before = namesIn(File(modsDir.text))
        val historyBefore = File(history.text).readText(Charsets.UTF_8)

        val outcome = ModUpdateTransaction.rollback(modsDir, record, history, nowMillis = { 1300L })
        assertTrue(outcome is Outcome.Failed, "归档准备失败时回滚不能报成功，实际是 $outcome")
        assertEquals(before, namesIn(File(modsDir.text)))
        assertEquals("0.6.0", jarVersion(File(modsDir.text, record.toFile)))
        assertEquals("0.5.13", jarVersion(File(modsDir.text, assertNotNull(record.oldDisabledFile))))
        assertEquals(historyBefore, File(history.text).readText(Charsets.UTF_8))
        assertFalse(ModUpdateHistory.load(history).single().rolledBack)
        assertEquals("blocker", archiveRoot.readText(Charsets.UTF_8))
    }

    @Test
    fun `待回滚记录隐藏旧备份而已回滚记录不隐藏`() = runBlocking<Unit> {
        val (_, record, _) = installForRollback("rollback-hidden-backups")
        val pending = record.copy(id = "pending", oldDisabledFile = "pending.jar.disabled")
        val done = record.copy(id = "done", oldDisabledFile = "done.jar.disabled", rolledBack = true, rolledBackAtMillis = 1L)
        val legacy = record.copy(id = "legacy", oldDisabledFile = null)
        val blank = record.copy(id = "blank", oldDisabledFile = " ")
        assertEquals(setOf("pending.jar.disabled"), ModUpdateHistory.hiddenRollbackBackups(listOf(pending, done, legacy, blank)))
        assertEquals(emptySet(), ModUpdateHistory.hiddenRollbackBackups(listOf(done, legacy, blank)))
    }
}
