package io.github.huang404yan.platypus.core.engine.search

import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.mods.ModEntry

/**
 * 全局搜索：一个框里同时找实例、模组、页面入口。
 *
 * 为什么要单独一份而不是复用 [InstanceCatalog.search]：那一条只认实例，而且它的
 * 判定口径（按词切、词间是「且」）是对的，这里把它照搬过来，只是把「能被搜到的东西」
 * 从实例一类扩到三类。口径必须一致 —— 同一个词在实例页搜得到、在全局搜索里搜不到，
 * 用户不会觉得「范围不同」，只会觉得有一个坏了。
 *
 * 三类里没有单独的「版本」：本项目里一个版本就是一个实例（[Instance] 的 KDoc 写得很清楚），
 * 再单列一组只会让同一个东西在结果里出现两次、点哪条都一样。换成了「页面」——
 * 那才是全局搜索真正缺的另一半：想改内存的人打「内存」，该直接落到设置里那张卡，
 * 而不是先猜它在哪个一级页下面。
 *
 * 不碰盘、不碰 Compose、不联网：调用方把手上已有的东西（实例表、各实例的模组快照、
 * 页面清单）交给它，它只做字符串比对。索引在每次调用时现拼 —— 几百条实例加几千条模组
 * 拼一遍是微秒级，为它维护一份会过期的缓存反而更容易出错。
 */
object GlobalSearch {

    /**
     * 命中的是哪一类。
     *
     * 枚举顺序就是结果里的分组顺序：实例最常用，模组次之，页面最后 ——
     * 打一个词进去，多数时候想找的是「我那个实例」，而不是「设置页在哪」。
     */
    enum class Kind {
        INSTANCE,
        MOD,
        PLACE,
        ;

        /**
         * 分组标题上的字。
         *
         * core 里拿不到界面的 CompositionLocal，只能由调用方把文案表递进来；
         * 默认简体中文是给 core 自己的测试与不关心语言的调用点用的。
         */
        fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
            INSTANCE -> strings[UiText.SEARCH_KIND_INSTANCE]
            MOD -> strings[UiText.SEARCH_KIND_MOD]
            PLACE -> strings[UiText.SEARCH_KIND_PLACE]
        }
    }

    /**
     * 界面上「能去哪儿」的一条。
     *
     * 由界面层给：core 不认识 Compose 的 Page，也不该认识。这里只当数据用，
     * [anchor] 是界面自己的寻址串（现在写的是二级项的 id），搜索层不解释它。
     */
    data class Place(val title: String, val detail: String, val anchor: String)

    /**
     * 一条命中。
     *
     * @param title 一行主文案。实例是实例名、模组是模组名、页面是那一项的名字
     * @param detail 补充说明，界面上用次级色显示
     * @param anchor 点它之后要落到哪儿：实例与模组是 [instanceKey]，页面是 [Place.anchor]
     * @param rank 0 = 每个词都在标题里，1 = 每个词都在标题或说明里。小的排前面
     */
    data class Hit(
        val kind: Kind,
        val title: String,
        val detail: String,
        val anchor: String,
        val rank: Int = 1,
    )

    /** 空查询不返回任何东西，也不返回「全部」：一个空框下面铺几百条，看着像是坏了。 */
    fun search(
        instances: List<Instance>,
        mods: Map<String, List<ModEntry>>,
        places: List<Place> = emptyList(),
        query: String,
        strings: UiStrings = UiStringsZhCn,
    ): List<Hit> {
        val terms = termsOf(query)
        if (terms.isEmpty()) return emptyList()
        val hits = ArrayList<Hit>(instances.size + 32)
        for (instance in instances) {
            val key = instanceKey(instance)
            val haystack = instanceHaystack(instance)
            if (!terms.all { haystack.contains(it) }) continue
            val title = instance.name.ifBlank { instance.id }
            hits += Hit(
                kind = Kind.INSTANCE,
                title = title,
                detail = instanceDetail(instance, strings),
                anchor = key,
                rank = rankOf(title, haystack, terms),
            )
        }
        // 模组只在它所属的那个实例的目录里才有意义：同一个 sodium 在两个实例里各装一份，
        // 结果里就该是两条，点哪条落到哪个实例 —— 合并成一条的话用户点进去不知道在哪个实例上。
        for (instance in instances) {
            val key = instanceKey(instance)
            val owner = instance.name.ifBlank { instance.id }
            for (entry in mods[key].orEmpty()) {
                val haystack = modHaystack(entry, owner)
                if (!terms.all { haystack.contains(it) }) continue
                val title = entry.title
                hits += Hit(
                    kind = Kind.MOD,
                    title = title,
                    detail = modDetail(entry, owner, strings),
                    anchor = key,
                    rank = rankOf(title, haystack, terms),
                )
            }
        }
        for (place in places) {
            val haystack = (place.title + '\n' + place.detail + '\n' + place.anchor).lowercase()
            if (!terms.all { haystack.contains(it) }) continue
            hits += Hit(
                kind = Kind.PLACE,
                title = place.title,
                detail = place.detail,
                anchor = place.anchor,
                rank = rankOf(place.title, haystack, terms),
            )
        }
        // 排序：先按命中位置，再按类别，最后短的在前 —— 打「1.20」时
        // 「1.20.1」该排在「1.20.1-forge-47.2.0 试枪械的」前面。
        return hits.sortedWith(
            compareBy({ it.rank }, { it.kind.ordinal }, { it.title.length }, { it.title.lowercase() }),
        )
    }

    /** 按类别分组，组内保持 [search] 给的顺序；空组不出现。 */
    fun group(hits: List<Hit>): Map<Kind, List<Hit>> =
        Kind.entries.associateWith { kind -> hits.filter { it.kind == kind } }.filterValues { it.isNotEmpty() }

    /**
     * 查询切成词。与 [io.github.huang404yan.platypus.core.engine.instance.InstanceCatalog.search]
     * 同一套：半角空格与全角空格都当分隔符，词间是「且」。
     */
    fun termsOf(query: String): List<String> =
        query.split(' ', '\u3000').map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    private fun rankOf(title: String, haystack: String, terms: List<String>): Int {
        val lowered = title.lowercase()
        if (terms.all { lowered.contains(it) }) return 0
        return if (terms.all { haystack.contains(it) }) 1 else 2
    }

    private fun instanceHaystack(instance: Instance): String = buildString {
        append(instance.name).append('\n')
        append(instance.id).append('\n')
        append(instance.gameVersion).append('\n')
        append(instance.loader.name).append('\n')
        append(instance.loaderVersion ?: "").append('\n')
        append(instance.group).append('\n')
        append(instance.note).append('\n')
        append(instance.directory.replace('\\', '/'))
    }.lowercase()

    private fun instanceDetail(instance: Instance, strings: UiStrings): String = buildString {
        append(strings.searchDetailGame).append(instance.gameVersion)
        if (instance.loaderVersion != null) {
            append(strings.searchDetailLoader).append(instance.loaderVersion)
        }
        if (instance.group.isNotBlank()) append(strings.searchDetailGroup).append(instance.group)
    }

    private fun modHaystack(entry: ModEntry, owner: String): String = buildString {
        append(entry.title).append('\n')
        append(entry.fileName).append('\n')
        append(entry.modId ?: "").append('\n')
        append(entry.version ?: "").append('\n')
        append(owner)
    }.lowercase()

    private fun modDetail(entry: ModEntry, owner: String, strings: UiStrings): String = buildString {
        append(owner).append(" · ").append(entry.fileName)
        if (entry.version != null) append(" · ").append(entry.version)
        if (!entry.enabled) append(strings.searchDetailDisabled)
    }
}
