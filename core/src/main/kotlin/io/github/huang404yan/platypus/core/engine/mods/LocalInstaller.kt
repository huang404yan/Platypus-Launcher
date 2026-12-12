package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.packs.PackKind
import io.github.huang404yan.platypus.core.engine.packs.PackScanner
import io.github.huang404yan.platypus.core.platform.fs.FileTextProvider
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * 用户手上已经有的文件，属于哪一类。
 *
 * 不用 [PackKind] 一种枚举收全，是因为模组与包的分目录规则本来就不同（`mods/` 与
 * `shaderpacks/`），而且这里要回答的是「该往哪儿放」，多一个 MOD 值反而让 when 少一条分支。
 */
enum class LocalKind(val dirName: String, val suffixes: List<String>) {

    /** 模组：`.jar`，进 `mods/`。 */
    MOD(ModScanner.MODS_DIR_NAME, listOf(".jar")),

    /** 光影：`.zip`，进 `shaderpacks/`。 */
    SHADER(PackKind.SHADER.dirName, listOf(".zip")),

    /** 资源包：`.zip`，进 `resourcepacks/`。 */
    RESOURCE_PACK(PackKind.RESOURCE_PACK.dirName, listOf(".zip")),

    /** 数据包：`.zip`，进 `datapacks/`。 */
    DATAPACK(PackKind.DATAPACK.dirName, listOf(".zip")),
    ;

    /** 这一类在界面上叫什么。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        MOD -> strings.localKindMod
        SHADER -> strings.localKindShader
        RESOURCE_PACK -> strings.localKindResourcePack
        DATAPACK -> strings.localKindDatapack
    }

    /** 这个分类在实例里对应的目录：`<实例>/mods`、`<实例>/shaderpacks` …… */
    fun dirOf(instanceDir: FsPath): FsPath = instanceDir.child(dirName)
}

/**
 * 单个文件的归宿。三种终态与 [Outcome] 同一个道理：放进去了、本来就有一模一样的、
 * 这个文件不能放（说清为什么）。
 */
sealed interface LocalEntryResult {

    val name: String

    /** 复制进去了。[target] 是落好之后的路径。 */
    data class Placed(override val name: String, val target: FsPath, val kind: LocalKind) : LocalEntryResult

    /** 目标位置已经有一模一样的文件，没动它。 */
    data class AlreadyThere(override val name: String, val target: FsPath, val kind: LocalKind) : LocalEntryResult

    /** 这个文件不能放。至少有一个时整次操作算「部分失败」，界面要把 [reason] 说出来。 */
    data class Rejected(override val name: String, val reason: String, val hint: String) : LocalEntryResult
}

/**
 * 一次「把这几个文件收进实例」的结果。
 *
 * 与 [io.github.huang404yan.platypus.core.contract.mod.ModInstallResult] 形状一致（都分三桶），
 * 但这里没有「下载失败」这一桶 —— 文件已经在用户手上，出问题只可能是名字不对、读不出来、写不进去。
 */
data class LocalInstallResult(val results: List<LocalEntryResult> = emptyList()) {

    val placed: List<LocalEntryResult.Placed> get() = results.filterIsInstance<LocalEntryResult.Placed>()

    val alreadyThere: List<LocalEntryResult.AlreadyThere> get() =
        results.filterIsInstance<LocalEntryResult.AlreadyThere>()

    val rejected: List<LocalEntryResult.Rejected> get() = results.filterIsInstance<LocalEntryResult.Rejected>()

    /** 一个都没放进去（且确实有输入）才算整次失败。 */
    val ok: Boolean get() = rejected.isEmpty()

    /**
     * 把这一次的结果说成一句人话，界面直接显示。
     *
     * 放在 core 而不是各端各写一遍：桌面模组页、桌面光影页、安卓那两页都要显示同一件事，
     * 各写一处一定会有一处把「本来就有」说成「装好了」，用户会去游戏里找那个其实没被复制的文件。
     */
    fun summary(strings: UiStrings = UiStringsZhCn): String {
        if (results.isEmpty()) return strings.localNoFiles
        val parts = mutableListOf<String>()
        if (placed.isNotEmpty()) {
            val dirs = placed.map { it.kind.dirName }.distinct().joinToString(" / ")
            parts += strings.localPlaced(dirs, namesOf(placed, strings))
        }
        if (alreadyThere.isNotEmpty()) parts += strings.localAlreadyThere(namesOf(alreadyThere, strings))
        if (rejected.isNotEmpty()) {
            parts += rejected.joinToString(strings.localRejectedSeparator) { one ->
                strings.localRejected(one.name, one.reason, one.hint)
            }
        }
        return parts.joinToString(strings.localSentenceSeparator) + strings.localSentenceEnd
    }

    /** 文件名列表：超过三个就砍成「a、b 等 5 个」，提示条放不下二十个名字。 */
    private fun namesOf(entries: List<LocalEntryResult>, strings: UiStrings): String {
        val names = entries.map { it.name }
        return if (names.size <= 3) {
            strings.localNameList(names)
        } else {
            strings.localNamesMore(names[0], names[1], names.size)
        }
    }
}

/**
 * 把用户自己的文件收进某个实例。
 *
 * 存在的理由：模组页只能从 Modrinth 下载，用户从群里、从 CurseForge 手动下好的 `.jar`
 * 与资源包 `.zip` 没有任何入口 —— 只能自己开资源管理器找 `mods/` 再拖。拖拽安装
 * （桌面端 `Modifier.dragAndDropTarget`）与「从本地文件安装…」按钮需要的都是这同一件事，
 * 所以合在 core 一处，两端共用。
 *
 * 三条定死的取舍：
 * 1. **复制，不移动**。用户拖进来的是他下载目录里的原件，我们从那儿搬走会让他在别处找不到；
 *    而且同一份文件还可能要收进第二个实例。复制多了几个 G 是代价，原件被我们搬没了是事故。
 * 2. **默认不覆盖**。目标位置已有同名文件时：内容一样（大小与 sha1 都对得上）算「本来就有一份」，
 *    悄悄地什么都不做；内容不一样则拒绝并说清名字，让用户自己决定删哪个。
 *    自动改写文件名更糟 —— 游戏会把两份都加载，玩家会看到两个同名模组条目却不知道哪个在生效。
 * 3. **一类一份目录**。`.jar` 只进 `mods/`；`.zip` 到底算光影、资源包还是数据包，
 *    由 [kindOf] 看包里的内容判断，判断不出来就拒绝而不是猜 —— 放错目录的包游戏根本不加载，
 *    而用户会以为已经装好了。
 *
 * 失败一律收进 [LocalInstallResult]，只有「连目标目录都建不出来」这种一开始就做不下去的
 * 情况才返回 [Outcome.Failed]。这与 [ModInstallEngine] 的口径一致：一次拖进来五个文件，
 * 其中一个读不出来，不该让另外四个白拖。
 */
object LocalInstaller {

    /** 失败原因里的「卡在哪一步」；只进日志与 FailureReason，不上界面。 */
    private const val STAGE_PLACE = "place"

    /**
     * 这个文件名看起来属于哪一类；认不出返回 null。
     *
     * 只按键名判断，不读内容 —— 给拖拽时的即时提示用（拖到窗口上就要亮出「会放进 mods/」）。
     * 真正落地时 `.zip` 还要再按包内容细分，见 [kindOf]。
     */
    fun kindByName(fileName: String): LocalKind? {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".jar") -> LocalKind.MOD
            lower.endsWith(".zip") -> LocalKind.RESOURCE_PACK
            else -> null
        }
    }

    /**
     * 按内容判断这个文件该进哪个目录；判断不出来返回 null。
     *
     * `.jar` 一律算模组（不解析 jar 里的 fabric.mod.json —— 那只能分出「是不是模组」，
     * 分不出该进哪个目录，多读一次没收益）。`.zip` 按包内条目判：
     * 根目录有 `shaders/` 是光影；有 `pack.mcmeta` 时，再有 `data/` 是数据包，否则资源包。
     * 都不满足就是普通压缩包，不收 —— 硬塞进 `resourcepacks/` 游戏不认，用户还以为装好了。
     */
    fun kindOf(file: FsPath): LocalKind? {
        val name = file.name.lowercase()
        if (name.endsWith(".jar")) return LocalKind.MOD
        if (!name.endsWith(".zip")) return null
        val reader = LocalFiles.openZipReader(file) ?: return null
        return reader.use { zip ->
            val entries = zip.entries()
            val hasShaders = entries.any { it.name.startsWith("shaders/") }
            val hasMcmeta = entries.any { it.name == "pack.mcmeta" }
            val hasData = entries.any { it.name.startsWith("data/") }
            when {
                hasShaders -> LocalKind.SHADER
                hasMcmeta && hasData -> LocalKind.DATAPACK
                hasMcmeta -> LocalKind.RESOURCE_PACK
                else -> null
            }
        }
    }

    /** 挂起版本：实际工作全在 [installBlocking] 里，这里只换到 IO 线程。 */
    suspend fun install(
        instanceDir: FsPath,
        files: List<FsPath>,
        kind: LocalKind? = null,
        overwrite: Boolean = false,
        onProgress: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<LocalInstallResult> = withContext(Dispatchers.IO) {
        installBlocking(instanceDir, files, kind, overwrite, onProgress, strings)
    }

    /**
     * 同步做完整件事。
     *
     * [kind] 给了就整批按它放（「从本地文件安装」时用户已经在下拉里选了「光影」，
     * 这时候再按内容猜反而会把他选的意思改掉）；不给才逐条判断。
     */
    fun installBlocking(
        instanceDir: FsPath,
        files: List<FsPath>,
        kind: LocalKind? = null,
        overwrite: Boolean = false,
        onProgress: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<LocalInstallResult> {
        if (files.isEmpty()) return Outcome.Ok(LocalInstallResult())

        // 每个文件归哪一类只判一次：判 .zip 要开压缩包读条目，对同一个几百 MB 的包
        // 判两遍（建目录一遍、落地一遍）纯属白花时间。
        val kinds = files.associateWith { file -> kind ?: kindOfOrNull(file) }

        // 先把目标目录都建出来。建不出来直接失败：后面每个文件都会撞同一个原因，
        // 报五遍「建不了目录」不如报一遍。
        val needed = kinds.values.filterNotNull().distinct()
        for (one in needed) {
            val dir = one.dirOf(instanceDir)
            if (LocalFiles.isDirectory(dir)) continue
            LocalFiles.makeDirs(dir)
            if (!LocalFiles.isDirectory(dir)) {
                return Outcome.Failed(
                    FailureReason(
                        stage = STAGE_PLACE,
                        message = strings.localDirNotCreatable(dir.text),
                        hint = strings.localDirNotCreatableHint,
                    ),
                )
            }
        }

        val results = mutableListOf<LocalEntryResult>()
        for (file in files) {
            onProgress(file.name)
            results += placeOne(instanceDir, file, kinds[file], overwrite, strings)
        }
        return Outcome.Ok(LocalInstallResult(results))
    }

    private fun kindOfOrNull(file: FsPath): LocalKind? = runCatching { kindOf(file) }.getOrNull()

    private fun placeOne(
        instanceDir: FsPath,
        file: FsPath,
        kind: LocalKind?,
        overwrite: Boolean,
        strings: UiStrings,
    ): LocalEntryResult {
        val name = file.name
        if (!LocalFiles.isFile(file)) {
            return LocalEntryResult.Rejected(name, FileTextProvider.text.fileMissing(file.text), strings.localPickAgainHint)
        }
        val resolved = kind
            ?: return LocalEntryResult.Rejected(
                name,
                strings.localKindUnknown,
                strings.localKindUnknownHint,
            )
        if (resolved.suffixes.none { name.endsWith(it, ignoreCase = true) }) {
            return LocalEntryResult.Rejected(
                name,
                strings.localWrongSuffix(resolved.labelOf(strings), resolved.suffixes.joinToString(" / ")),
                strings.localWrongSuffixHint,
            )
        }
        val dir = resolved.dirOf(instanceDir)
        val target = dir.child(name)
        if (LocalFiles.isFile(target)) {
            if (sameContent(file, target)) {
                return LocalEntryResult.AlreadyThere(name, target, resolved)
            }
            if (!overwrite) {
                return LocalEntryResult.Rejected(
                    name,
                    strings.localNameConflict(resolved.labelOf(strings)),
                    strings.localNameConflictHint(dir.name, name),
                )
            }
            // 覆盖要先把旧的删掉再复制：LocalFiles.copy 是直接写目标文件，
            // 中途失败会留下半个文件，删掉重来至少不会让旧文件变成残骸。
            LocalFiles.delete(target)
        }
        return when (val copied = LocalFiles.copy(file, target)) {
            is Outcome.Ok -> LocalEntryResult.Placed(name, target, resolved)
            is Outcome.Failed -> LocalEntryResult.Rejected(
                name,
                copied.reason.message,
                copied.reason.hint ?: strings.localCopyHint,
            )
            Outcome.Cancelled -> LocalEntryResult.Rejected(name, strings.localCopyCancelled, strings.localCopyCancelledHint)
        }
    }

    /**
     * 目标位置那个文件与源文件是不是同一份。
     *
     * 比大小再比 sha1：大小先过一遍能挡掉绝大多数「只是同名」的情况，省一次整文件哈希；
     * 大小一样才去算 sha1。读文件失败一律当「不一样」—— 宁可拒绝让用户自己看一眼，
     * 也不要把一个读不出来的文件当成「已经有了」悄悄跳过。
     */
    private fun sameContent(source: FsPath, target: FsPath): Boolean {
        val sourceSize = LocalFiles.lengthOrZero(source)
        if (sourceSize != LocalFiles.lengthOrZero(target)) return false
        val a = digestOf(source) ?: return false
        val b = digestOf(target) ?: return false
        return a.equals(b, ignoreCase = true)
    }

    private fun digestOf(file: FsPath): String? = try {
        (LocalFiles.digest(file) as? Outcome.Ok)?.value
    } catch (e: IOException) {
        null
    }
}
