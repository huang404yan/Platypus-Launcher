package io.github.huang404yan.platypus.core.engine.settings

/**
 * 界面字体来源。
 *
 * [SYSTEM] 跟随系统（默认）：不打包任何字体文件，用机器自己装的那些。
 * [BUILTIN] 随启动器附带的思源黑体（Noto Sans SC，SIL OFL 1.1）。
 */
object UiFont {
    const val SYSTEM: String = "system"
    const val BUILTIN: String = "builtin"
    const val DEFAULT: String = SYSTEM

    fun normalize(raw: String): String = if (raw.trim().lowercase() == BUILTIN) BUILTIN else SYSTEM
}
