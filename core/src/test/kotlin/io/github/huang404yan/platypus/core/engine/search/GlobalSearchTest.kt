package io.github.huang404yan.platypus.core.engine.search

import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.mods.ModEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GlobalSearchTest {

    private fun instance(
        id: String,
        name: String = id,
        gameVersion: String = "1.20.1",
        loaderVersion: String? = null,
        group: String = "",
        note: String = "",
        directory: String = "D:/mc/versions/" + id,
    ) = Instance(
        id = id,
        name = name,
        gameVersion = gameVersion,
        loader = if (loaderVersion == null) LoaderKind.VANILLA else LoaderKind.FABRIC,
        loaderVersion = loaderVersion,
        directory = directory,
        group = group,
        note = note,
    )

    private fun mod(name: String, fileName: String = name + ".jar", version: String? = null, enabled: Boolean = true) =
        ModEntry(fileName = fileName, path = "D:/mc/mods/" + fileName, sizeBytes = 1024L, version = version, enabled = enabled)

    @Test
    fun emptyQueryFindsNothing() {
        val found = GlobalSearch.search(listOf(instance("a")), emptyMap(), emptyList(), "")
        assertTrue(found.isEmpty(), "空查询不该铺一屏结果，实际是 " + found)
    }

    @Test
    fun blankQueryFindsNothing() {
        val found = GlobalSearch.search(listOf(instance("a")), emptyMap(), emptyList(), "   ")
        assertTrue(found.isEmpty())
    }

    @Test
    fun instanceIsFoundByName() {
        val found = GlobalSearch.search(listOf(instance("a", name = "生存档")), emptyMap(), emptyList(), "生存")
        assertEquals(1, found.size)
        assertEquals(GlobalSearch.Kind.INSTANCE, found[0].kind)
        assertEquals("生存档", found[0].title)
    }

    @Test
    fun instanceIsFoundByNoteAndGroup() {
        val list = listOf(instance("a", note = "试枪械的"), instance("b", group = "Mod-战斗"))
        assertEquals("a", GlobalSearch.search(list, emptyMap(), emptyList(), "枪械")[0].anchor.substringAfterLast('/'))
        assertEquals("b", GlobalSearch.search(list, emptyMap(), emptyList(), "战斗")[0].anchor.substringAfterLast('/'))
    }

    @Test
    fun instanceAnchorIsTheInstanceKey() {
        val one = instance("a")
        val found = GlobalSearch.search(listOf(one), emptyMap(), emptyList(), "1.20")
        assertEquals("d:/mc/versions/a", found[0].anchor)
    }

    @Test
    fun modIsFoundAndKnowsWhichInstanceItIsIn() {
        val one = instance("a", name = "生存档")
        val found = GlobalSearch.search(
            listOf(one),
            mapOf("d:/mc/versions/a" to listOf(mod("Sodium", version = "0.5.13"))),
            emptyList(),
            "sodium",
        )
        assertEquals(1, found.size)
        assertEquals(GlobalSearch.Kind.MOD, found[0].kind)
        assertTrue(found[0].detail.contains("生存档"), "详情里要写明它属于哪个实例，实际是 " + found[0].detail)
    }

    @Test
    fun theSameModInTwoInstancesIsTwoHits() {
        val a = instance("a", name = "甲")
        val b = instance("b", name = "乙")
        val found = GlobalSearch.search(
            listOf(a, b),
            mapOf("d:/mc/versions/a" to listOf(mod("Sodium")), "d:/mc/versions/b" to listOf(mod("Sodium"))),
            emptyList(),
            "sodium",
        )
        assertEquals(2, found.size, "同一个模组装在两个实例里就是两条，点哪条落到哪个实例")
        assertEquals(setOf("d:/mc/versions/a", "d:/mc/versions/b"), found.map { it.anchor }.toSet())
    }

    @Test
    fun disabledModIsMarkedInTheDetail() {
        val one = instance("a")
        val found = GlobalSearch.search(
            listOf(one),
            mapOf("d:/mc/versions/a" to listOf(mod("Sodium", enabled = false))),
            emptyList(),
            "sodium",
        )
        assertTrue(found[0].detail.contains("已停用"), "停用的模组要在详情里说出来，实际是 " + found[0].detail)
    }

    @Test
    fun placeIsFound() {
        val places = listOf(GlobalSearch.Place("界面", "配色与界面模式", "ui"))
        val found = GlobalSearch.search(emptyList(), emptyMap(), places, "配色")
        assertEquals(1, found.size)
        assertEquals(GlobalSearch.Kind.PLACE, found[0].kind)
        assertEquals("ui", found[0].anchor)
    }

    @Test
    fun everyTermMustMatch() {
        val list = listOf(instance("a", gameVersion = "1.20.1", loaderVersion = "0.15.0"))
        assertEquals(1, GlobalSearch.search(list, emptyMap(), emptyList(), "1.20 fabric").size)
        assertTrue(GlobalSearch.search(list, emptyMap(), emptyList(), "1.20 forge").isEmpty())
    }

    @Test
    fun fullWidthSpaceIsATermSeparatorToo() {
        val list = listOf(instance("a", gameVersion = "1.20.1", loaderVersion = "0.15.0"))
        assertEquals(1, GlobalSearch.search(list, emptyMap(), emptyList(), "1.20\u3000fabric").size)
    }

    @Test
    fun titleMatchComesBeforeDetailMatch() {
        val list = listOf(
            instance("a", name = "老档", note = "跑 1.20 的"),
            instance("b", name = "1.20 原版"),
        )
        val found = GlobalSearch.search(list, emptyMap(), emptyList(), "1.20")
        assertEquals("1.20 原版", found[0].title, "标题里就有的排在只在备注里提到的前面")
    }

    @Test
    fun instancesComeBeforeModsAndPlaces() {
        val one = instance("a", name = "sodium 服")
        val found = GlobalSearch.search(
            listOf(one),
            mapOf("d:/mc/versions/a" to listOf(mod("Sodium"))),
            listOf(GlobalSearch.Place("Sodium 说明", "", "help")),
            "sodium",
        )
        assertEquals(
            listOf(GlobalSearch.Kind.INSTANCE, GlobalSearch.Kind.MOD, GlobalSearch.Kind.PLACE),
            found.map { it.kind },
        )
    }

    @Test
    fun shorterTitleWinsWithinTheSameRank() {
        val list = listOf(instance("a", name = "1.20.1-forge-47.2.0 试枪械的"), instance("b", name = "1.20.1"))
        val found = GlobalSearch.search(list, emptyMap(), emptyList(), "1.20.1")
        assertEquals("1.20.1", found[0].title)
    }

    @Test
    fun groupingSkipsEmptyKinds() {
        val found = GlobalSearch.search(listOf(instance("a")), emptyMap(), emptyList(), "1.20")
        val grouped = GlobalSearch.group(found)
        assertEquals(setOf(GlobalSearch.Kind.INSTANCE), grouped.keys)
    }

    @Test
    fun groupingKeepsTheOrderInsideEachKind() {
        val list = listOf(instance("a", name = "1.20 甲"), instance("b", name = "1.20 乙"))
        val found = GlobalSearch.search(list, emptyMap(), emptyList(), "1.20")
        val grouped = GlobalSearch.group(found)
        assertEquals(found.filter { it.kind == GlobalSearch.Kind.INSTANCE }, grouped[GlobalSearch.Kind.INSTANCE])
    }

    @Test
    fun termsOfSplitsOnBothSpaces() {
        assertEquals(listOf("a", "b"), GlobalSearch.termsOf("A\u3000 b "))
    }

    @Test
    fun instanceWithoutANameFallsBackToItsId() {
        val found = GlobalSearch.search(listOf(instance("a", name = "")), emptyMap(), emptyList(), "1.20")
        assertEquals("a", found[0].title)
    }

    @Test
    fun modsOfInstancesThatAreNotListedAreIgnored() {
        val found = GlobalSearch.search(
            emptyList(),
            mapOf("d:/mc/versions/ghost" to listOf(mod("Sodium"))),
            emptyList(),
            "sodium",
        )
        assertTrue(found.isEmpty(), "实例表里没有的 key 不该冒出模组结果")
    }
}
