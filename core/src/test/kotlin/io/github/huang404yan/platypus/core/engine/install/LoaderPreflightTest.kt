package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.LoaderKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoaderPreflightTest {

    @Test
    fun fabricAcceptsItsOldestVersion() {
        assertNull(LoaderPreflight.check(LoaderKind.FABRIC, "1.14"))
        assertNull(LoaderPreflight.check(LoaderKind.FABRIC, "1.20.1"))
    }

    @Test
    fun fabricRejectsVersionsBefore114() {
        val note = assertNotNull(LoaderPreflight.check(LoaderKind.FABRIC, "1.13.2"))
        assertTrue(note.advice.contains("Legacy Fabric"), note.advice)
    }

    @Test
    fun legacyFabricAcceptsItsNewestVersion() {
        assertNull(LoaderPreflight.check(LoaderKind.LEGACY_FABRIC, "1.13.2"))
        assertNull(LoaderPreflight.check(LoaderKind.LEGACY_FABRIC, "1.7.10"))
    }

    @Test
    fun legacyFabricRejectsVersionsAfter1132() {
        val note = assertNotNull(LoaderPreflight.check(LoaderKind.LEGACY_FABRIC, "1.14"))
        assertTrue(note.advice.contains("Fabric"), note.advice)
    }

    @Test
    fun quiltStartsAt1144() {
        assertNull(LoaderPreflight.check(LoaderKind.QUILT, "1.14.4"))
        // 1.14.3 比 1.14.4 老，不能被当成 1.14 就放过
        assertNotNull(LoaderPreflight.check(LoaderKind.QUILT, "1.14.3"))
        assertNotNull(LoaderPreflight.check(LoaderKind.QUILT, "1.13.2"))
    }

    @Test
    fun neoforgeStartsAt1202() {
        assertNull(LoaderPreflight.check(LoaderKind.NEOFORGE, "1.20.2"))
        assertNotNull(LoaderPreflight.check(LoaderKind.NEOFORGE, "1.20.1"))
    }

    @Test
    fun forgeIsNeverRejected() {
        // Forge 自己会说「没有为这个版本发布」，这里不重复拦，免得两句话打架
        assertNull(LoaderPreflight.check(LoaderKind.FORGE, "1.7.10"))
        assertNull(LoaderPreflight.check(LoaderKind.FORGE, "1.20.1"))
    }

    @Test
    fun vanillaIsNeverRejected() {
        assertNull(LoaderPreflight.check(LoaderKind.VANILLA, "1.20.1"))
    }

    @Test
    fun unknownVersionNeverBlocks() {
        // 拦错比漏拦更糟（拦错没有绕过办法），认不出就放过
        assertNull(LoaderPreflight.check(LoaderKind.FABRIC, ""))
        assertNull(LoaderPreflight.check(LoaderKind.FABRIC, "24w14a"))
        assertNull(LoaderPreflight.check(LoaderKind.FABRIC, "1.20.5-pre1"))
        assertNull(LoaderPreflight.check(LoaderKind.QUILT, "最新版"))
    }

    @Test
    fun comparesVersionsByNumberNotText() {
        // 字典序会把 1.9 排到 1.10 后面，这是这种比较最典型的坑
        assertEquals(-1, LoaderPreflight.compareMcVersion("1.9", "1.10"))
        assertEquals(0, LoaderPreflight.compareMcVersion("1.14", "1.14.0"))
        assertEquals(1, LoaderPreflight.compareMcVersion("1.20.1", "1.20"))
        assertNull(LoaderPreflight.compareMcVersion("1.20.1", "二十"))
    }

    @Test
    fun choiceCarriesTheSameAnswerAsKind() {
        assertEquals(
            LoaderPreflight.check(LoaderKind.FABRIC, "1.13.2")?.title,
            LoaderPreflight.of(LoaderChoice.Fabric(), "1.13.2")?.title,
        )
        assertNull(LoaderPreflight.of(LoaderChoice.Vanilla, "1.13.2"))
        assertNull(LoaderPreflight.of(LoaderChoice.Forge(), "1.13.2"))
    }
}
