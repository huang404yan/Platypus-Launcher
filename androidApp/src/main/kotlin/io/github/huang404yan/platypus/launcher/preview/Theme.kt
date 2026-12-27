package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import io.github.huang404yan.platypus.core.engine.download.DownloadPreference
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.setup.AndroidSetup
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.UiFont
import io.github.huang404yan.platypus.core.engine.theme.LauncherTheme
import io.github.huang404yan.platypus.core.engine.theme.launcherThemeOf
import io.github.huang404yan.platypus.core.engine.theme.paletteOf
import io.github.huang404yan.platypus.launcher.preview.R
import java.io.File
import kotlinx.coroutines.CancellationException

/**
 * 把 [LauncherTheme] 的色值套到 Material 3 上（桌面端 `ui/.../Theme.kt` 的同形副本）。
 *
 * 两端各留一份而不是塞进 core：core 是纯 JVM，打包成 Long 就已经是为了不依赖图形库，
 * 再往里塞 Compose 的 ColorScheme 就等于让 core 拖上 Compose。色值本身在 core 的
 * [io.github.huang404yan.platypus.core.engine.theme.ThemeColors] 里，这里只做「Long 转 Color」。
 */
/** 随包附带的思源黑体（Noto Sans SC，SIL OFL 1.1），Regular / Medium / Bold 三个字重。 */
private val BuiltinFontFamily: FontFamily by lazy {
    FontFamily(
        Font(R.font.noto_sans_sc_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.noto_sans_sc_medium, FontWeight.Medium, FontStyle.Normal),
        Font(R.font.noto_sans_sc_bold, FontWeight.Bold, FontStyle.Normal),
    )
}

/** 选到系统时返回 null：Typography 不设 fontFamily 即走系统默认字体。 */
internal fun uiFontFamily(uiFont: String): FontFamily? =
    if (UiFont.normalize(uiFont) == UiFont.BUILTIN) BuiltinFontFamily else null

private fun typographyWithFamily(base: Typography, family: FontFamily?): Typography {
    if (family == null) return base
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family),
    )
}

/**
 * @param fontFamily null = 跟随系统字体；选了内置思源黑体时由 [uiFontFamily] 给出来。
 */
@Composable
internal fun PlatypusTheme(theme: LauncherTheme, fontFamily: FontFamily? = null, content: @Composable () -> Unit) {
    // AUTO 在这里兜底解析：没打开过设置页的用户拿到的就是 AUTO，得按系统当前的深浅色挑一套。
    val resolved = theme.resolve(isSystemInDarkTheme())
    val palette = paletteOf(resolved)
    val scheme = if (resolved.isDark) {
        darkColorScheme(
            primary = Color(palette.primary),
            onPrimary = Color(palette.onPrimary),
            primaryContainer = Color(palette.primaryContainer),
            onPrimaryContainer = Color(palette.onPrimaryContainer),
            secondary = Color(palette.secondary),
            onSecondary = Color(palette.onSecondary),
            secondaryContainer = Color(palette.secondaryContainer),
            onSecondaryContainer = Color(palette.onSecondaryContainer),
            tertiary = Color(palette.tertiary),
            onTertiary = Color(palette.onTertiary),
            tertiaryContainer = Color(palette.tertiaryContainer),
            onTertiaryContainer = Color(palette.onTertiaryContainer),
            background = Color(palette.background),
            onBackground = Color(palette.onBackground),
            surface = Color(palette.surface),
            onSurface = Color(palette.onSurface),
            surfaceVariant = Color(palette.surfaceVariant),
            onSurfaceVariant = Color(palette.onSurfaceVariant),
            outline = Color(palette.outline),
            outlineVariant = Color(palette.outlineVariant),
            error = Color(palette.error),
            onError = Color(palette.onError),
            errorContainer = Color(palette.errorContainer),
            onErrorContainer = Color(palette.onErrorContainer),
        )
    } else {
        lightColorScheme(
            primary = Color(palette.primary),
            onPrimary = Color(palette.onPrimary),
            primaryContainer = Color(palette.primaryContainer),
            onPrimaryContainer = Color(palette.onPrimaryContainer),
            secondary = Color(palette.secondary),
            onSecondary = Color(palette.onSecondary),
            secondaryContainer = Color(palette.secondaryContainer),
            onSecondaryContainer = Color(palette.onSecondaryContainer),
            tertiary = Color(palette.tertiary),
            onTertiary = Color(palette.onTertiary),
            tertiaryContainer = Color(palette.tertiaryContainer),
            onTertiaryContainer = Color(palette.onTertiaryContainer),
            background = Color(palette.background),
            onBackground = Color(palette.onBackground),
            surface = Color(palette.surface),
            onSurface = Color(palette.onSurface),
            surfaceVariant = Color(palette.surfaceVariant),
            onSurfaceVariant = Color(palette.onSurfaceVariant),
            outline = Color(palette.outline),
            outlineVariant = Color(palette.outlineVariant),
            error = Color(palette.error),
            onError = Color(palette.onError),
            errorContainer = Color(palette.errorContainer),
            onErrorContainer = Color(palette.onErrorContainer),
        )
    }
    MaterialTheme(colorScheme = scheme, typography = typographyWithFamily(Typography(), fontFamily)) {
        // 最外层必须自己铺一层底色，否则窗口露出的是 Swing 的默认白底：
        // 深色那套的空白处会是刺眼的白，而正文颜色来自 LocalContentColor ——
        // 没有 Surface 提供它时 Compose 退回 Color.Black，于是「白底 + 黑字」
        // 和「显式指定成奶油白的标题」同时出现在一屏上，正是「刺眼又看不清」。
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            content()
        }
    }
}

/**
 * 启动时把几项「进程级默认量」灌进 core。
 *
 * 目前两件：新建实例默认隔离（[InstanceLayouts.defaultIsolated]，在册全局）、下载同时开几个连接
 * （AndroidServices.downloadPreferences.connections，B-1b 起的实例；DownloadPreference 对象只剩常量与纯函数）。
 * 与桌面 App.kt 里同一件事：读不到就当默认值 —— 与 LauncherSettings 里那两个字段的默认值一致。
 */
internal suspend fun applyProcessDefaults() {
    val effective = readSettingsFile() ?: return
    InstanceLayouts.defaultIsolated = effective.defaultIsolation
    // 0 表示「自动」，核心那份会把它折算成代码里的默认并发数。
    AndroidServices.downloadPreferences.connections = DownloadPreference.normalizeConnections(effective.downloadConnections)
}

/**
 * 这台设备是不是还没走过安卓的初次引导。
 *
 * 读不到一律当作**不需要引导** —— 宁可不弹，也不要在读不出设置的情况下把人锁在一页
 * 准备界面里。
 */
internal suspend fun androidGuideNeeded(): Boolean {
    val settings = readSettingsFile() ?: return false
    return AndroidSetup.needed(settings)
}

/**
 * 启动时读一次用户选的配色。读不到、读坏了、字段认不出来，一律当 [LauncherTheme.AUTO]。
 */
internal suspend fun readThemePreference(): LauncherTheme {
    val stored = readSettingsFile() ?: return LauncherTheme.AUTO
    return launcherThemeOf(stored.theme)
}

/**
 * 启动时读一次「少动一点」。读不到一律当没勾 —— 动效是默认状态，
 * 读失败时把界面变死板比偶尔多晃一下更让人困惑。
 */
internal suspend fun readReduceMotion(): Boolean = readSettingsFile()?.reduceMotion ?: false

/** 启动时读一次界面字体（[UiFont.SYSTEM] / [UiFont.BUILTIN]）。读不到或认不出都当跟随系统。 */
internal suspend fun readUiFontPreference(): String =
    UiFont.normalize(readSettingsFile()?.uiFont ?: UiFont.SYSTEM)

/**
 * 读一次实际生效的设置，读不到就当没有。三个调用点都只关心其中一格。
 *
 * 「走两跳找设置文件」这件事已经收进 [AndroidServices.settingsOf]，这里只剩一层容错。
 */
internal suspend fun readSettingsFile(): LauncherSettings? =
    readSettingsSafely { AndroidServices.settingsOf() }

internal suspend fun readSettingsSafely(load: suspend () -> LauncherSettings): LauncherSettings? =
    try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

internal suspend fun guideNeededOrFalse(read: suspend () -> Boolean): Boolean =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
