package io.github.huang404yan.platypus.core.engine.screenshots

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.extension
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 一张游戏截图。
 *
 * [file] 是磁盘上那一份；[width] / [height] 只有 PNG 读得出来，读不出就是 0，
 * 界面按「不知道」显示，不拿 0 去画一个 0×0 的框。
 */
data class Screenshot(
    val file: FsPath,
    val name: String,
    val sizeBytes: Long = 0L,
    val lastModified: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
) {
    /** 读到了像素尺寸。JPEG 不解析，所以这一项只对 PNG 可能为真。 */
    val hasSize: Boolean get() = width > 0 && height > 0

    /** 界面上那句「1920 × 1080」；不知道时给空串，调用方直接不显示。 */
    val sizeText: String get() = if (hasSize) width.toString() + " × " + height else ""
}

/** 同一天的截图。组按时间从新到旧排，组内也按时间从新到旧。 */
data class ScreenshotDay(
    val label: String,
    val shots: List<Screenshot>,
)

/** 一次扫描的结果。目录不存在（[exists] 为假）不算错误，是「还没截过图」。 */
data class ScreenshotSnapshot(
    val dir: FsPath,
    val exists: Boolean,
    val shots: List<Screenshot> = emptyList(),
    val warnings: List<String> = emptyList(),
) {
    val totalBytes: Long get() = shots.sumOf { it.sizeBytes }
}

/**
 * 截图目录：列、分组。
 *
 * 只读不写。删截图这件事这里不做 —— 本仓库没有回收站实现（见 InstanceDeleter 的说明），
 * 删掉就是真没了，交给系统的文件管理器去删更稳。
 */
object Screenshots {
    /** 一次最多列这么多张，防止有人把整个图片库 junction 进 screenshots/。 */
    const val MAX_FILES = 2_000

    /** 客户端自己只写 png；jp(e)g 是用户自己扔进来的，也一并列出来。 */
    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg")

    /** PNG 签名，读尺寸前先认一下，认不出就别把别的东西当图读。 */
    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )

    private const val PNG_HEADER_BYTES = 24
    private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun screenshotsDir(gameDir: FsPath): FsPath = gameDir.child("screenshots")

    /**
     * 扫描 `screenshots/`。
     *
     * 目录不在：返回 exists=false，由调用方决定怎么说（这个实例还没截过图）。
     * 单个文件读不了：跳过它并记一条 warning，不影响其余截图。
     */
    fun scan(gameDir: FsPath, strings: UiStrings = UiStringsZhCn): ScreenshotSnapshot {
        val dir = screenshotsDir(gameDir)
        if (!LocalFiles.isDirectory(dir)) return ScreenshotSnapshot(dir, exists = false)
        val warnings = mutableListOf<String>()
        val children = runCatching { LocalFiles.childrenOrEmpty(dir) }.getOrElse {
            return ScreenshotSnapshot(
                dir = dir,
                exists = true,
                warnings = listOf(strings.screenshotsDirUnreadable(it.message ?: it.toString())),
            )
        }
        val found = mutableListOf<Screenshot>()
        for (child in children) {
            if (found.size >= MAX_FILES) {
                warnings += strings.screenshotsTooMany(MAX_FILES)
                break
            }
            val name = child.name
            if (child.extension !in IMAGE_EXTENSIONS) continue
            if (!LocalFiles.isFile(child)) continue
            val measured = if (child.extension == "png") readPngSize(child) else null
            found += Screenshot(
                file = child,
                name = name,
                sizeBytes = LocalFiles.lengthOrZero(child),
                lastModified = LocalFiles.lastModifiedOrZero(child),
                width = measured?.first ?: 0,
                height = measured?.second ?: 0,
            )
        }
        // 最新的在最上面：用户要找的基本都是刚截的那张。
        val sorted = found.sortedWith(
            compareByDescending<Screenshot> { it.lastModified }.thenBy { it.name.lowercase() },
        )
        return ScreenshotSnapshot(dir = dir, exists = true, shots = sorted, warnings = warnings)
    }

    /**
     * 按天分组：今天、昨天、更早的写日期。
     *
     * 输入按时间从新到旧排过，[linkedMapOf] 保持插入顺序，所以组间、组内都天然是从新到旧，
     * 不用再排一次。时间读不出来（0）的算今天 —— 它至少是「这次看到的」，塞到最下面更奇怪。
     */
    fun groupByDay(
        shots: List<Screenshot>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        strings: UiStrings = UiStringsZhCn,
    ): List<ScreenshotDay> {
        if (shots.isEmpty()) return emptyList()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val yesterday = today.minusDays(1)
        val groups = linkedMapOf<String, MutableList<Screenshot>>()
        for (shot in shots) {
            val stamp = if (shot.lastModified > 0L) shot.lastModified else now
            val date = Instant.ofEpochMilli(stamp).atZone(zone).toLocalDate()
            val label = when (date) {
                today -> strings[UiText.SHOTS_TODAY]
                yesterday -> strings[UiText.SHOTS_YESTERDAY]
                else -> date.format(DAY_FORMAT)
            }
            groups.getOrPut(label) { mutableListOf() } += shot
        }
        return groups.map { ScreenshotDay(label = it.key, shots = it.value) }
    }

    /**
     * 读 PNG 的像素尺寸：签名 8 字节之后是 IHDR，宽高在偏移 16 与 20，都是大端 4 字节。
     *
     * 只读文件头 24 字节 —— 一张 4K 截图有好几 MB，为了两个数字把整张读进内存不值。
     * 认不出、读不到、尺寸为 0，一律返回 null，调用方按「不知道」处理。
     */
    fun readPngSize(file: FsPath): Pair<Int, Int>? = runCatching {
        file.toFile().inputStream().use { input ->
            val head = ByteArray(PNG_HEADER_BYTES)
            var read = 0
            while (read < head.size) {
                val step = input.read(head, read, head.size - read)
                if (step <= 0) return@use null
                read += step
            }
            for (index in PNG_SIGNATURE.indices) {
                if (head[index] != PNG_SIGNATURE[index]) return@use null
            }
            val width = bigEndianInt(head, 16)
            val height = bigEndianInt(head, 20)
            if (width <= 0 || height <= 0) null else width to height
        }
    }.getOrNull()

    private fun bigEndianInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

}
