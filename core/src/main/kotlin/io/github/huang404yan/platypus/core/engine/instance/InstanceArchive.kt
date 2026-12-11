package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.fs.relativeOrNull
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 一个整实例备份包里的元信息。
 *
 * 为什么要把整条 [Instance] 记进包里：版本目录里那堆文件只能说明「装了什么」，
 * 说不清「用户把它叫什么、给了多少内存、加过哪些 JVM 参数、是不是置顶过」。
 * 这些都在 instances.json 里，而还原的目标机器上那份 instances.json 根本不存在。
 * 不带的话，还原出来的实例只能按目录名重建一条默认记录，用户得从头再调一遍。
 *
 * [directory] 存的是导出那台机器上的绝对路径，**只作参考**：还原时一律按目标机的
 * 游戏根目录重新算，绝不照抄（照抄就会写到别人机器上的另一个盘去）。
 */
@Serializable
data class InstanceArchiveManifest(
    val format: String = InstanceArchive.FORMAT,
    val version: Int = InstanceArchive.VERSION,
    /** 导出时的毫秒时间戳。 */
    val exportedAt: Long = 0L,
    /** 导出时打进去的文件数（不含这份元信息本身）。 */
    val files: Int = 0,
    /** 导出时打进去的字节数。 */
    val bytes: Long = 0L,
    val instance: Instance,
)

/** 一次整实例备份的结果。 */
data class InstanceArchiveResult(
    /** 打出来的 zip。 */
    val zip: FsPath,
    /** 被备份的那条记录（原样，没改）。 */
    val instance: Instance,
    /** 包里有多少个文件（不含元信息）。 */
    val files: Int,
    val bytes: Long,
    /** 因为路径不安全或读不动而跳过的条目数。大于 0 时界面要如实说。 */
    val skipped: Int,
)

/** 一次整实例还原的结果。 */
data class InstanceRestoreResult(
    /** 还原出来的版本 id，也就是新目录名。 */
    val versionId: String,
    /** 还原出来的版本目录 `<gameRoot>/versions/<新 id>`。 */
    val dir: FsPath,
    /** 按包里的记录重建的实例，交给调用方去 InstanceRepository.save。 */
    val instance: Instance,
    val files: Int,
    val bytes: Long,
    /** 包里记的导出时间（0 = 包里没记）。 */
    val exportedAt: Long,
)

/**
 * 把一个实例整个打成 zip，或者从 zip 还原回来。
 *
 * 与 [Saves] 的分工：那个只管 `saves/` 下面单个世界，备份出来是「一份世界」；
 * 这里是「一整个实例」—— 版本 json、client jar、mods、config、存档、资源包、光影、
 * 甚至 natives 解压目录，一次带走。换机器、换盘、试炸了想回滚，用的都是这个。
 *
 * 与 [InstanceCopier] 的分工：那个是在同一台机器上复制出第二份能直接启动的实例；
 * 这个产出的是**离线包**，不依赖任何一边的目录结构，拷到哪台机器上都能还原。
 *
 * 包里第一项永远是 [MANIFEST_NAME]，里面是 [InstanceArchiveManifest]。
 * 其余条目一律相对版本目录，用 `/` 分隔 —— 与 [Saves.backup] 同一套约定，
 * 解开就是一份能直接塞回 `versions/` 的目录。
 */
object InstanceArchive {

    /** 备份包里那份元信息的条目名。 */
    const val MANIFEST_NAME: String = "platypus-instance.json"

    /** 包格式标识。读的时候对不上就是别的包，不是我们的。 */
    const val FORMAT: String = "platypus-instance"

    /** 格式版本。以后改字段时靠它判断能不能读。 */
    const val VERSION: Int = 1

    /** 备份失败时卡住的阶段名。 */
    fun stageBackup(strings: UiStrings = UiStringsZhCn): String = strings.instanceStageBackup

    /** 还原失败时卡住的阶段名。 */
    fun stageRestore(strings: UiStrings = UiStringsZhCn): String = strings.instanceStageRestore

    /**
     * 一个实例最多打多少个文件。
     *
     * 与 [Saves.MAX_BACKUP_FILES] 同一个量级：再多就不是「备份一个实例」，
     * 是把整个游戏目录打包了（libraries 与 assets 几万个文件，那些是所有实例共用的，
     * 本来也不在这个目录里）。
     */
    const val MAX_FILES: Int = 50_000

    private val PRETTY = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** 界面上那个「保存为」对话框建议的文件名。 */
    fun suggestedNameOf(instance: Instance): String = instance.id.ifBlank { "instance" } + ".zip"

    /**
     * 把 [instance] 整个打成 [target] 这个 zip。
     *
     * 先写临时文件、成功才换上 —— 中途失败不留下半个包。目标已存在时照成功（覆盖），
     * 因为调用方是用户在「保存为」对话框里明确挑的这个位置。
     *
     * [onProgress] 收的是「已经写了几个文件、一共几个」。
     */
    fun backup(
        instance: Instance,
        target: FsPath,
        strings: UiStrings = UiStringsZhCn,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Outcome<InstanceArchiveResult> {
        val layout = InstanceLayouts.of(instance)
        val source = layout.versionDir
        if (!LocalFiles.isDirectory(source)) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageBackup(strings),
                    message = strings.instanceFailNoVersionDir(source.text),
                    hint = strings.instanceFailNoVersionDirHint,
                ),
            )
        }
        val files = LocalFiles.walkFiles(source, maxFiles = MAX_FILES)
        if (files.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageBackup(strings),
                    message = strings.instanceFailNoFiles(source.text),
                    hint = strings.instanceFailNoFilesHint,
                ),
            )
        }
        if (files.size >= MAX_FILES) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageBackup(strings),
                    message = strings.instanceFailTooManyFiles(files.size, MAX_FILES),
                    hint = strings.instanceFailTooManyFilesHint,
                ),
            )
        }

        val totalBytes = files.sumOf { LocalFiles.sizeOrZero(it) }
        val manifest = InstanceArchiveManifest(
            exportedAt = System.currentTimeMillis(),
            files = files.size,
            bytes = totalBytes,
            instance = instance,
        )
        val temp = FsPath(target.text + ".part")
        var written = 0
        var skipped = 0
        try {
            val out = LocalFiles.openOutput(temp)
                ?: throw IOException(strings.instanceErrNoBackupFile(temp.text))
            ZipOutputStream(out.buffered()).use { zip ->
                writeText(zip, MANIFEST_NAME, PRETTY.encodeToString(InstanceArchiveManifest.serializer(), manifest))
                for (file in files) {
                    val relative = LocalFiles.relativeText(source, file) ?: continue
                    // 根目录下真有一个同名文件时让给元信息：宁可少带这一个，也不能把包写坏。
                    if (relative == MANIFEST_NAME) {
                        skipped++
                        continue
                    }
                    val safe = relativeOrNull(relative)
                    if (safe == null) {
                        skipped++
                        continue
                    }
                    val input = LocalFiles.openInput(file)
                        ?: throw IOException(strings.instanceErrUnreadable(file.name))
                    zip.putNextEntry(ZipEntry(safe))
                    input.use { it.copyTo(zip) }
                    zip.closeEntry()
                    written++
                    onProgress(written, files.size)
                }
            }
            when (val moved = LocalFiles.replace(temp, target)) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> throw IOException(moved.reason.message, moved.reason.cause)
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        } catch (e: IOException) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageBackup(strings),
                    message = strings.instanceFailWriteBackup(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.instanceFailWriteBackupHint,
                ),
            )
        } finally {
            if (LocalFiles.exists(temp)) LocalFiles.delete(temp)
        }
        return Outcome.Ok(
            InstanceArchiveResult(
                zip = target,
                instance = instance,
                files = written,
                bytes = totalBytes,
                skipped = skipped,
            ),
        )
    }

    /**
     * 从 [zip] 还原一个实例到 `<gameRoot>/versions/<id>`。
     *
     * [newId] 留空时用包里记的那个 id；撞名时自动往后找 `_2`、`_3`，绝不覆盖
     * —— 还原是「把别人的东西放进来」，覆盖等于替用户删了他原来的那一份。
     *
     * 失败时把已经解了一半的目录清掉：半份实例比没有更糟，用户会以为还原成了。
     */
    fun restore(
        zip: FsPath,
        gameRoot: FsPath,
        newId: String = "",
        strings: UiStrings = UiStringsZhCn,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Outcome<InstanceRestoreResult> {
        if (!LocalFiles.isFile(zip)) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.instanceFailNoBackupFile(zip.text),
                    hint = strings.instanceFailNoBackupFileHint,
                ),
            )
        }
        val manifest = when (val read = readManifest(zip, strings)) {
            is Outcome.Ok -> read.value
            is Outcome.Failed -> return read
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        if (manifest.format != FORMAT) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.instanceFailNotInstance(manifest.format),
                    hint = strings.instanceFailNotInstanceHint(MANIFEST_NAME),
                ),
            )
        }
        if (manifest.version > VERSION) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.instanceFailNewerFormat(manifest.version),
                    hint = strings.instanceFailNewerFormatHint,
                ),
            )
        }

        // 先只读条目名，把打不开的包挡在动盘之前 —— 能早失败的不要留半份。
        val entries: List<Pair<String, String>> = try {
            val reader = LocalFiles.openZipReader(zip)
                ?: throw IOException(strings.savesErrNotZip)
            reader.use { archive ->
                archive.names()
                    .filter { it != MANIFEST_NAME }
                    .mapNotNull { raw -> relativeOrNull(raw)?.let { raw to it } }
            }
        } catch (e: IOException) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailZipUnreadable(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.savesFailZipUnreadableHint,
                ),
            )
        }
        if (entries.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.instanceFailZipEmpty,
                    hint = strings.instanceFailZipEmptyHint,
                ),
            )
        }

        val wanted = newId.trim().ifBlank { manifest.instance.id.trim() }.ifBlank { "instance" }
        val targetId = InstanceDuplicator.nextFreeId(gameRoot, wanted)
        val target = gameRoot.child(InstanceLayouts.VERSIONS_DIR_NAME).child(targetId)
        when (val made = LocalFiles.makeDirs(target)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.instanceFailNoInstanceDir(made.reason.message),
                    hint = strings.instanceFailNoInstanceDirHint,
                ),
            )
            Outcome.Cancelled -> return Outcome.Cancelled
        }

        var done = 0
        var bytes = 0L
        try {
            val reader = LocalFiles.openZipReader(zip)
                ?: throw IOException(strings.savesErrNotZip)
            reader.use { archive ->
                for ((entryName, relative) in entries) {
                    val out = target.child(relative)
                    // 真写盘之前再按解析后的路径比一次：条目名里的 `..` 已经在 relativeOrNull 挡掉，
                    // 这一层防的是符号链接把落点绕到实例目录外面去。
                    val inside = when (val checked = LocalFiles.isInside(out, target)) {
                        is Outcome.Ok -> checked.value
                        is Outcome.Failed -> false
                        Outcome.Cancelled -> return Outcome.Cancelled
                    }
                    if (!inside) continue
                    out.parent?.let { LocalFiles.makeDirs(it) }
                    archive.extract(entryName, out)
                    bytes += LocalFiles.sizeOrZero(out)
                    done++
                    onProgress(done, entries.size)
                }
            }
        } catch (e: Exception) {
            LocalFiles.deleteTree(target)
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.instanceFailRestore(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.instanceFailRestoreHint,
                ),
            )
        }

        // 包里那对版本壳是按导出时那个 id 命名的（<旧 id>.json / <旧 id>.jar）。目标 id 变了就必须
        // 跟着改名并改写 json 里的 id —— 不改的话启动器按 <新 id>.json 去找，什么都找不到，实例直接起不来。
        if (targetId != manifest.instance.id) renameShell(target, manifest.instance.id, targetId)

        // 撞名换了 id 时名字也跟着换：留着原来的名字会出现两张一模一样的卡，
        // 用户分不清哪张是刚还原的。没撞名就保住包里那个名字（那是用户自己起的）。
        val keptName = if (targetId == manifest.instance.id) manifest.instance.name else targetId
        val made = manifest.instance.copy(
            id = targetId,
            name = keptName.ifBlank { targetId },
            directory = target.text,
            registered = false,
        )
        return Outcome.Ok(
            InstanceRestoreResult(
                versionId = targetId,
                dir = target,
                instance = made,
                files = done,
                bytes = bytes,
                exportedAt = manifest.exportedAt,
            ),
        )
    }

    /** 读包里那份元信息。读不到、不是 JSON、字段对不上，各说各话。 */
    private fun readManifest(zip: FsPath, strings: UiStrings): Outcome<InstanceArchiveManifest> {
        val text = try {
            val reader = LocalFiles.openZipReader(zip)
                ?: throw IOException(strings.savesErrNotZip)
            reader.use { archive ->
                archive.readText(MANIFEST_NAME)
                    ?: throw IOException(strings.instanceFailMissingManifest(MANIFEST_NAME))
            }
        } catch (e: IOException) {
            return Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.savesFailZipUnreadable(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.instanceFailNotInstanceHint(MANIFEST_NAME),
                ),
            )
        }
        return try {
            Outcome.Ok(PRETTY.decodeFromString(InstanceArchiveManifest.serializer(), text))
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = stageRestore(strings),
                    message = strings.instanceFailManifestUnreadable(e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = strings.instanceFailManifestUnreadableHint,
                ),
            )
        }
    }

    /**
     * 把顶层那对版本壳从 [oldId] 改名成 [newId]，并改写 json 里的 id 字段。
     *
     * 只动顶层：mods/ 或 saves/ 里真有个叫 <oldId>.json 的东西是用户的数据，不能碰。
     * 改名失败就让异常冒出去 —— 外层会把整个还原判成失败并清掉半成品目录，
     * 这比留下一个 id 对不上、点也点不动的实例强。
     */
    private fun renameShell(dir: FsPath, oldId: String, newId: String) {
        for (file in LocalFiles.childrenOrEmpty(dir)) {
            if (!LocalFiles.isFile(file)) continue
            val name = file.name
            val isJson = InstanceDuplicator.isOurVersionJson(name, oldId)
            if (!isJson && name != oldId + ".jar") continue
            val target = dir.child(InstanceDuplicator.renameFor(name, oldId, newId))
            if (isJson) {
                val text = (LocalFiles.readText(file) as? Outcome.Ok)?.value ?: continue
                LocalFiles.writeText(target, InstanceDuplicator.reidJson(text, newId))
            } else {
                LocalFiles.move(file, target)
            }
            if (LocalFiles.exists(file)) LocalFiles.delete(file)
        }
    }

    private fun writeText(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
}
