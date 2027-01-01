package io.github.huang404yan.platypus.ui

import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DESIGN.md 里能机器判的几条契约。扫描前先遮掉注释与字符串，避免说明文字被当成代码。
 * 只扫桌面 ui 的实现源码，不扫本测试。
 */
class DesignContractTest {
    private val sourceDir: File = listOf(
        File("src/jvmMain/kotlin/io/github/huang404yan/platypus/ui"),
        File("ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui"),
        File("../ui/src/jvmMain/kotlin/io/github/huang404yan/platypus/ui"),
    ).firstOrNull { it.isDirectory }
        ?: error("找不到 ui 源码目录，当前目录为 " + File(".").absolutePath)

    private val sources: List<SourceFile> = sourceDir
        .listFiles { file -> file.isFile && file.extension == "kt" }
        .orEmpty()
        .sortedBy { it.name }
        .map { SourceFile(it.name, it.readText()) }
        .also { files -> assertTrue(files.isNotEmpty(), "ui 源码目录里没有 Kotlin 文件") }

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
            it.file == "Motion.kt" || (it.file == "App.kt" && it.text.startsWith("AnimatedContent"))
        }
        assertTrue(bad.isEmpty(), "过渡走 Motion.* 助手；只允许 App.kt 的 AnimatedContent 页面切换：\n" + bad.render())
    }

    @Test
    fun `换页位移不再按窗口宽度分片`() {
        val bad = sources.scan(FULL_FRACTION_SHIFT)
        assertTrue(bad.isEmpty(), "换页位移取 Motion.SHIFT_IN/SHIFT_OUT 的绝对 dp，不再写 full / 24 或 full / 8：\n" + bad.render())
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

    @Test
    fun `简洁档分区线只有一处共享实现`() {
        assertTrue(
            sources.any { it.name == "SectionBlock.kt" && "fun SimpleSectionDivider()" in it.code },
            "SimpleSectionDivider 应只定义在 SectionBlock.kt",
        )
        val bad = mutableListOf<Hit>()
        for (file in sources) {
            if ("private fun SimpleSectionDivider" in file.code) {
                bad += Hit(file.name, 0, "不得复制 private SimpleSectionDivider")
            }
            if ("outlineVariant.copy(alpha = 0.55f)" in file.code) {
                bad += Hit(file.name, 0, "简洁档分隔线不得降 alpha，统一走共享 SimpleSectionDivider")
            }
        }
        assertTrue(bad.isEmpty(), "分区线实现漂移：\n" + bad.render())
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
        val FULL_FRACTION_SHIFT = Regex("""\bfull\s*/\s*(?:8|24)\b""")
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
