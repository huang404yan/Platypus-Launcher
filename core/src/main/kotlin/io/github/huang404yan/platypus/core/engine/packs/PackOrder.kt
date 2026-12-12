package io.github.huang404yan.platypus.core.engine.packs

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 资源包在游戏里的加载顺序。
 *
 * 游戏把这份顺序写在自己的 `options.txt` 里，一行 `resourcePacks:["vanilla","file/a.zip"]`。
 * 数组**从先加载到后加载**排：排在后头的盖住排在前头的，所以尾项优先级最高，
 * 游戏界面里看到的「从上到下」正是这个数组**倒过来**。
 *
 * 为什么不把顺序另存一份到启动器自己的配置里：资源包和游戏语言是同一个文件、同一套机制，
 * 用户也可能在游戏里拖过顺序。启动器再存一份，两边迟早各说各话，而游戏只认自己那份。
 *
 * 为什么只改这一行而不是重建整个文件：`options.txt` 的键随游戏版本变，我们不认识的有几十个，
 * 整份重写等于把键位、音量、视距一起清掉（这条教训在 [io.github.huang404yan.platypus.core.engine.launch.GameOptions]
 * 已经吃过一次，这里照同一套规矩办）。
 */
object PackOrder {

    /** 顺序所在的键名。 */
    const val KEY: String = "resourcePacks"

    /** 版本不兼容但已被选中的那一批；它同样是一份顺序，改完要跟着重排。 */
    const val INCOMPATIBLE_KEY: String = "incompatibleResourcePacks"

    /** 内置原版包的名字。 */
    const val VANILLA: String = "vanilla"

    /**
     * 不归我们排的键：原版、加载器的虚拟资源包、游戏自带的几套。
     *
     * 它们的位置由游戏决定，混进我们排的顺序里只会把用户的包挤到错误的位置。
     */
    private val BUILT_IN = setOf(VANILLA, "mod_resources", "fabric", "programmer_art", "high_contrast")

    /** `options.txt` 的位置：就在 `--gameDir` 那一层，与语言同一份。 */
    fun fileOf(gameDir: FsPath): FsPath = gameDir.child("options.txt")

    /** 盘上的一个包在游戏数组里的写法：`resourcepacks/` 下的包一律是 `file/<文件名>`。 */
    fun keyOf(fileName: String): String = "file/" + fileName

    /** 是不是内置包（原版、加载器虚拟包）；这类不参与排序。 */
    fun isBuiltIn(key: String): Boolean = key in BUILT_IN

    /**
     * 读出文件里记的顺序。
     *
     * @return 数组内容；文件不在、没有这一行、或者值被手改坏了，都返回 null —— 宁可先按
     *   文件名排，也不拿半份数据去洗用户的文件。
     */
    fun readKeys(gameDir: FsPath): List<String>? {
        val raw = (LocalFiles.readText(fileOf(gameDir)) as? Outcome.Ok)?.value ?: return null
        return keysIn(raw.lines())
    }

    /**
     * 把界面上的顺序写进 `options.txt`。
     *
     * @param uiOrder **从高优先级到低优先级**（界面从上到下）。写盘时倒过来，因为游戏数组是
     *   先加载的在前；内置包与不认识的键（别的启动器或游戏自己加的）按原相对顺序摆在我们
     *   这些包之前，一条都不丢。
     * @param strings 界面语言。
     * @return 写进去的那个数组（游戏顺序），调用方可直接拿去渲染。
     */
    fun write(
        gameDir: FsPath,
        uiOrder: List<String>,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<List<String>> {
        val file = fileOf(gameDir)
        val raw = (LocalFiles.readText(file) as? Outcome.Ok)?.value
        val existing = raw?.lines()?.filterNot { it.isEmpty() }.orEmpty()
        val previous = keysIn(existing).orEmpty()
        val mine = uiOrder.filterNot { isBuiltIn(it) }.distinct()
        // 内置包按原相对顺序留在最前；一个都没有时补上 vanilla —— 缺了它这一行会被游戏当成
        // 「原版没选」重排一次，等于白写。
        val builtIn = previous.filter { isBuiltIn(it) }.ifEmpty { listOf(VANILLA) }
        // 既不是内置、也不在目录里的键（其它启动器放的、手写的）原样留在中间，不替用户删。
        val unknown = previous.filterNot { isBuiltIn(it) || it in mine }
        val wanted = (builtIn + unknown + mine.reversed()).distinct()
        if (wanted == previous) return Outcome.Ok(wanted)

        var updated = replaceKey(existing, KEY, renderList(wanted))
        // 不兼容那一行也是同一批包的一份顺序；只按新顺序把仍在其中的项重排，不增不删。
        val incompatible = keysIn(existing, INCOMPATIBLE_KEY)
        if (!incompatible.isNullOrEmpty()) {
            val kept = incompatible.toSet()
            updated = replaceKey(updated, INCOMPATIBLE_KEY, renderList(wanted.filter { it in kept }))
        }
        val text = updated.joinToString("\n", postfix = "\n")
        return when (val written = LocalFiles.writeText(file, text)) {
            is Outcome.Ok -> Outcome.Ok(wanted)
            is Outcome.Failed -> Outcome.Failed(
                FailureReason(
                    stage = strings.packOrderStage,
                    message = strings.packOrderCannotWrite(file.text),
                    cause = written.reason.cause,
                    hint = strings.packOrderCannotWriteHint,
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /**
     * 按 [keys] 把扫描出来的包排好。
     *
     * 游戏数组里有的包按数组**倒过来**排在最前（界面从上到下 = 优先级从高到低）；
     * 数组里没有的（刚拖进目录、还没被游戏记下）排在后面，按文件名 —— 它们本来就没有位置可言。
     * [keys] 为 null 时全部按文件名，与 [PackScanner.scan] 的原始顺序一致。
     */
    fun sort(entries: List<PackEntry>, keys: List<String>?): List<PackEntry> {
        if (keys == null) return entries
        val rank = HashMap<String, Int>(keys.size)
        keys.forEachIndexed { index, key -> rank[key] = index }
        return entries.sortedWith(
            Comparator<PackEntry> { a, b ->
                val ra = rank[keyOf(a.fileName)]
                val rb = rank[keyOf(b.fileName)]
                when {
                    // 数组尾 = 界面顶，所以名次大的反而排前面
                    ra != null && rb != null -> rb.compareTo(ra)
                    ra != null -> -1
                    rb != null -> 1
                    else -> a.fileName.lowercase().compareTo(b.fileName.lowercase())
                }
            },
        )
    }

    /**
     * 把 [from] 位置的那一项挪到 [to]。
     *
     * 越界、原地挪都原样返回 —— 界面上拖到原位不该白写一次盘。
     * 抽成纯函数是为了能测：真拖一次手的路径没法自动跑，位移算在哪一格却能。
     */
    fun move(entries: List<PackEntry>, from: Int, to: Int): List<PackEntry> {
        if (from !in entries.indices || to !in entries.indices || from == to) return entries
        return entries.toMutableList().apply { add(to, removeAt(from)) }
    }

    /**
     * 把一份数组字面量拆成条目。
     *
     * `["vanilla","file/a.zip"]` 这种形状。手改坏的（引号没闭合、方括号不配对）返回 null。
     */
    fun parseList(value: String): List<String>? {
        val text = value.trim()
        if (!text.startsWith("[") || !text.endsWith("]")) return null
        val inner = text.substring(1, text.length - 1).trim()
        if (inner.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        for (ch in inner) {
            when {
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> {
                    current.toString().trim().takeIf { it.isNotEmpty() }?.let { out += it }
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
        }
        if (quoted) return null
        current.toString().trim().takeIf { it.isNotEmpty() }?.let { out += it }
        return out
    }

    /** 拼回游戏写的形状：每项带引号、逗号分隔、没有空格。 */
    fun renderList(keys: List<String>): String = "[" + keys.joinToString(",") { '"' + it + '"' } + "]"

    /** 从若干行里找 [key] 那一行的值再拆成条目；键名不区分大小写。 */
    fun keysIn(lines: List<String>, key: String = KEY): List<String>? {
        for (line in lines) {
            val index = line.indexOf(':')
            if (index <= 0) continue
            if (!line.substring(0, index).trim().equals(key, ignoreCase = true)) continue
            return parseList(line.substring(index + 1))
        }
        return null
    }

    /** 替换或追加 [key] 那一行，其余行按原顺序原样保留。 */
    internal fun replaceKey(lines: List<String>, key: String, value: String): List<String> {
        val wanted = key + ":" + value
        val out = ArrayList<String>(lines.size + 1)
        var replaced = false
        for (line in lines) {
            val index = line.indexOf(':')
            val hit = index > 0 && line.substring(0, index).trim().equals(key, ignoreCase = true)
            if (!hit) {
                out += line
                continue
            }
            // 同一个键重复出现时只留第一条，别把重复行抄出去
            if (!replaced) {
                out += wanted
                replaced = true
            }
        }
        if (!replaced) out += wanted
        return out
    }
}
