package io.github.huang404yan.platypus.core.engine.settings

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.download.DownloadPreference
import io.github.huang404yan.platypus.core.engine.auth.OfflineProfile
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import kotlinx.serialization.Serializable

/**
 * 启动器自己的设置（不是某个实例的设置）。
 *
 * 只有三件事值得跨会话记住，都能直接影响「双击就玩」：
 * - [offlineUsername]：离线模式下进游戏的玩家名。写死 "Dev" 的话，用户改完关掉窗口就丢，
 *   换台机器或换个存档还得再改一次。
 * - [defaultGameRoot]：上次用的 .minecraft 目录。检测不到默认位置时，用户每次开程序都要重新填一遍。
 * - [defaultMemoryMb]：新登记实例的默认内存。实例自己的内存仍然存在 instances.json 里，
 *   这里只决定「第一次建实例给多少」。默认是按 [defaultMemoryAuto] 由物理内存算出来的，
 *   见 [io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults]。
 *
 * 读写宽容是刻意的：文件损坏、字段缺失、以后加了新字段，都退到默认值继续跑，
 * 不让一个设置文件把启动器顶死。
 */
@Serializable
data class LauncherSettings(
    val offlineUsername: String = DEFAULT_OFFLINE_USERNAME,
    /** 离线模式自定义 UUID；空串按用户名生成，非法手改值原样保留让界面报告。 */
    val offlineUuid: String = "",
    val defaultGameRoot: String = "",
    val defaultMemoryMb: Int = Instance.DEFAULT_MEMORY_MB,
    /**
     * 默认内存按本机物理内存自动算（2026-11-16 加）。
     *
     * 为什么默认开：这一版是发给别人的，2048 MB 在 8 GB 的机器上开模组整合包必爆、
     * 在 64 GB 的机器上又浪费。算法在 [io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults]，
     * 读这个字段的界面**不要**直接用 [defaultMemoryMb]，要走
     * `MemoryDefaults.resolve(defaultMemoryMb, defaultMemoryAuto, 物理内存)`。
     *
     * 默认 true 会改变旧数据的意思（老用户存的那个数不再生效），这是有意的：
     * 老用户里绝大多数没调过这一项，留着 2048 反而是 bug。真拖过滑条的人，
     * 界面上把开关关掉就回到手动模式，值还在 [defaultMemoryMb] 里没丢。
     */
    val defaultMemoryAuto: Boolean = true,
    /**
     * 新建实例默认开不开版本隔离（2026-11-16 从「版本设置」里提出来的全局默认）。
     *
     * 隔离的意思见 [Instance.isolated]：开 = 这个版本自己一份存档/模组/配置，
     * 关 = 与同目录下别的版本共用游戏根目录那一份。
     *
     * 为什么要有全局默认：绝大多数人从来不需要改它，而每个实例各有一个开关意味着
     * 每装一个版本都要重新确认一次。关掉它的人通常是「整合包把 mods/ 平铺在根目录」，
     * 那种人一次只能玩一个包，全局一个开关刚好。
     *
     * 已经单独设过的实例不受影响：它们自己存着 [Instance.isolated]，只有标了
     * [Instance.isolatedFollowsDefault] 的才跟着这一项走。
     */
    val defaultIsolation: Boolean = true,
    /**
     * 内存值怎么显示（2026-12-31 加）：AUTO = 1024 MB 以上自动带 GB 换算尾巴，
     * MB / GB = 固定一种单位。写进设置而不是跟着语言走 —— 这是个人习惯，不是语言习惯。
     */
    val memoryDisplayUnit: String = "AUTO",
    /**
     * 进游戏用哪个语言；空串表示跟随系统（2026-11-16 加）。
     *
     * 存的是 Minecraft 的 options.txt 里 lang: 那一行的值（zh_cn、en_us…），
     * 不是给人看的名字 —— 启动前原样写进文件，省一层映射就不会两边对不上。
     * 空串时按系统语言猜，见 [io.github.huang404yan.platypus.core.engine.launch.GameLanguage]。
     */
    val gameLanguage: String = "",
    /**
     * 启动时用哪个正版账号的 UUID；空串表示走离线模式。
     *
     * 只记 UUID 不记令牌：令牌在 platypus/accounts.json 里，由账号仓库单独管。
     * 这样用户在设置页换游戏目录、或者把设置文件发给别人时，不会连账号一起带出去。
     */
    val activeAccountUuid: String = "",
    /**
     * 用户自己注册的微软应用（Client）ID；空串表示没填，正版登录用不了。
     *
     * 刻意不内置一个随包发出去的 ID：那等于让所有使用者共用一份别人的应用注册，
     * 出了限流或被微软收紧，拿到安装包的人无从处理。填一次就行，存在本机这个
     * settings.json 里，不进仓库也不进安装包。申请步骤写在设置页的账号那一栏里。
     */
    val microsoftClientId: String = "",
    /**
     * 配色方案：`auto` 跟随系统（系统深色走 natural、浅色走 perry），其余是用户手动选的。
     *
     * 存 id 字符串而不是枚举下标：以后加主题、改顺序都不会把老文件读歪。
     * 认不出来的一律当 auto（[io.github.huang404yan.platypus.core.engine.theme.launcherThemeOf]）。
     */
    val theme: String = "auto",
    /**
     * 下载源偏好：auto 官方源优先，mirror 优先国内镜像（默认，2026-11-16 起）。
     *
     * 存 id 字符串而不是枚举下标，理由同 theme。这一项影响的是全部下载
     *（游戏本体、模组、整合包、Java、服务端），因为国内网络下官方源经常不是慢而是根本连不上。
     */
    val downloadSource: String = "mirror",
    /**
     * 空壳发布包用的镜像根地址（见 [Endpoints]）；完整版这里是空串，根本不读。
     *
     * 为什么存进设置：空壳包里所有下载/搜索地址都从这个根拼出来（[Endpoints.use]），
     * 用户填一次就整个会话有效，下次开程序还得能记住。只认 http/https 的完整地址，
     * 填歪了一律当归零处理（[Endpoints.normalizeBase]），不在这里抛错。
     */
    val serverBase: String = "",
    /**
     * 存档自动备份开着没有。
     *
     * 默认开着：存档是玩家唯一无法重新下载的东西（模组能重下、Java 能重装、
     * 整合包能重导），而「备份」这件事人一定会忘。代价只是盘上多几个 zip。
     */
    val autoBackupEnabled: Boolean = true,
    /**
     * 同一个世界隔多少小时再备份一次。
     *
     * 存数字而不是枚举档位：用户可能就想改成 6 小时，档位里塞不下这些组合。
     * 超范围的值由 [normalize] 夹回 [io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy.INTERVAL_RANGE]。
     */
    val autoBackupHours: Int = AutoBackupPolicy.DEFAULT_INTERVAL_HOURS,
    /** 每个世界最多留几份自动备份；超出的从最旧的开始删。 */
    val autoBackupKeep: Int = AutoBackupPolicy.DEFAULT_KEEP,
    /**
     * 用户自己申请的 CurseForge API Key；空串表示没填，导出 CurseForge 包时查不了文件归属。
     *
     * 刻意不内置：CurseForge 的 API 要 Key，而内置进仓库的 Key 会随源码一起公开 ——
     * 轻则被刷爆额度，重则整个应用被封。填一次就行，只存在本机 settings.json 里。
     * 没填时导出照样能导，只是 manifest.json 的 files 列表空着（文件全在 overrides/ 里）。
     */
    val curseForgeApiKey: String = "",
    /**
     * **已废弃**：界面上不再有「自动分配」这个开关（2026-11-16 删）。
     *
     * 它从来没有接进 JVM 参数 —— [io.github.huang404yan.platypus.core.engine.launch.LaunchPlanner]
     * 直接取实例上的 memoryMb，LaunchArguments 拿它拼 -Xmx，中间没人看这个字段。
     * 现在留着只为读旧 settings.json 时别报错（@Serializable 有默认值，删了也能读，
     * 但保留字段可以避免「存回去就把用户原来的值丢了」）；不要在新代码里读它。
     */
    val memoryAuto: Boolean = true,
    // 这里原来还有 memoryOptimize（内存优化）与 memoryAskSkipped（「以后都这样」）两格，
    // 2026-11-16 一并删了：前者在设置页有个勾选框，但启动链从没读过它 —— -Xmx 只认实例上的
    // memoryMb，勾了也不会往 JVM 参数里加任何东西；后者全仓库没有任何读取方，是个纯存储位。
    // 删字段不会让旧 settings.json 读失败：Json 配了 ignoreUnknownKeys，多出来的键直接丢掉。
    /**
     * 上次真正启动过的实例（[io.github.huang404yan.platypus.core.engine.instance.instanceKey] 的写法）。
     *
     * 启动页扫完目录后按「实例页点名 > 当前选中 > 上次启动的那个 > 列表第一个」挑，
     * 这样隔天再开程序，默认停在昨天玩的那个版本上，而不是按名字排在最前面的那个。
     * 存 key 而不是 uuid：实例目录被挪走、重新扫描后 id 会变，目录才是稳定身份。
     */
    val lastInstanceKey: String = "",
    /**
     * 首次启动引导走完的时刻（毫秒）；0 表示还没走过。
     *
     * 用时间戳而不是一个布尔：布尔能回答「走没走过」，时间戳还能回答「什么时候装的」。
     * 后者在排查「我明明登录过，为什么又弹窗」时是唯一的线索 —— 常见原因是游戏目录换了，
     * 而 settings.json 是跟着游戏目录走的（见 [io.github.huang404yan.platypus.core.engine.edition.FirstRun]）。
     */
    val firstRunAt: Long = 0L,
    /**
     * 安卓端初次引导走完的时刻（毫秒）；0 表示还没走过。
     *
     * 为什么不复用 [firstRunAt]：那一格在桌面端也读，而且它管的是「正版账号那扇门」。
     * 手机上还有两件桌面没有的事 —— 应用内 JRE 与图形转译库 —— 缺了第一件事就寸步难行，
     * 混进同一格会让「桌面上走过了、导出到手机」的设备直接跳过正准备的事。
     * 分开记的代价只是多一格（见 [io.github.huang404yan.platypus.core.engine.setup.AndroidSetup]）。
     */
    val androidGuideAt: Long = 0L,
    /**
     * 界面模式：`full` 完整、`simple` 简洁；空串表示还没选过，按默认档渲染（简洁，见 `UiMode.DEFAULT`）。
     *
     * 存 id 字符串而不是布尔或下标，理由同 [theme]：以后加第三档（自定义）不用改读法，
     * 认不出来的一律当完整模式（[io.github.huang404yan.platypus.ui.UiMode.of]）。
     *
     * 这一格**只影响渲染**：简洁模式下藏起来的二级项、区块仍然存在，切回完整模式原样回来，
     * 盘上的实例、存档、模组一个字节都不动。所以它不进 [normalize] 的白名单校验 ——
     * 认不出的值让读取方退默认，不要把用户手改的字符串洗成空。
     */
    val uiMode: String = "",
    /**
     * 启动器界面用哪种语言：`zh_cn` 简体中文、`en_us` 英文；空串表示跟随系统（2026-12-01 加）。
     *
     * 与 [gameLanguage] 是两件事，别合并：那一格写进实例的 options.txt 决定游戏里说什么话，
     * 这一格只决定启动器窗口里的字。一个人完全可能界面用中文、进游戏用英文（对着攻略玩）。
     *
     * 同样存 id 字符串而不是下标：以后加第三种语言不用改读法。这一格也**只影响渲染**，
     * 所以与 [uiMode] 一样不进 [normalize] 的白名单 —— 认不出的值让读取方退「跟随系统」，
     * 不要把用户手改的字符串洗成空。
     */
    val launcherLanguage: String = "",
    /**
     * 关掉界面动效（2026-11-21 加）。
     *
     * 远程桌面、录屏、老机器上动画会拖慢操作，而「这台机器跑不跑得动动画」没法自动判断
     *（帧率采样要在渲染时才有数，第一帧就已经在动了）。所以给一个直白的开关。
     *
     * **2026-11-22 起桌面端不再读它**（用户口径 m07326：「减少一些动画选项去除，保留
     * 简洁/完整模式」）：桌面端的动效只由 [uiMode] 决定 —— 简洁档不留过渡、完整档留，
     * 原先那格「少动一点」勾选框从设置页删掉了。字段留着是因为安卓端还在用
     *（它侧边那个开关直连这里），也免得旧 settings.json 掉一个键。
     */
    val reduceMotion: Boolean = false,
    /**
     * 关窗口时收进通知区（托盘）还是直接退出（2026-11-22 加，默认关）。
     *
     * 原来只要系统支持托盘就一律装上，用户点「×」以为退了，进程其实还在，
     * 后台的下载与游戏也还在跑——「以为关了其实没关」比「没法最小化到托盘」更让人难受，
     * 所以默认按「关了就是关了」来。打开这个开关之后才装托盘图标、才把「×」变成收起。
     *
     * 与 [reduceMotion] 一样是纯渲染/纯行为开关，不进 [normalize] 的白名单：
     * 加新布尔字段不该逼着旧配置文件跟着补一行。
     */
    val trayEnabled: Boolean = false,
    /**
     * 主页新闻卡片是否显示（2026-12-31 加，H20）。默认显示；关掉后卡片不画，也不联网拉取。
     */
    val showNews: Boolean = true,
    /**
     * 主页新闻卡片是否收起（2026-12-31 加，H20）。收起只留标题栏，状态持久化在这里。
     */
    val newsCollapsed: Boolean = false,
    /**
     * 新闻是否翻译成界面语言（2026-12-31 加，H15）。默认关：开了才会把公开新闻文本发给第三方翻译服务。
     */
    val translateNews: Boolean = false,
    /**
     * 翻译服务端点（2026-12-31 加，H15）；空串表示用内置的 MCIM 类默认端点。
     * 只认 http/https 完整地址，填歪了一律按空串处理（[Endpoints.normalizeBase]）。
     */
    val translateEndpoint: String = "",
    /**
     * 界面缩放百分比：80 ~ 150，100 = 不缩放（2026-12-02 加）。
     *
     * 为什么不是「字号大小」：只改字号会让卡片高度、按钮宽度、行间距全对不上，
     * 一屏里一半挤一半空。整棵树按同一比例缩（渲染层的 density 倍数），比例才是对的。
     *
     * 默认 100 而不是「跟随系统」：系统 DPI 由操作系统给，这一格只叠在它上面，
     * 100% 等于完全听系统的。
     *
     * 与 [trayEnabled] 不同，它**要**过 [normalize]：这一格是数字，手改 JSON 写成 400
     * 或 -5 会让整棵树缩到看不见，所以范围由 [UiScale.normalize] 夹住（0 与负数兜底成
     * 默认 100）。trayEnabled 那种布尔不需要这一道，认不出的值反序列化就会退默认。
     */
    val uiScalePercent: Int = UiScale.DEFAULT_PERCENT,
    /**
     * 界面字体：[UiFont.SYSTEM]（默认，跟随系统）或 [UiFont.BUILTIN]（内置思源黑体）。
     * 认不出的值（手改坏了、老版本没有这一项）一律退回跟随系统。
     */
    val uiFont: String = UiFont.SYSTEM,
    /**
     * 同时下几个文件；0 表示自适应。
     *
     * 只影响「一次装多少个文件并发下」，不影响单个文件内部的分段（那个上限是
     * [io.github.huang404yan.platypus.core.engine.download.HttpDownloader] 里写死的：
     * 实测国内镜像对多段并发 Range 不友好，开得越多越慢，所以不给用户调）。
     */
    val downloadConnections: Int = 0,
    /**
     * 允许同时跑几个长任务：一键安装、整合包导入、服务端安装各算一件。
     *
     * 1 = 排队（搬迁前的老行为），默认 3 = 三件事可以各跑各的。
     * 到上限时新任务被拒并提示一句，不会默默什么都不做 —— 老代码是静默 return，
     * 用户看到的只是按钮没反应。
     *
     * 上限只到 [MAX_PARALLEL_TASKS]：槽位按任务种类分，再多也没处放；
     * 而且同时往同一个游戏目录里写文件本来就不安全。
     */
    val parallelTasks: Int = DEFAULT_PARALLEL_TASKS,
    /**
     * 已经确认过「里面的开服脚本可以执行」的服务端目录（键是
     * [io.github.huang404yan.platypus.core.engine.server.ServerScriptConsent.keyOf]
     * 的规范化路径，2026-12-31 加）。
     *
     * 外来整合包自带的开服脚本点「开服」会被原样执行，每个目录第一次经界面启动前
     * 要弹一次确认；用户点过「确认并启动」的目录记进这一格，下次不再弹。键用规范化
     * 路径：同一目录换写法（反斜杠与 /、末尾斜杠）还是同一条；目录删掉重建（路径
     * 相同）也仍然算确认过——脚本是哪个文件都不变，重弹一次只添堵。老 settings.json
     * 没有这一格，反序列化取空列表，等于全部目录重新确认一次。
     */
    val confirmedServerDirs: List<String> = emptyList(),
    /**
     * 已经确认过「重装可以覆盖里面已有的服务端」的目录（键是
     * [io.github.huang404yan.platypus.core.engine.server.ServerScriptConsent.keyOf]
     * 的规范化路径，2027-01-01 加）。
     *
     * 「下载 → 服务端」往一个已有服务端文件的目录里再装，以前是直接覆盖写盘；
     * 现在第一次要先弹一次行内确认，点过「确认覆盖重装」的目录记进这一格，
     * 之后重装不再弹 —— 重装更新是常态，不该每趟都拦。与 [confirmedServerDirs]
     * 分开记：那边确认的是「这个目录的脚本可以执行」，这边是「这个目录可以覆盖」，
     * 混用一格会让一边的确认把另一边的安全确认也一并跳过去。
     */
    val confirmedServerInstallDirs: List<String> = emptyList(),
    val topBarBrandOpen: Boolean = true,
    val topBarVersionOpen: Boolean = true,
    val topBarShowLabels: Boolean = true,
    /** 最近一次写盘时间（毫秒）；0 表示还没写过。 */
    val updatedAt: Long = 0L,
) {
    companion object {
        /** 与官方启动器离线模式的习惯一致；3 位是 Minecraft 用户名的最小长度。 */
        const val DEFAULT_OFFLINE_USERNAME: String = "Dev"

        /** Minecraft 用户名的长度限制（含）。 */
        const val MIN_USERNAME_LENGTH = 3
        const val MAX_USERNAME_LENGTH = 16

        /** 同时跑几个长任务的默认值：一键安装 / 整合包导入 / 服务端安装各占一件。 */
        const val DEFAULT_PARALLEL_TASKS = 3
        const val MIN_PARALLEL_TASKS = 1
        const val MAX_PARALLEL_TASKS = 4

        /**
         * 把并发任务数收敛到合法范围。
         *
         * 0 与负数当作默认值：手改文件写坏、或旧配置文件里根本没有这一格时，
         * 都要落到「能同时做三件事」上，而不是变成 0 件（那样什么按钮都点不动）。
         */
        fun normalizeParallelTasks(raw: Int): Int =
            if (raw <= 0) DEFAULT_PARALLEL_TASKS else raw.coerceIn(MIN_PARALLEL_TASKS, MAX_PARALLEL_TASKS)

        /** 把设置收敛到合法范围：内存夹到区间、用户名去空白、空名回退默认值。 */
        fun normalize(raw: LauncherSettings): LauncherSettings = raw.copy(
            offlineUsername = normalizeOfflineUsername(raw.offlineUsername),
            offlineUuid = OfflineProfile.normalizeUuid(raw.offlineUuid) ?: raw.offlineUuid.trim(),
            defaultGameRoot = raw.defaultGameRoot.trim().trim('"'),
            defaultMemoryMb = Instance.clampMemoryMb(raw.defaultMemoryMb),
            gameLanguage = raw.gameLanguage.trim().lowercase(),
            activeAccountUuid = raw.activeAccountUuid.trim(),
            microsoftClientId = raw.microsoftClientId.trim().trim('"').trim(),
            theme = raw.theme.trim().lowercase(),
            uiMode = raw.uiMode.trim().lowercase(),
            launcherLanguage = raw.launcherLanguage.trim().lowercase(),
            downloadSource = raw.downloadSource.trim().lowercase(),
            downloadConnections = DownloadPreference.normalizeConnections(raw.downloadConnections),
            parallelTasks = normalizeParallelTasks(raw.parallelTasks),
            uiScalePercent = UiScale.normalize(raw.uiScalePercent),
            uiFont = UiFont.normalize(raw.uiFont),
            serverBase = Endpoints.normalizeBase(raw.serverBase),
            translateEndpoint = Endpoints.normalizeBase(raw.translateEndpoint),
            curseForgeApiKey = raw.curseForgeApiKey.trim().trim('"').trim(),
            lastInstanceKey = raw.lastInstanceKey.trim(),
            // 负数一律当没走过：时间戳只可能从 0 往上长，负值是手改文件或写坏的结果。
            firstRunAt = raw.firstRunAt.coerceAtLeast(0L),
            androidGuideAt = raw.androidGuideAt.coerceAtLeast(0L),
            autoBackupHours = raw.autoBackupHours.coerceIn(
                AutoBackupPolicy.INTERVAL_RANGE.first,
                AutoBackupPolicy.INTERVAL_RANGE.last,
            ),
            autoBackupKeep = raw.autoBackupKeep.coerceIn(
                AutoBackupPolicy.KEEP_RANGE.first,
                AutoBackupPolicy.KEEP_RANGE.last,
            ),
        )

        /** 设置里的三格合成自动备份策略，界面与启动页都从这一处取。 */
        fun policyOf(settings: LauncherSettings): AutoBackupPolicy = AutoBackupPolicy.of(
            enabled = settings.autoBackupEnabled,
            intervalHours = settings.autoBackupHours,
            keep = settings.autoBackupKeep,
        )
    }
}

/** 用户名去首尾空白；空串回退默认名，避免存下去一个空名字。 */
fun normalizeOfflineUsername(raw: String): String =
    raw.trim().ifBlank { LauncherSettings.DEFAULT_OFFLINE_USERNAME }

/**
 * 校验离线用户名，合法返回 null，不合法返回一句给用户看的原因。
 *
 * 规则照抄 Minecraft 正版名：3–16 位，只允许英文字母、数字和下划线。
 * 校验失败不阻止保存（离线模式实际比这宽松），只是让界面能提前提醒一句，
 * 免得用户带着一个带空格的名字进游戏、然后在服务器上被踢。
 */
fun usernameProblem(raw: String, strings: UiStrings = UiStringsZhCn): String? {
    val name = raw.trim()
    if (name.isEmpty()) return strings.usernameEmpty
    if (name.length < LauncherSettings.MIN_USERNAME_LENGTH || name.length > LauncherSettings.MAX_USERNAME_LENGTH) {
        return strings.usernameLength(
            LauncherSettings.MIN_USERNAME_LENGTH,
            LauncherSettings.MAX_USERNAME_LENGTH,
            name.length,
        )
    }
    val bad = name.firstOrNull { !it.isAsciiLetterOrDigit() && it != '_' }
    if (bad != null) return strings.usernameBadChar(bad.toString())
    return null
}

private fun Char.isAsciiLetterOrDigit(): Boolean =
    (this in 'a'..'z') || (this in 'A'..'Z') || (this in '0'..'9')

/** 设置的读写。实现自己保证并发安全与「写坏不炸」。 */
interface SettingsRepository {
    suspend fun load(): LauncherSettings
    suspend fun save(settings: LauncherSettings): LauncherSettings

    /**
     * 写设置，并说明「用户手填的那几格」该怎么处置。
     *
     * 应用 ID、服务地址、CurseForge Key 只能由用户填出来，程序变不出新值。而写设置的
     * 地方有一大把（配置页保存、切账号、换配色、换模式、换下载源），任何一处拿着一份
     * 不完整的设置写盘，这三格就永久变成空串了 —— 用户得重新申请一遍、重新找一遍地址。
     *
     * 默认实现退回 [save]（= 不特殊处理），这样只关心读写的实现（测试用的假仓库、
     * 冒烟脚本）不用跟着改；[JsonSettingsRepository] 覆写它来真正护住那三格。
     *
     * @param keepUserFilled true（默认）= 传进来的为空而盘上有值时留盘上的；
     *   false = 原样写，用于用户在界面上亲手清空的场景。
     */
    suspend fun save(settings: LauncherSettings, keepUserFilled: Boolean): LauncherSettings =
        save(settings)

    /**
     * 读-改-写一次完成：调用方只说「改哪一格」，其余字段原样留着。
     *
     * 存在的理由是「补全字段」这件事不该由每个调用点各抄一遍。[LauncherSettings] 现在有
     * 二十多个字段，而写设置的地方（配置页保存、切账号、存 Client ID、换配色、换界面模式、
     * 换托盘开关、换下载源、调连接数、存 CurseForge Key、存服务地址）每一处都曾手写一份
     * `copy(十几个字段)`。列表漏一个，那个字段就被冲回默认值 —— 托盘开关那批就是这样：
     * 十处 copy 里漏一处，点别的即时开关就会把托盘设置冲回「关」。
     *
     * 换成这个之后，调用点只表达它真正关心的一件事：
     *
     * ```
     * repository.edit { it.copy(trayEnabled = picked) }
     * ```
     *
     * 默认实现退回 [load] + [save]（测试用的假仓库不用改）；[JsonSettingsRepository] 覆写成
     * 在同一把锁里完成 —— 默认实现要加两次锁，中间能被另一处写盘插队，那次插队就被吞了。
     *
     * @param keepUserFilled 同 [save] 的同名参数。[JsonSettingsRepository] 默认护住用户手填的
     *   凭据三格；用户亲手清空时要传 false，否则盘上的旧值会把空串顶回来。
     */
    suspend fun edit(
        keepUserFilled: Boolean = true,
        block: (LauncherSettings) -> LauncherSettings,
    ): LauncherSettings {
        val current = load()
        return save(block(current), keepUserFilled)
    }
}
