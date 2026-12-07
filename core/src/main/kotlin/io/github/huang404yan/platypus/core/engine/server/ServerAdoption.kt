package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.ServerKind
import io.github.huang404yan.platypus.core.engine.install.ServerPorts
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.PathCompare

/**
 * 从磁盘上认出一个已经在跑的服务端，并把它接管进列表。
 *
 * 与 ServerInstaller 的分工：那个负责从上游下一个新的装出来，这个负责已经有的那个别再重下一遍。
 * 用户手上常见的是一份从朋友那里拷来、或者自己几个月前搭好的目录 —— 让他重新下一份是浪费，
 * 直接登记下来即可。
 *
 * 全程只读，唯一会写的是备份原开服脚本（backupScript）。接管不该改动别人的服务器：
 * 识别只读文件、登记只写我们自己的 servers.json、备份只是复制一份。
 */
object ServerAdoption {

    /** 失败原因里卡在哪一步。 */
    const val STAGE_DETECT: String = "识别服务端"
    const val STAGE_BACKUP: String = "备份开服脚本"

    /** 原开服脚本备份到这个名字：原文件不动，我们只在旁边留一份。 */
    fun backupNameOf(scriptName: String): String = scriptName + ".before-platypus"

    /**
     * 认出来的东西。每一条都带 evidence —— 它是从哪儿看出来的。
     *
     * 为什么每条都要证据：识别必然会有认错的时候，用户看到 Paper 1.20.1 而实际是 Folia 时，
     * 他唯一能判断该不该信的办法就是看依据（文件名？日志里那行？）。
     */
    data class Detected(
        val dir: FsPath,
        val kind: ServerKind,
        val gameVersion: String = "",
        val loaderVersion: String = "",
        val memoryMb: Int = 0,
        val port: Int = ServerPorts.DEFAULT_PORT,
        val script: FsPath? = null,
        val evidence: String = "",
    ) {
        /** 列表上那一行。同上，名字跟界面语言走，得由调用方传 [UiStrings]。 */
        fun titleOf(strings: UiStrings = UiStringsZhCn): String =
            buildString {
                append(kind.labelOf(strings))
                if (gameVersion.isNotBlank()) {
                    append(' ')
                    append(gameVersion)
                }
                if (loaderVersion.isNotBlank()) {
                    append(' ')
                    append(loaderVersion)
                }
            }
    }

    /**
     * 这个目录是不是一个服务端；是的话它是什么。
     *
     * 判据顺序从最不会骗人的排到最容易骗人的：
     * 1. 没有开服脚本也没有任何 jar —— 直接说不是，别硬认。
     * 2. Forge/NeoForge 的 libraries 目录 —— 那是它们无疑。
     * 3. paper/folia/purpur/leaves/mohist 的 jar（按文件名），混合端先于纯 Paper。
     * 4. fabric-server-launch / fabric-server —— Fabric。
     * 5. server.jar 或 minecraft_server*.jar —— 原版。
     * 6. 什么都对不上但确实有 jar —— 认成原版并明说认不出具体核心。
     *
     * 全部靠文件名与目录名，不解 jar 包：解包要读几 MB，而且用户手上那份可能已经被改过。
     * 名字对不上时宁可承认认不出，也不猜。
     */
    fun detect(dir: FsPath): Outcome<Detected> {
        val root = LocalFiles.parsePath(dir.text)
        if (!LocalFiles.isDirectory(root)) {
            return Outcome.Failed(
                failure(STAGE_DETECT, "这个路径不是目录：" + root.text, "选一个服务端文件夹再试。"),
            )
        }
        val script = ServerFiles.scriptOf(root)
        val jars = LocalFiles.walkFiles(root, maxFiles = 2000)
            .filter { it.name.endsWith(".jar", ignoreCase = true) }
            .filterNot { PathCompare.isInside(it, root.child("libraries")) }
        if (jars.isEmpty() && script == null) {
            return Outcome.Failed(
                failure(
                    STAGE_DETECT,
                    "这里既没有开服脚本（start.bat / run.bat），也没有任何 jar：" + root.text,
                    "确认一下是不是少选了一层 —— 服务端目录里应当有 server.jar 或 start.bat。",
                ),
            )
        }
        val names = jars.map { it.name.lowercase() }
        val log = readLatestLog(root)
        val versions = readVersionHints(root, log)

        var kind = ServerKind.VANILLA
        var evidence = ""

        // 顺序即优先级。混合端先于纯 Paper：Mohist 的 jar 名里也带 paper。
        val forgeLib = LocalFiles.isDirectory(root.child("libraries/net/minecraftforge"))
        val neoLib = LocalFiles.isDirectory(root.child("libraries/net/neoforged"))
        when {
            neoLib || names.any { it.startsWith("neoforge-") } -> {
                kind = ServerKind.NEOFORGE
                evidence = if (neoLib) "libraries/net/neoforged 目录" else "jar 文件名 neoforge-"
            }
            forgeLib || names.any { it.startsWith("forge-") && !it.contains("installer") } -> {
                kind = ServerKind.FORGE
                evidence = if (forgeLib) "libraries/net/minecraftforge 目录" else "jar 文件名 forge-"
            }
            names.any { it.startsWith("mohist") } -> {
                kind = ServerKind.MOHIST
                evidence = "jar 文件名 mohist"
            }
            names.any { it.startsWith("purpur") } -> {
                kind = ServerKind.PURPUR
                evidence = "jar 文件名 purpur"
            }
            names.any { it.startsWith("folia") } -> {
                kind = ServerKind.FOLIA
                evidence = "jar 文件名 folia"
            }
            names.any { it.startsWith("leaves") } -> {
                kind = ServerKind.LEAVES
                evidence = "jar 文件名 leaves"
            }
            names.any { it.startsWith("velocity") } -> {
                kind = ServerKind.VELOCITY
                evidence = "jar 文件名 velocity"
            }
            names.any { it.startsWith("waterfall") } -> {
                kind = ServerKind.WATERFALL
                evidence = "jar 文件名 waterfall"
            }
            names.any { it.startsWith("paper") } -> {
                kind = ServerKind.PAPER
                evidence = "jar 文件名 paper"
            }
            names.any { it.contains("fabric-server") } -> {
                kind = ServerKind.FABRIC
                evidence = "jar 文件名 fabric-server"
            }
            names.any { it == "server.jar" || it.startsWith("minecraft_server") } -> {
                kind = ServerKind.VANILLA
                evidence = "jar 文件名 server.jar / minecraft_server"
            }
            else -> {
                kind = ServerKind.VANILLA
                evidence = "只有开服脚本，jar 名字认不出核心；按原版记，可在配置里改"
            }
        }

        val port = runCatching { ServerPorts.portOf(root) }.getOrDefault(ServerPorts.DEFAULT_PORT)
        return Outcome.Ok(
            Detected(
                dir = root,
                kind = kind,
                gameVersion = versions.first,
                loaderVersion = versions.second,
                memoryMb = readMemoryMb(root, script),
                port = port,
                script = script,
                evidence = evidence,
            ),
        )
    }

    /**
     * 读最新一版日志的开头几行，取版本号。
     *
     * 服务端启动时第一行就是 Starting minecraft server version 1.20.1，比文件名可靠：
     * 用户可能把 server.jar 改过名，但日志是服务端自己写的。
     * 只读 logs/latest.log 而不是整个 logs/ —— 老日志会误导。
     */
    private fun readLatestLog(root: FsPath): String {
        val file = root.child("logs/latest.log")
        if (!LocalFiles.isFile(file)) return ""
        val text = (LocalFiles.readText(file) as? Outcome.Ok)?.value.orEmpty()
        // 只看开头 4000 字符：版本行在第一屏，读整份日志没有意义。
        return text.take(4000)
    }

    /**
     * 从目录与日志里取（游戏版本, 加载器版本）。取不到就留空。
     *
     * 两条来源按可靠性排：日志里的 Starting 行 / jar 文件名里的版本号。都没有就留空 ——
     * 空白比错的好：错版本号会让用户以为装的是别的版本。
     */
    private fun readVersionHints(root: FsPath, log: String): Pair<String, String> {
        val fromLog = Regex("Starting minecraft server version\\s+([0-9][0-9A-Za-z.\\-_]*)")
            .find(log)?.groupValues?.getOrNull(1).orEmpty()
        if (fromLog.isNotBlank()) return fromLog to ""
        // jar 文件名里的版本：paper-1.20.1-196.jar / purpur-1.20.1-2069.jar / server-1.20.1.jar
        val jarNames = LocalFiles.childrenOrEmpty(root)
            .filter { it.name.endsWith(".jar", ignoreCase = true) }
            .map { it.name }
        val fromJar = jarNames.firstNotNullOfOrNull { jarName ->
            Regex("(?:^|[-_])(1\\.[0-9]+(?:\\.[0-9]+)?)").find(jarName)?.groupValues?.getOrNull(1)
        }.orEmpty()
        return fromJar to ""
    }

    /**
     * 从开服脚本里读 -Xmx。
     *
     * 读脚本而不是猜：用户当初设多少，接管后就该继续是多少。数字里可能带 G（-Xmx4G），
     * 统一换成 MB。读不出来返 0（表示没读到），由调用方决定要不要用默认值。
     */
    private fun readMemoryMb(root: FsPath, script: FsPath?): Int {
        val file = script ?: return 0
        val text = (LocalFiles.readText(file) as? Outcome.Ok)?.value.orEmpty()
        val raw = Regex("-Xmx(\\d+)([GgMm]?)").find(text) ?: return 0
        val number = raw.groupValues.getOrNull(1)?.toIntOrNull() ?: return 0
        val unit = raw.groupValues.getOrNull(2).orEmpty().lowercase()
        return if (unit == "g") number * 1024 else number
    }

    /**
     * 接管：把识别结果写成一条登记，并把原开服脚本备份一份。
     *
     * 备份而不是改写：原脚本是用户自己的东西，我们读它、不改它。备份放在它旁边，名字带
     * .before-platypus 后缀，用户随时能对照。已经有了就不再覆盖 —— 第二次接管同一目录时
     * 覆盖掉第一次的备份，等于把原样变成第一次接管后的样子。
     */
    fun adopt(dir: FsPath, entryId: String, name: String = ""): Outcome<AdoptionResult> {
        val detected = when (val found = detect(dir)) {
            is Outcome.Ok -> found.value
            is Outcome.Failed -> return found
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val script = detected.script
        var backup: FsPath? = null
        var backedUp = false
        if (script != null) {
            val target = siblingOf(script, backupNameOf(script.name))
            if (!LocalFiles.exists(target)) {
                when (val copied = LocalFiles.copy(script, target)) {
                    is Outcome.Ok -> {
                        backup = target
                        backedUp = true
                    }
                    is Outcome.Failed -> return Outcome.Failed(
                        failure(
                            STAGE_BACKUP,
                            "备份开服脚本失败：" + copied.reason.message,
                            "原脚本没有被改动。检查一下目录是不是只读，或者换个位置再接管。",
                        ),
                    )
                    Outcome.Cancelled -> return Outcome.Cancelled
                }
            } else {
                backup = target
            }
        }
        return Outcome.Ok(
            AdoptionResult(
                detected = detected,
                entryId = entryId,
                name = name.ifBlank { detected.dir.name }.ifBlank { "server" },
                backup = backup,
                backedUp = backedUp,
            ),
        )
    }

    /** 一次接管的结果。 */
    data class AdoptionResult(
        val detected: Detected,
        val entryId: String,
        val name: String,
        val backup: FsPath? = null,
        /** 这次真的备份了（false = 之前已经有一份备份，没覆盖）。 */
        val backedUp: Boolean = false,
    ) {
        /** 给界面看的一句话。 */
        fun summary(strings: UiStrings = UiStringsZhCn): String = strings.adoptionSummary(
            title = detected.titleOf(strings),
            evidence = detected.evidence,
            backup = backup?.name.orEmpty(),
            backedUp = backedUp,
        )
    }

    private fun failure(stage: String, message: String, hint: String) =
        io.github.huang404yan.platypus.core.contract.FailureReason(
            stage = stage,
            message = message,
            hint = hint,
        )

    /** 在同一个目录里拼一个兄弟文件名。 */
    private fun siblingOf(file: FsPath, fileName: String): FsPath {
        val parentText = file.text.substringBeforeLast('/', missingDelimiterValue = file.text)
        return LocalFiles.parsePath(parentText + "/" + fileName)
    }
}
