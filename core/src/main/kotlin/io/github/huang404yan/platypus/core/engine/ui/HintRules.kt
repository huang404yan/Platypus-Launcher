package io.github.huang404yan.platypus.core.engine.ui

/** 说明文字的分级：短说明常驻，长说明只留行尾 ⓘ 入口，空白不画。 */
enum class HintMode { None, Inline, Info }

/**
 * 桌面与安卓共用的说明文字判定（docs/94 R5「说明文字显示分级」）。
 *
 * 「一行放得下」按显示单元格估算：全角字占 2 格、半角占 1 格，换行符一律视为多行。
 * 两端只在「一行有多宽」上不同：桌面最小窗口内容行 [DESKTOP_INLINE_CELLS]，
 * 手机竖屏 [ANDROID_INLINE_CELLS]；同一句说明在两端的判定语义一致。
 */
object HintRules {
    /** 桌面 800dp 最小窗口下正文一行约能放下的显示单元格数。 */
    const val DESKTOP_INLINE_CELLS = 80

    /** 安卓竖屏正文一行约能放下的显示单元格数。 */
    const val ANDROID_INLINE_CELLS = 48

    /** 说明文字的显示宽度：全角字 2 格，半角字 1 格。 */
    fun displayCells(text: String): Int {
        var cells = 0
        for (ch in text.trim()) {
            cells += if (isWide(ch)) 2 else 1
        }
        return cells
    }

    /** 空白说明不渲染；含换行或超过 [maxInlineCells] 的说明收进 ⓘ，其余常驻占一行。 */
    fun modeOf(text: String, maxInlineCells: Int = DESKTOP_INLINE_CELLS): HintMode {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return HintMode.None
        if (trimmed.contains('\n') || trimmed.contains('\r')) return HintMode.Info
        return if (displayCells(trimmed) <= maxInlineCells) HintMode.Inline else HintMode.Info
    }

    private fun isWide(ch: Char): Boolean {
        val code = ch.code
        return code in 0x1100..0x115F ||
            code in 0x2E80..0xA4CF ||
            code in 0xAC00..0xD7A3 ||
            code in 0xF900..0xFAFF ||
            code in 0xFE30..0xFE4F ||
            code in 0xFF00..0xFF60 ||
            code in 0xFFE0..0xFFE6
    }
}
