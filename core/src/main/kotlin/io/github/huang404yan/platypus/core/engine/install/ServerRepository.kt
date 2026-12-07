package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.settings.ConfigFiles
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.server.ServerSchedule
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * 装过一次、还想再开一次的服务端。
 *
 * 为什么不复用游戏实例的 [io.github.huang404yan.platypus.core.engine.instance.Instance]：
 * 服务端没有 versions/ 布局、不进启动页、也不需要 Java 探测那一套。硬塞进去会让
 * 「实例」列表里混进一堆点「启动」会报错的东西。
 *
 * @param directory 服务端目录（server.jar 或 Forge 的 run.bat 所在处）。
 * @param kind 装的时候选的加载器，只用来在列表上写清楚这是什么。
 * @param loaderVersion Paper 是构建号，Fabric 是 loader 版本，Forge / NeoForge 是加载器版本。
 * @param javaPath 装 Forge / NeoForge 时用的 Java；别的加载器不记。
 */
@Serializable
data class ServerEntry(
    val id: String,
    val name: String,
    val kind: ServerKind = ServerKind.VANILLA,
    val gameVersion: String,
    val loaderVersion: String? = null,
    val directory: String,
    val memoryMb: Int = ServerInstaller.DEFAULT_MEMORY_MB,
    val javaPath: String? = null,
    val createdAt: Long = 0L,
    /**
     * 这个服务端的定时任务与崩溃自动重启策略（2026-12-03 加）。
     *
     * 跟着登记一起存而不是单独一个文件：策略属于某个具体目录，脱离目录没有意义；
     * 分两个文件存就会出现「登记删了策略还在」或者反过来的半份状态。
     * 老版本写的 JSON 里没有这一段，反序列化时取默认值（全关），不会报错。
     */
    val schedule: ServerSchedule.Policy = ServerSchedule.Policy(),
) {
    /**
     * 列表上那一行：「Paper 1.20.1 196」「Forge 1.20.1 47.4.0」。
     *
     * 是方法不是属性：原版那一格的名字跟着界面语言走（中文「原版」/ 英文 Vanilla），
     * 而 [ServerEntry] 是存盘数据、不带语言状态，语言只能由调用方传进来。
     */
    fun titleOf(strings: UiStrings = UiStringsZhCn): String =
        buildString {
            append(kind.labelOf(strings))
            append(' ')
            append(gameVersion)
            if (!loaderVersion.isNullOrBlank()) {
                append(' ')
                append(loaderVersion)
            }
        }
}

/**
 * 服务端登记的读写。界面只需要这几个动作，实现见 [JsonServerRepository]。
 *
 * 写操作返回 [Outcome]：磁盘满、目录只读、文件被杀软锁住的时候，
 * `Unit` 与「存上了」对调用方完全一样 —— 用户会以为登记好了，下次打开却没了。
 */
interface ServerRepository {
    suspend fun list(): List<ServerEntry>
    suspend fun save(entry: ServerEntry): Outcome<Unit>
    suspend fun remove(id: String): Outcome<Unit>
}

/**
 * 以单个 JSON 文件保存服务端登记。
 *
 * 与 [io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository] 同一套做法：
 * 人眼能看、出错能手工修、写坏了不至于连游戏都开不了；写入走临时文件再改名。
 */
class JsonServerRepository(private val indexFile: FsPath) : ServerRepository {

    private val mutex = Mutex()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    /** 索引文件路径（界面上告诉用户「登记存在哪」用）。 */
    val path: String get() = indexFile.text

    override suspend fun list(): List<ServerEntry> = mutex.withLock { read() }

    override suspend fun save(entry: ServerEntry): Outcome<Unit> = mutex.withLock {
        if (entry.id.isBlank()) {
            return@withLock Outcome.Failed(
                FailureReason(
                    stage = STAGE_SAVE,
                    message = "这条服务端没有 id，登记不了。",
                    hint = "id 是装的时候自动生成的；刷新一下列表，重新装一次或手工改 servers.json 里那一条。",
                ),
            )
        }
        if (entry.directory.isBlank()) {
            return@withLock Outcome.Failed(
                FailureReason(
                    stage = STAGE_SAVE,
                    message = "这条服务端没有目录，登记不了。",
                    hint = "重新装一次就会带上目录；装好的服务端也可以手工填 servers.json 里的 directory。",
                ),
            )
        }
        val current = read().toMutableList()
        val stored = entry.copy(
            memoryMb = entry.memoryMb.coerceIn(512, 32768),
            createdAt = if (entry.createdAt > 0) entry.createdAt else System.currentTimeMillis(),
        )
        // 同一个目录只留一条：用户重装同一个服务端不该在列表里长出第二条。
        val index = current.indexOfFirst { it.id == stored.id || sameDir(it, stored) }
        if (index >= 0) current[index] = stored else current += stored
        write(current.sortedBy { it.createdAt })
    }

    /** 要删的那条本来就不在时也算成功：这时候的目的已经达到了。 */
    override suspend fun remove(id: String): Outcome<Unit> = mutex.withLock {
        val current = read()
        val kept = current.filterNot { it.id == id }
        if (kept.size == current.size) Outcome.Ok(Unit) else write(kept)
    }

    private fun read(): List<ServerEntry> {
        if (!LocalFiles.isFile(indexFile)) return emptyList()
        val text = (LocalFiles.readText(indexFile) as? Outcome.Ok)?.value.orEmpty()
        if (text.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ServerEntry.serializer()), text)
        }.getOrElse { emptyList() }
    }

    /** 写盘失败原样透传 [LocalFiles] 的原因：它已经带上了路径与权限提示。 */
    private fun write(entries: List<ServerEntry>): Outcome<Unit> {
        val text = json.encodeToString(ListSerializer(ServerEntry.serializer()), entries)
        return LocalFiles.writeText(indexFile, text)
    }

    private fun sameDir(a: ServerEntry, b: ServerEntry): Boolean =
        a.directory.trim().trim('"').replace('\\', '/').lowercase() ==
            b.directory.trim().trim('"').replace('\\', '/').lowercase()

    companion object {
        /** 失败原因里的「卡在哪一步」。这一句会直接显示给用户。 */
        private const val STAGE_SAVE = "登记服务端"

        /** 默认索引位置：<gameRoot>/platypus/servers.json，与实例索引平级。 */
        fun defaultIndexFile(gameRoot: FsPath): FsPath = ConfigFiles.under(gameRoot).servers
    }
}

/** 把一次安装结果变成可登记的条目。目录取绝对路径，名字取「加载器 + 版本」。 */
fun serverEntryOf(
    result: ServerInstaller.ServerInstallResult,
    memoryMb: Int,
    javaPath: String? = null,
): ServerEntry = ServerEntry(
    id = "server-" + System.currentTimeMillis().toString(36),
    name = result.dir.name.ifBlank { result.versionId },
    kind = result.kind,
    gameVersion = result.versionId,
    loaderVersion = result.loaderVersion,
    directory = result.dir.text,
    memoryMb = memoryMb,
    javaPath = javaPath,
)
