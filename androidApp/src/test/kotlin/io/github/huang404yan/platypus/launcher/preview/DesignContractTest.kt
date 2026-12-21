package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DESIGN.md 里能机器判的几条契约。扫描前先遮掉注释与字符串，避免说明文字被当成代码。
 * 只扫安卓预览端的实现源码，不扫本测试。
 */
class DesignContractTest {
    private val sourceDir: File = listOf(
        File("src/main/kotlin/io/github/huang404yan/platypus/launcher/preview"),
        File("androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview"),
        File("../androidApp/src/main/kotlin/io/github/huang404yan/platypus/launcher/preview"),
    ).firstOrNull { it.isDirectory }
        ?: error("找不到安卓预览端源码目录，当前目录为 " + File(".").absolutePath)

    private val sources: List<SourceFile> = sourceDir
        .listFiles { file -> file.isFile && file.extension == "kt" }
        .orEmpty()
        .sortedBy { it.name }
        .map { SourceFile(it.name, it.readText()) }
        .also { files -> assertTrue(files.isNotEmpty(), "安卓预览端源码目录里没有 Kotlin 文件") }

    @Test
    fun `间距只使用 Space 六档，零保留为 0 dp`() {
        assertEquals(4.dp, Space.XS)
        assertEquals(8.dp, Space.SM)
        assertEquals(12.dp, Space.MD)
        assertEquals(16.dp, Space.LG)
        assertEquals(24.dp, Space.XL)
        assertEquals(32.dp, Space.XXL)
        val bad = mutableListOf<Hit>()
        for (file in sources) {
            for (match in DP_NUMBER.findAll(file.code)) {
                if (match.groupValues[1].toDouble() == 0.0) continue
                val open = openingParenBefore(file.code, match.range.first)
                if (open < 0) continue
                val callee = calleeBefore(file.code, open).lowercase()
                val isSpacing = callee in SPACING_CALLEES || (
                    callee in SPACER_SIZES &&
                        SPACER_PREFIX.containsMatchIn(file.code.substring(max(0, open - 200), open))
                    )
                if (isSpacing) bad += Hit(file.name, lineOf(file.code, match.range.first), match.value)
            }
        }
        assertTrue(bad.isEmpty(), "间距与 Spacer 必须用 Space.XS/SM/MD/LG/XL/XXL：\n" + bad.render())
    }

    @Test
    fun `自建点击入口统一保留 48 dp 触控热区`() {
        assertEquals(48.dp, TouchTarget)
        val bypass = sources
            .filter { it.name != "TouchTargets.kt" }
            .scan(CUSTOM_CLICK)
        assertTrue(
            bypass.isEmpty(),
            "自建点击入口改走 Modifier.touchTargetClickable，不在页面里直接缩热区：\n" + bypass.render(),
        )
        assertTrue(
            CUSTOM_CLICK.containsMatchIn("Modifier.clickable { onClick() }") &&
                CUSTOM_CLICK.containsMatchIn("Modifier.combinedClickable(onClick = onClick)"),
            "扫描规则必须同时识别尾随 lambda 与显式参数，避免绕开统一入口",
        )
        val helper = sources.singleOrNull { it.name == "TouchTargets.kt" }?.code
            ?: error("缺少 TouchTargets.kt，无法核对统一触控入口")
        val hasClick = Regex("""\bclickable\s*\([^)]*\)""").containsMatchIn(helper)
        val hasMinSize = Regex("""\bsizeIn\s*\(\s*minWidth\s*=\s*TouchTarget\s*,\s*minHeight\s*=\s*TouchTarget\s*,?\s*\)""").containsMatchIn(helper)
        assertTrue(
            hasClick && hasMinSize,
            "touchTargetClickable 必须保留 clickable，并用 sizeIn 同时约束宽高为 TouchTarget，防止只留下图形大小",
        )
    }

    @Test
    fun `圆角只用 4 8 12 或全圆`() {
        val bad = mutableListOf<Hit>()
        for (file in sources) {
            for (match in ROUNDED_SHAPE.findAll(file.code)) {
                val args = match.groupValues[1]
                val noDp = args.replace(DP_NUMBER, "")
                val line = lineOf(file.code, match.range.first)
                if (noDp.any { it.isDigit() }) {
                    bad += Hit(file.name, line, match.value.replace('\n', ' '))
                    continue
                }
                for (number in DP_NUMBER.findAll(args)) {
                    if (number.groupValues[1] !in ALLOWED_RADIUS) {
                        bad += Hit(file.name, line, match.value.replace('\n', ' '))
                        break
                    }
                }
            }
        }
        assertTrue(bad.isEmpty(), "RoundedCornerShape 只允许 4/8/12dp，圆点与胶囊用 CircleShape：\n" + bad.render())
    }

    @Test
    fun `字号与行高不在 Theme 之外直写`() {
        val bad = sources.filter { it.name != "Theme.kt" }.scan(FONT_LITERAL)
        assertTrue(bad.isEmpty(), "页面只读 MaterialTheme.typography，不直写 fontSize/lineHeight：\n" + bad.render())
    }

    @Test
    fun `页面颜色只取主题语义角色`() {
        val literal = sources.scan(COLOR_HEX)
        val named = sources.scan(COLOR_NAMED).filter {
            it.text.substringAfter("Color.") !in ALLOWED_COLOR_NAMES
        }
        assertTrue(literal.isEmpty(), "页面不得出现 Color(0x...)：\n" + literal.render())
        assertTrue(named.isEmpty(), "页面不得直接用 Color.Black/White 等具名色（Transparent 例外）：\n" + named.render())
    }

    @Test
    fun `动画时长不写裸数字`() {
        val bad = (sources.scan(TWEEN_LITERAL) + sources.scan(DURATION_LITERAL)).distinct()
        assertTrue(bad.isEmpty(), "时长取 Motion.FAST/BASE/SLOW 或 motionMillis，不写 tween(数字)：\n" + bad.render())
    }

    @Test
    fun `会建动画的 API 只藏在 Motion 与页面切换白名单里`() {
        val raw = sources.scan(RAW_ANIMATION)
        val bad = raw.filterNot {
            it.file == "Motion.kt" || (it.file == "MainActivity.kt" && it.text.startsWith("AnimatedContent"))
        }
        assertTrue(bad.isEmpty(), "过渡走 Motion.* 助手；只允许 MainActivity.kt 的 AnimatedContent 页面切换：\n" + bad.render())
    }

    @Test
    fun `换页位移不再按窗口宽度分片`() {
        val bad = sources.scan(WIDTH_FRACTION_SHIFT)
        assertTrue(bad.isEmpty(), "换页位移取 Motion.SHIFT_IN/SHIFT_OUT 的绝对 dp，不再写 full / 24 或 it / 20 这类随窗口宽度变化的分片：\n" + bad.render())
    }

    @Test
    fun `换页位移固定且短促`() {
        assertEquals(12.dp, Motion.SHIFT_IN)
        assertEquals(8.dp, Motion.SHIFT_OUT)
        assertTrue(Motion.SHIFT_IN <= 16.dp && Motion.SHIFT_OUT <= 16.dp)
    }

    @Test
    fun `契约扫描器不被注释与字符串干扰`() {
        val sample = listOf(
            "// padding(10.dp)",
            "val a = \"fontSize = 13.sp\"",
            "/* Color(0xFF000000) /* nested */ */",
            "val raw = \"\"\"RoundedCornerShape(50)\"\"\"",
            "val b = 1",
        ).joinToString("\n")
        val masked = maskNonCode(sample)
        assertFalse(masked.contains("padding"), "行注释不得参与扫描")
        assertFalse(masked.contains("fontSize"), "普通字符串不得参与扫描")
        assertFalse(masked.contains("RoundedCornerShape"), "raw 字符串不得参与扫描")
        assertFalse(masked.contains("Color"), "嵌套块注释不得参与扫描")
        assertTrue(masked.contains("val b = 1"), "真正的代码必须保留下来")
    }

    private data class Hit(val file: String, val line: Int, val text: String)

    private class SourceFile(val name: String, val text: String) {
        val code: String = maskNonCode(text)
    }

    private fun List<SourceFile>.scan(regex: Regex): List<Hit> = flatMap { file ->
        regex.findAll(file.code).map { match ->
            Hit(file.name, lineOf(file.code, match.range.first), match.value.replace('\n', ' ').take(140))
        }
    }

    private fun List<Hit>.render(): String = joinToString("\n") { "${it.file}:${it.line} ${it.text}" }

    private companion object {
        val SPACING_CALLEES = setOf("padding", "spacedby", "paddingvalues", "absolutepadding")
        val SPACER_SIZES = setOf("width", "height", "size")
        val ALLOWED_RADIUS = setOf("4", "8", "12")
        val ALLOWED_COLOR_NAMES = setOf("Transparent", "Unspecified")
        val DP_NUMBER = Regex("""(\d+(?:\.\d+)?)\.dp\b""")
        val SPACER_PREFIX = Regex("""Spacer\s*\(\s*(?:modifier\s*=\s*)?Modifier\s*\.\s*(?:width|height|size)\s*${'$'}""")
        val ROUNDED_SHAPE = Regex("""RoundedCornerShape\s*\(([^)]*)\)""")
        val FONT_LITERAL = Regex("""\b(?:fontSize|lineHeight)\s*=\s*\d""")
        val COLOR_HEX = Regex("""\bColor\s*\(\s*0[xX][0-9A-Fa-f]+""")
        val COLOR_NAMED = Regex("""\bColor\.([A-Za-z_][A-Za-z0-9_]*)""")
        val TWEEN_LITERAL = Regex("""\btween\s*\(\s*(?:durationMillis\s*=\s*)?\d""")
        val DURATION_LITERAL = Regex("""\bdurationMillis\s*=\s*\d""")
        val RAW_ANIMATION = Regex("""\b(?:AnimatedVisibility|AnimatedContent|Crossfade|rememberInfiniteTransition|animateContentSize|animateItemPlacement|animateItem|animate[A-Za-z]*AsState)\s*\(""")
        val WIDTH_FRACTION_SHIFT = Regex("""\b(?:full|it)\s*/\s*(?:8|20|24)\b""")
        val CUSTOM_CLICK = Regex("""\.\s*(?:clickable|toggleable|selectable|combinedClickable)\s*(?:\(|\{)""")
    }
}

private fun maskNonCode(source: String): String {
    val chars = source.toCharArray()
    fun blank(from: Int, to: Int) {
        for (i in from until to) {
            if (chars[i] != '\n' && chars[i] != '\r') chars[i] = ' '
        }
    }
    var i = 0
    while (i < source.length) {
        when {
            source.startsWith("//", i) -> {
                var j = i + 2
                while (j < source.length && source[j] != '\n') j++
                blank(i, j)
                i = j
            }
            source.startsWith("/*", i) -> {
                var j = i + 2
                var depth = 1
                while (j < source.length && depth > 0) {
                    when {
                        source.startsWith("/*", j) -> { depth++; j += 2 }
                        source.startsWith("*/", j) -> { depth--; j += 2 }
                        else -> j++
                    }
                }
                blank(i, j)
                i = j
            }
            source.startsWith("\"\"\"", i) -> {
                val found = source.indexOf("\"\"\"", i + 3)
                val end = if (found < 0) source.length else found + 3
                blank(i, end)
                i = end
            }
            source[i] == '"' -> {
                var j = i + 1
                while (j < source.length) {
                    if (source[j] == '\\') { j += 2; continue }
                    if (source[j] == '"') { j++; break }
                    j++
                }
                val end = minOf(j, source.length)
                blank(i, end)
                i = end
            }
            source[i] == '\'' -> {
                var j = i + 1
                while (j < source.length) {
                    if (source[j] == '\\') { j += 2; continue }
                    if (source[j] == '\'') { j++; break }
                    j++
                }
                val end = minOf(j, source.length)
                blank(i, end)
                i = end
            }
            else -> i++
        }
    }
    return chars.concatToString()
}

private fun lineOf(code: String, index: Int): Int = code.take(index).count { it == '\n' } + 1

private fun openingParenBefore(code: String, from: Int): Int {
    var depth = 0
    var i = from - 1
    while (i >= 0) {
        when (code[i]) {
            ')' -> depth++
            '(' -> if (depth == 0) return i else depth--
        }
        i--
    }
    return -1
}

private fun calleeBefore(code: String, open: Int): String {
    var i = open - 1
    while (i >= 0 && code[i].isWhitespace()) i--
    val end = i + 1
    while (i >= 0 && (code[i].isLetterOrDigit() || code[i] == '_' || code[i] == '.')) i--
    return code.substring(i + 1, end).substringAfterLast('.')
}
