package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.net.NetworkProbe
import io.github.huang404yan.platypus.core.contract.net.ServerPinger
import io.github.huang404yan.platypus.core.contract.process.ProcessHost
import io.github.huang404yan.platypus.core.contract.settings.ConfigFiles
import io.github.huang404yan.platypus.core.contract.task.TaskFailureStore
import io.github.huang404yan.platypus.core.contract.system.FilePickers
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.engine.auth.AccountAuth
import io.github.huang404yan.platypus.core.engine.auth.AccountRepository
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilAccountAuth
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.launch.GameRuntime
import io.github.huang404yan.platypus.core.engine.launch.LaunchHistoryStore
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.server.ServerRuntime
import io.github.huang404yan.platypus.core.engine.settings.SettingsRepository

/**
 * 界面需要的后端能力集合。
 *
 * ui 模块只依赖 core 的接口；具体实现（桌面端的探测与进程管理）由 app-desktop 装配后注入，
 * 这样 ui 里不出现任何平台 API，也便于用假实现做预览或测试。
 */
interface LauncherBackend {
    val javaRuntimes: JavaRuntimeService
    val gameRuntime: GameRuntime

    /** 实例登记（本启动器建过 / 用户改过的实例，带内存与 Java 路径）。 */
    val instances: InstanceRepository

    /**
     * 启动器设置（离线用户名、默认游戏目录、默认内存）。
     *
     * 给默认值 null 是为了让只关心实例与运行时的假实现（预览、单测）不用跟着改；
     * 生产装配（DesktopServices）一定会提供，界面在 null 时退回内置默认值。
     */
    val settings: SettingsRepository? get() = null

    /**
     * 服务端登记（「下载 / 服务端」页装过的那些）。
     *
     * 同样给默认 null：服务端不进实例列表，不给它也不影响其它页面。
     */
    val servers: ServerRepository? get() = null

    /**
     * 正版账号登记（只存 refresh_token 的那份）。
     *
     * 给默认 null：不登录也能玩，没有账号存储时「账号」页会明说这一点。
     */
    val accounts: AccountRepository? get() = null

    /**
     * 正版登录与会话。
     *
     * 与 [accounts] 分开是因为两件事的失败方式完全不同：仓库读不出来只影响列表，
     * 登录失败要给用户看微软那边的原话。
     */
    val auth: AccountAuth? get() = null

    /**
     * 外置登录（Yggdrasil / authlib-injector）。
     *
     * 与 [auth] 并列而不是塞进同一个实现里：微软那条线只要令牌，外置这条还要在启动时
     * 往 JVM 参数里挂一个 javaagent，两边的「失败方式」和「启动时要做什么」都不一样。
     * 给默认 null —— 没有账号存储的假后端不该被迫实现它。
     */
    val yggdrasil: YggdrasilAccountAuth? get() = null

    /**
     * 启动器自己的目录：安装版是安装目录（exe 那层），便携版是解压出来的文件夹。
     *
     * 只有「托管 Java 下在哪儿、哪份删得掉」用得上它（见 core 的 `ManagedJava`）。
     * 给默认 null：读不到就等于「不知道」，界面据此不画删除按钮 —— 宁可少一个按钮，
     * 也不能删到用户的系统 JDK。
     *
     * 类型是 core 的 [FsPath] 而不是 `java.io.File`：界面只拿它拼路径、显示文字，
     * 不需要平台类型。以前这里给的是 File，装配层为了把 `DesktopJavaRuntimeService`
     * 手里的 FsPath 变成 File 还多做了一次向下转型（见 docs/67 阶段 4）。
     */
    val launcherDir: FsPath? get() = null

    /**
     * 便携模式的数据目录：非空就说明这一份启动器把设置、账号、实例索引全放在
     * 启动器目录里，没往系统用户目录写东西（见 core 的 `PortableMode`）。
     *
     * 给默认 null：常规模式（以及只关心实例与运行时的假后端）都是 null，界面据此
     * 不显示那行状态。
     */
val portableDataDir: FsPath? get() = null

/**
 * 是否是安装版（MSI）。绿色 zip 版为 false，检查更新只在安装版里显示。
 *
 * 默认 true：没有后端（预览、单测）按原样显示；真正的判定由桌面装配层给。
 */
val isInstalledEdition: Boolean get() = true

    /**
     * 设置、实例、服务端、账号这几个配置文件的位置（外加版本清单缓存）。
     *
     * 界面要显示「数据在哪儿」、或者要判断「这份启动器有没有自己的数据目录」时用它，
     * 省得自己拿根目录拼一遍 —— 拼法在 core 里只该有一份（见 `ConfigFiles`）。
     *
     * 给默认 null：只关心实例与运行时的假后端不用为了实现它跟着改。
     */
    val configFiles: ConfigFiles? get() = null

    /** 最近任务失败的落盘存储；给默认 null 的假后端（预览）保持进程内内存。 */
    val taskFailures: TaskFailureStore? get() = null

    /** 启动耗时记录；给默认 null 的假后端不记录（预览/旧后端不受影响）。 */
    val launchHistory: LaunchHistoryStore? get() = null

    /**
     * 起外部程序的那个口子。
     *
     * 界面自己需要起进程的地方只有「联机页把用户挑的那个 exe 拉起来」一处 —— 它不属于
     * 游戏启动（[gameRuntime]），也不属于 Java 探测（[javaRuntimes]），就是「双击一个 exe」。
     * 但**它必须和那两处用的是同一个实现**：挂 Job 杀子孙、按行读、编码兜底这些细节
     * 只该在 platform 层有一份，界面各自 new 一个出来只会让「同一个 exe 从联机页能起、
     * 从实例页起不来」这种问题变成偶发。
     *
     * 给默认 null：只关心实例与运行时的假后端不用为了实现它跟着改；界面拿不到时
     * 就把按钮置灰并说明原因，而不是偷偷退回自己造一个。
     */
    val processes: ProcessHost? get() = null

    /**
     * 服务端控制台运行时（开服 / 停服 / 命令通道）。
     *
     * 由装配根创建并持有唯一一份，界面从后端取用，不再有进程级单例。
     * 给默认 null：只关心其它页面的假后端不用跟着实现。
     */
    val serverRuntime: ServerRuntime? get() = null

    /**
     * 下载偏好（源排序 + 并发数）。整个程序一份，界面从后端取出来显式传给下载入口。
     *
     * 后端没给（预览 / 只装了一半的测试后端）时为 null，页面自己现造一份。
     */
    val downloadPreferences: DownloadPreferences? get() = null

    /**
     * 交给操作系统去做的那三件小事：打开文件夹、打开网址、复制到剪贴板。
     *
     * 界面不自己调 `java.awt.Desktop` / 系统剪贴板：那些 API 要先判支不支持、抛的东西五花八门、
     * 失败文案在不同页面上还会各写一套。收在这里之后，安卓端将来走 Intent 实现一份，
     * 界面代码一行都不用改（安卓不依赖 ui，所以它自己注入自己的实现）。
     *
     * 给默认 null：只关心实例与运行时的假后端不用为了实现它跟着改；界面拿不到时
     * 就把相关按钮置灰并说明原因，而不是偷偷退回自己造一个。
     */
    val systemShell: SystemShell? get() = null

    /**
     * 让用户挑路径的那个口子：选目录、选已存在的文件、选保存到哪。
     *
     * 界面不自己 `new JFileChooser()`：改造前 ui 里有四份实现（`DirectoryPicker` 一份、
     * `FileDialogs` 两份、整合包页一份 AWT `FileDialog`），各自配一遍外观、各自决定
     * 点取消返回什么。于是同一件事弹出两种窗口 —— 一个中文按钮、一个英文按钮，
     * 用户只会觉得这工具在某些地方是半成品。
     *
     * 给默认 null：只关心实例与运行时的假后端不用为了实现它跟着改；界面拿不到时
     * 就说明原因让用户手填路径（输入框一直都在），而不是偷偷退回自己造一个。
     */
    val filePickers: FilePickers? get() = null

    /**
     * 问「本机到外面那一层通不通」的口子：域名解析得出来吗、请求走不走代理。
     *
     * 界面不自己调 `InetAddress` / `ProxySelector`：这两个都在 `java.net` 里，安卓端
     * 有各自的一套（`Proxy` 在安卓上还要从 `ConnectivityManager` 读），收在契约后面
     * 之后诊断页的判据一行都不用改。
     *
     * 给默认 null：只关心实例与运行时的假后端不用为了实现它跟着改；界面拿不到时
     * 就说明原因并把「开始诊断」置灰，而不是偷偷退回自己造一个。
     */
    val networkProbe: NetworkProbe? get() = null

    /**
     * 问「某个游戏服现在什么状态」的口子：在线人数、MOTD、延迟、版本。
     *
     * 与 [networkProbe] 分开：那边问本机 DNS 与代理通不通，这边问一个具体服务器开没开。
     * 界面不自己开 Socket —— 原版那条状态协议要手写 VarInt 与字节序，只该有一份实现。
     *
     * 给默认 null：只关心实例与运行时的假后端不用为了实现它跟着改；界面拿不到时
     * 就把查询按钮置灰并说明原因。
     */
    val serverPinger: ServerPinger? get() = null
}
