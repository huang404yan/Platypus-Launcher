package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import io.github.huang404yan.platypus.core.engine.search.GlobalSearch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GlobalSearchTextTest {

    private val strings = UiTexts.of(LauncherLanguage.ZH_CN)

    @Test
    fun placesCoverEveryPageAndEverySubTab() {
        val expected = Page.entries.size + Page.entries.sumOf { PAGE_SUB_TABS[it].orEmpty().size }
        assertEquals(expected, searchPlaces(strings).size)
    }

    @Test
    fun placesHaveNoDuplicateAnchors() {
        val anchors = searchPlaces(strings).map { it.anchor }
        assertEquals(anchors.size, anchors.distinct().size)
    }

    @Test
    fun pageAnchorAndSubAnchorAreWrittenDifferently() {
        assertEquals("page:SETTINGS", placeAnchor(Page.SETTINGS, null))
        assertEquals("sub:SETTINGS/ui", placeAnchor(Page.SETTINGS, "ui"))
    }

    @Test
    fun aPageHitGoesToThatPageWithNoSubTab() {
        val target = searchTargetOf(hit(GlobalSearch.Kind.PLACE, "page:MORE"))
        assertIs<SearchTarget.Place>(target)
        assertEquals(Page.MORE, target.page)
        assertNull(target.sub)
    }

    @Test
    fun aSubHitCarriesItsSubTab() {
        val target = searchTargetOf(hit(GlobalSearch.Kind.PLACE, "sub:DOWNLOAD/mods"))
        assertIs<SearchTarget.Place>(target)
        assertEquals(Page.DOWNLOAD, target.page)
        assertEquals("mods", target.sub)
    }

    @Test
    fun anInstanceHitCarriesItsKey() {
        val target = searchTargetOf(hit(GlobalSearch.Kind.INSTANCE, "d:/mc/versions/a"))
        assertIs<SearchTarget.Instance>(target)
        assertEquals("d:/mc/versions/a", target.key)
    }

    @Test
    fun aModHitCarriesTheInstanceKeyToo() {
        val target = searchTargetOf(hit(GlobalSearch.Kind.MOD, "d:/mc/versions/a"))
        assertIs<SearchTarget.Instance>(target)
        assertEquals("d:/mc/versions/a", target.key)
    }

    @Test
    fun unknownAnchorsAreNotClickable() {
        assertNull(searchTargetOf(hit(GlobalSearch.Kind.PLACE, "wherever")))
        assertNull(searchTargetOf(hit(GlobalSearch.Kind.PLACE, "page:NOPE")))
        assertNull(searchTargetOf(hit(GlobalSearch.Kind.PLACE, "sub:NOPE/mods")))
        assertNull(searchTargetOf(hit(GlobalSearch.Kind.PLACE, "sub:")))
        assertNull(searchTargetOf(hit(GlobalSearch.Kind.PLACE, "sub:DOWNLOAD/")))
        assertNull(searchTargetOf(hit(GlobalSearch.Kind.INSTANCE, "")))
    }

    @Test
    fun headerSaysNothingWhenThereIsNothing() {
        assertEquals("", searchResultHeader(emptyList()))
    }

    @Test
    fun headerCountsEachKind() {
        val hits = listOf(
            hit(GlobalSearch.Kind.INSTANCE, "a"),
            hit(GlobalSearch.Kind.INSTANCE, "b"),
            hit(GlobalSearch.Kind.MOD, "a"),
        )
        assertEquals("找到 3 条 · 实例 2 · 模组 1", searchResultHeader(hits))
    }

    @Test
    fun headerSkipsKindsWithNoHits() {
        assertEquals("找到 1 条 · 页面 1", searchResultHeader(listOf(hit(GlobalSearch.Kind.PLACE, "page:MORE"))))
    }

    @Test
    fun anEmptyQueryTeachesHowToUseIt() {
        val text = searchEmptyText("  ")
        assertTrue(text.contains("试试"), text)
        assertTrue(!text.contains("没有找到"), text)
    }

    @Test
    fun aQueryWithNoHitsQuotesWhatWasTyped() {
        val text = searchEmptyText("  钠  ")
        assertTrue(text.contains("没有找到「钠」"), text)
    }

    @Test
    fun hitDetailIsTrimmed() {
        assertEquals("游戏 1.20.1", searchHitDetail(GlobalSearch.Hit(GlobalSearch.Kind.INSTANCE, "a", "  游戏 1.20.1 ", "k")))
    }

    private fun hit(kind: GlobalSearch.Kind, anchor: String) =
        GlobalSearch.Hit(kind = kind, title = "t", detail = "d", anchor = anchor)
}
