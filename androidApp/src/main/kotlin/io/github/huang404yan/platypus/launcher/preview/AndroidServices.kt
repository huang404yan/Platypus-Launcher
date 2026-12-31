package io.github.huang404yan.platypus.launcher.preview

import android.os.Environment
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.contract.settings.ConfigFiles
import io.github.huang404yan.platypus.core.engine.auth.AccountRepository
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.auth.JsonAccountRepository
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.GameRoots
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.install.JsonServerRepository
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.settings.JsonSettingsRepository
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.core.engine.settings.SettingsRepository
import io.github.huang404yan.platypus.core.platform.crypto.KeyProtectorProvider
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File

/**
 * 安卓端的组合根：四个仓库、四个配置文件、一个游戏目录，都从这里取。
 *
 * 为什么要有它（docs/67 阶段 4 / docs/68 的 M1）：建仓库这件事以前散在 34 个页面里，
 * 一共 28 处 `JsonSettingsRepository(JsonSettingsRepository.defaultFile(...))` 这种现造，
 * 外加 [Theme.kt] 里五个函数各自抄一遍「走两跳读设置」的二十行。
 * 散着写有三个后果：① 同一个页面里两处建出来的仓库指向不同目录（一个用输入框的值、
 * 一个用默认值），改完设置发现有的地方生效有的地方没生效；② 想换存储位置得搜全仓；
 * ③ 谁在什么时候碰盘看不出，测不了。
 *
 * 与桌面 [io.github.huang404yan.platypus.desktop.DesktopServices] 的区别：
 * 那边实现 `LauncherBackend` 接口、由 Activity 构造一次往下传；安卓这边**不是**接口实现，
 * 而是进程级单例。理由：`:ui` 模块（`LauncherBackend` 住在那儿）安卓根本没依赖
 * （docs/67 §八第 4 条，`checkLayerBoundaries` 守着），所以拿不到那个接口；
 * 而安卓页面各自 `remember` 自己那份状态，也没有一条「Activity 构造、往下传十几层」的链路。
 * 同目录的 [AndroidTasks] 就是同一个形状，照它来。
 *
 * 单例不等于「一个固定目录」：`gameRoot` 由存储根算出来，而每个页面上的游戏目录还可能被
 * 用户改过（页面自己 `remember { defaultGameRoot() }`，设置页写盘后各页不重建）。
 * 所以每个工厂函数都接一个 `gameRoot` 参数，默认取 [gameRoot]() —— 现造点的行为一字不变，
 * 只是把「怎么拼文件名」收成了一处。
 *
 * 无状态：这里不缓存任何东西。`gameRoot()` 每次都要探四次老目录，与改之前
 * 每个页面各调一次 `defaultGameRoot()` 的成本完全一样，没有多出来。
 */
internal object AndroidServices {

    init {
        // 账号密钥的系统级保护：Android 上存进 AndroidKeyStore 的 AES 密钥。
        KeyProtectorProvider.install(AndroidKeystoreProtector())
    }

    /**
     * 下载偏好（源排序 + 并发数）。全进程一份：设置页改的就是它，各下载入口显式传进来。
     *
     * 安卓没有桌面那样的实例组合根（见类注释），这一份挂在进程级服务对象上，与仓库工厂同址。
     */
    val downloadPreferences: DownloadPreferences = DownloadPreferences()

    /**
     * 外部存储根（`/storage/emulated/0`）。
     *
     * 拿不到时退回 `/sdcard` 这层软链：宁可给一条可能不存在的路径，也不要让各页面
     * 拿到空串 —— 空的 `File("")` 指向的是进程的当前目录，那会把东西写到谁也找不到的地方。
     */
    @Suppress("DEPRECATION")
    fun storageRoot(): FsPath {
        val dir = runCatching { Environment.getExternalStorageDirectory() }.getOrNull() ?: File("/sdcard")
        return dir.toFsPath()
    }

    /**
     * 默认游戏目录。
     *
     * 规则在 [GameRoots.androidGameDir]：老位置（`/sdcard/.minecraft`、PojavLauncher 的目录）
     * 里已经有东西就继续用老的，一个都没有才落到 `/sdcard/Platypus/game`。**不静默搬家** ——
     * 升级一下就把用了半年的目录换掉，用户第一眼只会觉得存档全丢了。
     */
    fun gameRoot(): FsPath = GameRoots.androidGameDir(storageRoot())

    /** 这四个配置文件在哪儿。文件名只在这里拼一次，见 [ConfigFiles] 的注释。 */
    fun configFiles(gameRoot: FsPath = gameRoot()): ConfigFiles = ConfigFiles.under(gameRoot)

    /** 设置仓库。跟着游戏目录走：`<根>/platypus/settings.json`。 */
    fun settings(gameRoot: FsPath = gameRoot()): SettingsRepository =
        JsonSettingsRepository(configFiles(gameRoot).settings)

    /** 实例登记仓库：`<根>/platypus/instances.json`。 */
    fun instances(gameRoot: FsPath = gameRoot(), strings: UiStrings = UiStringsZhCn): InstanceRepository =
        JsonInstanceRepository(configFiles(gameRoot).instances, strings)

    /** 服务端登记仓库：`<根>/platypus/servers.json`。 */
    fun servers(gameRoot: FsPath = gameRoot(), strings: UiStrings = UiStringsZhCn): ServerRepository =
        JsonServerRepository(configFiles(gameRoot).servers, strings)

    /** 正版账号仓库：`<根>/platypus/accounts.json`。 */
    fun accounts(gameRoot: FsPath = gameRoot()): AccountRepository =
        JsonAccountRepository(configFiles(gameRoot).accounts)

    /**
     * 实际生效的那份设置：先读默认游戏目录下的，如果它写了别的游戏目录，再去那儿读一次。
     *
     * 这段「走两跳」以前在 [Theme.kt] 里抄了五遍（[applyProcessDefaults]、[androidGuideNeeded]、
     * [readThemePreference]，每个还各带一个第二跳），现在只有这一份。
     *
     * 为什么只跳一次：设置文件跟着游戏目录走，理论上游戏目录又能指向第三个目录 ——
     * 但那要求用户连着改两次路径且两次都写进了对方那份文件，实际不可能出现；
     * 多跳几次只是让「读到哪份」更难说清。
     *
     * 读不到、目录不存在、字段认不出：一律退回第一次读到的那份（可能也是默认值）。
     * 与改之前每处的 `?: settings` 兜底语义一致。
     */
    suspend fun settingsOf(gameRoot: FsPath = gameRoot()): LauncherSettings {
        val first = settings(gameRoot).load()
        val actual = first.defaultGameRoot.trim()
        if (actual.isEmpty()) return first
        val moved = LocalFiles.parsePath(actual)
        // 只比文本：parsePath 已经转成绝对路径，两边归一之后相等就是同一个目录。
        if (moved.normalized().text == gameRoot.normalized().text) return first
        return settings(moved).load()
    }

    /**
     * 手机上还有哪些能直接拿过来用的游戏目录，连同「它原来是谁的」一起给。
     *
     * 只认 [GameRoots.androidLegacyGameDirs] 那几个固定位置，不猜第三方启动器的私有文件 ——
     * 它们改版一次我们就跟着坏一次。判活用「有没有 versions/」，与桌面那套一致：
     * 光有目录不算，里面是空的、或者只是别的东西恰好叫 .minecraft，指过去一样是白跑一趟。
     *
     * [currentRoot] 是界面当前正看着的那个目录：它自己不列 —— 点「用这个」切到自己正在看的
     * 目录上等于什么都没发生，但界面会闪一下、提示先说「已切到」。
     *
     * 为什么要摆在组装根里（而不是让 MainActivity 自己扫）：这是「哪些目录算数」的业务判断，
     * 页面不该认识 [LocalFiles]。端上直接摸平台层那条检查就是为了把这种判断逼到一处。
     */
    fun importTargets(
        currentRoot: String,
        storageRoot: FsPath = storageRoot(),
        strings: UiStrings = UiStringsZhCn,
    ): List<Pair<FsPath, String>> {
        val current = LocalFiles.parsePath(currentRoot).normalized().text
        return GameRoots.androidLegacyGameDirs(storageRoot)
            .filter { LocalFiles.isDirectory(it) && LocalFiles.isDirectory(it.child("versions")) }
            .map { it to GameRoots.androidSourceOf(storageRoot, it).labelOf(strings) }
            .filterNot { (path, _) -> path.normalized().text == current }
    }
}
