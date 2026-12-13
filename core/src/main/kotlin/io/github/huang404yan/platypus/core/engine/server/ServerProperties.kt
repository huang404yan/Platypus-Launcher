package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.io.IOException
import kotlinx.coroutines.CancellationException

/**
 * `server.properties` 的一份可编辑视图。
 *
 * 为什么不是「读成 Map 再写回去」：这个文件是**服务端自己写的**，第一次开服之后它会把
 * 几十个键按它自己的顺序重排一遍，里面还可能夹着用户手写的注释、以及被 `#` 注释掉的旧值
 * （很多人用注释来记「上次这个端口不通，换过」）。读成 Map 再写回去，这些都会消失，
 * 用户改一个端口却发现整个文件被重排了 —— 那会让人不敢再点第二次。
 *
 * 所以这里是**按行保留**的：注释行、空行、键的顺序全部原样留着，只有被显式改过的键
 * 才动它那一行；要新增的键追加在末尾。
 *
 * [lines] 里 [PropertyLine.key] 为 null 表示这一行不是键值对（注释或空行）。
 */
data class ServerPropertiesView(val lines: List<PropertyLine>) {

    /** 第一个出现的键的值；没有这个键就返回 null。 */
    fun raw(key: String): String? = lines.firstOrNull { it.key != null && it.key.equals(key, true) }?.value

    /**
     * 按键取字符串值。
     *
     * 文件里没写这个键时返回 [default] —— 原版服务端对缺失的键也用它内置的默认值，
     * 我们跟着退才不会出现「界面显示 max-players=20 但服务端跑的是 20」这种假一致。
     */
    fun string(key: String, default: String = ""): String = raw(key) ?: default

    fun int(key: String, default: Int = 0): Int = raw(key)?.trim()?.toIntOrNull() ?: default

    fun boolean(key: String, default: Boolean = false): Boolean =
        when (raw(key)?.trim()?.lowercase()) {
            "true" -> true
            "false" -> false
            else -> default
        }

    fun contains(key: String): Boolean = raw(key) != null

    /** 改一个键：已有的改第一处，没有的追加到末尾。返回新视图，不改自己。 */
    fun withValue(key: String, value: String, strings: UiStrings = UiStringsZhCn): ServerPropertiesView {
        val trimmedKey = key.trim()
        require(trimmedKey.isNotEmpty()) { strings.serverPropertiesKeyEmpty }
        val safeValue = ServerProperties.sanitizeValue(trimmedKey, value)
        val index = lines.indexOfFirst { it.key != null && it.key.equals(trimmedKey, true) }
        val next = if (index >= 0) {
            lines.toMutableList().also { list ->
                list[index] = PropertyLine(raw = trimmedKey + "=" + safeValue, key = trimmedKey, value = safeValue)
            }
        } else {
            lines + PropertyLine(raw = trimmedKey + "=" + safeValue, key = trimmedKey, value = safeValue)
        }
        return copy(lines = next)
    }

    /** 批量改；任一键的值不合法时整个不改（不做「改了一半」）。 */
    fun withValues(changes: Map<String, String>, strings: UiStrings = UiStringsZhCn): ServerPropertiesView {
        var result = this
        for ((key, value) in changes) result = result.withValue(key, value, strings)
        return result
    }

    /** 写回磁盘的文本。行尾统一 CRLF —— Windows 上的服务端自己写的就是它。 */
    fun toText(): String = lines.joinToString("\r\n") { it.raw } + "\r\n"
}

/** 一行。注释与空行的 [key] / [value] 都是 null。 */
data class PropertyLine(val raw: String, val key: String? = null, val value: String? = null)

/**
 * 服务端配置里我们**敢让用户改**的那些键。
 *
 * 不是全表：原版有几十个键，大部分（`network-compression-threshold`、`sync-chunk-writes`…）
 * 改了只会让服务端变慢或起不来，界面上给一堆看不懂的开关不是补全而是负担。这里的十来个
 * 是「开服的人真的要改」的那一批，其余保持服务端自己的默认值。
 */
enum class PropertyKind { NUMBER, SWITCH, CHOICE, TEXT }

/**
 * 字段分组，只为界面分节用。
 *
 * [BASIC] 是空串：最早那批字段（端口、难度、视距…）都属于它，界面上不加小标题、
 * 顺序也不动 —— 用户已经认熟了那一段，为了加分组把它打散是净损失。
 * 后来补的按主题分组，多一层小标题，免得表单变成一条三十多行的长龙。
 */
object PropertyGroups {
    const val BASIC = ""
    const val PLAYERS = "players"
    const val WORLD = "world"
    const val VISIBILITY = "visibility"
    const val PERFORMANCE = "performance"

    /** 渲染顺序；[BASIC] 永远在最前。 */
    val ORDER = listOf(BASIC, PLAYERS, WORLD, VISIBILITY, PERFORMANCE)

    /** 分组的标题；[BASIC] 没有标题，返回空串。 */
    fun labelOf(group: String, strings: UiStrings = UiStringsZhCn): String = when (group) {
        PLAYERS -> strings[UiText.PROP_GROUP_PLAYERS]
        WORLD -> strings[UiText.PROP_GROUP_WORLD]
        VISIBILITY -> strings[UiText.PROP_GROUP_VISIBILITY]
        PERFORMANCE -> strings[UiText.PROP_GROUP_PERFORMANCE]
        else -> ""
    }
}

data class PropertyField(
    val key: String,
    val label: UiText,
    val kind: PropertyKind,
    val default: String,
    val note: UiText? = null,
    /** NUMBER 用；闭区间。 */
    val range: IntRange? = null,
    /** CHOICE 用：写进文件的值 → 界面上的字。 */
    val options: List<Pair<String, UiText>> = emptyList(),
    /** 界面分节用；见 [PropertyGroups]。 */
    val group: String = PropertyGroups.BASIC,
    /**
     * TEXT 类型是否允许留空。
     *
     * 大多数文本项留空是没有意义的（世界文件夹名叫空串服务端直接起不来），
     * 但 level-seed 恰恰相反：空串的语义是「随机一个种子」，这是最常见的选择。
     */
    val allowEmpty: Boolean = false,
)

object ServerProperties {

    const val FILE_NAME = "server.properties"

    /** 原版默认端口。与 [io.github.huang404yan.platypus.core.engine.install.ServerPorts.DEFAULT_PORT] 同一个值。 */
    const val DEFAULT_PORT = 25565

    fun fileOf(dir: FsPath): FsPath = dir.child(FILE_NAME)

    /** 读文件；不存在或读不动都返回空视图（全空视图 + 默认值 = 原版内置默认，是对的行为）。 */
    fun read(dir: FsPath): ServerPropertiesView {
        val text = (LocalFiles.readText(fileOf(dir)) as? Outcome.Ok)?.value.orEmpty()
        return parse(text)
    }

    fun parse(text: String): ServerPropertiesView {
        if (text.isEmpty()) return ServerPropertiesView(emptyList())
        val lines = text.split("\n").map { it.trimEnd('\r') }.toMutableList()
        // 文件末尾那个换行会 split 出一个空串；它不是「文件里有个空行」，去掉免得每读一次长一行。
        if (lines.isNotEmpty() && lines.last().isEmpty()) lines.removeAt(lines.size - 1)
        return ServerPropertiesView(lines.map(::parseLine))
    }

    private fun parseLine(line: String): PropertyLine {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
            return PropertyLine(raw = line)
        }
        // 原版按第一个 = 切；键里不会有 =，值里可能有（motd 里写 = 很常见）。
        val eq = trimmed.indexOf('=')
        if (eq <= 0) return PropertyLine(raw = line)
        val key = trimmed.substring(0, eq).trim()
        val value = trimmed.substring(eq + 1).trim()
        return PropertyLine(raw = line, key = key, value = value)
    }

    /** 写回磁盘：整个文件一次换上，写坏了不会留下半个 properties。 */
    fun write(dir: FsPath, view: ServerPropertiesView, strings: UiStrings = UiStringsZhCn): FsPath {
        if (LocalFiles.makeDirs(dir) !is Outcome.Ok) throw IllegalStateException(strings.serverPropertiesDirUncreatable(dir.text))
        val target = fileOf(dir)
        // toText() 只算一次：早先这里算了两遍，一份给临时文件、一份给退路。
        when (val done = LocalFiles.writeText(target, view.toText())) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> throw IOException(done.reason.message, done.reason.cause)
            Outcome.Cancelled -> throw CancellationException(strings.serverPropertiesWriteCancelled(FILE_NAME))
        }
        return target
    }

    /**
     * 写值之前的清洗。
     *
     * 两件必须做：① `properties` 是**逐行**格式的，值里一旦有换行，写进去就变成两个键
     * （motd 里换行是最常见的输入）—— 换成空格。② 值首尾的空白会被服务端 `trim()` 掉，
     * 这里先去掉，免得磁盘上的文本与界面上显示的不一致。
     */
    fun sanitizeValue(key: String, value: String): String =
        value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').trim()

    /** 界面表单里列出来的字段，顺序即显示顺序。 */
    val FIELDS: List<PropertyField> = listOf(
        PropertyField(
            key = "motd",
            label = UiText.PROP_MOTD_LABEL,
            kind = PropertyKind.TEXT,
            default = "A Minecraft Server",
            note = UiText.PROP_MOTD_NOTE,
        ),
        PropertyField(
            key = "server-port",
            label = UiText.PROP_SERVER_PORT_LABEL,
            kind = PropertyKind.NUMBER,
            default = DEFAULT_PORT.toString(),
            range = 1..65535,
            note = UiText.PROP_SERVER_PORT_NOTE,
        ),
        PropertyField(
            key = "max-players",
            label = UiText.PROP_MAX_PLAYERS_LABEL,
            kind = PropertyKind.NUMBER,
            default = "20",
            range = 1..1000,
        ),
        PropertyField(
            key = "player-idle-timeout",
            label = UiText.PROP_PLAYER_IDLE_TIMEOUT_LABEL,
            kind = PropertyKind.NUMBER,
            default = "0",
            range = 0..1440,
            note = UiText.PROP_PLAYER_IDLE_TIMEOUT_NOTE,
            group = PropertyGroups.PLAYERS,
        ),
        PropertyField(
            key = "difficulty",
            label = UiText.PROP_DIFFICULTY_LABEL,
            kind = PropertyKind.CHOICE,
            default = "easy",
            options = listOf(
                "peaceful" to UiText.PROP_DIFFICULTY_PEACEFUL,
                "easy" to UiText.PROP_DIFFICULTY_EASY,
                "normal" to UiText.PROP_DIFFICULTY_NORMAL,
                "hard" to UiText.PROP_DIFFICULTY_HARD,
            ),
        ),
        PropertyField(
            key = "gamemode",
            label = UiText.PROP_GAMEMODE_LABEL,
            kind = PropertyKind.CHOICE,
            default = "survival",
            options = listOf(
                "survival" to UiText.PROP_GAMEMODE_SURVIVAL,
                "creative" to UiText.PROP_GAMEMODE_CREATIVE,
                "adventure" to UiText.PROP_GAMEMODE_ADVENTURE,
                "spectator" to UiText.PROP_GAMEMODE_SPECTATOR,
            ),
        ),
        PropertyField(
            key = "hardcore",
            label = UiText.PROP_HARDCORE_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
            note = UiText.PROP_HARDCORE_NOTE,
        ),
        PropertyField(
            key = "pvp",
            label = UiText.PROP_PVP_LABEL,
            kind = PropertyKind.SWITCH,
            default = "true",
        ),
        PropertyField(
            key = "online-mode",
            label = UiText.PROP_ONLINE_MODE_LABEL,
            kind = PropertyKind.SWITCH,
            default = "true",
            note = UiText.PROP_ONLINE_MODE_NOTE,
        ),
        PropertyField(
            key = "white-list",
            label = UiText.PROP_WHITE_LIST_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
            note = UiText.PROP_WHITE_LIST_NOTE,
        ),
        PropertyField(
            key = "enforce-whitelist",
            label = UiText.PROP_ENFORCE_WHITELIST_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
            note = UiText.PROP_ENFORCE_WHITELIST_NOTE,
        ),
        PropertyField(
            key = "allow-flight",
            label = UiText.PROP_ALLOW_FLIGHT_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
            note = UiText.PROP_ALLOW_FLIGHT_NOTE,
        ),
        PropertyField(
            key = "allow-nether",
            label = UiText.PROP_ALLOW_NETHER_LABEL,
            kind = PropertyKind.SWITCH,
            default = "true",
        ),
        PropertyField(
            key = "enable-command-block",
            label = UiText.PROP_ENABLE_COMMAND_BLOCK_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
        ),
        PropertyField(
            key = "view-distance",
            label = UiText.PROP_VIEW_DISTANCE_LABEL,
            kind = PropertyKind.NUMBER,
            default = "10",
            range = 3..32,
            note = UiText.PROP_VIEW_DISTANCE_NOTE,
        ),
        PropertyField(
            key = "simulation-distance",
            label = UiText.PROP_SIMULATION_DISTANCE_LABEL,
            kind = PropertyKind.NUMBER,
            default = "10",
            range = 3..32,
            note = UiText.PROP_SIMULATION_DISTANCE_NOTE,
        ),
        PropertyField(
            key = "spawn-protection",
            label = UiText.PROP_SPAWN_PROTECTION_LABEL,
            kind = PropertyKind.NUMBER,
            default = "16",
            range = 0..1000,
            note = UiText.PROP_SPAWN_PROTECTION_NOTE,
        ),
        PropertyField(
            key = "op-permission-level",
            label = UiText.PROP_OP_PERMISSION_LEVEL_LABEL,
            kind = PropertyKind.NUMBER,
            default = "4",
            range = 1..4,
            note = UiText.PROP_OP_PERMISSION_LEVEL_NOTE,
        ),
        PropertyField(
            key = "level-name",
            label = UiText.PROP_LEVEL_NAME_LABEL,
            kind = PropertyKind.TEXT,
            default = "world",
            note = UiText.PROP_LEVEL_NAME_NOTE,
        ),
        PropertyField(
            key = "level-seed",
            label = UiText.PROP_LEVEL_SEED_LABEL,
            kind = PropertyKind.TEXT,
            default = "",
            allowEmpty = true,
            note = UiText.PROP_LEVEL_SEED_NOTE,
            group = PropertyGroups.WORLD,
        ),
        PropertyField(
            key = "level-type",
            label = UiText.PROP_LEVEL_TYPE_LABEL,
            kind = PropertyKind.CHOICE,
            default = "minecraft:normal",
            options = listOf(
                "minecraft:normal" to UiText.PROP_LEVEL_TYPE_NORMAL,
                "minecraft:flat" to UiText.PROP_LEVEL_TYPE_FLAT,
                "minecraft:large_biomes" to UiText.PROP_LEVEL_TYPE_LARGE_BIOMES,
                "minecraft:amplified" to UiText.PROP_LEVEL_TYPE_AMPLIFIED,
                "minecraft:single_biome_surface" to UiText.PROP_LEVEL_TYPE_SINGLE_BIOME_SURFACE,
            ),
            note = UiText.PROP_LEVEL_TYPE_NOTE,
            group = PropertyGroups.WORLD,
        ),
        PropertyField(
            key = "generate-structures",
            label = UiText.PROP_GENERATE_STRUCTURES_LABEL,
            kind = PropertyKind.SWITCH,
            default = "true",
            note = UiText.PROP_GENERATE_STRUCTURES_NOTE,
            group = PropertyGroups.WORLD,
        ),
        PropertyField(
            key = "max-world-size",
            label = UiText.PROP_MAX_WORLD_SIZE_LABEL,
            kind = PropertyKind.NUMBER,
            default = "29999984",
            range = 1..29999984,
            note = UiText.PROP_MAX_WORLD_SIZE_NOTE,
            group = PropertyGroups.WORLD,
        ),
        PropertyField(
            key = "enable-status",
            label = UiText.PROP_ENABLE_STATUS_LABEL,
            kind = PropertyKind.SWITCH,
            default = "true",
            note = UiText.PROP_ENABLE_STATUS_NOTE,
            group = PropertyGroups.VISIBILITY,
        ),
        PropertyField(
            key = "hide-online-players",
            label = UiText.PROP_HIDE_ONLINE_PLAYERS_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
            note = UiText.PROP_HIDE_ONLINE_PLAYERS_NOTE,
            group = PropertyGroups.VISIBILITY,
        ),
        PropertyField(
            key = "prevent-proxy-connections",
            label = UiText.PROP_PREVENT_PROXY_CONNECTIONS_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
            note = UiText.PROP_PREVENT_PROXY_CONNECTIONS_NOTE,
            group = PropertyGroups.VISIBILITY,
        ),
        PropertyField(
            key = RconClient.ENABLE_KEY,
            label = UiText.PROP_RCON_ENABLE_LABEL,
            kind = PropertyKind.SWITCH,
            default = "false",
            note = UiText.PROP_RCON_ENABLE_NOTE,
            group = PropertyGroups.VISIBILITY,
        ),
        PropertyField(
            key = RconClient.PORT_KEY,
            label = UiText.PROP_RCON_PORT_LABEL,
            kind = PropertyKind.NUMBER,
            default = RconClient.DEFAULT_PORT.toString(),
            range = 1..65535,
            note = UiText.PROP_RCON_PORT_NOTE,
            group = PropertyGroups.VISIBILITY,
        ),
        PropertyField(
            key = RconClient.PASSWORD_KEY,
            label = UiText.PROP_RCON_PASSWORD_LABEL,
            kind = PropertyKind.TEXT,
            default = "",
            allowEmpty = true,
            note = UiText.PROP_RCON_PASSWORD_NOTE,
            group = PropertyGroups.VISIBILITY,
        ),
        PropertyField(
            key = "network-compression-threshold",
            label = UiText.PROP_NETWORK_COMPRESSION_THRESHOLD_LABEL,
            kind = PropertyKind.NUMBER,
            default = "256",
            range = -1..65535,
            note = UiText.PROP_NETWORK_COMPRESSION_THRESHOLD_NOTE,
            group = PropertyGroups.PERFORMANCE,
        ),
        PropertyField(
            key = "max-tick-time",
            label = UiText.PROP_MAX_TICK_TIME_LABEL,
            kind = PropertyKind.NUMBER,
            default = "60000",
            range = -1..60000,
            note = UiText.PROP_MAX_TICK_TIME_NOTE,
            group = PropertyGroups.PERFORMANCE,
        ),
        PropertyField(
            key = "entity-broadcast-range-percentage",
            label = UiText.PROP_ENTITY_BROADCAST_RANGE_LABEL,
            kind = PropertyKind.NUMBER,
            default = "100",
            range = 10..1000,
            note = UiText.PROP_ENTITY_BROADCAST_RANGE_NOTE,
            group = PropertyGroups.PERFORMANCE,
        ),
        PropertyField(
            key = "sync-chunk-writes",
            label = UiText.PROP_SYNC_CHUNK_WRITES_LABEL,
            kind = PropertyKind.SWITCH,
            default = "true",
            note = UiText.PROP_SYNC_CHUNK_WRITES_NOTE,
            group = PropertyGroups.PERFORMANCE,
        ),
    )

    /**
     * 按 [PropertyGroups.ORDER] 分好的字段，界面照着渲染。
     *
     * 认不出的分组追加在末尾而不是丢掉：以后有人加了字段却忘了登记到 ORDER 里，
     * 结果应该是「位置靠后」而不是「这个设置在界面上消失」—— 后者是个很难发现的 bug。
     */
    fun groupedFields(): List<Pair<String, List<PropertyField>>> {
        val byGroup = FIELDS.groupBy { it.group }
        val ordered = PropertyGroups.ORDER.mapNotNull { name ->
            byGroup[name]?.let { name to it }
        }
        val known = PropertyGroups.ORDER.toSet()
        val extra = byGroup.filterKeys { it !in known }.toSortedMap()
        return ordered + extra.toList()
    }

    /** 桌面端 / 安卓端都用的默认视图（空文件 + 内置默认）。 */
    fun defaults(): Map<String, String> = FIELDS.associate { it.key to it.default }

    /** 某字段当前值（缺键时取 [PropertyField.default]）。 */
    fun valueOf(view: ServerPropertiesView, field: PropertyField): String = view.raw(field.key) ?: field.default

    /**
     * 校验一个字段的新值。合法返回 null，不合法返回一句给人看的话。
     *
     * 界面上边输边调它；[ServerPropertiesView.withValue] 不校验（它要能改任意键），
     * 校验放在这一层，是因为「哪些键有什么约束」本身就是界面表单的知识。
     */
    fun problemOf(field: PropertyField, raw: String, strings: UiStrings = UiStringsZhCn): String? {
        val value = raw.trim()
        return when (field.kind) {
            PropertyKind.SWITCH -> if (value.equals("true", true) || value.equals("false", true)) {
                null
            } else {
                strings[UiText.PROP_ERR_SWITCH]
            }
            PropertyKind.CHOICE -> {
                val allowed = field.options.map { it.first }
                if (allowed.any { sameChoice(it, value) }) null
                else strings.propErrChoice(allowed)
            }
            PropertyKind.NUMBER -> {
                val number = value.toIntOrNull()
                val range = field.range
                when {
                    number == null -> strings[UiText.PROP_ERR_INTEGER]
                    range != null && number !in range -> strings.propErrRange(range.first, range.last)
                    else -> null
                }
            }
            PropertyKind.TEXT -> when {
                value.isEmpty() && field.key != "motd" && !field.allowEmpty -> strings[UiText.PROP_ERR_BLANK]
                field.key == "level-name" && !isSafeWorldName(value) -> strings[UiText.PROP_ERR_WORLD_NAME]
                else -> null
            }
        }
    }
    /**
     * 比较 CHOICE 的取值时用的规范化形式。
     *
     * 为什么要这一步：原版写 level-type 时会把冒号转义成 `minecraft\\:normal`（java.util.Properties
     * 的老习惯），而人手工填、教程里抄的又普遍是不带反斜杠的 `minecraft:normal`。两种写法
     * 服务端都认，但直接字符串比较会把磁盘上那份判成「不在选项里」，界面上明明选着却报错。
     */
    fun choiceKeyOf(raw: String): String = raw.trim().replace("\\:", ":").replace("\\\\", "\\").lowercase()

    /** 两个值是不是同一个 CHOICE 选项。 */
    fun sameChoice(left: String, right: String): Boolean = choiceKeyOf(left) == choiceKeyOf(right)

    /** 世界文件夹名：服务端会把它当目录名用，所以挡掉路径分隔符与 Windows 非法字符。 */
    fun isSafeWorldName(raw: String): Boolean {
        val name = raw.trim()
        if (name.isEmpty() || name == "." || name == "..") return false
        if (name.contains('/') || name.contains('\\')) return false
        val forbidden = charArrayOf(':', '*', '?', '"', '<', '>', '|')
        return name.none { c -> c in forbidden || c.code < 0x20 }
    }

    /** 空文件时给界面一个「这些值是原版默认」的提示用。 */
    fun exists(dir: FsPath): Boolean = LocalFiles.isFile(fileOf(dir))
}
