package io.github.huang404yan.platypus.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.PortableMode
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.ui.App
import io.github.huang404yan.platypus.core.engine.settings.UiScale
import io.github.huang404yan.platypus.ui.defaultGameRoot
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import org.jetbrains.skia.Image
import java.awt.Dimension
import java.io.File

/**
 * 默认窗口 1280x820：1080p 屏上不用最大化也能放下整页。
 *
 * 以前没有默认尺寸，Compose 给的初始窗口比内容窄，右侧按钮会被裁掉，
 * 用户第一眼看到的就是「必须最大化才好用」。最小尺寸卡在 1024x640，
 * 再小就没法并排放下侧栏与表单了——各页面自己还有滚动兜底。
 */
fun main(args: Array<String>) {
    // 渲染后端：默认 OPENGL，绕开 Direct3D 的 resize 错位渲染（CMP-8055：窗口
    // 缩放一次后所有按钮悬停/点击内容错位抖动。2026-12-31 真窗口对比确认——
    // SOFTWARE 不抖、DIRECT3D 抖，布局层修复全部无效）。Windows 上 skiko
    // 只有这三种后端（DIRECT3D / OPENGL / SOFTWARE），没有 Vulkan 可选。
    // 环境变量 PLATYPUS_RENDER 仍可覆盖（排查渲染层问题时用），
    // 必须在第一个 Skia 场景建立前设置。
    val renderApi = System.getenv("PLATYPUS_RENDER")?.takeIf { it.isNotBlank() } ?: "OPENGL"
    System.setProperty("skiko.renderApi", renderApi)
    println("[render] skiko.renderApi=$renderApi" + if (renderApi == "OPENGL") " (default)" else " (from PLATYPUS_RENDER)")
    // 便携模式：启动器目录下有 portable.txt（或环境变量 PLATYPUS_PORTABLE=1）时，
    // 设置、账号、实例索引全落在 <启动器目录>/data 下，不往系统用户目录写。
    // 目录建不出来（只读介质、Program Files 无写权限）就当没开，退回常规位置。
    val launcherRoot = installDir()
    // Windows 隐藏属性不进 zip：每次解压 / 安装后的首次启动都补一遍。
    hidePackagedDirs(launcherRoot)
    val launcherDir = launcherRoot?.toFsPath()
    val portableHome = PortableMode.dataDir(launcherDir)
    if (portableHome != null) {
        println("[portable] 便携模式，数据目录 = " + portableHome.text)
    } else if (launcherDir != null && PortableMode.isEnabled(launcherDir)) {
        println("[portable] 想用便携模式，但 " + PortableMode.dataDirIn(launcherDir).text + " 建不出来，退回常规位置")
    }

    // 目录优先级：命令行参数 > 环境变量 > 安装目录下的 game\ > %APPDATA%\.minecraft。
    // 第三条是这一版才加的：以前默认落在 C 盘的用户目录里，便携版拷到别的机器、
    // 或者用户想把整个启动器连游戏一起搬走时，游戏数据会留在原地。
    val root = args.firstOrNull()?.takeIf { it.isNotBlank() }
        ?: System.getenv("PLATYPUS_GAME_DIR")?.takeIf { it.isNotBlank() }
        ?: installGameRoot()
        ?: defaultGameRoot()

    if (root.isNotBlank()) {
        val result = InstanceScanner.scan(parsePath(root))
        println("[scan] root=${result.root.text} gameDirectory=${result.isGameDirectory} instances=${result.instances.size}")
        result.instances.forEach { println("[scan]   ${it.name}  mc=${it.gameVersion}  loader=${it.loader} ${it.loaderVersion ?: ""}") }
        result.warnings.forEach { println("[scan] warning: $it") }
    }

    // 组合根：整个程序只有这一处装配后端，Composable 里不 new 任何实现。
    // launcherDir 是启动器自己的目录：托管 Java 下在那里，不在游戏目录。
    val services = DesktopServices.create(
        gameRoot = root.takeIf { it.isNotBlank() }?.let { parsePath(it) },
        instanceIndex = null,
        launcherDir = launcherDir,
        homeDir = portableHome,
    )

    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
        // 打包时录 AOT 缓存用的开关：环境变量 PLATYPUS_AOT_RECORD_MS 有值时，
        // 窗口显示后等这么久就自己正常退出（走 exitApplication，= onCloseConfirmed 那条路）。
        //
        // 为什么非要有这个环境变量：AOT 缓存只在 JVM 正常退出时写盘，点右上角那个 ×
        // 在装了托盘的情况下只是收进托盘、进程不退；强杀与 Ctrl-Break 也录不出来（都实测过）。
        // 发行包里没人设这个变量，它不产生任何行为。
        val aotRecordMs = System.getenv("PLATYPUS_AOT_RECORD_MS")?.toLongOrNull()
        // 点右上角那个 × 只是「提出关窗」，不直接退：还有游戏在跑的时候要先问一句
        // （见 App 的 closeSignal）。真正退出的入口只有一个 —— onCloseConfirmed。
        var closeSignal by remember { mutableStateOf(0) }
        // 托盘：默认**不装**。设置里那个「收进通知区」打开之后才装，装上了关窗口才是收起来。
        //
        // 默认关是 2026-11-22 用户定的口径：「关了就是彻底关闭」。原来只要系统支持就一律装上，
        // 点 × 之后进程还在后台跑，用户以为退了 —— 那是个 bug，不是个省事。
        //
        // trayWanted 是「用户想不想要」（设置里那一格），trayReady 是「实际装上没有」
        //（系统不支持、图标读不出来时会给 false）。两个分开是因为文案要用后者的真假：
        // 想要但装不上时，× 仍然得是真退出，界面上不能写「收进托盘」。
        var trayWanted by remember { mutableStateOf(false) }
        var trayReady by remember { mutableStateOf(false) }
        // 界面语言在 App 里，窗口标题与托盘要用它，所以由 App 通过 onLauncherLanguageChanged 回传上来。
        var language by remember { mutableStateOf(LauncherLanguage.systemDefault()) }
        var uiScalePercent by remember { mutableStateOf(UiScale.DEFAULT_PERCENT) }
        val title = UiTexts.of(language).launcherBrandName(Brand.isPreview) +
            if (Brand.isPreview) " " + Brand.version else ""
        val windowRef = remember { mutableStateOf<ComposeWindow?>(null) }
        val tray = remember {
            TrayController(
                strings = { UiTexts.of(language) },
                onOpen = {
                    windowRef.value?.let { w ->
                        w.isVisible = true
                        // 从托盘叫回来时要抢到最前面：用户刚在别的窗口干活，不抢焦点会「点了没反应」。
                        w.toFront()
                        w.requestFocus()
                    }
                },
                onExit = ::exitApplication,
            )
        }
        DisposableEffect(Unit) { onDispose { tray.dispose() } }

        if (aotRecordMs != null) {
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(aotRecordMs)
                exitApplication()
            }
        }

        Window(
            onCloseRequest = { closeSignal++ },
            title = title,
            icon = loadWindowIcon(),
            state = windowState,
        ) {
            LaunchedEffect(uiScalePercent) {
                // 最小逻辑尺寸 800×540dp，按系统 DPI 与界面缩放换算成物理像素。
                val systemScale = window.graphicsConfiguration?.defaultTransform?.scaleX?.takeIf { it > 0.0 } ?: 1.0
                val factor = systemScale * UiScale.scaleOf(uiScalePercent)
                window.minimumSize = Dimension(
                    (800 * factor).toInt().coerceAtLeast(640),
                    (540 * factor).toInt().coerceAtLeast(460),
                )
            }
            LaunchedEffect(trayWanted, title) {
                windowRef.value = window
                // 图标读不到（资源缺失）或系统不支持托盘时 install 返回 false，
                // 之后一切退回「关窗口就是退出」的老行为，不留下一个空白通知区格子。
                //
                // 开关关掉就走 dispose：不光是「以后不装」，已经装着的那个图标也要当场卸掉，
                // 否则用户关了开关、点了 ×，窗口还是被收起来 —— 那等于开关没生效。
                trayReady = if (trayWanted) tray.install(loadTrayBytes(), title) else { tray.dispose(); false }
            }
            // 标题栏按版本固定，不随配色切换（2026-11-14 定案；2026-12-31 真窗口走查
            // 复测确认跟随配色会闪丢标题与最小/全屏/关闭按钮，恢复定案）。
            // Win10 上 DWM 的深色属性只能单向生效，强行重绘就是那阵闪动，
            // 见 WindowTheme 顶部与 guzhang-anli/dwm-biaotilan-qiehuan-buchonghui。
            // 所以只在启动时设一次：正式版深色（默认自然原色），孵化版浅色（默认特工蓝橙）。
            // 启动时机常赶在窗口 peer 建好之前，失败时等一帧重试一次。
            LaunchedEffect(Unit) {
                val dark = !Brand.isPreview
                var applied = WindowTheme.applyDarkTitleBar(window, dark)
                if (!applied) {
                    kotlinx.coroutines.delay(250)
                    applied = WindowTheme.applyDarkTitleBar(window, dark)
                }
                println("[ui] title bar dark=$dark applied=$applied (per-version fixed)")
            }
            App(
                initialGameRoot = root.ifBlank { null },
                backend = services,
                serverInstallRunner = services.serverInstallRunner,
                closeSignal = closeSignal,
                onCloseConfirmed = { exitApplication() },
                // 托盘装上了才给这条回调：给了就意味着「×」不再是退出。
                onHideToTray = if (trayReady) {
                    { gameCount ->
                        window.isVisible = false
                        // 第一次收起时弹一句说明，之后不再打扰（见 TrayController.hintHidden）。
                        tray.hintHidden(gameCount)
                    }
                } else {
                    null
                },
                // 窗口收进托盘之后界面上那张卡没人看得见，这时才补一个系统气泡；
                // 窗口在前台时不弹，界面上已经说完了。
                onSystemNotice = if (trayReady) {
                    { title, body ->
                        if (!window.isVisible) tray.mirror(title, body)
                    }
                } else {
                    null
                },
                // 设置页那一格改了就立刻转过来：装上或卸掉图标，不用等下次开程序。
                onTrayEnabledChanged = { trayWanted = it },
                onLauncherLanguageChanged = { language = it },
                onUiScaleChanged = { uiScalePercent = it },
            )
        }
    }
}

/**
 * 安装目录下的 game\：便携版默认就把游戏放这儿，不往 C 盘写。
 *
 * 安装目录从 jpackage 启动器的 jpackage.app-path（exe 的绝对路径）拿；
 * 直接跑 jar 的场合退回「自己这个 jar 往上两级」，也就是 app\<产品名>\app\ 的再上一层。
 * 目录建不出来（比如装在 Program Files 下没有写权限）就返回 null，让调用方退回
 * %APPDATA%\.minecraft —— 不能因为默认值选不出来就起不来。返回空串不行：
 * 空串不是 null，`?:` 不会触发，root 会变成「没有默认目录」。
 */
private fun installGameRoot(): String? {
    val base = installDir() ?: return null
    val candidate = File(base, "game")
    val usable = runCatching { candidate.isDirectory || candidate.mkdirs() }.getOrDefault(false)
    if (!usable) return null
    println("[dir] 默认游戏目录 = " + candidate.absolutePath)
    return candidate.absolutePath
}

/**
 * 启动器安装目录；两个来源都拿不到就返回 null。
 *
 * 两处在用：默认游戏目录（[installGameRoot]），以及托管 Java 的落盘位置
 * （[DesktopServices.create] 的 launcherDir）。便携版下它就是解压出来的那个文件夹。
 */
internal fun installDir(): File? {
    System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }?.let { path ->
        return runCatching { File(path).absoluteFile.parentFile }.getOrNull()
    }
    val jar = runCatching {
        val cls = Class.forName("io.github.huang404yan.platypus.desktop.MainKt")
        val location = cls.protectionDomain?.codeSource?.location ?: return@runCatching null
        File(location.toURI())
    }.getOrNull() ?: return null
    // <安装目录>\app\<jar>：再往上两级才是安装目录。
    return jar.absoluteFile.parentFile?.parentFile
}

/**
 * 窗口图标按通道取 jar 内的 icon/platypus-adult.png 或 icon/platypus-baby.png。
 *
 * 以前只有一份写死的 icon/platypus.png，而那份是幼体的图 —— 于是正式版窗口、
 * 任务栏、Alt-Tab 里的图标全是幼体，跟安装包图标也不一致。读不到就不带图标，不阻断启动。
 */
private fun loadWindowIcon(): BitmapPainter? {
    val name = if (Brand.isPreview) "icon/platypus-baby.png" else "icon/platypus-adult.png"
    val loader = Thread.currentThread().contextClassLoader
    val bytes = loader?.getResourceAsStream(name)?.use { it.readBytes() }
        ?: loader?.getResourceAsStream("icon/platypus-adult.png")?.use { it.readBytes() }
        ?: return null
    return runCatching { BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap()) }.getOrNull()
}

/**
 * 托盘图标的原始字节。
 *
 * 用的是**专门给托盘做的透明底小图**（32×32 的 tray-baby.png / tray-adult.png），
 * 不是窗口图标那两张 512×512 的原画。原画是深青绿的整块不透明背景，缩到通知区
 * 的 16×16 之后只剩一坨暗色方块 —— 用户 2026-11-22 反馈的「图标还是有些问题」
 * 就是它。tray-*.png 按「棕鸭子 vs 青绿背景」的色差抠掉了背景，主体居中、
 * 四周留一圈透明边，缩到 16 像素仍看得出鸭嘴与轮廓。
 *
 * 窗口图标那边继续用原画（[loadWindowIcon]），不要混。
 *
 * 不复用 [loadWindowIcon]：那条路已经把字节解成了 Compose 的 BitmapPainter，
 * 而 AWT 的 TrayIcon 只吃 java.awt.Image，得自己过一遍 ImageIO。
 * 读不到返回 null，[TrayController.install] 会据此放弃装托盘。
 */
private fun loadTrayBytes(): ByteArray? {
    val name = if (Brand.isPreview) "icon/tray-baby.png" else "icon/tray-adult.png"
    val loader = Thread.currentThread().contextClassLoader
    return loader?.getResourceAsStream(name)?.use { it.readBytes() }
        ?: loader?.getResourceAsStream("icon/tray-adult.png")?.use { it.readBytes() }
}
