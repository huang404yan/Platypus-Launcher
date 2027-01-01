package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.PathCompare
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 三种「不能删」的情况。
 *
 * 都做成明确的枚举而不是一句人话字符串：界面要据此决定按钮是不是灰的，
 * 测试也要断言「到底是哪一种拒绝」，字符串比对太脆。
 */
enum class DeletionRefusal {
    /** 版本目录不存在（多半是已经被删过一次，或者 id 打错了）。 */
    VERSION_DIR_MISSING,

    /** 目录跑到 <gameRoot>/versions/ 之外了。宁可拒绝，也不能删别人的目录。 */
    OUTSIDE_GAME_ROOT,

    /** instances.json 里还有另一条记录指着同一个目录，删了会连累那个实例。 */
    SHARED_BY_INSTANCES,

    /** 用户自己把这一版锁上了（[Instance.locked]），界面上的删除按钮该是灰的，别给「还要删吗」。 */
    LOCKED,
}

/**
 * 删除一个版本目录之前算出来的「将要发生什么」。
 *
 * 单独做成数据类，是为了让界面能在动手之前把「删哪个绝对路径、多少文件、多大、
 * 存档留不留」摆给用户看；也让 inspect 与 delete 之间的判断能被单测逐项覆盖。
 *
 * @param versionDir 目标目录的绝对路径（已 canonical 化，避免 ../ 之类的花招）
 * @param refusal 不能删的原因；null 表示可以删
 * @param refusalReason 给界面直接显示的中文原因
 * @param fileCount 目录下普通文件个数（不含目录本身；带加载器时把 [DeletionPlan.loaderArtifactDirs]
 *   里那些目录的文件也计进去，确认框显示的就是真正会删掉的数字）
 * @param totalBytes 目录下所有普通文件的字节数（口径同 [DeletionPlan.fileCount]）
 * @param savesFileCount / savesBytes 存档目录单独统计一份，界面要显示「保留的存档有多大」
 * @param sharedWith 共用同一目录的其他实例（id + 目录），只在不共用时为空
 */
data class DeletionPlan(
    val gameRoot: FsPath,
    val instanceId: String,
    val versionDir: FsPath,
    val refusal: DeletionRefusal? = null,
    val refusalReason: String = "",
    val fileCount: Int = 0,
    val totalBytes: Long = 0L,
    val hasMods: Boolean = false,
    val hasSaves: Boolean = false,
    val savesFileCount: Int = 0,
    val savesBytes: Long = 0L,
    val hasResourcePacks: Boolean = false,
    val sharedWith: List<String> = emptyList(),
    /**
     * 随本次删除一并清掉的加载器产物目录（主版本 json 的 inheritsFrom 指向的原版目录）。
     *
     * 装加载器必然把原版目录建出来（Forge/NeoForge 的 installer 拿它当父版本），
     * 只删带加载器那条会留下这条原版目录，下次扫描它就变成一条新的「原版实例」，
     * 用户得再删一次。收进来的判据见 [InstanceDeleter.loaderArtifactDirs]：
     * 真的只是加载器顺带建出来的才收，里面有用户数据或被别处共用的一律不收。
     */
    val loaderArtifactDirs: List<FsPath> = emptyList(),
) {
    /** 能不能删；界面据此禁用「删除」按钮。 */
    val deletable: Boolean get() = refusal == null
}

/** 删除失败时指出「哪个文件 / 什么错」，不能只说一句「删除失败」。 */
data class DeleteFailure(
    val path: String,
    val message: String,
)

/** 一次删除的结果。失败时也要把「已经改成了什么名字」告诉用户，否则找不回来。 */
data class DeleteOutcome(
    val ok: Boolean,
    val instanceId: String,
    val versionDir: FsPath,
    /** 现在磁盘上的目录名：成功且真的删掉了是 null；回滚后是原路径；回收站模式是改名后的路径。 */
    val renamedTo: FsPath? = null,
    val deletedFiles: Int = 0,
    val freedBytes: Long = 0L,
    /** 存档是否被保留（includeSaves=false 且确实有存档时为 true）。 */
    val savesKept: Boolean = false,
    /** 存档被挪到了哪里；没有存档或连存档一起删时为 null。 */
    val savesMovedTo: FsPath? = null,
    val failure: DeleteFailure? = null,
    /** 失败之后是否成功把目录名改了回来。 */
    val rolledBack: Boolean = false,
) {
    /** 给界面/日志用的一句总结。 */
    fun summary(strings: UiStrings = UiStringsZhCn): String {
        if (!ok) {
            val detail = failure?.let { it.path + " — " + it.message } ?: strings.instanceDeleteUnknownError()
            return if (rolledBack) strings.instanceDeleteFailedRolledBack(detail)
            else strings.instanceDeleteFailedKept(detail, renamedTo?.text ?: versionDir.text)
        }
        val renamed = renamedTo
        return if (renamed != null) strings.instanceDeleteRenamed(versionDir.name, renamed.name)
        else strings.instanceDeleteDone(versionDir.name, deletedFiles, formatBytes(freedBytes))
    }
}

/** 字节数转成便于阅读的 MB/GB；界面提示用。 */
fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return bytes.toString() + " B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.ROOT, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.ROOT, "%.1f MB", mb)
    return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0)
}

/**
 * 删除一个已登记实例对应的版本目录。
 *
 * 为什么不用回收站库：项目是纯 Kotlin + 零第三方依赖，Windows 的回收站要走 COM
 * （JNA/JNI），Linux 要走 XDG trash 规范，两条路都给 APK 与桌面端加一堆平台代码。
 * 这里退一步用「同卷改名 + 递归删」：改名是原子的、失败也无损，改名之后再删，
 * 中途出错还能把名字改回来，用户至少能找回目录。
 *
 * 所有磁盘操作都是同步阻塞的，调用方（界面）负责放到 Dispatchers.IO。
 */
object InstanceDeleter {

    /** 默认的实例索引位置，与 [JsonInstanceRepository.defaultIndexFile] 保持一致。 */
    fun defaultIndexFile(gameRoot: FsPath): FsPath = JsonInstanceRepository.defaultIndexFile(gameRoot)

    /**
     * 算出删除计划，不写盘。
     *
     * @param indexFile 实例索引；默认 <gameRoot>/platypus/instances.json，测试可以换成别的文件
     */
    fun inspect(
        gameRoot: FsPath,
        instanceId: String,
        indexFile: FsPath = defaultIndexFile(gameRoot),
        knownInstances: List<Instance>? = null,
        strings: UiStrings = UiStringsZhCn,
    ): DeletionPlan {
        val id = instanceId.trim()
        val versionsRoot = gameRoot.child("versions")
        val raw = versionsRoot.child(id)

        // ① 越界：id 里带分隔符、或 canonical 之后不在 versions/ 下面，一律拒绝。
        //    先于「存在性」判断，否则 ../ 指向的目录恰好存在时会被当成正常目标。
        if (id.isEmpty() || !isInside(raw, versionsRoot)) {
            return DeletionPlan(
                gameRoot = gameRoot,
                instanceId = id,
                versionDir = LocalFiles.parsePath(raw.text),
                refusal = DeletionRefusal.OUTSIDE_GAME_ROOT,
                refusalReason = strings.instanceDeleteOutsideRoot(versionsRoot.text, raw.text),
            )
        }

        val dir = canonical(raw)

        // ② 用户锁上了。这一步只读登记、不看磁盘：锁的语义是「我说了别删」，
        //    目录现状如何是后面几步的事，先把它拦住，用户才不会在确认框里点到最后才发现删不了。
        val records = knownInstances ?: JsonInstanceRepository(indexFile, strings).snapshot()
        if (records.firstOrNull { it.id == id }?.locked == true) {
            return DeletionPlan(
                gameRoot = gameRoot,
                instanceId = id,
                versionDir = dir,
                refusal = DeletionRefusal.LOCKED,
                refusalReason = strings.instanceDeleteLocked(),
            )
        }

        // ③ 目录不存在
        if (!LocalFiles.isDirectory(dir)) {
            return DeletionPlan(
                gameRoot = gameRoot,
                instanceId = id,
                versionDir = dir,
                refusal = DeletionRefusal.VERSION_DIR_MISSING,
                refusalReason = strings.instanceDeleteDirMissing(dir.text),
            )
        }

        // ④ 多实例共用：instances.json 里还有别的记录指着同一目录。
        //    用 instanceKey 的同一套归一化（反斜杠/大小写）比较，避免 Windows 上 A:/x 与 a:\x 被当成两处。
        val others = sharedRecords(records, id, dir)

        val files = measure(dir)
        val savesDir = dir.child("saves")
        val saves = if (LocalFiles.isDirectory(savesDir)) measure(savesDir) else 0 to 0L

        val refusal = if (others.isEmpty()) null else DeletionRefusal.SHARED_BY_INSTANCES
        // 带加载器的实例把 inheritsFrom 指向的原版目录一并算进删除计划（判据见
        // [loaderArtifactDirs]）：删了 Forge 留下一条原版实例要再删一次，是走查点名的问题。
        val artifacts = if (others.isEmpty()) loaderArtifactDirs(gameRoot, id, dir, records) else emptyList()
        val artifactStats = artifacts.fold(0 to 0L) { acc, artifactDir ->
            val measured = measure(artifactDir)
            (acc.first + measured.first) to (acc.second + measured.second)
        }
        return DeletionPlan(
            gameRoot = gameRoot,
            instanceId = id,
            versionDir = dir,
            refusal = refusal,
            refusalReason = if (others.isEmpty()) "" else
                strings.instanceDeleteShared(others.size, others),
            fileCount = files.first + artifactStats.first,
            totalBytes = files.second + artifactStats.second,
            hasMods = LocalFiles.isDirectory(dir.child("mods")),
            hasSaves = LocalFiles.isDirectory(savesDir),
            savesFileCount = saves.first,
            savesBytes = saves.second,
            hasResourcePacks = LocalFiles.isDirectory(dir.child("resourcepacks")),
            sharedWith = others,
            loaderArtifactDirs = artifacts,
        )
    }

    /**
     * 执行删除。
     *
     * @param includeSaves 是否连 saves/ 一起删。默认 false：存档是用户唯一不能重新下载的东西。
     * @param moveToRecycleBin true 时只把目录改名为 <dir>.deleting-<时间戳>，不递归删除（本地回收站）。
     *   之所以保留这个参数：以后界面要出「移到回收站」按钮时，不必再改一次实现。
     */
    fun delete(
        plan: DeletionPlan,
        includeSaves: Boolean = false,
        moveToRecycleBin: Boolean = false,
        strings: UiStrings = UiStringsZhCn,
    ): DeleteOutcome {
        val base = DeleteOutcome(ok = false, instanceId = plan.instanceId, versionDir = plan.versionDir)

        // 不可删的计划直接拒绝，绝不「尽力而为」。
        if (!plan.deletable) {
            return base.copy(failure = DeleteFailure(plan.versionDir.text, plan.refusalReason))
        }

        val dir = plan.versionDir
        val stamp = timestamp()
        val renamed = LocalFiles.parsePath(dir.parent?.text.orEmpty() + "/" + dir.name + ".deleting-" + stamp)

        // ① 先把存档搬出去。搬移走 rename（同卷瞬时、不复制），失败就什么都不动。
        var savesMovedTo: FsPath? = null
        val savesDir = dir.child("saves")
        if (!includeSaves && LocalFiles.isDirectory(savesDir)) {
            val backupRoot = plan.gameRoot.child("platypus").child("saves-backup")
            val target = backupRoot.child(safeName(plan.instanceId) + "-" + stamp)
            LocalFiles.makeDirs(backupRoot)
            if (LocalFiles.move(savesDir, target) !is Outcome.Ok) {
                return base.copy(
                    failure = DeleteFailure(savesDir.text, strings.instanceDeleteSavesMoveFailed()),
                    savesKept = true,
                )
            }
            savesMovedTo = target
        }

        // ② 改名成 .deleting-<时间戳>：这一步失败说明目录被占用，先别动别的。
        if (safeRename(dir, renamed) !is Outcome.Ok) {
            savesMovedTo?.let { LocalFiles.move(it, savesDir) }
            return base.copy(
                failure = DeleteFailure(dir.text, strings.instanceDeleteRenameFailed()),
                savesKept = savesMovedTo != null,
            )
        }

        if (moveToRecycleBin) {
            return DeleteOutcome(
                ok = true,
                instanceId = plan.instanceId,
                versionDir = dir,
                renamedTo = renamed,
                savesKept = savesMovedTo != null,
                savesMovedTo = savesMovedTo,
            )
        }

        // ③ 递归删。必须先删文件再删目录，否则目录非空删不掉（[LocalFiles.walkFiles] 由深到浅给）。
        val stats = deleteTree(renamed, strings)
        if (stats.failures.isNotEmpty()) {
            // 回滚：名字改回去，存档放回原位，用户还能手工处理剩下的文件。
            val back = safeRename(renamed, dir) is Outcome.Ok
            var restoredSaves: FsPath? = null
            if (back && savesMovedTo != null) {
                if (LocalFiles.move(savesMovedTo, dir.child("saves")) is Outcome.Ok) restoredSaves = savesMovedTo
            }
            return DeleteOutcome(
                ok = false,
                instanceId = plan.instanceId,
                versionDir = dir,
                renamedTo = if (back) dir else renamed,
                deletedFiles = stats.files,
                freedBytes = stats.bytes,
                savesKept = restoredSaves != null,
                savesMovedTo = restoredSaves,
                failure = stats.failures.first(),
                rolledBack = back,
            )
        }

        // ④ 目录本身如果还残留（不该有），也算失败，不能报「删干净了」。
        if (LocalFiles.exists(renamed)) {
            return DeleteOutcome(
                ok = false,
                instanceId = plan.instanceId,
                versionDir = dir,
                renamedTo = renamed,
                deletedFiles = stats.files,
                freedBytes = stats.bytes,
                failure = DeleteFailure(renamed.text, strings.instanceDeleteDirStillThere()),
                savesKept = savesMovedTo != null,
                savesMovedTo = savesMovedTo,
            )
        }

        // ⑤ 加载器产物（inheritsFrom 指向的原版目录）一并清掉：留着会被扫描成一条新的
        //    「原版实例」，用户得再删一次。inspect 已确认这些目录里没有存档/模组、没有
        //    别的登记或版本继承它们。删失败不回滚 —— 主目录已经删净，为它回滚只会更乱；
        //    把卡住的路径报给用户，剩下的残留他自己能看见、能再删。
        var artifactFiles = 0
        var artifactBytes = 0L
        var artifactFailure: DeleteFailure? = null
        for (artifactDir in plan.loaderArtifactDirs) {
            val artifactRenamed = LocalFiles.parsePath(
                artifactDir.parent?.text.orEmpty() + "/" + artifactDir.name + ".deleting-" + stamp,
            )
            if (safeRename(artifactDir, artifactRenamed) !is Outcome.Ok) {
                artifactFailure = DeleteFailure(artifactDir.text, strings.instanceDeleteRenameFailed())
                break
            }
            val artifactStats = deleteTree(artifactRenamed, strings)
            artifactFiles += artifactStats.files
            artifactBytes += artifactStats.bytes
            if (artifactStats.failures.isNotEmpty() || LocalFiles.exists(artifactRenamed)) {
                artifactFailure = artifactStats.failures.firstOrNull()
                    ?: DeleteFailure(artifactRenamed.text, strings.instanceDeleteDirStillThere())
                break
            }
        }

        return DeleteOutcome(
            ok = artifactFailure == null,
            instanceId = plan.instanceId,
            versionDir = dir,
            deletedFiles = stats.files + artifactFiles,
            freedBytes = stats.bytes + artifactBytes,
            savesKept = savesMovedTo != null,
            savesMovedTo = savesMovedTo,
            failure = artifactFailure,
        )
    }

    /** 删除统计：删了多少、释放多少、哪几个删不掉。 */
    private class TreeStats(val files: Int, val bytes: Long, val failures: List<DeleteFailure>)

    private fun deleteTree(root: FsPath, strings: UiStrings): TreeStats {
        var files = 0
        var bytes = 0L
        val failures = mutableListOf<DeleteFailure>()
        // 先删文件（由深到浅），再删空目录：目录非空删不掉，顺序不能反。
        for (entry in LocalFiles.walkFiles(root)) {
            val length = LocalFiles.sizeOrZero(entry)
            when (val done = LocalFiles.delete(entry)) {
                is Outcome.Ok -> {
                    files++
                    bytes += length
                }
                else -> {
                    // 只记第一条：后面的多半是「父目录非空」的连带失败，全列出来反而看不清根因。
                    if (failures.isEmpty()) {
                        val hint = if (LocalFiles.exists(entry)) strings.instanceDeleteDenied() else strings.instanceDeleteFileGone()
                        failures += DeleteFailure(entry.text, hint)
                    }
                }
            }
        }
        if (failures.isEmpty()) {
            LocalFiles.deleteTree(root)
            if (LocalFiles.exists(root)) {
                failures += DeleteFailure(root.text, strings.instanceDeleteDirStillThere())
            }
        }
        return TreeStats(files, bytes, failures)
    }

    /** 统计一个目录下普通文件的个数与总字节。 */
    private fun measure(dir: FsPath): Pair<Int, Long> {
        val total = LocalFiles.measure(dir)
        return total.files to total.bytes
    }

    /**
     * 除自己之外、目录与 [dir] 相同的记录。
     *
     * [all] 是调用方给的那一份完整登记（界面手上已经有 list() 的结果，而 inspect 是
     * 同步函数、调不了 suspend 的 list()）。调用方没给时由 inspect 自己从 indexFile 读一次，
     * 锁判断与共用判断用同一份，不会出现「两次读盘之间被人改了」的错位。
     */
    private fun sharedRecords(
        all: List<Instance>,
        instanceId: String,
        dir: FsPath,
    ): List<String> {
        return all.filter { it.id != instanceId }
            .filter { samePath(LocalFiles.parsePath(it.directory), dir) }
            .map { it.name.ifBlank { it.id } + "（" + it.id + "）" }
    }

    /** 归一化路径后判断是不是同一个目录。Windows 大小写不敏感，统一 lowercase 比。 */
    private fun samePath(a: FsPath, b: FsPath): Boolean = PathCompare.sameAs(a, b)

    /** child 是否在 parent 之内（含相等）。父级比较走 [PathCompare]，解析后再比，防 `../` 与符号链接绕过。 */
    internal fun isInside(child: FsPath, parent: FsPath): Boolean = PathCompare.isInside(child, parent)

    private fun canonical(f: FsPath): FsPath = PathCompare.resolve(f)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * 找出随这次删除一并清掉的加载器产物目录：主版本 json 的 inheritsFrom 指向的原版目录。
     *
     * 装 Forge/NeoForge 时官方 installer 必然把原版目录建出来（Fabric/Quilt/OptiFine 也写
     * inheritsFrom 指回它），删掉带加载器那条会留下这条原版目录，下次扫描它就变成一条
     * 新的「原版实例」，用户得再删一次。只收「真的只是加载器顺带建出来的」目录，
     * 下面四条判据有一条不满足就整个不收 —— 宁可留着让用户手动删，也不误删：
     * ① 自己是纯原版（json 没有 inheritsFrom，id 也认不出加载器）；
     * ② 里面没有 saves/、mods/、resourcepacks/（有用户数据的不动）；
     * ③ 没有别的登记指着它（那是用户自己下过的原版实例，登记还在）；
     * ④ 盘上没有别的版本继承它（Forge 叠 OptiFine 时先删会把另一条弄残）。
     */
    private fun loaderArtifactDirs(
        gameRoot: FsPath,
        instanceId: String,
        dir: FsPath,
        records: List<Instance>,
    ): List<FsPath> {
        val versionsRoot = gameRoot.child("versions")
        val inherits = inheritsFromOf(dir, instanceId) ?: return emptyList()
        if (inherits.equals(instanceId, ignoreCase = true)) return emptyList()
        val base = versionsRoot.child(inherits)
        if (!LocalFiles.isDirectory(base) || !isInside(base, versionsRoot)) return emptyList()
        val baseJson = readJsonObject(base.child(inherits + ".json")) ?: return emptyList()
        if (hasInheritsFrom(baseJson)) return emptyList()
        if (InstanceScanner.detectLoader(inherits).first != LoaderKind.VANILLA) return emptyList()
        for (userDir in listOf("saves", "mods", "resourcepacks")) {
            if (LocalFiles.isDirectory(base.child(userDir))) return emptyList()
        }
        if (records.any { it.id != instanceId && samePath(LocalFiles.parsePath(it.directory), base) }) {
            return emptyList()
        }
        val otherInheritor = LocalFiles.childrenOrEmpty(versionsRoot)
            .filter { LocalFiles.isDirectory(it) && !it.name.equals(instanceId, ignoreCase = true) }
            .any { sibling ->
                readJsonObject(sibling.child(sibling.name + ".json"))
                    ?.let { hasInheritsFrom(it, inherits) } == true
            }
        if (otherInheritor) return emptyList()
        return listOf(base)
    }

    private fun readJsonObject(file: FsPath): JsonObject? =
        (LocalFiles.readText(file) as? Outcome.Ok)?.value?.let { text ->
            runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
        }

    private fun inheritsFromOf(dir: FsPath, id: String): String? =
        readJsonObject(dir.child(id + ".json"))?.let { element ->
            (element["inheritsFrom"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        }

    private fun hasInheritsFrom(element: JsonObject, target: String? = null): Boolean {
        val value = (element["inheritsFrom"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: return false
        return target == null || value.equals(target, ignoreCase = true)
    }

    /** 改名；目标已存在时先加序号，避免 Windows 上改名直接失败。 */
    private fun safeRename(from: FsPath, to: FsPath): Outcome<FsPath> = LocalFiles.rename(from, to)

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())

    /** 版本 id 里可能出现路径分隔符之外的怪字符，兜底换成下划线再拿去当目录名。 */
    private fun safeName(raw: String): String {
        val cleaned = raw.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.') ch else '_'
        }.joinToString("")
        return cleaned.ifBlank { "instance" }
    }
}
