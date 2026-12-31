package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.engine.auth.OfflineProfile
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.CancellationException
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/**
 * 服务端的白名单与管理员名单。
 *
 * 两个文件都是服务端自己维护的 JSON，结构几乎一样（`ops.json` 多一个 `level` 与 `bypassesPlayerLimit`）。
 * 这里刻意**不直接手写这两个文件**来做「加个人」：服务端在线时会把自己的内存状态定期写回去，
 * 我们改盘上的文件会被它覆盖。所以真正的入口是控制台命令（`whitelist add <名字>` / `op <名字>`），
 * 而这里的读写有两个用途：① 看现在有谁（不进游戏也能查）② 服务端**没在跑**时直接改文件。
 *
 * 判断「名字对应哪个 UUID」用的是官方那一套：正版走 Mojang 的档案接口，查不到就是离线
 * UUID（`OfflinePlayer:<名字>` 的 MD5）。这跟 [OfflineProfile] 是同一个算法 —— 两边算不一样，
 * 离线启动器进来的玩家就永远加不进白名单。
 */
@Serializable
data class ServerPlayer(
    val uuid: String,
    val name: String,
    /** 只在 `ops.json` 里有；1..4，4 是最高。 */
    val level: Int = 4,
    val bypassesPlayerLimit: Boolean = false,
) {
    /** 32 位小写无横线，比较用。 */
    val key: String get() = uuid.replace("-", "").lowercase()
}

/** 加的这个人是怎么认出来的 —— 界面要说清楚，否则用户不知道名字会不会踩到别人。 */
enum class PlayerLookupKind(val key: UiText) {
    /** Mojang 档案接口查到了。 */
    MOJANG(UiText.SERVERPLAYER_KIND_MOJANG),

    /** 接口说没有这个人，按离线规则算。 */
    OFFLINE(UiText.SERVERPLAYER_KIND_OFFLINE),

    /** 网络不通，按离线规则算 —— 这一条必须提示，因为正版服里大概率是错的。 */
    ASSUMED_OFFLINE(UiText.SERVERPLAYER_KIND_ASSUMED_OFFLINE),

    /** 输入的就是 UUID 本身：跳过查询直接采用，名字留空等玩家上线后服务端自补。 */
    UUID_INPUT(UiText.SERVERPLAYER_KIND_UUID);

    fun labelOf(strings: UiStrings = UiStringsZhCn): String = strings[key]
}

data class PlayerLookup(val name: String, val uuid: String, val kind: PlayerLookupKind)

object ServerPlayers {

    const val WHITELIST_NAME = "whitelist.json"
    const val OPS_NAME = "ops.json"

    private const val MOJANG_LOOKUP = "https://api.mojang.com/users/profiles/minecraft/"
    private const val USER_AGENT = "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000

    /** 发请求走统一的那一层；8 秒是这里特有的短超时（查不到就按离线算，不该让人等）。 */
    private val http: Http = JvmHttp(
        userAgent = USER_AGENT,
        defaultConnectTimeoutMillis = CONNECT_TIMEOUT_MS,
        defaultReadTimeoutMillis = READ_TIMEOUT_MS,
    )

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun whitelistFile(dir: FsPath): FsPath = dir.child(WHITELIST_NAME)

    fun opsFile(dir: FsPath): FsPath = dir.child(OPS_NAME)

    /** 读白名单。文件不存在、读坏了都返回空表 —— 界面上显示「还没有人」比报错有用。 */
    fun whitelist(dir: FsPath): List<ServerPlayer> = read(whitelistFile(dir))

    fun ops(dir: FsPath): List<ServerPlayer> = read(opsFile(dir))

    private fun read(file: FsPath): List<ServerPlayer> {
        val text = (LocalFiles.readText(file) as? Outcome.Ok)?.value.orEmpty()
        if (text.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ServerPlayer.serializer()), text)
        }.getOrElse { emptyList() }
    }

    /** 写白名单（服务端没在跑时才该调用，理由见类注释）。整个文件一次换上。 */
    fun writeWhitelist(
        dir: FsPath,
        players: List<ServerPlayer>,
        strings: UiStrings = UiStringsZhCn,
    ): FsPath = write(whitelistFile(dir), players, strings)

    fun writeOps(
        dir: FsPath,
        players: List<ServerPlayer>,
        strings: UiStrings = UiStringsZhCn,
    ): FsPath = write(opsFile(dir), players, strings)

    private fun write(target: FsPath, players: List<ServerPlayer>, strings: UiStrings): FsPath {
        val parent = target.parent
        if (parent != null && LocalFiles.makeDirs(parent) !is Outcome.Ok) {
            throw IllegalStateException(strings.serverPlayerDirUncreatable(parent.text))
        }
        // 服务端自己的两个文件都是数组；空的也要写 []，不是空文件。
        val text = json.encodeToString(ListSerializer(ServerPlayer.serializer()), players.distinctBy { it.key })
        when (val done = LocalFiles.writeText(target, text)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> throw IOException(done.reason.message, done.reason.cause)
            Outcome.Cancelled -> throw CancellationException(strings.serverPlayerWriteCancelled(target.name))
        }
        return target
    }

    /**
     * 一个名字对应哪个 UUID。
     *
     * 先问 Mojang 的档案接口（正版名字是全局唯一的，这个接口也是它给的）；
     * 接口返回 204/404 表示「没有这个正版账号」，那就按离线规则算；
     * 网络不通时**也**按离线规则算，但把 [PlayerLookupKind.ASSUMED_OFFLINE] 带回去，
     * 让界面能说「网络不通，这个 UUID 可能不对」。
     */
    suspend fun lookup(name: String, strings: UiStrings = UiStringsZhCn): PlayerLookup {
        return lookupWith(name, strings, http)
    }

    internal suspend fun lookupWith(name: String, strings: UiStrings, http: Http): PlayerLookup {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) throw IllegalArgumentException(strings.serverPlayerNameEmpty)
        // UUID 直用（2026-12-31 拍板）：36 位带横线或 32 位十六进制都认，跳过 Mojang 查询。
        // 名字留空 —— 玩家上线后服务端自己把名字补进 json。
        uuidOf(cleaned)?.let { return PlayerLookup("", it, PlayerLookupKind.UUID_INPUT) }
        if (cleaned.length > 16) throw IllegalArgumentException(strings.serverPlayerNameTooLong)
        if (!cleaned.all(::isNameChar)) {
            throw IllegalArgumentException(strings.serverPlayerNameBadChars)
        }
        val uuid = try {
            lookupMojang(cleaned, strings, http)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return PlayerLookup(cleaned, OfflineProfile.uuidFor(cleaned), PlayerLookupKind.ASSUMED_OFFLINE)
        }
        return if (uuid == null) {
            PlayerLookup(cleaned, OfflineProfile.uuidFor(cleaned), PlayerLookupKind.OFFLINE)
        } else {
            PlayerLookup(cleaned, uuid, PlayerLookupKind.MOJANG)
        }
    }

    /** 输入串是不是 UUID：36 位带横线或 32 位纯十六进制都算；返回标准化（带横线小写）形式。 */
    private fun uuidOf(text: String): String? {
        val lower = text.lowercase()
        if (lower.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))) return lower
        val hex = lower.replace("-", "")
        if (!hex.matches(Regex("[0-9a-f]{32}"))) return null
        return hex.substring(0, 8) + "-" + hex.substring(8, 12) + "-" + hex.substring(12, 16) + "-" +
            hex.substring(16, 20) + "-" + hex.substring(20, 32)
    }

    /** 查到了返回带横线的标准 UUID；接口明确说没有这个人返回 null；查询失败或响应无效抛异常。 */
    private suspend fun lookupMojang(name: String, strings: UiStrings, http: Http): String? {
        val outcome = http.execute(
            HttpRequest(
                url = MOJANG_LOOKUP + name,
                connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                readTimeoutMillis = READ_TIMEOUT_MS,
            ),
        )
        val response = when (outcome) {
            is Outcome.Ok -> outcome.value
            // 这一层的历史约定是「网络错抛异常」，调用方靠它区分「明确没有」与「没问到」。
            is Outcome.Failed -> throw IllegalStateException(outcome.reason.message, outcome.reason.cause)
            Outcome.Cancelled -> throw CancellationException(strings.serverPlayerLookupCancelled)
        }
        return when (response.status) {
            // 204 是「没有这个人」，404 是老接口的写法，两个都算明确否定。
            204, 404 -> null
            in 200..299 -> {
                val id = json.parseToJsonElement(response.text).let { element ->
                    element.jsonObject["id"]?.toString()?.trim('\"')
                }
                if (id.isNullOrBlank()) throw IllegalStateException(strings.serverPlayerLookupStatus(response.status))
                dashUuid(id)
            }
            else -> throw IllegalStateException(strings.serverPlayerLookupStatus(response.status))
        }
    }

    /** 32 位无横线转成 8-4-4-4-12。 */
    fun dashUuid(compact: String): String {
        val hex = compact.replace("-", "").lowercase()
        if (hex.length != 32) return compact
        return hex.substring(0, 8) + "-" + hex.substring(8, 12) + "-" + hex.substring(12, 16) +
            "-" + hex.substring(16, 20) + "-" + hex.substring(20)
    }

    /** 加一个白名单；已经在里面就不动。 */
    fun addWhitelist(
        dir: FsPath,
        player: ServerPlayer,
        strings: UiStrings = UiStringsZhCn,
    ): List<ServerPlayer> {
        val current = whitelist(dir)
        if (current.any { it.key == player.key }) return current
        val next = current + player
        writeWhitelist(dir, next, strings)
        return next
    }

    fun removeWhitelist(
        dir: FsPath,
        key: String,
        strings: UiStrings = UiStringsZhCn,
    ): List<ServerPlayer> {
        val current = whitelist(dir)
        val next = current.filterNot { it.key == key.replace("-", "").lowercase() }
        if (next.size != current.size) writeWhitelist(dir, next, strings)
        return next
    }

    fun addOp(
        dir: FsPath,
        player: ServerPlayer,
        strings: UiStrings = UiStringsZhCn,
    ): List<ServerPlayer> {
        val current = ops(dir)
        val normalized = player.copy(level = player.level.coerceIn(1, 4))
        val index = current.indexOfFirst { it.key == player.key }
        val next = if (index >= 0) current.toMutableList().also { it[index] = normalized } else current + normalized
        writeOps(dir, next, strings)
        return next
    }

    fun removeOp(
        dir: FsPath,
        key: String,
        strings: UiStrings = UiStringsZhCn,
    ): List<ServerPlayer> {
        val current = ops(dir)
        val next = current.filterNot { it.key == key.replace("-", "").lowercase() }
        if (next.size != current.size) writeOps(dir, next, strings)
        return next
    }

    /** 名字里允许的字符：原版允许字母数字下划线，正版名不分大小写但不含空格。 */
    private fun isNameChar(c: Char): Boolean =
        c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_'

    /** ops.json 里写的权限等级是什么意思。 */
    fun levelLabel(level: Int, strings: UiStrings = UiStringsZhCn): String = when (level.coerceIn(1, 4)) {
        1 -> strings[UiText.SERVERPLAYER_LEVEL_1]
        2 -> strings[UiText.SERVERPLAYER_LEVEL_2]
        3 -> strings[UiText.SERVERPLAYER_LEVEL_3]
        else -> strings[UiText.SERVERPLAYER_LEVEL_4]
    }
}
