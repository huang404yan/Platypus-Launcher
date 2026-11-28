package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.io.path.createTempDirectory

class GameLanguageTest {

    private fun tempDir(): FsPath = createTempDirectory("platypus-lang-test").toFile().toFsPath()

    @Test
    fun systemDefaultSimplifiedChinese() {
        assertEquals("zh_cn", GameLanguage.systemDefault(Locale.forLanguageTag("zh-CN")))
        assertEquals("zh_cn", GameLanguage.systemDefault(Locale.forLanguageTag("zh")))
    }

    @Test
    fun systemDefaultTraditionalChinese() {
        assertEquals("zh_tw", GameLanguage.systemDefault(Locale.forLanguageTag("zh-TW")))
        assertEquals("zh_tw", GameLanguage.systemDefault(Locale.forLanguageTag("zh-HK")))
        assertEquals("zh_tw", GameLanguage.systemDefault(Locale.forLanguageTag("zh-MO")))
    }

    @Test
    fun systemDefaultMatchesOtherLanguages() {
        assertEquals("en_us", GameLanguage.systemDefault(Locale.forLanguageTag("en-US")))
        assertEquals("ja_jp", GameLanguage.systemDefault(Locale.forLanguageTag("ja-JP")))
        assertEquals("de_de", GameLanguage.systemDefault(Locale.forLanguageTag("de-AT")))
    }

    @Test
    fun systemDefaultFallsBackWhenUnknown() {
        assertEquals(GameLanguage.FALLBACK, GameLanguage.systemDefault(Locale.forLanguageTag("th-TH")))
        assertEquals("en_us", GameLanguage.FALLBACK)
    }

    @Test
    fun resolveEmptyMeansFollowSystem() {
        assertEquals("zh_cn", GameLanguage.resolve("", Locale.forLanguageTag("zh-CN")))
        assertEquals("en_us", GameLanguage.resolve("   ", Locale.forLanguageTag("en-GB")))
    }

    @Test
    fun resolveNormalizesDashAndCase() {
        assertEquals("zh_cn", GameLanguage.resolve("zh-CN", Locale.forLanguageTag("en-US")))
        assertEquals("en_us", GameLanguage.resolve(" EN_US ", Locale.forLanguageTag("zh-CN")))
    }

    @Test
    fun labelOfReturnsIdWhenUnknown() {
        assertEquals("简体中文", GameLanguage.labelOf("zh_cn"))
        assertEquals("xx_yy", GameLanguage.labelOf("xx_yy"))
    }

    @Test
    fun writeLangCreatesFileWhenMissing() {
        val dir = tempDir().child("空目录")
        assertNull(GameOptions.readLang(dir))
        assertTrue(GameOptions.writeLang(dir, "zh_cn"), "会顺手建目录并新建一份只含这一行的")
        assertEquals("zh_cn", GameOptions.readLang(dir))
    }

    @Test
    fun writeLangOnlyTouchesLangLine() {
        val dir = tempDir()
        val file = dir.child("options.txt")
        LocalFiles.writeText(
            file,
            "version:3955\n" +
                "fov:0.0\n" +
                "lang:en_us\n" +
                "gamma:0.5\n",
        )
        assertTrue(GameOptions.writeLang(dir, "zh_cn"))
        assertEquals(
            listOf("version:3955", "fov:0.0", "lang:zh_cn", "gamma:0.5"),
            linesOf(file),
        )
    }

    @Test
    fun writeLangSkipsWhenUnchanged() {
        val dir = tempDir()
        val file = dir.child("options.txt")
        LocalFiles.writeText(file, "lang:zh_cn\n")
        val before = LocalFiles.lastModifiedOrZero(file)
        assertFalse(GameOptions.writeLang(dir, "zh_cn"))
        assertEquals(before, LocalFiles.lastModifiedOrZero(file))
    }

    @Test
    fun writeLangAppendsWhenAbsent() {
        val dir = tempDir()
        val file = dir.child("options.txt")
        LocalFiles.writeText(file, "version:3955\nfov:0.0\n")
        assertTrue(GameOptions.writeLang(dir, "ja_jp"))
        assertEquals(listOf("version:3955", "fov:0.0", "lang:ja_jp"), linesOf(file))
    }

    @Test
    fun writeLangIgnoresBlank() {
        val dir = tempDir()
        assertFalse(GameOptions.writeLang(dir, "  "))
        assertFalse(LocalFiles.isFile(dir.child("options.txt")))
    }

    @Test
    fun replaceLangKeepsSingleLine() {
        val lines = listOf("lang:en_us", "fov:0.0", "lang:ja_jp")
        assertEquals(listOf("lang:zh_cn", "fov:0.0"), GameOptions.replaceLang(lines, "zh_cn"))
    }

    @Test
    fun ensureLangWritesSystemLanguageWhenSettingIsBlank() {
        // 「跟随系统」存的是空串。早先两端都拿 isNotBlank() 挡了一道，于是选了跟随系统
        // 反而什么都不写 —— 用户看到的就是「跟随没生效」。这条测试钉住这个行为。
        val dir = tempDir()
        val result = GameOptions.ensureLang(dir, "", Locale.forLanguageTag("zh-CN"))
        assertTrue(result is GameOptions.LangWrite.Written, "空串也要真的写一次")
        assertEquals("zh_cn", result.lang)
        assertEquals("zh_cn", GameOptions.readLang(dir))
    }

    @Test
    fun ensureLangReportsAlreadyWhenValueMatches() {
        val dir = tempDir()
        LocalFiles.writeText(dir.child("options.txt"), "lang:ja_jp\n")
        val result = GameOptions.ensureLang(dir, "ja_jp")
        assertTrue(result is GameOptions.LangWrite.Already, "值本来就对时不该被当成写失败")
        assertEquals("ja_jp", result.lang)
    }

    @Test
    fun ensureLangReportsWrittenWhenValueChanges() {
        val dir = tempDir()
        LocalFiles.writeText(dir.child("options.txt"), "lang:en_us\n")
        val result = GameOptions.ensureLang(dir, "zh-CN")
        assertTrue(result is GameOptions.LangWrite.Written)
        assertEquals("zh_cn", result.lang, "手写成 zh-CN 也要归一成游戏认的写法")
        assertEquals("zh_cn", GameOptions.readLang(dir))
    }

    @Test
    fun ensureLangReportsFailedWhenTargetIsAFile() {
        // 把 gameDir 指到一个普通文件上：建目录必然失败，返回值必须是 Failed 而不是 Already。
        val notADir = tempDir().child("not-a-dir")
        LocalFiles.writeText(notADir, "x")
        val result = GameOptions.ensureLang(notADir, "zh_cn")
        assertTrue(result is GameOptions.LangWrite.Failed)
        assertEquals("zh_cn", result.lang)
    }

    @Test
    fun langKeyIgnoresCase() {
        assertEquals("zh_cn", GameOptions.langIn(listOf("Lang : zh_cn")))
        assertNull(GameOptions.langIn(listOf("language:zh_cn")))
    }
}

/** 与 `String.lines()` 一致：末尾换行不算多一行。 */
private fun linesOf(file: FsPath): List<String> =
    (LocalFiles.readText(file) as? Outcome.Ok)?.value?.lines().orEmpty().let { lines ->
        if (lines.size > 1 && lines.last().isEmpty()) lines.dropLast(1) else lines
    }
