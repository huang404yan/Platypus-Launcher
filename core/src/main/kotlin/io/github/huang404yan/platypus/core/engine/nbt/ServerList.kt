package io.github.huang404yan.platypus.core.engine.nbt

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * `servers.dat` 里的一条。
 *
 * 字段名与原版一一对应（`name` / `ip` / `icon` / `acceptTextures`），
 * 这是原版自己定的键名，不是笔误，不能改。
 */
data class ServerListEntry(
    /** 列表上显示的名字。原版允许空串，但界面上空名字点不着，所以新建时会补一个。 */
    val name: kotlin.String,
    /** `host` 或 `host:port`。端口是 25565 时原版也照样写全，这里跟着写。 */
    val ip: kotlin.String,
    /** 服务端图标，base64 的 png（不含 `data:image/png;base64,` 前缀）。空串 = 没有。 */
    val icon: kotlin.String = "",
    /** 原版的「服务器资源包」提示：0 询问、1 总是、2 从不。 */
    val acceptTextures: kotlin.Int = 0,
) {
    /** 界面上那一行：名字为空时退回地址，不显示空白。 */
    val label: kotlin.String get() = name.ifBlank { ip }
}

/** 一份 `servers.dat` 读出来的样子。 */
data class ServerList(
    val servers: kotlin.collections.List<ServerListEntry> = emptyList(),
) {
    val isEmpty: kotlin.Boolean get() = servers.isEmpty()

    /** 有没有重名的（原版允许，但界面上两个一样的名字点起来会分不清）。 */
    fun duplicateNames(): kotlin.collections.List<kotlin.String> =
        servers.groupBy { it.name }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.toList()
}

/**
 * 读写游戏目录里的 `servers.dat`（多人游戏列表）。
 *
 * 为什么值得做：这份文件是游戏自己维护的，用户想批量删掉一堆早就关服的服务器、
 * 想把朋友给的地址存进去，只能在游戏里一条条点。原版没有导出/导入。
 *
 * **写盘前一定先备份**：这是用户自己的数据，我们只碰过它一次，没有第二次机会。
 * 备份叫 `servers.dat.bak`，原版不认这个名字所以不会误读；同一份只留一个，
 * 每次写之前覆盖 —— 留一堆带时间戳的备份等于把问题推给用户。
 */
object ServerListFile {

    const val FILE_NAME: kotlin.String = "servers.dat"

    /** 写盘前的备份名。原版只认 `servers.dat`，所以这个文件不会被游戏读走。 */
    const val BACKUP_NAME: kotlin.String = "servers.dat.bak"

    /** 文件位置：游戏目录根上，与 `options.txt` 并列。 */
    fun fileIn(gameDir: FsPath): FsPath = gameDir.child(FILE_NAME)

    /**
     * 读一份。
     *
     * **文件不存在不算失败**：绝大多数人没进过多人游戏，那个文件本来就没有。
     * 这时返回空的 [ServerList]，界面照常显示「还没有服务器」与「添加」按钮。
     */
    fun read(gameDir: FsPath, strings: UiStrings = UiStringsZhCn): Outcome<ServerList> {
        val file = fileIn(gameDir)
        if (!LocalFiles.isFile(file)) return Outcome.Ok(ServerList())
        val bytes = when (val loaded = LocalFiles.readBytes(file)) {
            is Outcome.Ok -> loaded.value
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = STAGE_READ_SERVERS,
                    message = strings.serverListReadFailed(file.text, loaded.reason.message),
                    cause = loaded.reason.cause,
                    hint = strings.serverListReadFailedHint,
                ),
            )
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val root = Nbt.read(bytes, strings) ?: return Outcome.Failed(
            FailureReason(
                stage = STAGE_READ_SERVERS,
                message = strings.serverListNotReadable(file.text),
                hint = strings.serverListNotReadableHint,
            ),
        )
        return Outcome.Ok(ServerList(parse(root)))
    }

    /**
     * 把根标签里的 `servers` 列表转成条目。
     *
     * 抽成纯函数是为了能测：真文件里字段可能缺（老版本写的没有 `acceptTextures`）、
     * 类型可能不对（手改过的 `ip` 写成了数字），这些都不该让整份列表读不出来。
     */
    fun parse(root: kotlin.collections.Map<kotlin.String, NbtTag>): kotlin.collections.List<ServerListEntry> {
        val list = root["servers"] as? NbtTag.Items ?: return emptyList()
        return list.items.mapNotNull { item ->
            val compound = item as? NbtTag.Compound ?: return@mapNotNull null
            val ip = (compound["ip"] as? NbtTag.Text)?.value.orEmpty()
            // 没有地址的条目没法用，跳过而不是补一个空地址 —— 空地址点进去必然连不上。
            if (ip.isBlank()) return@mapNotNull null
            ServerListEntry(
                name = (compound["name"] as? NbtTag.Text)?.value.orEmpty(),
                ip = ip,
                icon = (compound["icon"] as? NbtTag.Text)?.value.orEmpty(),
                acceptTextures = (compound["acceptTextures"] as? NbtTag.Byte)?.value?.toInt() ?: 0,
            )
        }
    }

    /** 把条目转成 NBT。与 [parse] 对称，单测里来回走一遍就能证明写对了。 */
    fun toTag(servers: kotlin.collections.List<ServerListEntry>): NbtTag.Compound {
        val items = servers.map { entry ->
            NbtTag.Compound(
                linkedMapOf(
                    "name" to NbtTag.Text(entry.name),
                    "ip" to NbtTag.Text(entry.ip),
                    "icon" to NbtTag.Text(entry.icon),
                    "acceptTextures" to NbtTag.Byte(entry.acceptTextures.toByte()),
                ),
            )
        }
        return NbtTag.Compound(
            linkedMapOf(
                "servers" to NbtTag.Items(Nbt.TAG_COMPOUND, items),
            ),
        )
    }

    /**
     * 写一份。
     *
     * 三步，顺序不能换：**先备份原文件**（有的话）、再写临时文件、最后改名覆盖。
     * 直接覆盖原文件的写法在中途断电时会把用户的列表整份弄丢 —— 这个文件里没有别的东西，
     * 丢了就是全丢。
     */
    fun write(
        gameDir: FsPath,
        servers: kotlin.collections.List<ServerListEntry>,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<FsPath> {
        val file = fileIn(gameDir)
        if (!LocalFiles.isDirectory(gameDir)) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_WRITE_SERVERS,
                    message = strings.serverListGameDirMissing(gameDir.text),
                    hint = strings.serverListGameDirMissingHint,
                ),
            )
        }
        if (LocalFiles.isFile(file)) {
            val backupFile = gameDir.child(BACKUP_NAME)
            when (val copied = LocalFiles.copy(file, backupFile)) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> return Outcome.Failed(
                    FailureReason(
                        stage = STAGE_WRITE_SERVERS,
                        message = strings.serverListBackupFailed(file.text, copied.reason.message),
                        cause = copied.reason.cause,
                        hint = strings.serverListBackupFailedHint,
                    ),
                )
                Outcome.Cancelled -> return Outcome.Cancelled
            }
            if (!LocalFiles.isFile(backupFile)) {
                return Outcome.Failed(
                    FailureReason(
                        stage = STAGE_WRITE_SERVERS,
                        message = strings.serverListBackupMissing(file.text),
                        hint = strings.serverListBackupMissingHint,
                    ),
                )
            }
        }
        val bytes = Nbt.write(toTag(servers).entries)
        return when (val written = LocalFiles.writeAtomically(file, bytes)) {
            is Outcome.Ok -> Outcome.Ok(file)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = STAGE_WRITE_SERVERS,
                    message = strings.serverListWriteFailed(file.text, written.reason.message),
                    cause = written.reason.cause,
                    hint = strings.serverListWriteFailedHint(BACKUP_NAME),
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }
}

/** 读 `servers.dat` 时失败写进 stage 的标记（只进日志，不上界面，语言无关）。 */
const val STAGE_READ_SERVERS: kotlin.String = "read"

/** 写 `servers.dat` 时失败写进 stage 的标记（只进日志，不上界面，语言无关）。 */
const val STAGE_WRITE_SERVERS: kotlin.String = "write"
