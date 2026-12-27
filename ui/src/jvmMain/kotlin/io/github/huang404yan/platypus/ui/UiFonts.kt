package io.github.huang404yan.platypus.ui

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import io.github.huang404yan.platypus.core.engine.settings.UiFont

/** 随包附带的思源黑体（Noto Sans SC，SIL OFL 1.1），Regular / Medium / Bold 三个字重。 */
private val BuiltinFontFamily: FontFamily by lazy {
    FontFamily(
        Font(resource = "fonts/NotoSansSC-Regular.otf", weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(resource = "fonts/NotoSansSC-Medium.otf", weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(resource = "fonts/NotoSansSC-Bold.otf", weight = FontWeight.Bold, style = FontStyle.Normal),
    )
}

/** 选到系统时返回 null：Typography 不设 fontFamily 即走系统默认字体。 */
internal fun uiFontFamily(uiFont: String): FontFamily? =
    if (UiFont.normalize(uiFont) == UiFont.BUILTIN) BuiltinFontFamily else null
