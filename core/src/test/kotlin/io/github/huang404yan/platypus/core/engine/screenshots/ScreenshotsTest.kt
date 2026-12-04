package io.github.huang404yan.platypus.core.engine.screenshots

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.ZoneId
import javax.imageio.ImageIO
import java.awt.image.BufferedImage
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 截图列目录与分组。
 *
 * 这里造的是真 PNG（ImageIO 写出来的），所以读尺寸那条不是对着假字节自证的：
 * 认得出真文件的宽高，才说明游戏写出来的截图能被读对。
 */
class ScreenshotsTest {
    private val base: FsPath = Files.createTempDirectory("platypus-screenshots-test").toFile().toFsPath()

    @AfterTest
    fun tearDown() {
        LocalFiles.deleteTree(base)
    }

    @Test
    fun `目录不在时不算错`() {
        val snapshot = Screenshots.scan(base)
        assertFalse(snapshot.exists)
        assertTrue(snapshot.shots.isEmpty())
        assertTrue(snapshot.warnings.isEmpty())
    }

    @Test
    fun `空目录说空，不说错`() {
        ensureDir(Screenshots.screenshotsDir(base))
        val snapshot = Screenshots.scan(base)
        assertTrue(snapshot.exists)
        assertTrue(snapshot.shots.isEmpty())
    }

    @Test
    fun `认得 png 的宽高`() {
        val dir = ensureDir(Screenshots.screenshotsDir(base))
        writePng(dir.child("2026-12-04_20.00.00.png"), 1920, 1080)
        val snapshot = Screenshots.scan(base)
        val shot = snapshot.shots.single()
        assertEquals(1920, shot.width)
        assertEquals(1080, shot.height)
        assertTrue(shot.hasSize)
        assertEquals("1920 × 1080", shot.sizeText)
    }

    @Test
    fun `非图片文件不列`() {
        val dir = ensureDir(Screenshots.screenshotsDir(base))
        writePng(dir.child("a.png"), 64, 32)
        LocalFiles.writeText(dir.child("说明.txt"), "这不是截图")
        ensureDir(dir.child("子目录.png"))
        val snapshot = Screenshots.scan(base)
        assertEquals(listOf("a.png"), snapshot.shots.map { it.name })
    }

    @Test
    fun `损坏的 png 照样列出来，只是不知道尺寸`() {
        val dir = ensureDir(Screenshots.screenshotsDir(base))
        LocalFiles.writeBytes(dir.child("坏.png"), byteArrayOf(1, 2, 3, 4, 5))
        val shot = Screenshots.scan(base).shots.single()
        assertFalse(shot.hasSize)
        assertEquals("", shot.sizeText)
        assertEquals(5L, shot.sizeBytes)
    }

    @Test
    fun `jpg 认得出来但不解析尺寸`() {
        val dir = ensureDir(Screenshots.screenshotsDir(base))
        LocalFiles.writeBytes(dir.child("截图.JPG"), byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01))
        val shot = Screenshots.scan(base).shots.single()
        assertEquals("截图.JPG", shot.name)
        assertFalse(shot.hasSize)
    }

    @Test
    fun `按时间从新到旧排`() {
        val dir = ensureDir(Screenshots.screenshotsDir(base))
        val old = writePng(dir.child("old.png"), 8, 8)
        val fresh = writePng(dir.child("fresh.png"), 8, 8)
        LocalFiles.setLastModified(old, 1_700_000_000_000L)
        LocalFiles.setLastModified(fresh, 1_800_000_000_000L)
        val snapshot = Screenshots.scan(base)
        assertEquals(listOf("fresh.png", "old.png"), snapshot.shots.map { it.name })
    }

    @Test
    fun `分组按今天昨天和日期`() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = millisOf(zone, 2026, 12, 4, 20, 0)
        val shots = listOf(
            shot("今天.png", millisOf(zone, 2026, 12, 4, 9, 0)),
            shot("昨天.png", millisOf(zone, 2026, 12, 3, 9, 0)),
            shot("前天.png", millisOf(zone, 2026, 12, 2, 9, 0)),
        )
        val days = Screenshots.groupByDay(shots, now, zone)
        assertEquals(listOf("今天", "昨天", "2026-12-02"), days.map { it.label })
        assertEquals(listOf("今天.png"), days[0].shots.map { it.name })
    }

    @Test
    fun `同一天的多张留在同一组且保持顺序`() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = millisOf(zone, 2026, 12, 4, 23, 0)
        val shots = listOf(
            shot("新.png", millisOf(zone, 2026, 12, 4, 21, 0)),
            shot("旧.png", millisOf(zone, 2026, 12, 4, 8, 0)),
        )
        val days = Screenshots.groupByDay(shots, now, zone)
        assertEquals(1, days.size)
        assertEquals(listOf("新.png", "旧.png"), days[0].shots.map { it.name })
    }

    @Test
    fun `时间读不出来的算今天`() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = millisOf(zone, 2026, 12, 4, 12, 0)
        val days = Screenshots.groupByDay(listOf(shot("无时间.png", 0L)), now, zone)
        assertEquals(listOf("今天"), days.map { it.label })
    }


    @Test
    fun `空列表分组返回空`() {
        assertTrue(Screenshots.groupByDay(emptyList(), 0L, ZoneId.of("Asia/Shanghai")).isEmpty())
    }

    /** [LocalFiles.makeDirs] 给的是 Outcome，测试里不需要它的返回值；目录建不出来就直接炸掉。 */
    private fun ensureDir(dir: FsPath): FsPath {
        val done = LocalFiles.makeDirs(dir)
        check(done is Outcome.Ok) { "建目录失败：" + dir.text }
        return dir
    }

    private fun shot(name: String, at: Long): Screenshot =
        Screenshot(file = base.child(name), name = name, lastModified = at)

    private fun millisOf(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    private fun writePng(file: FsPath, width: Int, height: Int): FsPath {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val buffer = ByteArrayOutputStream()
        ImageIO.write(image, "png", buffer)
        LocalFiles.writeBytes(file, buffer.toByteArray())
        return file
    }
}
