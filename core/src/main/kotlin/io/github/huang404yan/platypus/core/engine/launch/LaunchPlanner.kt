package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.auth.Session
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayout
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.engine.version.OsFamily
import io.github.huang404yan.platypus.core.engine.version.VersionJson

/**
 * 一次启动要准备的全部东西：解析好的版本、拼好的上下文、拼好的命令行、要解压的 natives。
 *
 * 这个类存在的理由只有一条：**「怎么把一次启动翻译成命令行」这件事与平台无关**。
 * 桌面端翻译完交给 `ProcessBuilder`，安卓以后翻译完交给 JNI 里的 `JVM_CreateJavaVM`，
 * 两边前面的步骤一模一样（读 json、合继承链、挑当前平台的库、拼参数）。
 * 所以把它放 core，而不是留在桌面那个实现里复制一份。
 */
data class LaunchPlan(
    val layout: InstanceLayout,
    val resolved: ResolvedVersion,
    val context: LaunchContext,
    val command: LaunchCommand,
    /** 老版本要解压的 natives jar；1.20.1 这类新版本是空列表。 */
    val nativeArchives: List<NativeArchive> = emptyList(),
    /** 解析过程中值得让用户看见的话（缺父版本、直连降级之类）。 */
    val notes: List<String> = emptyList(),
    /** 这次要直接开的存档目录名；没打算直接开就是空串。 */
    val quickPlayWorld: String = "",
) {
    /** 客户端 jar：classpath 里那一份，找不到时为 null。 */
    val clientJar: FsPath? get() = resolved.clientJar
}

/**
 * 把 [LaunchRequest] 展开成 [LaunchPlan]。纯读盘、不联网、不起进程。
 *
 * 单独拆出来是为了能测：启动失败有一半原因出在「这一步算出来的东西不对」，
 * 而验算一张命令行完全不需要真起一个游戏。
 */
object LaunchPlanner {

    /**
     * @param request 要启动的实例、选好的 Java、登录会话
     * @param launcherName 写进 `--versionType` 之外的启动器标识
     * @param launcherVersion 同上
     * @param os 目标平台；桌面用 [OsFamily.current]，安卓以后传 LINUX（规则里安卓吃的是 Linux 分支）
     * @param arch 目标架构；同上
     */
    fun plan(
        request: LaunchRequest,
        launcherName: String = Brand.NAME_EN,
        launcherVersion: String = Brand.version,
        os: OsFamily = OsFamily.current(),
        arch: String = OsFamily.currentArch(),
        strings: UiStrings = UiStringsZhCn,
    ): LaunchPlan {
        val layout = InstanceLayouts.of(request.instance)
        // 版本 json 永远在 <gameRoot>/versions/<id>/ 下；layout.gameDir 是实例自己的游戏目录
        // （隔离后等于版本目录），不能拿它当 gameRoot 传进来，否则会去找 <实例目录>/versions/<id>。
        val versionId = layout.versionDir.name
        val resolved = VersionResolver.load(layout.gameRoot, versionId, strings = strings)
            ?: throw IllegalStateException(
                strings.launchVersionFileMissing(VersionResolver.jsonFile(layout.gameRoot, versionId).text),
            )
        val notes = mutableListOf<String>()
        notes += resolved.warnings

        val version = resolved.version
        // 单人存档优先：两个都给了只认存档。让游戏「既进存档又连服务器」是没法预测的行为，
        // 与其赌一个不如明确取其一，并把这件事说给用户听。
        val quickWorld = LaunchArguments.singleplayerArgName(request.quickPlayWorld)
        val serverAddress = if (quickWorld == null) request.quickPlayServer.trim() else ""
        if (quickWorld != null) {
            if (request.quickPlayServer.isNotBlank()) notes += worldOverServerNote(strings)
            // 这个版本认不认「进去直接开存档」：不认就得在界面上说清，否则用户点完停在主菜单
            // 会以为是自己没选中世界。
            if (!LaunchArguments.supportsQuickPlaySingleplayer(version)) {
                notes += worldUnsupportedNote(version.id, strings)
            }
        }
        val context = buildContext(
            request = request,
            layout = layout,
            version = version,
            resolvedJar = resolved.clientJar,
            launcherName = launcherName,
            launcherVersion = launcherVersion,
            os = os,
            arch = arch,
            notes = notes,
            quickWorld = quickWorld,
            serverAddress = serverAddress,
        )
        // 降级要说一声：用户点的是「直接进」，命令行里却没有 quickPlay，不解释会以为没生效。
        if (LaunchArguments.directConnectMode(version, serverAddress) == DirectConnectMode.SERVER_ARG) {
            notes += degradeNote(version.id, strings)
        }
        return LaunchPlan(
            layout = layout,
            resolved = resolved,
            context = context,
            command = LaunchArguments.build(version, context),
            nativeArchives = LaunchArguments.nativeArchives(version, context),
            notes = notes,
            quickPlayWorld = quickWorld.orEmpty(),
        )
    }

    /** 「这个版本没有 quickPlay，改用 --server/--port 直连」。两端用同一句话。 */
    fun degradeNote(versionId: String, strings: UiStrings = UiStringsZhCn): String =
        strings.launchDegradeToServerArg(versionId)

    /** 「这个版本做不到进游戏直接开存档」。两端用同一句话。 */
    fun worldUnsupportedNote(versionId: String, strings: UiStrings = UiStringsZhCn): String =
        strings.launchNoQuickPlayWorld(versionId)

    /** 「存档与服务器同时指定时，只认存档」。 */
    fun worldOverServerNote(strings: UiStrings = UiStringsZhCn): String =
        strings.launchWorldOverServer

    /**
     * 把实际要执行的命令行写到 `logs/platypus-launch-<版本>.txt`。
     *
     * 只读落盘，失败就返回 null —— 写不进去不该让启动失败。accessToken 一律替换成 ***：
     * 这份文件会被用户随手发到群里。
     */
    fun dumpCommandLine(
        gameDir: FsPath,
        versionName: String,
        arguments: List<String>,
        session: Session,
    ): FsPath? {
        val dir = gameDir.child("logs")
        LocalFiles.makeDirs(dir)
        val file = dir.child("platypus-launch-" + versionName + ".txt")
        val token = session.accessToken
        val masked = if (token.isNotBlank()) arguments.map { it.replace(token, "***") } else arguments
        val text = masked.joinToString(System.lineSeparator()) + System.lineSeparator()
        return if (LocalFiles.writeText(file, text) is Outcome.Ok) file else null
    }

    private fun buildContext(
        request: LaunchRequest,
        layout: InstanceLayout,
        version: VersionJson,
        resolvedJar: FsPath?,
        launcherName: String,
        launcherVersion: String,
        os: OsFamily,
        arch: String,
        notes: MutableList<String>,
        /** 已经过 [LaunchArguments.singleplayerArgName] 换片的存档目录名；null = 不直接开存档。 */
        quickWorld: String?,
        /** 已经按「存档优先」决定过的服务器地址；存档不为 null 时这里是空串。 */
        serverAddress: String,
    ): LaunchContext {
        // 「直接连接」：1.20+ 走版本 json 里的 quickPlay（要同时打开 feature 开关），
        // 1.19 及更早没有那条规则，由 LaunchArguments 改拼 --server/--port，这里不用区别对待。
        val address = serverAddress
        val direct = LaunchArguments.directConnectMode(version, address)
        // 两条 quickPlay 各有自己的 feature 名：只开「多人」那条不会让「单人」那条出现，反之亦然。
        // 两边同时给的时候上面已经只留了存档，所以这里不会互相干扰。
        val features = when {
            quickWorld != null -> LaunchArguments.quickPlaySingleplayerFeatures()
            direct == DirectConnectMode.QUICK_PLAY -> LaunchArguments.quickPlayFeatures()
            else -> emptyMap()
        }
        val placeholder = LaunchContext(
            gameDir = layout.gameDir,
            assetsDir = layout.assetsDir,
            librariesDir = layout.librariesDir,
            nativesDir = layout.nativesDir,
            classpath = emptyList(),
            session = request.session,
            versionName = layout.versionDir.name,
            memoryMb = request.instance.memoryMb,
            features = features,
            quickPlayMultiplayer = address,
            quickPlaySingleplayer = quickWorld.orEmpty(),
            os = os,
            arch = arch,
            launcherName = launcherName,
            launcherVersion = launcherVersion,
            // 实例上存的那份在前，本次请求带来的在后：后者是「这一次启动临时加的」
            // （外置登录的 agent、界面上点的那一下），该盖过长期设置。
            extraJvmArgs = request.instance.extraJvmArgs + request.jvmArgs,
            extraGameArgs = request.instance.extraGameArgs + request.gameArgs,
        )
        val classpath = buildList {
            addAll(LaunchArguments.classpathLibraries(version, placeholder))
            (resolvedJar ?: clientJar(version, layout))?.let { add(it) }
        }
        return placeholder.copy(classpath = classpath)
    }

    /**
     * 客户端 jar：先看 json 里的 downloads.client.path，再退回 versions/<id>/<id>.jar。
     *
     * Forge 的继承型 json 自己不写 client，需要用父版本的 id 去找 —— 这里按「继承链最底层的 id」兜底。
     */
    private fun clientJar(version: VersionJson, layout: InstanceLayout): FsPath? {
        val declared = version.downloads?.client?.path
        if (!declared.isNullOrBlank()) {
            val file = LocalFiles.parsePath(layout.librariesDir.text + "/" + declared)
            if (LocalFiles.isFile(file)) return file
        }
        // 合并后 id 是子版本，client jar 却常常在父版本目录下，逐个试。
        val candidates = LocalFiles.childrenOrEmpty(layout.gameRoot.child("versions"))
            .filter { LocalFiles.isDirectory(it) }
            .map { it.child(it.name + ".jar") }
            .filter { LocalFiles.isFile(it) }
            .sortedBy { it.text }
        return candidates.firstOrNull { it.parent?.name == version.id }
            ?: candidates.firstOrNull()
    }
}
