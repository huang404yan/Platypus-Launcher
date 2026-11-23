package io.github.huang404yan.platypus.launcher.preview

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 诊断页上那个「内存 / 存储」数字的格式化。
 *
 * 它只吃 Long、只吐字符串，不碰 Context，所以能直接在本机 JVM 上跑。
 * 之所以盯住它，是因为用户把诊断信息发回来时，这一列是唯一能看出
 * 「他说卡」到底是多少内存的东西 —— 单位错一位，判断就整个反了。
 */
class FormatBytesTest {

    @Test
    fun belowOneKilobyteKeepsRawBytes() {
        assertEquals("0 B", fmtBytes(0L))
        assertEquals("1023 B", fmtBytes(1023L))
    }

    @Test
    fun exactlyOneKilobyteCrossesToKb() {
        assertEquals("1.0 KB", fmtBytes(1024L))
    }

    @Test
    fun eachStepIsADivisionBy1024() {
        assertEquals("2.0 KB", fmtBytes(2048L))
        assertEquals("1.0 MB", fmtBytes(1024L * 1024L))
        assertEquals("1.0 GB", fmtBytes(1024L * 1024L * 1024L))
        assertEquals("1.0 TB", fmtBytes(1024L * 1024L * 1024L * 1024L))
    }

    @Test
    fun keepsOneDecimalAndNeverOverflowsTheUnitTable() {
        // 再大也留在 TB，不能越界去取 units[4]。
        val huge = 1024L * 1024L * 1024L * 1024L * 5L
        assertEquals("5.0 TB", fmtBytes(huge))
    }

    @Test
    fun decimalPointStaysADot() {
        // 诊断信息会原样贴进 issue，Locale.US 保证小数点不会被本地化成逗号。
        assertEquals("1.5 KB", fmtBytes(1536L))
    }
}
