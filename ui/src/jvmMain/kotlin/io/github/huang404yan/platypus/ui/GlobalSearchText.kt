package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.search.GlobalSearch

/**
 * 全局搜索的文案与寻址规则。
 *
 * 放在这里而不是写进 Compose 里，是因为「找到几条、怎么念、点下去去哪」这三件事
 * 都能用纯函数测：界面里写一遍就只剩肉眼验证，而肉眼永远看不出「分组计数少算了一类」。
 */

/**
 * 搜索框能搜到的「页面」：五个一级页 + 它们下面的二级项。
 *
 * 由 [PAGE_SUB_TABS] 生成而不是手写一张表：加二级项时这张表跟着长，
 * 不会出现「搜索里还写着那个已经删掉的入口」。
 */
internal fun searchPlaces(strings: UiStrings): List<GlobalSearch.Place> = buildList {
    Page.entries.forEach { page ->
        val pageName = strings.pageName(page)
        add(GlobalSearch.Place(pageName, strings.searchPlaceTopLevel(pageShortcut(page)), placeAnchor(page, null)))
        PAGE_SUB_TABS[page].orEmpty().forEach { sub ->
            add(
                GlobalSearch.Place(
                    title = strings[sub.textKey],
                    detail = strings.searchPlaceSub(pageName),
                    anchor = placeAnchor(page, sub.id),
                ),
            )
        }
    }
}

/** 页面类命中的寻址串：`page:<一级页名>` 或 `sub:<一级页名>/<二级项 id>`。 */
internal fun placeAnchor(page: Page, sub: String?): String =
    if (sub.isNullOrBlank()) "page:" + page.name else "sub:" + page.name + "/" + sub

/** 点一条结果之后该去哪儿。认不出的锚（比如以后换了写法）返回 null，界面就不给点。 */
internal sealed interface SearchTarget {
    data class Place(val page: Page, val sub: String?) : SearchTarget
    data class Instance(val key: String) : SearchTarget
}

internal fun searchTargetOf(hit: GlobalSearch.Hit): SearchTarget? {
    if (hit.kind != GlobalSearch.Kind.PLACE) {
        return if (hit.anchor.isBlank()) null else SearchTarget.Instance(hit.anchor)
    }
    val anchor = hit.anchor
    if (anchor.startsWith("page:")) {
        val page = Page.entries.firstOrNull { it.name == anchor.removePrefix("page:") } ?: return null
        return SearchTarget.Place(page, null)
    }
    if (anchor.startsWith("sub:")) {
        val rest = anchor.removePrefix("sub:")
        val cut = rest.indexOf('/')
        if (cut <= 0) return null
        val page = Page.entries.firstOrNull { it.name == rest.substring(0, cut) } ?: return null
        val sub = rest.substring(cut + 1)
        if (sub.isBlank()) return null
        return SearchTarget.Place(page, sub)
    }
    return null
}

/** 结果标题行：「找到 3 条 · 实例 2 · 模组 1」；没有结果时返回空串，界面据此不画这一行。 */
internal fun searchResultHeader(
    hits: List<GlobalSearch.Hit>,
    strings: UiStrings = UiStringsZhCn,
): String {
    if (hits.isEmpty()) return ""
    val grouped = GlobalSearch.group(hits)
    val parts = grouped.map { (kind, list) -> kind.labelOf(strings) + " " + list.size }
    return strings.searchResultHeader(hits.size, parts)
}

/**
 * 结果为空时说什么。两种空要分开说：
 * 还没打字是「怎么用」，打了字没找到是「换个词」—— 合成一句会让刚打开的人以为已经搜过了。
 */
internal fun searchEmptyText(query: String, strings: UiStrings = UiStringsZhCn): String {
    if (query.isBlank()) {
        return strings[UiText.SEARCH_DLG_EMPTY_HINT]
    }
    return strings.searchEmptyMiss(query.trim())
}

/** 一条结果的第二行。空详情不画，免得留一条空白。 */
internal fun searchHitDetail(hit: GlobalSearch.Hit): String = hit.detail.trim()
