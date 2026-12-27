package io.github.huang404yan.platypus.core.engine.instance

import kotlinx.serialization.Serializable
import io.github.huang404yan.platypus.core.contract.fs.normalized
import kotlinx.coroutines.CancellationException

// 已搬进 core/contract/LoaderKind.kt：它要在契约之间传，不属于实例模块。
// 这里留别名，引用它的五十多个文件不用改。
typealias LoaderKind = io.github.huang404yan.platypus.core.contract.LoaderKind

/**
 * 一个实例 = 一个自包含目录。
 * 导入导出就是复制目录，避免全局 .minecraft 被写脏。
 *
 * @param directory 版本目录（<gameRoot>/versions/<id>）。DesktopGameRuntime 由它反推 gameDir。
 * @param registered 是否由本启动器登记（登记过的才能改内存、才会出现在「实例」页的托管分组里）。
 *   目录扫描出来的外部实例恒为 false，但仍然可以用，只是改动会顺带把它登记进来。
 * @param memoryFollowsDefault 内存跟着设置页的「默认内存」走（PCL 的「跟随全局设置」）。
 *   为 true 时 [memoryMb] 总被读成设置里的默认值，实例自己不存独立的数；用户在这个实例上
 *   拖过滑条才变成 false。默认 false 是为了不改变旧数据的意思：老实例里那个数是用户
 *   亲手选的（或当初的默认值），不能因为加了这一版就集体跳到新的默认内存上。
 *   新扫描到 / 从目录导入的实例在构造处显式给 true（跟随全局），见 InstanceScanner / LocalInstance。
 * @param isolated 这个实例的存档 / 模组 / 配置是「自己一份」还是「和同目录下别的版本共用」。
 *   默认 true（等于旧行为：--gameDir 指 <gameRoot>/versions/<id>）。设成 false 时
 *   --gameDir 指回 <gameRoot>，所有版本共用 <gameRoot>/mods、saves、options.txt ——
 *   只有一种情况该这么用：一个整合包把 mods/ 平铺在游戏根目录下，版本目录里干干净净。
 *   参照 PCL 的「版本隔离」开关（ModMinecraft.vb 的 PathIndie）。
 *   想要「新实例按设置里的默认来」用 [isolatedFollowsDefault]，不是每次建实例都抄一遍。
 */
@Serializable
data class Instance(
    val id: String,
    val name: String,
    val gameVersion: String,
    val loader: LoaderKind = LoaderKind.VANILLA,
    val loaderVersion: String? = null,
    val directory: String,
    val javaPath: String? = null,
    val memoryMb: Int = DEFAULT_MEMORY_MB,
    val extraJvmArgs: List<String> = emptyList(),
    /**
     * 额外游戏参数（一行一个，界面上是「额外游戏参数」那个框）。
     *
     * 与 [extraJvmArgs] 分开存，因为两者去的地方完全不同：那一条进 java 的命令行
     * （-XX、-D 那些），这一条进游戏自己的参数位（--width、--height、--fullscreen）。
     * 合成一栏存的话启动时没法判断该塞给谁，而塞错不是「不生效」——把 -XX 塞给游戏，
     * 游戏不认；把 --width 塞给 java，java 直接报「无法识别的选项」起不来。
     *
     * 默认空是为了不改老数据的意思：老实例一个游戏参数都没有。
     */
    val extraGameArgs: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val registered: Boolean = false,
    val isolated: Boolean = true,
    val memoryFollowsDefault: Boolean = false,
    /**
     * 版本隔离跟着设置页的「默认」走（2026-11-16 加，参照 [memoryFollowsDefault] 的做法）。
     *
     * 为 true 时 [isolated] 存的那份不再作数，实际用 [InstanceLayouts.effectiveIsolated]。
     * 默认 false 是为了不改老数据的意思：老实例里那个开关是当初建的实例自己带的，
     * 不能因为加了全局默认就集体跳一次 —— 那会让一部分人的存档在没人察觉时换地方。
     */
    val isolatedFollowsDefault: Boolean = false,
    /**
     * 上次从启动器起这个实例的时间（毫秒时间戳，0 = 从没启动过）。
     *
     * 只记「点过启动、进程真的起来了」那一次，不在退出时更新：退出可能在崩溃里，
     * 那种时候还要不要在磁盘上动手，是另一件事。
     *
     * 默认 0 是为了不改老数据的意思 —— 老实例一律算「没记录过」，排序时排在
     * 有记录的后面，而不是被当成「刚玩过」掉到前面去。
     */
    val lastPlayedAt: Long = 0L,
    /**
     * 用户手动置顶（界面上叫「收藏」）。
     *
     * 参照 PCL 的「收藏的版本」（ModMinecraft.vb 的 IsStar），但存在我们自己的
     * `instances.json` 里，不写进版本目录下的 ini —— 那个目录可能同时被别的启动器
     * 用着，往里塞私货是污染，卸载我们之后对方还得清理。
     *
     * 默认 false 是为了不改老数据的意思：老实例一律算没置顶，排序与从前一致。
     */
    val pinned: Boolean = false,
    /**
     * 用户给这一版起的组名（空串 = 没分组）。
     *
     * 和 [pinned] 一样只落在 `instances.json`，不往版本目录写文件：那个目录常常是别的
     * 启动器（甚至压缩包）带来的，往里塞我们自己的配置属于污染。
     *
     * 用单个字符串而不是标签列表：列表页是按段摆的，一条实例同时属于两组就得在两段里
     * 各出现一次，删除、启动、改内存都会出现「改了一处另一处没变」的错觉。真要多个归类，
     * 用「Mod-战斗」这种名字即可，不要一条实例两条命。
     */
    val group: String = "",
    /**
     * 用户给这一版写的备注（空串 = 没写）。
     *
     * 和 [group]、[pinned] 一样只落在 `instances.json`，不往版本目录写文件 —— 那个目录
     * 常常是别的启动器（甚至压缩包）带来的，往里塞我们自己的配置属于污染。
     *
     * 干什么用：`1.20.1-fabric` 这种目录名过半年没人记得当初装了什么，一句「试 TACZ 的，
     * 崩了就删」比任何字段都有用。备注也进搜索（见 InstanceCatalog.haystackOf），
     * 所以「我那个试枪械的实例叫什么来着」能直接搜出来。
     *
     * 默认空串是为了不改老数据的意思：老实例一律算没写过备注，界面上不占那一行。
     */
    val note: String = "",
    /**
     * 用户把这一版锁上了（防误删、防误改）。
     *
     * 锁只管两件事：删除被拒绝（[InstanceDeleter.DeletionRefusal.LOCKED]），设置保存被拒绝
     * （[InstanceEdits.fromInput]）。启动、复制、打开目录照旧 —— 锁的意思是「别弄坏它」，
     * 不是「别用它」。
     *
     * 和 [pinned]、[group]、[note] 一样只落在 `instances.json`，不往版本目录写文件：
     * 那个目录常常是别的启动器（甚至压缩包）带来的，往里塞我们自己的配置属于污染。
     *
     * 默认 false 是为了不改老数据的意思：老实例一律算没锁，行为与从前一致。
     */
    val locked: Boolean = false,
) {
    companion object {
        const val DEFAULT_MEMORY_MB = 2048
        const val MIN_MEMORY_MB = 512
        const val MAX_MEMORY_MB = 32768

        /** 把用户输入的内存夹到合法区间；低于 512 几乎必然启动失败，高于 32G 基本是手滑。 */
        fun clampMemoryMb(value: Int): Int = value.coerceIn(MIN_MEMORY_MB, MAX_MEMORY_MB)

        /**
         * 这个实例实际该用多少内存。
         *
         * 跟随全局的实例读设置页那个默认值，其余的读自己存的数。启动、详情、卡片、安卓端
         * 都该走这里，不要直接读 [Instance.memoryMb] —— 直接读会让「跟随全局」在那些地方
         * 静默失效（改设置里的默认内存，界面上这些实例纹丝不动）。
         */
        fun effectiveMemoryMb(instance: Instance, defaultMemoryMb: Int): Int =
            if (instance.memoryFollowsDefault) clampMemoryMb(defaultMemoryMb) else instance.memoryMb

        /**
         * 跟随全局时把默认值抄进实例自己存的字段。
         *
         * 为什么还要抄一份：`instances.json` 是给人看、也能手改的，里面留着一个和实际
         * 不一样的老数会让人以为改设置没生效。抄一份只让文件自解释，读的时候仍以设置页
         * 那个默认值为准。
         */
        fun applyDefaultMemory(instance: Instance, defaultMemoryMb: Int): Instance =
            if (!instance.memoryFollowsDefault) instance
            else instance.copy(memoryMb = clampMemoryMb(defaultMemoryMb))
    }
}

interface InstanceRepository {
    suspend fun list(): List<Instance>
    suspend fun find(id: String): Instance?
    suspend fun save(instance: Instance)
    suspend fun remove(id: String)

    /** 只摘掉这一目录的登记；同 id 的另一目录不受影响。旧实现可只覆盖单参 [remove]。 */
    suspend fun remove(id: String, directory: String) = remove(id)
}

/**
 * 把「登记的实例」与「目录扫描到的实例」合成一份列表。
 *
 * 同一目录只留一条，登记的优先（保住用户改过的内存与 Java 路径）；扫描到的外部实例
 * 原样保留在列表里，避免「别的启动器装的版本」从界面上消失。
 *
 * [libraryVersions] 是扫描器判定的「只被加载器版本继承的原版目录」。这些目录在磁盘上
 * 必须留着（加载器靠 inheritsFrom 拿它的 client jar 与库），但不该在列表里和带加载器的
 * 那条并排出现 —— 用户会以为装重了。**登记的也要一起挡**：先前单独下过原版、后来又在
 * 同一目录上补装加载器的用户，原版那条是登记过的，光靠扫描层折叠挡不住。
 */
fun mergeInstances(
    registered: List<Instance>,
    scanned: List<Instance>,
    libraryVersions: List<String> = emptyList(),
): List<Instance> {
    val merged = LinkedHashMap<String, Instance>()
    registered.forEach {
        // 只挡「就是那个纯原版目录」的登记项：别的加载器版本、或者用户自己加过 mod 的
        // 同名目录不算（后者 loader 仍标 VANILLA，但它的 id 不会被别的版本 inheritsFrom 指到）。
        if (it.loader == LoaderKind.VANILLA && it.id in libraryVersions) return@forEach
        merged[instanceKey(it)] = it.copy(registered = true)
    }
    scanned.forEach { merged.putIfAbsent(instanceKey(it), it.copy(registered = false)) }
    return merged.values.sortedWith(instanceOrder)
}

/**
 * 实例列表的排序：置顶的在前，其次登记的在前，再按最近玩过，最后按名字。
 *
 * 置顶排在最前，且压过「登记的在前」：用户手动钉上去的那几条，意思就是
 * 「不管其他规则，这几条我要一直看得到」。压缩包里带一堆外部版本时会特别明显。
 *
 * 「登记的在前」保留旧行为：扫描到的外部实例排在后面，用户自己建的那几条不会
 * 被别的启动器装的版本挤下去。第四级用名字而不是 id，是为了让两个从没启动过的
 * 实例之间也有稳定顺序 —— 少了这一级，同一次扫描两次刷新可能顺序不同。
 *
 * 时间戳取 0（从没启动过）的排在所有有记录之后：0 不能被当成「很久以前刚玩过」。
 */
private val instanceOrder: Comparator<Instance> =
    compareByDescending<Instance> { it.pinned }
        .thenByDescending { it.registered }
        .thenByDescending { it.lastPlayedAt }
        .thenBy { it.name.lowercase() }

/** 判定「同一条实例」的键：目录（归一化后的绝对路径），取不到才退回 id。 */
fun instanceKey(instance: Instance): String =
    instanceDirectoryKey(instance.directory).ifBlank { "id:" + instance.id }

/** 目录身份：不碰盘，统一路径形态与大小写，让同一目录的不同写法落到同一条。 */
fun instanceDirectoryKey(directory: String): String {
    val raw = directory.trim().trim('"')
    if (raw.isBlank()) return ""
    val normalized = runCatching {
        io.github.huang404yan.platypus.core.platform.fs.LocalFiles.parsePath(raw).normalized().text.trimEnd('/', '\\')
    }.getOrElse { raw }.replace('\\', '/').trimEnd('/').lowercase()
    return if (normalized.isEmpty()) "" else normalized
}

/** 读取已登记实例；取消原样上抛，普通读失败按各页旧口径降级为空表。 */
suspend fun loadRegisteredInstances(list: suspend () -> List<Instance>): List<Instance> =
    try {
        list()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
