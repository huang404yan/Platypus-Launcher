package io.github.huang404yan.platypus.core.engine.theme

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 启动器的配色方案。
 *
 * 四套，都按「60% 背景 + 30% 模块 + 10% 强调」定的，不是随手挑的色：
 * - [NATURAL] 自然原色（深色）：深潭青底 + 泥土棕卡片 + 鸭嘴橙强调。正式版默认。
 * - [PERRY] 特工蓝橙（浅色）：灰白底 + 泰瑞蓝绿模块 + 亮橙强调。孵化版默认。
 * - [MOSS] 苔原绿（深色）：墨绿底 + 苔藓灰绿卡片 + 嫩芽黄绿强调。
 * - [GLACIER] 冰川蓝（浅色）：雾白底 + 冰蓝卡片 + 砖红强调。
 *
 * 为什么是这四套、且都只取「色」：两深两浅，深浅各给一个「暖强调」和一个「冷强调」——
 * 挑不到合适的不是缺第十套，而是第一套不合口味。再多就成了调色盘：让人纠结十分钟
 * 然后随便选一个，还拖慢所有页面的验收（每套都要过一遍对比度与截图走查）。
 *
 * [AUTO] 不是其中一套颜色，是「还没选过」：跟着系统的深浅色走 —— 系统是深色就用
 * 深色那套「自然原色」，系统是浅色就用浅色那套「特工蓝橙」。用户一旦手动选过，
 * 就记进设置文件，从此不再看系统。
 *
 * 色值以 ARGB 打包成 [Long]，这样这一层不依赖 Compose 或 Android 的任何图形库，
 * 桌面端与安卓端各自映射到自己的 ColorScheme 即可。
 */
enum class LauncherTheme(val id: String) {
    AUTO("auto"),
    NATURAL("natural"),
    PERRY("perry"),
    MOSS("moss"),
    GLACIER("glacier"),
    ;

    /**
     * 把 [AUTO] 解析成具体的一套。
     *
     * 只有 [AUTO] 会用到 [isSystemDark]（系统当前的深浅色）；显式选过的几套原样返回 ——
     * 用户选了「自然原色」，就该一直是自然原色，不能在系统切成浅色时又跳去别的。
     *
     * 深浅各钉一套：深色走「自然原色」，浅色走「特工蓝橙」。不按版本分，是因为同一个
     * 包里两种人都有 —— 白天用的人要浅色，晚上用的人要深色，这不该由版本号替他们决定。
     */
    fun resolve(isSystemDark: Boolean): LauncherTheme = when (this) {
        AUTO -> if (isSystemDark) NATURAL else PERRY
        NATURAL, PERRY, MOSS, GLACIER -> this
    }

    /**
     * 设置页那张配色卡上这一套的名字。
     *
     * 名字是文案不是标识：id 要进设置文件、不能跟语种走，名字只给界面看。
     * 枚举构造参数带不了默认值，所以语种只能在调用时现取，与 ServerKind / ComponentKind 同一个先例。
     */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        AUTO -> strings.themeAuto
        NATURAL -> strings.themeNatural
        PERRY -> strings.themePerry
        MOSS -> strings.themeMoss
        GLACIER -> strings.themeGlacier
    }

    /**
     * 设置页那一行选项底下的小字。
     *
     * 放在这里而不是两端各写一份：桌面与安卓的设置页各自有一张配色卡，
     * 两份文案早就漂开了（桌面多一句「夜里不刺眼」）。一个字段一句话，改一处两端都对。
     *
     * [effective] 是 [AUTO] 解析后的那一套，只有「跟随系统」用得到；它要回答的是「现在到底在用哪一套」。
     */
    fun noteOf(effective: LauncherTheme, strings: UiStrings = UiStringsZhCn): String = when (this) {
        AUTO -> strings.themeNoteAuto(effective.labelOf(strings))
        NATURAL -> strings.themeNoteNatural
        PERRY -> strings.themeNotePerry
        MOSS -> strings.themeNoteMoss
        GLACIER -> strings.themeNoteGlacier
    }

    /** 这一套是不是深色底（决定 Material 3 用 darkColorScheme 还是 lightColorScheme 打底）。 */
    val isDark: Boolean
        get() = when (this) {
            NATURAL -> true
            MOSS -> true
            PERRY -> false
            GLACIER -> false
            // AUTO 走到这里说明没先 resolve。这里没有系统深浅色的信息，只能给个安全答案：
            // 浅色打底（M3 的浅色 scheme 对未覆盖角色更保守），实际绘制一律先 resolve。
            AUTO -> false
        }
}

/**
 * 从设置文件里的字符串还原枚举。
 *
 * 认不出来的一律当 [LauncherTheme.AUTO]：字段可能是手改的、也可能来自以后版本
 * 里已经不存在的主题名，退到「跟随系统」总比让整个程序起不来好。
 */
fun launcherThemeOf(raw: String): LauncherTheme {
    val id = raw.trim().lowercase()
    return LauncherTheme.entries.firstOrNull { it.id == id } ?: LauncherTheme.AUTO
}

/** 一套配色里我们真正用到的那些语义色。字段名与 Material 3 的 ColorScheme 对齐。 */
data class ThemeColors(
    val background: Long,
    val surface: Long,
    val surfaceVariant: Long,
    val onBackground: Long,
    val onSurface: Long,
    val onSurfaceVariant: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondary: Long,
    val onSecondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val outline: Long,
    val outlineVariant: Long,
)

/**
 * 自然原色：深潭青底、泥土棕卡片、鸭嘴橙强调。
 *
 * 文字用奶油白而不是纯白 —— 纯白在深色底上盯久了发刺眼，奶油白把对比度压到
 * 90% 左右，夜里打游戏更舒服。
 *
 * 橙色上的字用深棕而不是白：白字压在 #FF8C00 上对比度只有 2.2:1，达不到可读标准；
 * 深棕底反着来有 8:1。
 */
private val NATURAL_PALETTE = ThemeColors(
    background = 0xFF1A2B2C,
    surface = 0xFF213638,
    surfaceVariant = 0xFF3E2723,
    onBackground = 0xFFFDF5E6,
    onSurface = 0xFFFDF5E6,
    onSurfaceVariant = 0xFFC7B5A5,
    primary = 0xFFFF8C00,
    onPrimary = 0xFF2A1600,
    primaryContainer = 0xFF5C3A12,
    onPrimaryContainer = 0xFFFFDCBE,
    secondary = 0xFF7FB8B0,
    onSecondary = 0xFF10332F,
    secondaryContainer = 0xFF2E4A47,
    onSecondaryContainer = 0xFFCBE9E4,
    tertiary = 0xFFC9A227,
    onTertiary = 0xFF2E2400,
    tertiaryContainer = 0xFF4A3C13,
    onTertiaryContainer = 0xFFF0E0A8,
    error = 0xFFFFB4AB,
    onError = 0xFF690005,
    errorContainer = 0xFF93000A,
    onErrorContainer = 0xFFFFDAD6,
    outline = 0xFF9A8A7A,
    outlineVariant = 0xFF55443C,
)

/**
 * 特工蓝橙：灰白底、泰瑞蓝绿模块、亮橙强调。
 *
 * 侧栏与卡片用的是蓝绿兑淡下来的 surfaceVariant 而不是饱和的 #00A896 本身：
 * 30% 模块色的意思是「占三成面积的那一层」，一整条侧栏刷成饱和蓝绿会盖过橙色，
 * 10% 强调就不再是强调了。饱和蓝绿留在 secondary 上给次要按钮用。
 */
private val PERRY_PALETTE = ThemeColors(
    background = 0xFFF4F7F6,
    surface = 0xFFFFFFFF,
    surfaceVariant = 0xFFDDEFEC,
    onBackground = 0xFF2C3E50,
    onSurface = 0xFF2C3E50,
    onSurfaceVariant = 0xFF4A6B68,
    primary = 0xFFFF7F00,
    onPrimary = 0xFF3A1D00,
    primaryContainer = 0xFFFFDDBB,
    onPrimaryContainer = 0xFF2E1500,
    secondary = 0xFF00A896,
    onSecondary = 0xFF00332E,
    secondaryContainer = 0xFFB2E8E0,
    onSecondaryContainer = 0xFF00504A,
    tertiary = 0xFF4A6572,
    onTertiary = 0xFFFFFFFF,
    tertiaryContainer = 0xFFCFE6F0,
    onTertiaryContainer = 0xFF23343D,
    error = 0xFFB3261E,
    onError = 0xFFFFFFFF,
    errorContainer = 0xFFF9DEDC,
    onErrorContainer = 0xFF410E0B,
    outline = 0xFF6F8B88,
    outlineVariant = 0xFFB9D6D2,
)

/**
 * 苔原绿：墨绿底、苔藓灰绿卡片、嫩芽黄绿强调。
 *
 * 和自然原色同为深色，但换的是「冷调」那一半：自然原色的强调是暖橙，夜里看久了偏燥；
 * 嫩芽黄绿把注意力引到同一处，眼睛却不用在橙红上反复对焦。绿底的彩度压得很低
 * （#16211B 的 RGB 差只有 11），不然深绿在大屏上会发闷、看久了像屏幕坏了。
 */
private val MOSS_PALETTE = ThemeColors(
    background = 0xFF16211B,
    surface = 0xFF1E2C24,
    surfaceVariant = 0xFF33422F,
    onBackground = 0xFFE8F0E4,
    onSurface = 0xFFE8F0E4,
    onSurfaceVariant = 0xFFB6C7AE,
    primary = 0xFFD9E04B,
    onPrimary = 0xFF2A2F00,
    primaryContainer = 0xFF4A5014,
    onPrimaryContainer = 0xFFEAF0A8,
    secondary = 0xFF7FB2A0,
    onSecondary = 0xFF0E2A22,
    secondaryContainer = 0xFF24483E,
    onSecondaryContainer = 0xFFC4E6DA,
    tertiary = 0xFFD98E5F,
    onTertiary = 0xFF2E1405,
    tertiaryContainer = 0xFF4C2A14,
    onTertiaryContainer = 0xFFF4D2B8,
    error = 0xFFFFB4AB,
    onError = 0xFF690005,
    errorContainer = 0xFF93000A,
    onErrorContainer = 0xFFFFDAD6,
    outline = 0xFF8A9B82,
    outlineVariant = 0xFF46543F,
)

/**
 * 冰川蓝：雾白底、冰蓝卡片、砖红强调。
 *
 * 和特工蓝橙同为浅色，但把强调色从亮橙换成砖红（#B23F1E）：亮橙压在白底上对比度只有
 * 2.6:1，做强调色得靠大色块撑，砖红当文字色也有 5.8:1，能直接当链接与选中态的颜色用。
 * 卡片蓝的饱和度刻意比特工那套再低一档，两种浅色主题并排放才不会「只是换了个色相」。
 */
private val GLACIER_PALETTE = ThemeColors(
    background = 0xFFF2F6F8,
    surface = 0xFFFFFFFF,
    surfaceVariant = 0xFFDCE8EF,
    onBackground = 0xFF22303A,
    onSurface = 0xFF22303A,
    onSurfaceVariant = 0xFF4C6270,
    primary = 0xFFB23F1E,
    onPrimary = 0xFFFFFFFF,
    primaryContainer = 0xFFFFDBCF,
    onPrimaryContainer = 0xFF3A0F00,
    secondary = 0xFF2E7D8F,
    onSecondary = 0xFFFFFFFF,
    secondaryContainer = 0xFFC7E6EE,
    onSecondaryContainer = 0xFF00323C,
    tertiary = 0xFF5B6E7F,
    onTertiary = 0xFFFFFFFF,
    tertiaryContainer = 0xFFD3E1EC,
    onTertiaryContainer = 0xFF1B2A36,
    error = 0xFFB3261E,
    onError = 0xFFFFFFFF,
    errorContainer = 0xFFF9DEDC,
    onErrorContainer = 0xFF410E0B,
    outline = 0xFF6E828E,
    outlineVariant = 0xFFB9CDD8,
)

/** 取一套配色的色值。传 [LauncherTheme.AUTO] 会拿到正式版那套（调用方应先用 [LauncherTheme.resolve]）。 */
fun paletteOf(theme: LauncherTheme): ThemeColors = when (theme) {
    // 常量名必须带 _PALETTE：裸 NATURAL 在 when 分支里会被解析成那个顶层 val 而不是枚举常量，
    // 报 "'when' expression must be exhaustive" 外加一串 "Incompatible types LauncherTheme and ThemeColors"。
    LauncherTheme.NATURAL -> NATURAL_PALETTE
    LauncherTheme.PERRY -> PERRY_PALETTE
    LauncherTheme.MOSS -> MOSS_PALETTE
    LauncherTheme.GLACIER -> GLACIER_PALETTE
    LauncherTheme.AUTO -> NATURAL_PALETTE
}
