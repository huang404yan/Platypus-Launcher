package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VersionManifestCacheTest {

    private fun tempDir(): FsPath =
        Files.createTempDirectory("platypus-manifest-cache-test").toFile().toFsPath()

    private fun manifestJson(vararg ids: String): String =
        "{\"latest\":{\"release\":\"" + (ids.firstOrNull() ?: "") + "\",\"snapshot\":\"\"}," +
            "\"versions\":[" +
            ids.joinToString(",") {
                "{\"id\":\"" + it + "\",\"type\":\"release\"," +
                    "\"url\":\"https://example.invalid/" + it + ".json\"," +
                    "\"time\":\"2024-01-01T00:00:00+00:00\"," +
                    "\"releaseTime\":\"2024-01-01T00:00:00+00:00\"}"
            } +
            "]}"

    @Test
    fun writtenManifestCanBeReadBack() {
        val base = tempDir()
        try {
            val file = base.child("manifest-cache.json")
            val wrote = VersionManifestCache.write(file, manifestJson("1.21.4", "1.21.3"))
            assertTrue(wrote is Outcome.Ok, wrote.toString())

            val read = requireNotNull(VersionManifestCache.read(file))
            assertEquals(listOf("1.21.4", "1.21.3"), read.manifest.versions.map { it.id })
            assertEquals("1.21.4", read.manifest.latest?.release)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun missingFileReadsAsNull() {
        val base = tempDir()
        try {
            assertNull(VersionManifestCache.read(base.child("nope.json")))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun brokenJsonReadsAsNull() {
        val base = tempDir()
        try {
            val file = base.child("manifest-cache.json")
            LocalFiles.writeText(file, "{ 这不是 json")
            assertNull(VersionManifestCache.read(file))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun emptyVersionListReadsAsNull() {
        val base = tempDir()
        try {
            val file = base.child("manifest-cache.json")
            LocalFiles.writeText(file, "{\"versions\":[]}")
            // 清单里一个版本都没有，等于没缓存：拿它填界面只会得到一个空白下拉框。
            assertNull(VersionManifestCache.read(file))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun blankTextIsNotWritten() {
        val base = tempDir()
        try {
            val file = base.child("manifest-cache.json")
            val wrote = VersionManifestCache.write(file, "   ")
            assertTrue(wrote is Outcome.Ok, wrote.toString())
            assertTrue(!LocalFiles.exists(file))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun writingAgainReplacesTheOlderFile() {
        val base = tempDir()
        try {
            val file = base.child("manifest-cache.json")
            VersionManifestCache.write(file, manifestJson("1.20.1"))
            VersionManifestCache.write(file, manifestJson("1.21.4", "1.20.1"))
            val read = VersionManifestCache.read(file)!!
            assertEquals(2, read.manifest.versions.size)
            assertEquals("1.21.4", read.manifest.versions.first().id)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun cachedHintMentionsTheTimeAndSaysItIsOffline() {
        val zh = UiTexts.of(LauncherLanguage.ZH_CN)
        val hint = VersionManifestCache.cachedManifestHint(1_700_000_000_000L, zh)
        assertTrue(hint.contains("缓存"), hint)
        assertTrue(hint.contains("-"), hint)
    }

    @Test
    fun hintWithoutTimestampDoesNotPretendToKnowWhen() {
        val hint = VersionManifestCache.cachedManifestHint(0L, UiTexts.of(LauncherLanguage.ZH_CN))
        assertTrue(hint.contains("上次联网时"), hint)
    }

    @Test
    fun cachedHintFollowsTheLanguage() {
        val en = UiTexts.of(LauncherLanguage.EN_US)
        val withTime = VersionManifestCache.cachedManifestHint(1_700_000_000_000L, en)
        assertTrue(withTime.startsWith("Cannot reach the version server"), withTime)
        assertTrue(withTime.contains("-"), withTime)
        assertTrue(!withTime.contains("联不上"), withTime)

        val noTime = VersionManifestCache.cachedManifestHint(0L, en)
        assertTrue(noTime.contains("last successful connection"), noTime)
        assertTrue(!noTime.contains("上次联网时"), noTime)
    }

    // ── firstOrFallback ──────────────────────────────────────────────────────

    @Test
    fun successDoesNotTouchTheFallback() {
        var asked = false
        val value = firstOrFallback(load = { "net" }, fallback = { asked = true; "disk" })
        assertEquals("net", value)
        assertTrue(!asked)
    }

    @Test
    fun ordinaryFailureFallsBack() {
        val value = firstOrFallback<String>(
            load = { throw IllegalStateException("没网") },
            fallback = { "disk" },
        )
        assertEquals("disk", value)
    }

    @Test
    fun failureWithoutFallbackRethrowsTheOriginal() {
        val error = assertFailsWith<IllegalStateException> {
            firstOrFallback<String>(load = { throw IllegalStateException("没网") }, fallback = { null })
        }
        assertEquals("没网", error.message)
    }

    @Test
    fun cancellationPassesStraightThrough() {
        var asked = false
        assertFailsWith<CancellationException> {
            firstOrFallback<String>(
                load = { throw CancellationException("用户切页了") },
                fallback = { asked = true; "disk" },
            )
        }
        // 取消不能拿磁盘上的旧文件糊过去，否则切页会卡在下载里等下完。
        assertTrue(!asked)
    }
}
