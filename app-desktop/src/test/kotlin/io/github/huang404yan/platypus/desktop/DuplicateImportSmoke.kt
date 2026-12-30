package io.github.huang404yan.platypus.desktop

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.install.ModpackImporter
import io.github.huang404yan.platypus.core.engine.install.ModpackStep
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.desktop.runtime.DesktopJavaRuntimeService
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.system.exitProcess

/**
 * 无头验收：同一个（游戏版本, 加载器）连续导入两个整合包，必须落成两条互不干扰的实例。
 *
 * 以前的行为是把第二个包装进同一个版本目录：两个包的 mods/ 挤在一起，表现为
 * 「导入完只剩一条实例」或「后导入的把前面的覆盖了」。现在期望 ——
 *
 *  1. 第一次导入落在 versions/1.20.1-fabric-<loader>/；
 *  2. 第二次导入复制出 versions/1.20.1-fabric-<loader>_2/，并登记成第二条实例；
 *  3. 两条实例的 directory 不同，各自 mods/ 里只有自己那份文件；
 *  4. 副本目录的 json 里 id 字段已改写成新目录名（不改的话启动器会去找老目录）。
 *
 * 这里不启动游戏：要验的是「导入不覆盖」，启动链路另有 modpackE2e 盯着。
 *
 * 参数：<游戏目录>（可选；留空时用 test-artifacts/_dup-import-smoke-<时间戳>） [loader 版本]
*
* 退出码：0 通过；2 造包失败；3 导入失败；4 断言失败；5 验收目录不干净。
*/
internal fun resolveSmokeGameDir(raw: String, stamp: String): File =
    (raw.takeIf { it.isNotBlank() }?.let(::File) ?: File("test-artifacts/_dup-import-smoke-$stamp")).absoluteFile

fun main(args: Array<String>) {
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
    val gameDir = resolveSmokeGameDir(args.getOrNull(0).orEmpty(), stamp)
    val packDir = File(gameDir.parentFile, "_dup-import-packs").absoluteFile
    val logDir = File("test-artifacts/_e2e-logs").apply { mkdirs() }
    val report = File(logDir, "dup-import-smoke-" + stamp + ".log")

    fun say(line: String) {
        val text = "[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS")) + "] " + line
        println(text)
        report.appendText(text + System.lineSeparator())
    }

    say("gameDir=" + gameDir.absolutePath)
    say("packDir=" + packDir.path)
    gameDir.mkdirs()
    val versionsDir = File(gameDir, "versions")
    if (versionsDir.listFiles()?.isNotEmpty() == true) {
        say("REFUSE: 验收目录里已有版本或实例，请换一个新的 -PdupDir 再跑：" + versionsDir.absolutePath)
        exitProcess(5)
    }
    packDir.mkdirs()

    // ── 造两个包：内置文件各不相同，装完一眼就能看出有没有串 ──
    // 两个包的游戏版本与 loader 版本完全一样 —— 这正是「会撞同一个版本目录」的触发条件。
    val loaderVersion = args.getOrElse(1) { "0.15.11" }
    val appleUrl = "https://cdn.modrinth.com/data/EsAfCjCV/versions/N5XeV21r/" +
        "appleskin-fabric-mc1.20.1-2.5.2.jar"
    val appleSha1 = "f859bb13130788ae2dc2e76a9c80c89e4bbbef5f"
    val appleSize = 1097240L
    val apiUrl = "https://cdn.modrinth.com/data/P7dR8mSH/versions/rvI2dfzR/" +
        "fabric-api-0.92.12%2B1.20.1.jar"
    val apiSha1 = "3e9cdd3e2f827ca9a259df9eb8e31949437b6bd4"
    val apiSize = 2137232L
    val apiName = "fabric-api-0.92.12+1.20.1.jar"

    fun indexOf(name: String, path: String, url: String, sha1: String, size: Long): String =
        """
        {
          "formatVersion": 1,
          "game": "minecraft",
          "versionId": "1.0.0",
          "name": "@NAME@",
          "summary": "鸭嘴兽重复导入验收",
          "files": [
            {
              "path": "@PATH@",
              "hashes": { "sha1": "@SHA1@" },
              "env": { "client": "required", "server": "required" },
              "downloads": [ "@URL@" ],
              "fileSize": @SIZE@
            }
          ],
          "dependencies": {
            "minecraft": "1.20.1",
            "fabric-loader": "@LOADER@"
          }
        }
        """.trimIndent()
            .replace("@NAME@", name)
            .replace("@PATH@", path)
            .replace("@SHA1@", sha1)
            .replace("@SIZE@", size.toString())
            .replace("@URL@", url)
            .replace("@LOADER@", loaderVersion)

    fun writePack(target: File, index: String) {
        ZipOutputStream(target.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("modrinth.index.json"))
            zip.write(index.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    val packA = File(packDir, "dup-pack-a.mrpack")
    val packB = File(packDir, "dup-pack-b.mrpack")
    try {
        writePack(
            packA,
            indexOf("鸭嘴兽验收包 A", "mods/appleskin-fabric-mc1.20.1-2.5.2.jar", appleUrl, appleSha1, appleSize),
        )
        writePack(
            packB,
            indexOf("鸭嘴兽验收包 B", "mods/" + apiName, apiUrl, apiSha1, apiSize),
        )
    } catch (e: Throwable) {
        say("PACK FAILED: " + e)
        exitProcess(2)
    }
    say("packA=" + packA.absolutePath + " bytes=" + packA.length())
    say("packB=" + packB.absolutePath + " bytes=" + packB.length())

    // 关掉全局扫描，跟 FabricE2e / ModpackE2e 一个理由：验的是「自动补 Java」那条分支。
    val javaService = DesktopJavaRuntimeService(gameRoot = gameDir.toFsPath(), scanGlobalLaunchers = false)
    val repository: InstanceRepository =
        JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir.toFsPath()))

    var lastStep: ModpackStep? = null
    fun importOnce(archive: FsPath, label: String): io.github.huang404yan.platypus.core.engine.install.ModpackImportOutcome {
        say("── IMPORT " + label + " " + archive.name)
        lastStep = null
        val done = try {
            kotlinx.coroutines.runBlocking {
                ModpackImporter.import(
                    archive = archive,
                    gameDir = gameDir.toFsPath(),
                    javaRuntimes = javaService,
                    instances = repository,
                    memoryMb = Instance.DEFAULT_MEMORY_MB,
                ) { p ->
                    if (p.step != lastStep) {
                        lastStep = p.step
                        say("  STEP " + p.step.name + " " + p.step.labelOf())
                    }
                    say("    " + p.step.name + " " + p.detail)
                }
            }
        } catch (e: Throwable) {
            say("IMPORT FAILED (unexpected): " + e)
            e.stackTrace.take(8).forEach { say("  at " + it) }
            exitProcess(3)
        }
        return when (done) {
            is Outcome.Ok -> done.value
            is Outcome.Failed -> {
                say("IMPORT FAILED stage=" + done.reason.stage + ": " + done.reason.message)
                done.reason.hint?.let { say("  hint: " + it) }
                done.reason.cause?.stackTrace?.take(8)?.forEach { say("  at " + it) }
                exitProcess(3)
            }
            Outcome.Cancelled -> {
                say("IMPORT CANCELLED")
                exitProcess(4)
            }
        }
    }

    val first = importOnce(packA.toFsPath(), "A")
    val second = importOnce(packB.toFsPath(), "B")

    var ok = true
    fun check(name: String, pass: Boolean, detail: String = "") {
        say((if (pass) "PASS " else "FAIL ") + name + (if (detail.isEmpty()) "" else " -> " + detail))
        if (!pass) ok = false
    }

    // ── 断言 ──
    val firstId = first.instance.id
    val secondId = second.instance.id
    val firstDir = FsPath(first.instance.directory)
    val secondDir = FsPath(second.instance.directory)
    say("first  id=" + firstId + " dir=" + firstDir.text)
    say("second id=" + secondId + " dir=" + secondDir.text)

    check("第一次导入没有加后缀", !secondId.isBlank() && firstId == firstId.trim(), firstId)
    check("第二次导入换了 id", secondId != firstId, secondId)
    check("第二个 id 带 _2 后缀", secondId.endsWith("_2"), secondId)
    check("两次导入目录不同", firstDir.text != secondDir.text)
    check("第二个目录存在", LocalFiles.isDirectory(secondDir), secondDir.text)
    check("第一个目录仍在", LocalFiles.isDirectory(firstDir), firstDir.text)
    check("两条实例都登记了", runBlockingList(repository).size >= 2, runBlockingList(repository).size.toString())
    check("实例 id 与目录名一致", secondDir.name == secondId, secondDir.name + " vs " + secondId)

    // mods 各归各的：A 里只有 appleskin，B 里只有 fabric-api
    val appleInFirst = firstDir.child("mods/appleskin-fabric-mc1.20.1-2.5.2.jar")
    val apiInSecond = secondDir.child("mods/" + apiName)
    check("A 的模组在 A 目录", LocalFiles.isFile(appleInFirst), appleInFirst.text)
    check("B 的模组在 B 目录", LocalFiles.isFile(apiInSecond), apiInSecond.text)
    check("A 目录里没有 B 的模组", !LocalFiles.isFile(firstDir.child("mods/" + apiName)))
    check("B 目录里没有 A 的模组", !LocalFiles.isFile(secondDir.child("mods/appleskin-fabric-mc1.20.1-2.5.2.jar")))
    if (LocalFiles.isFile(appleInFirst)) {
        check("A 的模组体积没变", LocalFiles.sizeOrZero(appleInFirst) == appleSize, LocalFiles.sizeOrZero(appleInFirst).toString())
    }
    if (LocalFiles.isFile(apiInSecond)) {
        check("B 的模组体积对得上", LocalFiles.sizeOrZero(apiInSecond) == apiSize, LocalFiles.sizeOrZero(apiInSecond).toString())
    }

    // 副本的版本壳：json 被改写 id、jar 跟着改名，且能独立解析出加载器
    val copyJson = secondDir.child(secondId + ".json")
    check("副本目录有 json", LocalFiles.isFile(copyJson), copyJson.text)
    if (LocalFiles.isFile(copyJson)) {
        val parsed = runCatching { parseVersionJson((LocalFiles.readText(copyJson) as? Outcome.Ok)?.value.orEmpty()) }.getOrNull()
        check("副本 json 能解析", parsed != null)
        check("副本 json 的 id 已改写", parsed?.id == secondId, parsed?.id ?: "null")
        check("副本 json 仍继承原版", parsed?.inheritsFrom == "1.20.1", parsed?.inheritsFrom ?: "null")
    }
    // 客户端 jar 不一定在实例目录里：Fabric/Quilt 的版本 json 是 inheritsFrom 型，
    // jar 落在父版本 versions/1.20.1/1.20.1.jar 上。真正要保证的是「副本还能解析出 jar」，
    // 所以拿 VersionResolver 走一遍，而不是直接看文件在不在。
    val resolved = io.github.huang404yan.platypus.core.engine.launch.VersionResolver.load(gameDir.toFsPath(), secondId)
    check("副本能解析成版本", resolved != null, secondId)
    check("副本能定位到客户端 jar", resolved?.clientJar?.let { LocalFiles.isFile(it) } == true, resolved?.clientJar?.text ?: "null")
    check("副本没带 A 的旧 json", !LocalFiles.isFile(secondDir.child(firstId + ".json")))

    val firstInstance = runBlockingList(repository).firstOrNull { it.id == firstId }
    val secondInstance = runBlockingList(repository).firstOrNull { it.id == secondId }
    check("A 实例仍是 FABRIC", firstInstance?.loader == LoaderKind.FABRIC, firstInstance?.loader?.name ?: "null")
    check("B 实例仍是 FABRIC", secondInstance?.loader == LoaderKind.FABRIC, secondInstance?.loader?.name ?: "null")
    check("A 的加载器版本认得出来", !firstInstance?.loaderVersion.isNullOrBlank(), firstInstance?.loaderVersion ?: "null")
    check("B 的加载器版本认得出来", !secondInstance?.loaderVersion.isNullOrBlank(), secondInstance?.loaderVersion ?: "null")
    check("两个实例名字不一样", firstInstance?.name != secondInstance?.name, (firstInstance?.name ?: "?") + " / " + (secondInstance?.name ?: "?"))

    say("RESULT ok=" + ok)
    say("report=" + report.absolutePath)
    if (!ok) {
        say("--- instances.json ---")
        val indexPath = JsonInstanceRepository.defaultIndexFile(gameDir.toFsPath())
        val indexBody = indexPath.takeIf { LocalFiles.isFile(it) }
            ?.let { (LocalFiles.readText(it) as? Outcome.Ok)?.value }
        indexBody?.lines()?.forEach { say("  | " + it) }
        exitProcess(4)
    }
    exitProcess(0)
}

private fun runBlockingList(repository: InstanceRepository): List<Instance> =
    kotlinx.coroutines.runBlocking { repository.list() }
