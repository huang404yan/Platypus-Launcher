package io.github.huang404yan.platypus.desktop

import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.auth.AccountAuth
import io.github.huang404yan.platypus.core.engine.auth.AccountRepository
import io.github.huang404yan.platypus.core.engine.auth.JsonAccountRepository
import io.github.huang404yan.platypus.core.engine.auth.ClientIds
import io.github.huang404yan.platypus.core.engine.auth.MicrosoftAccountAuth
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilAccountAuth
import io.github.huang404yan.platypus.core.engine.install.JsonServerRepository
import io.github.huang404yan.platypus.core.engine.install.ServerRepository
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.launch.GameRuntime
import io.github.huang404yan.platypus.core.engine.launch.FileLaunchHistoryStore
import io.github.huang404yan.platypus.core.engine.launch.LaunchHistoryStore
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.server.ServerRuntime
import io.github.huang404yan.platypus.core.engine.task.FileTaskFailureStore
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.net.NetworkProbe
import io.github.huang404yan.platypus.core.contract.net.ServerPinger
import io.github.huang404yan.platypus.core.contract.process.ProcessHost
import io.github.huang404yan.platypus.core.platform.net.JvmNetworkProbe
import io.github.huang404yan.platypus.core.platform.net.JvmServerPinger
import io.github.huang404yan.platypus.core.contract.settings.ConfigFiles
import io.github.huang404yan.platypus.core.contract.task.TaskFailureStore
import io.github.huang404yan.platypus.core.contract.system.FilePickers
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.process.JvmProcess
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.settings.JsonSettingsRepository
import io.github.huang404yan.platypus.core.engine.settings.SettingsRepository
import io.github.huang404yan.platypus.desktop.runtime.DesktopGameRuntime
import io.github.huang404yan.platypus.desktop.runtime.DesktopJavaRuntimeService
import io.github.huang404yan.platypus.desktop.system.DesktopFilePickers
import io.github.huang404yan.platypus.desktop.system.DesktopSystemShell
import io.github.huang404yan.platypus.ui.LauncherBackend
import io.github.huang404yan.platypus.core.engine.server.ServerInstallRunner
import io.github.huang404yan.platypus.core.engine.server.defaultServerInstallRunner
import java.io.File

/**
 * 桌面侧的服务装配（组合根）。
 *
 * ui 模块只认 core 里的接口，具体实现由这里创建；整个程序只有 [create] 一处装配点。
 * 刻意不在 Composable 里 new：DesktopJavaRuntimeService 持有探测缓存、DesktopGameRuntime 持有
 * 读日志用的 CoroutineScope，跟着重组重建会漏进程、漏协程。
 */
class DesktopServices private constructor(
    /** Java 运行时探测。 */
    override val javaRuntimes: JavaRuntimeService,
    /** 起游戏进程。 */
    override val gameRuntime: GameRuntime,
    /** 实例登记。 */
    override val instances: InstanceRepository,
    /** 启动器设置。 */
    override val settings: SettingsRepository,
    /** 服务端登记（与实例索引平级）。 */
    override val servers: ServerRepository,
    /** 正版账号登记（同样与实例索引平级）。 */
    override val accounts: AccountRepository,
    /** 正版登录。 */
    override val auth: AccountAuth,
    /** 外置登录（Yggdrasil）。 */
    override val yggdrasil: YggdrasilAccountAuth,
    /**
     * 便携模式的数据目录（<启动器目录>/data）。常规模式下为 null。
     *
     * 它非空就说明这一份启动器不往系统用户目录写东西：设置、账号、实例、服务端索引
     * 全在这下面，与游戏目录彼此独立。界面拿它显示状态。
     */
    override val portableDataDir: FsPath?,
    /**
     * 四个配置文件的位置。由 [create] 按同一个根算出来，四个仓库都从这里取 ——
     * 界面要显示「数据在哪儿」时也拿它，而不是自己拼。
     */
    override val configFiles: ConfigFiles,
    /** 最近任务失败落盘（配置目录 task-failures.json），启动恢复、变化写回。 */
    override val taskFailures: TaskFailureStore,
    /** 启动耗时记录（配置目录 launch-history.json），每实例保留最近若干条。 */
    override val launchHistory: LaunchHistoryStore,
    /**
     * 起外部程序的口子。
     *
     * 与 [javaRuntimes]、[gameRuntime] 用的是**同一个实例**：三处各自 new 一个 `JvmProcess()`
     * 也能跑，但「谁起的进程、怎么杀」会变成三份彼此不知道的账。它本身无状态，
     * 共用一份不牵动任何行为。
     */
    override val processes: ProcessHost,
    /** 服务端控制台运行时。整个程序一份，界面从 [LauncherBackend.serverRuntime] 取。 */
    override val serverRuntime: ServerRuntime,
    /** 下载偏好（源排序 + 并发数）。整个程序一份，界面从 [LauncherBackend.downloadPreferences] 取。 */
    override val downloadPreferences: DownloadPreferences,
    /**
     * 交给操作系统去做的那三件小事：打开文件夹、打开网址、复制到剪贴板。
     *
     * 唯一的实现是 [DesktopSystemShell]。界面只认这个接口 —— 那三件事以前在界面上
     * 被手写了十二份，每份都自己判一遍「这台机器支不支持」、自己拼一句失败文案。
     */
    override val systemShell: SystemShell,
    /**
     * 让用户挑路径的那个口子：选目录、选已存在的文件、选保存到哪。
     *
     * 唯一的实现是 [DesktopFilePickers]。界面只认这个接口 —— 那件事以前在 ui 里有四份
     * 实现，其中整合包那一份用的还是 AWT 的 FileDialog（中文系统上按钮是英文）。
     */
    override val filePickers: FilePickers,
    /**
     * 启动器自己的目录（安装版 = 安装目录，便携版 = 解压出来的文件夹）。
     *
     * 界面拿它判断「这份托管运行时归不归我删」——运行时就在 `<launcherDir>/java/<组件>` 下。
     * 拿不到时为空，界面就不会画删除按钮（宁可少一个按钮，不能删错目录）。
     *
     * 值由 [create] 在装配时算好传进来，**不再从 [javaRuntimes] 向下转型去掏**：那样装配层
     * 就得认识 `DesktopJavaRuntimeService` 这个具体类，界面拿到的还是 `java.io.File` ——
     * 两层都为「显示一段路径」付了不必要的耦合（docs/67 §六 阶段 4）。
     */
    override val launcherDir: FsPath?,
    /**
     * 网络诊断用的那个口子（域名解析 + 代理设置）。
     *
     * 唯一的实现是 [JvmNetworkProbe]。界面只认接口 —— 解析要 `InetAddress`、代理要问
     * `ProxySelector`，两者都在 `java.net` 里，engine 不许直接碰；安卓端将来有自己一份。
     */
    override val networkProbe: NetworkProbe,

    /** 查远端服务器状态。实现见 [JvmServerPinger]。 */
    override val serverPinger: ServerPinger,
    /** 服务端下载链；不属于 [LauncherBackend] 的能力。 */
    val serverInstallRunner: ServerInstallRunner,
) : LauncherBackend {

    /** 绿色 zip 版带 app/resources/app.aot（aotCache 只往 zip 那份里放），MSI 安装版没有。 */
    override val isInstalledEdition: Boolean
        get() = launcherDir == null ||
            !LocalFiles.isFile(launcherDir.child("app").child("resources").child("app.aot"))

    companion object {
        /**
         * @param gameRoot 当前游戏目录，可为 null。探测 Java 时会连带扫它的 runtime/ 子目录
         *   （PCL、HMCL、官方启动器把托管运行时都放在这里）；实例登记也存在它的 platypus/ 下。
         */
        fun create(gameRoot: FsPath?): DesktopServices = create(gameRoot, null)

        /**
         * @param instanceIndex 实例索引文件；null 时按 gameRoot 推导，gameRoot 也为 null 时
         *   退到用户目录下的 .platypus/instances.json（先能存下来，之后用户指了目录再迁移）。
         */
        fun create(gameRoot: FsPath?, instanceIndex: FsPath?): DesktopServices =
            create(gameRoot, instanceIndex, launcherDir = null)

        /**
         * @param launcherDir 启动器自己的目录（安装版 = 安装目录，便携版 = 解压出来的文件夹）。
         *   托管运行时（自动补的 Java）落在这里的 java/ 下，而不是游戏目录 —— 见
         *   [DesktopJavaRuntimeService]。null 时退回游戏目录，方便无头冒烟与单测。
         */
        fun create(gameRoot: FsPath?, instanceIndex: FsPath?, launcherDir: FsPath?): DesktopServices =
            create(gameRoot, instanceIndex, launcherDir, homeDir = null)

        /**
         * @param homeDir 便携模式的数据目录（<启动器目录>/data）。给了就把设置、账号、
         *   实例、服务端索引全放它下面，与游戏目录无关；常规模式传 null。
         *
         * 之所以让它压过 gameRoot：便携模式下游戏目录可能被用户指到 U 盘里已有的那份
         * .minecraft，而启动器自己的数据必须留在启动器目录里 —— 拔了 U 盘游戏没了，
         * 账号与设置不该跟着一起消失。
         */
        fun create(
            gameRoot: FsPath?,
            instanceIndex: FsPath?,
            launcherDir: FsPath?,
            homeDir: FsPath?,
        ): DesktopServices {
            // 四个文件的位置先一次算齐：下面四个仓库都从这里取，界面也拿同一份。
            val configFiles = ConfigFiles.under(dataRoot(gameRoot, homeDir))
            // 账号仓库要被登录流程和界面共用一份：两边各 new 一个会让「刚登录的账号
            // 没出现在列表里」这类问题变成偶发。
            val accountRepository = JsonAccountRepository(configFiles.accounts)
            return assemble(
                gameRoot = gameRoot,
                instanceIndex = instanceIndex,
                accountRepository = accountRepository,
                launcherDir = launcherDir?.takeIf { LocalFiles.isDirectory(it) },
                homeDir = homeDir,
                configFiles = configFiles,
            )
        }

        private fun assemble(
            gameRoot: FsPath?,
            instanceIndex: FsPath?,
            accountRepository: AccountRepository,
            launcherDir: FsPath?,
            homeDir: FsPath?,
            configFiles: ConfigFiles,
        ): DesktopServices {
            // 设置仓库与登录共用同一份：Client ID 存在设置里，登录时现读，
            // 两个实例指向同一个文件也问题不大，但共用一份能少一次「为什么刚填的没生效」。
            val settingsRepository = JsonSettingsRepository(configFiles.settings)
            // 起进程的实现先建一份，三个用处（Java 探测、游戏启动、联机页拉 exe）共用。
            val processes = JvmProcess()
            val downloadPreferences = DownloadPreferences()
            return DesktopServices(
                javaRuntimes = DesktopJavaRuntimeService(gameRoot = gameRoot, launcherDir = launcherDir, host = processes, downloadPreferences = downloadPreferences),
                gameRuntime = DesktopGameRuntime(host = processes),
                instances = JsonInstanceRepository(instanceIndex ?: configFiles.instances),
                settings = settingsRepository,
                servers = JsonServerRepository(configFiles.servers),
                accounts = accountRepository,
                // 应用 ID 的取舍在 ClientIds 里：这个包自带的优先（正式版由构建方注入，
                // 下载的人不用做任何事），没有才用用户自己填的（孵化版）。两者都是现读，
                // 用户注册完填进去，下一次点登录就该生效。
                auth = MicrosoftAccountAuth(
                    repository = accountRepository,
                    clientIdProvider = {
                        ClientIds.resolve(settingsRepository.load().microsoftClientId)
                    },
                ),
                // authlib-injector 落在 <gameRoot>/platypus/authlib-injector/ 下面，是这份
                // 游戏目录的附属物，所以跟着 gameRoot 走；没有游戏目录时退到用户目录。
                yggdrasil = YggdrasilAccountAuth(
                    gameRoot = dataRoot(gameRoot, homeDir),
                    repository = accountRepository,
                    preferences = downloadPreferences,
                ),
                portableDataDir = homeDir,
                // 与四个仓库用的是同一份，界面拿它显示「数据在哪儿」就不会和实际落盘位置分叉。
                configFiles = configFiles,
                taskFailures = FileTaskFailureStore(File(configFiles.directory.text, "task-failures.json")),
                launchHistory = FileLaunchHistoryStore(File(configFiles.launchHistory.text)),
                processes = processes,
                serverRuntime = ServerRuntime(),
                downloadPreferences = downloadPreferences,
                // 与 processes 同理：无状态，一份就够。
                systemShell = DesktopSystemShell(),
                // 与 systemShell 同理：无状态，一份就够。
                filePickers = DesktopFilePickers(),
                // 与上面 [DesktopJavaRuntimeService] 拿到的是同一份，可空性也一致：装配层
                // 已经 `takeIf { isDirectory }` 过一次，这里不必再兜。
                launcherDir = launcherDir,
                // 与 systemShell 同理：无状态，一份就够。
                networkProbe = JvmNetworkProbe(),
                serverPinger = JvmServerPinger(),
                serverInstallRunner = defaultServerInstallRunner(),
            )
        }

        /**
         * 启动器自己的数据该落在哪个根上，优先级：便携目录 > 游戏目录 > 用户目录。
         *
         * 便携模式排第一的理由见 [create] 的 homeDir 说明：启动器数据要跟着启动器走，
         * 而不是跟着游戏目录走。三者都可能为 null 之外的场合才用到 [fallbackHome]。
         */
        private fun dataRoot(gameRoot: FsPath?, homeDir: FsPath?): FsPath =
            homeDir ?: gameRoot ?: fallbackHome()

        private fun fallbackHome(): FsPath {
            val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
            return parsePath(home).child(".platypus")
        }
    }
}
