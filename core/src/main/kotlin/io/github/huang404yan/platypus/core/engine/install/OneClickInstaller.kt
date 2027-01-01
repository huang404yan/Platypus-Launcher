package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceAllocator
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.loader.FabricMeta
import io.github.huang404yan.platypus.core.engine.loader.ForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.LegacyFabricMeta
import io.github.huang404yan.platypus.core.engine.loader.NeoForgeMeta
import io.github.huang404yan.platypus.core.engine.loader.QuiltMeta
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.runtime.findPreferredJava
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** 一键装的分步状态；界面按这个顺序显示每一格的结果。 */
enum class InstallStep {
    IDLE,
    PLANNING,
    DOWNLOADING,
    JAVA_CHECK,
    JAVA_INSTALL,
    LOADER_INSTALL,
    REGISTERING,
    DONE,
    ;

    /** 界面上的步骤名；枚举值本身要进日志与 [FailureReason.stage]，不跟语言走。 */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
        IDLE -> strings[UiText.INSTANCE_STEP_IDLE]
        PLANNING -> strings[UiText.INSTANCE_STEP_PLANNING]
        DOWNLOADING -> strings[UiText.INSTANCE_STEP_DOWNLOADING]
        JAVA_CHECK -> strings[UiText.INSTANCE_STEP_JAVA_CHECK]
        JAVA_INSTALL -> strings[UiText.INSTANCE_STEP_JAVA_INSTALL]
        LOADER_INSTALL -> strings[UiText.INSTANCE_STEP_LOADER]
        REGISTERING -> strings[UiText.INSTANCE_STEP_REGISTERING]
        DONE -> strings[UiText.INSTANCE_STEP_DONE]
    }

    companion object {
        /**
         * 按 [name] 反查一步。
         *
         * [FailureReason.stage] 存的是 [name]，界面把失败原因画出来之后还要知道
         * 该在哪一格打红勾，所以这里必须有条反向路。认不出来就返回 null ——
         * 那说明 stage 不是这一步写的（比如外层更早的失败），界面按「没定位到」处理。
         */
        fun fromName(name: String): InstallStep? = entries.firstOrNull { it.name == name }
    }
}

/** 一次步骤回调：step 是当前步骤，detail 是给人看的一句话，done/total 用于进度条。 */
data class StepProgress(
    val step: InstallStep,
    val detail: String = "",
    val done: Long = 0L,
    val total: Long = 0L,
    /**
     * [total] 是否覆盖了这一步的全部工作。
     *
     * 下载阶段若有条目体积未知（没有 size 也没有 sha1 可推算），分母就少了那几项，
     * 百分比会虚高、看着「早该下完却停在 99%」。这种时候界面该只显示文件数，不显示进度条。
     */
    val totalReliable: Boolean = true,
    /**
     * 下载阶段现在实际在跟哪个地址说话（主地址，或失败后退到的镜像）。
     *
     * 候选表由下载源偏好排出来，但「偏好」和「实际」经常不是一回事：镜像挂了就会退到官方源，
     * 界面把实际地址显示出来，用户才看得见「速度掉下来是因为换源了」。
     */
    val activeUrl: String = "",
    /** 最后一次真正收到字节的时刻；0 表示这一步还没开始收数据。 */
    val lastByteAtMillis: Long = 0L,
) {
    val fraction: Float
        get() = if (total <= 0L) 0f else (done.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
}

/** 一键装的最终产物。 */
data class InstallOutcome(
    val instance: Instance,
    val versionId: String,
    val java: JavaRuntime,
    /** true 表示这次真的从 Mojang 下了一个运行时，false 表示本机已有精确主版本。 */
    val javaInstalled: Boolean,
    val downloadReport: DownloadReport,
    val elapsedMs: Long,
    /** 装了加载器时的 Fabric 安装结果；原版安装为 null。 */
    val fabric: FabricInstallResult? = null,
    /** 装了加载器时的 Forge 安装结果；原版安装为 null。 */
    val forge: ForgeInstallResult? = null,
    /** 装了加载器时的 NeoForge 安装结果；原版安装为 null。 */
    val neoforge: NeoForgeInstallResult? = null,
    /** 装了加载器时的 Quilt 安装结果；原版安装为 null。 */
    val quilt: QuiltInstallResult? = null,
    /** 装了加载器时的 Legacy Fabric 安装结果；原版安装为 null。 */
    val legacyFabric: LegacyFabricInstallResult? = null,
)

/**
 * 要顺带装的加载器。
 *
 * 安装顺序（原版 → 补 Java → 加载器 → 登记）对两种加载器都一样：先有原版文件，
 * 加载器才能以 inheritsFrom 叠在它上面。差别只在实现方式：Fabric 是拉一份 profile json
 * 再下几个库；Forge 要跑官方 installer（所以它必须排在补 Java 之后——得有个能用的 java 进程）。
 */
sealed interface LoaderChoice {
    /** 只装原版，不加加载器。 */
    data object Vanilla : LoaderChoice

    /** Fabric；loaderVersion 留空表示装最新的 stable。 */
    data class Fabric(val loaderVersion: String? = null) : LoaderChoice

    /** Forge；forgeVersion 留空表示装 recommended（没有推荐就取 latest）。 */
    data class Forge(val forgeVersion: String? = null) : LoaderChoice

    /**
     * NeoForge；neoforgeVersion 留空表示按游戏版本从清单里挑（优先稳定版）。
     *
     * NeoForge 是 Forge 分家后的新线，安装方式与 Forge 一样跑官方 installer，
     * 但版本号体系完全不同（没有 1.20.1-47.4.0 这种带原版号的坐标），
     * 细节见 [NeoForgeInstaller] 的类注释。
     */
    data class NeoForge(val neoforgeVersion: String? = null) : LoaderChoice

    /**
     * Quilt；loaderVersion 留空表示装最新稳定版（清单里没有 stable 标记，按版本号自己挑）。
     *
     * Quilt 走的是 meta.quiltmc.org 的 profile json，和 Fabric 一样是「原版之上叠一层」，
     * 不需要跑 java 安装器 —— 它的库清单里连 sha1 都没给，只给了 name + url，
     * 所以下载完必须自己补校验和，见 [QuiltInstaller]。
     */
    data class Quilt(val loaderVersion: String? = null) : LoaderChoice

    /**
     * Legacy Fabric；loaderVersion 留空表示装最新稳定版。
     *
     * 与 Fabric 同一套机制（拉 profile json 叠在原版上），差别全在元数据与仓库地址：
     * 版本清单在 meta.legacyfabric.net，intermediary 的 maven group 是 net.legacyfabric。
     * 它最高只到 1.13.2，再往后的版本没有。
     */
    data class LegacyFabric(val loaderVersion: String? = null) : LoaderChoice
}

/**
 * 「选版本 → 下载 → 补 Java → 建实例」的一条龙。
 *
 * 每一步失败都折成 [Outcome.Failed]，[FailureReason.stage] 直接用 [InstallStep.label]，
 * 界面拿 [InstallStep.fromLabel] 反查就能知道在哪一格打红勾；取消走 [Outcome.Cancelled]，
 * 与「失败」分开（取消不该在界面上留一条红字）。
 * 下载与解压都在调用方给的后台调度器上跑（本函数本身是 suspend 的，直接写状态即可）。
 */
object OneClickInstaller {

    suspend fun install(
        gameDir: FsPath,
        versionId: String,
        javaRuntimes: JavaRuntimeService,
        instances: InstanceRepository,
        manifest: VersionManifest? = null,
        memoryMb: Int = Instance.DEFAULT_MEMORY_MB,
        /** 自定义实例名；留空或全空白时退回版本号，保证老调用方行为不变。 */
        instanceName: String? = null,
        /** 要装的加载器；null 表示只装原版（老行为）。 */
        loader: LoaderChoice? = null,
        /**
         * 目标版本目录已经存在时，是否复制一份新的再登记。
         *
         * 整合包导入必须传 true：同一个 (游戏版本, 加载器) 再来一次时，旧行为会把新包
         * 装进同一个目录，两个包的 mods/、saves/ 挤在一起，表现为「后导入的覆盖前面的」
         * 或「导入完只剩一条实例」。复制只带版本壳（json + client jar），不带任何游戏数据，
         * 所以新实例一开始是干净的。见 [InstanceAllocator]。
         *
         * 默认 false 保持老调用方（新建实例、一条龙下载）的行为不变。
         */
        duplicateIfExists: Boolean = false,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onProgress: (StepProgress) -> Unit = {},
    ): Outcome<InstallOutcome> {
        val scope = InstallScope()
        return withContext(Dispatchers.IO + scope) {
        // 装的过程中版本目录会陆续冒出半成品 json（原版一次、加载器一次），
        // 扫描器只看 json 在不在，于是装到一半的目录会先一步出现在实例列表里。
        // 整个安装期间给原版目录挂「正在装」标记（加载器目录由各自 installer 自己挂），
        // 装完、失败、取消都在 finally 里撤掉。
        var vanillaDir: FsPath? = null
        // 复制出来的新目录也要在 finally 里撤标记，否则登记失败会把新实例挡在列表外 6 小时。
        var copiedDir: FsPath? = null
        // 哪些版本目录是「本来就在的」。装失败时只删本次新建的，老目录里可能有用户的存档、
        // 配置和手动塞进去的模组，绝不能连坐。这个集合还有第二个用处：导入整合包时
        // 目标还落在老目录上就说明同游戏版本、同加载器装过一次，要复制一份新的再登记
        // （四个加载器算出来的 id 是定死的），见下面 ⑤ 与参数 duplicateIfExists。
        var preexistingVersionIds: Set<String> = emptySet()
        // 装成功才置 true。失败与取消都走 finally 里那条清理。
        var finished = false
        // 成功时真正要保留的目录：登记的成品目录；带加载器时还要保留原版继承目录。
        // 仅作为复制来源的旧目录不在其中，避免失败创建者的遗留目录被永久保留。
        var successfulDirs: List<FsPath> = emptyList()
        try {
            val startedAt = System.currentTimeMillis()
            preexistingVersionIds = LocalFiles
                .childrenOrEmpty(gameDir.child(InstanceLayouts.VERSIONS_DIR_NAME))
                .filter { LocalFiles.isDirectory(it) }
                .map { it.name }
                .toSet()

            // ① 解析版本元数据（会把 <game>/versions/<id>/<id>.json 写盘）
            onProgress(StepProgress(InstallStep.PLANNING, strings.oneClickParsingMeta(versionId)))
            val plan = try {
                // 同一版本号的 plan 写同一个版本 json，按版本目录串行；不同版本照常并行。
                withPlanLock(gameDir, versionId) {
                    VanillaInstaller.plan(
                        gameDir = gameDir,
                        versionId = versionId,
                        manifest = manifest,
                        markInstalling = true,
                        preferences = preferences,
                        onVersionDir = { scope.claimOrUse(it) },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withContext failed(
                    InstallStep.PLANNING,
                    strings.oneClickMetaFailed(describe(e, strings)),
                    e,
                )
            }

            // plan 已经把版本 json 写进这个目录，标记也一起打上了（markInstalling = true）。
            vanillaDir = DownloadPlanner.versionDir(gameDir, plan.versionId)

            // ①½ 加载器认不认这个游戏版本。放在下载之前：上游对没有的版本回的是 400 空数组
            // 或 404，而 fetchText 只认 2xx、会把它们当成网络失败，用户就去换下载源白折腾了。
            // 这时候只写了一个版本 json，失败后 finally 会把整个目录清掉，不留半成品。
            if (loader != null) {
                val blocked = LoaderPreflight.of(loader, plan.gameVersion, strings)
                if (blocked != null) {
                    return@withContext failed(
                        InstallStep.LOADER_INSTALL,
                        blocked.title + "：" + blocked.reason,
                        hint = blocked.advice,
                    )
                }
            }

            // ② 下载客户端 / 库 / 资源
            onProgress(
                StepProgress(
                    InstallStep.DOWNLOADING,
                    strings.oneClickPlanFiles(plan.totalFiles),
                    done = 0L,
                    total = plan.totalBytes,
                ),
            )
            val report = try {
                VanillaInstaller.download(plan.items, preferences = preferences) { snapshot ->
                    // 续传过的文件单独说一句，用户才知道不是从头再下一遍。
                    val resumed = if (snapshot.resumedFiles > 0) {
                        strings.oneClickResumed(snapshot.resumedFiles, snapshot.resumedBytes / 1024L / 1024L)
                    } else {
                        ""
                    }
                    // 还没从网络读到第一个字节：这段时间在核对盘上已有的文件（逐个 sha1），
                    // 界面只写「已完成 N / M 个文件」看着像卡住 —— 这一阶段明说在扫描。
                    val detail = if (snapshot.lastByteAtMillis == 0L) {
                        strings.oneClickScanningExisting(snapshot.completedFiles, snapshot.totalFiles)
                    } else {
                        strings.oneClickDownloadProgress(snapshot.completedFiles, snapshot.totalFiles) + resumed
                    }
                    onProgress(
                        StepProgress(
                            InstallStep.DOWNLOADING,
                            detail,
                            done = snapshot.completedBytes,
                            total = snapshot.totalBytes,
                            // 有体积未知的文件时分母不全，界面改用文件数而不是百分比
                            totalReliable = snapshot.fractionReliable,
                            activeUrl = snapshot.activeUrl,
                            lastByteAtMillis = snapshot.lastByteAtMillis,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withContext failed(
                    InstallStep.DOWNLOADING,
                    strings.oneClickDownloadInterrupted(describe(e, strings)),
                    e,
                    hint = strings.oneClickDownloadInterruptedHint,
                )
            }
            if (!report.ok) {
                return@withContext failed(
                    InstallStep.DOWNLOADING,
                    strings.oneClickDownloadFailures(
                        report.failures.size,
                        DownloadFailureText.describe(
                            report.failures,
                            DownloadFailureText.INSTALL_MAX_LISTED,
                            strings,
                        ),
                    ),
                    hint = DownloadFailureText.hintFor(report.failures, strings),
                )
            }

            // ③ Java：先看本机有没有精确主版本，没有就按版本 json 的 javaVersion.component 现下
            val requiredMajor = plan.javaMajorVersion
            onProgress(StepProgress(InstallStep.JAVA_CHECK, strings.oneClickJavaNeeded(requiredMajor)))
            val local = try {
                javaRuntimes.detect()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withContext failed(InstallStep.JAVA_CHECK, strings.oneClickJavaProbeFailed(describe(e, strings)), e)
            }
            val existing = local.findPreferredJava(requiredMajor)
            val javaInstalled = existing == null
            val java = if (existing != null) {
                existing
            } else {
                onProgress(
                    StepProgress(
                        InstallStep.JAVA_INSTALL,
                        strings.oneClickJavaMissing(requiredMajor, plan.javaComponent),
                        total = 100L,
                    ),
                )
                when (
                    val done = javaRuntimes.ensureRuntime(requiredMajor, plan.javaComponent, strings) { fraction ->
                        onProgress(
                            StepProgress(
                                InstallStep.JAVA_INSTALL,
                                strings.oneClickJavaDownloading(requiredMajor),
                                done = (fraction * 100f).toLong(),
                                total = 100L,
                            ),
                        )
                    }
                ) {
                    is Outcome.Ok -> done.value
                    is Outcome.Failed -> return@withContext failed(
                        InstallStep.JAVA_INSTALL,
                        done.reason.message,
                        done.reason.cause,
                        done.reason.hint,
                    )
                    Outcome.Cancelled -> return@withContext Outcome.Cancelled
                }
            }

            // ④ 加载器：原版文件已经就位，Fabric 只是在它上面叠一层 inheritsFrom
            var effectiveVersionId = plan.versionId
            var fabric: FabricInstallResult? = null
            if (loader is LoaderChoice.Fabric) {
                val wanted = loader.loaderVersion?.trim().orEmpty()
                onProgress(
                    StepProgress(
                        InstallStep.LOADER_INSTALL,
                        if (wanted.isEmpty()) strings[UiText.STEP_LOADER_LOOKUP_FABRIC] else strings.stepLoaderInstall("Fabric", wanted),
                    ),
                )
                when (
                    val done = withLoaderLock(gameDir, "fabric", plan.versionId) {
                        FabricInstaller.install(
                            gameRoot = gameDir,
                            vanillaVersion = plan.versionId,
                            loaderVersion = wanted.takeIf { it.isNotEmpty() },
                            preferences = preferences,
                            onVersionDir = { scope.claimOrUse(it) },
                        ) { p ->
                            onProgress(
                                StepProgress(
                                    InstallStep.LOADER_INSTALL,
                                    strings.stepDetailLine(p.step.labelOf(strings), p.detail),
                                    done = p.done,
                                    total = p.total,
                                ),
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> fabric = done.value
                    is Outcome.Failed -> return@withContext failed(
                        InstallStep.LOADER_INSTALL,
                        strings.loaderFailedLine("Fabric", FabricStep.fromName(done.reason.stage)?.labelOf(strings) ?: done.reason.stage, done.reason.message),
                        done.reason.cause,
                    )
                    Outcome.Cancelled -> throw CancellationException(strings.oneClickCancelled("Fabric"))
                }
                effectiveVersionId = fabric.versionId
            }
            var forge: ForgeInstallResult? = null
            if (loader is LoaderChoice.Forge) {
                val wanted = loader.forgeVersion?.trim().orEmpty()
                onProgress(
                    StepProgress(
                        InstallStep.LOADER_INSTALL,
                        if (wanted.isEmpty()) strings[UiText.STEP_LOADER_LOOKUP_FORGE] else strings.stepLoaderInstall("Forge", wanted),
                    ),
                )
                // 用刚确定下来的那个 java 跑安装器：老版本 Forge（1.16 及以前）只认 Java 8，
                // 直接拿本机默认 java 常常跑不起来，而这里拿的正是这个游戏版本要求的精确主版本。
                when (
                    val done = withLoaderLock(gameDir, "forge", plan.versionId) {
                        ForgeInstaller.install(
                            gameRoot = gameDir,
                            vanillaVersion = plan.versionId,
                            javaPath = java.path,
                            forgeVersion = wanted.takeIf { it.isNotEmpty() },
                            strings = strings,
                            preferences = preferences,
                            onVersionDir = { scope.claimOrUse(it) },
                        ) { p ->
                            onProgress(
                                StepProgress(
                                    InstallStep.LOADER_INSTALL,
                                    strings.stepDetailLine(p.step.labelOf(strings), p.detail),
                                    done = p.done,
                                    total = p.total,
                                    // 安装器跑起来那段只有行数没有总量：别让界面画一个永远 0% 的实进度条
                                    totalReliable = p.total > 0L,
                                ),
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> forge = done.value
                    is Outcome.Failed -> return@withContext failed(
                        InstallStep.LOADER_INSTALL,
                        strings.loaderFailedLine("Forge", ForgeStep.fromName(done.reason.stage)?.labelOf(strings) ?: done.reason.stage, done.reason.message),
                        done.reason.cause,
                    )
                    Outcome.Cancelled -> throw CancellationException(strings.oneClickCancelled("Forge"))
                }
                effectiveVersionId = forge.versionId
            }
            var neoforge: NeoForgeInstallResult? = null
            if (loader is LoaderChoice.NeoForge) {
                val wanted = loader.neoforgeVersion?.trim().orEmpty()
                onProgress(
                    StepProgress(
                        InstallStep.LOADER_INSTALL,
                        if (wanted.isEmpty()) strings.stepNeoForgeLookup(plan.gameVersion) else strings.stepLoaderInstall("NeoForge", wanted),
                    ),
                )
                // 与 Forge 同理，用这个游戏版本要求的精确主版本来跑安装器。
                // NeoForge 的 installer 会在跑之前复核 jar 内 inheritsFrom，装错版本会被拦下。
                when (
                    val done = withLoaderLock(gameDir, "neoforge", plan.versionId) {
                        NeoForgeInstaller.install(
                            gameRoot = gameDir,
                            vanillaVersion = plan.versionId,
                            javaPath = java.path,
                            neoforgeVersion = wanted.takeIf { it.isNotEmpty() },
                            strings = strings,
                            preferences = preferences,
                            onVersionDir = { scope.claimOrUse(it) },
                        ) { p ->
                            onProgress(
                                StepProgress(
                                    InstallStep.LOADER_INSTALL,
                                    strings.stepDetailLine(p.step.labelOf(strings), p.detail),
                                    done = p.done,
                                    total = p.total,
                                    totalReliable = p.total > 0L,
                                ),
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> neoforge = done.value
                    is Outcome.Failed -> return@withContext failed(
                        InstallStep.LOADER_INSTALL,
                        strings.loaderFailedLine("NeoForge", NeoForgeStep.fromName(done.reason.stage)?.labelOf(strings) ?: done.reason.stage, done.reason.message),
                        done.reason.cause,
                    )
                    Outcome.Cancelled -> throw CancellationException(strings.oneClickCancelled("NeoForge"))
                }
                effectiveVersionId = neoforge.versionId
            }

            var quilt: QuiltInstallResult? = null
            if (loader is LoaderChoice.Quilt) {
                val wanted = loader.loaderVersion?.trim().orEmpty()
                onProgress(
                    StepProgress(
                        InstallStep.LOADER_INSTALL,
                        if (wanted.isEmpty()) strings[UiText.STEP_LOADER_LOOKUP_QUILT] else strings.stepLoaderInstall("Quilt", wanted),
                    ),
                )
                // Quilt 与 Fabric 同理，不跑安装器进程：拉 profile json 写完就是叠好了。
                when (
                    val done = withLoaderLock(gameDir, "quilt", plan.versionId) {
                        QuiltInstaller.install(
                            gameRoot = gameDir,
                            vanillaVersion = plan.versionId,
                            loaderVersion = wanted.takeIf { it.isNotEmpty() },
                            preferences = preferences,
                            onVersionDir = { scope.claimOrUse(it) },
                        ) { p ->
                            onProgress(
                                StepProgress(
                                    InstallStep.LOADER_INSTALL,
                                    strings.stepDetailLine(p.step.labelOf(strings), p.detail),
                                    done = p.done,
                                    total = p.total,
                                    totalReliable = p.total > 0L,
                                ),
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> quilt = done.value
                    is Outcome.Failed -> return@withContext failed(
                        InstallStep.LOADER_INSTALL,
                        strings.loaderFailedLine("Quilt", QuiltStep.fromName(done.reason.stage)?.labelOf(strings) ?: done.reason.stage, done.reason.message),
                        done.reason.cause,
                    )
                    Outcome.Cancelled -> throw CancellationException(strings.oneClickCancelled("Quilt"))
                }
                effectiveVersionId = quilt.versionId
            }

            var legacyFabric: LegacyFabricInstallResult? = null
            if (loader is LoaderChoice.LegacyFabric) {
                val wanted = loader.loaderVersion?.trim().orEmpty()
                onProgress(
                    StepProgress(
                        InstallStep.LOADER_INSTALL,
                        if (wanted.isEmpty()) strings[UiText.STEP_LOADER_LOOKUP_LEGACY_FABRIC] else strings.stepLoaderInstall("Legacy Fabric", wanted),
                    ),
                )
                // 与 Fabric / Quilt 同理，不跑安装器进程：拉 profile json 写完就是叠好了。
                when (
                    val done = withLoaderLock(gameDir, "legacyfabric", plan.versionId) {
                        LegacyFabricInstaller.install(
                            gameRoot = gameDir,
                            vanillaVersion = plan.versionId,
                            loaderVersion = wanted.takeIf { it.isNotEmpty() },
                            preferences = preferences,
                            onVersionDir = { scope.claimOrUse(it) },
                        ) { p ->
                            onProgress(
                                StepProgress(
                                    InstallStep.LOADER_INSTALL,
                                    strings.stepDetailLine(p.step.labelOf(strings), p.detail),
                                    done = p.done,
                                    total = p.total,
                                    totalReliable = p.total > 0L,
                                ),
                            )
                        }
                    }
                ) {
                    is Outcome.Ok -> legacyFabric = done.value
                    is Outcome.Failed -> return@withContext failed(
                        InstallStep.LOADER_INSTALL,
                        strings.loaderFailedLine("Legacy Fabric", LegacyFabricStep.fromName(done.reason.stage)?.labelOf(strings) ?: done.reason.stage, done.reason.message),
                        done.reason.cause,
                    )
                    Outcome.Cancelled -> throw CancellationException(strings.oneClickCancelled("Legacy Fabric"))
                }
                effectiveVersionId = legacyFabric.versionId
            }

            // ⑤ 已经装过同游戏版本、同加载器 → 复制一份新目录，别把新导入的包塞进老实例里。
            // 触发条件是「装完之后落地目录本来就在」：四个加载器算出来的版本 id 是定死的
            // （1.20.1-fabric-0.16.14 之类），所以重复安装必然撞同一个目录。
            // 该不该复制、复制成什么名字，全交给 InstanceAllocator；这里只负责把
            // 「动手之前它在不在」告诉它 —— 装的过程中 json 是自己写进去的，
            // 这时候再去问磁盘，答案永远是「在」，等于每次安装都白复制一份。
            var copyIndex: Int? = null
            if (duplicateIfExists) {
                val desiredDir = DownloadPlanner.versionDir(gameDir, effectiveVersionId)
                // 归属为准：只有本任务真正创建的目录才算「这次装出来的」；装前就有的、或是别的
                // 并发任务先建出来的目录都视为已被占用，交给 allocate 复制成新目录，避免互相覆盖。
                val ownedByThisInstall = scope.owns(desiredDir)
                if (effectiveVersionId in preexistingVersionIds || !ownedByThisInstall) {
                    onProgress(StepProgress(InstallStep.REGISTERING, strings.oneClickDuplicateCopying))
                }
                val allocation = try {
                    InstanceAllocator.allocate(
                        gameRoot = gameDir,
                        desiredId = effectiveVersionId,
                        keepExisting = true,
                        existedBefore = !ownedByThisInstall,
                        strings = strings,
                        onCopyDirChosen = { scope.claimCreated(it) },
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext failed(InstallStep.REGISTERING, strings.oneClickCopyFailed(describe(e, strings)), e)
                }
                if (allocation.copied) {
                    val newId = allocation.versionId
                    val copyDir = allocation.dir
                    copiedDir = copyDir
                    // 复制出来的目录已经带着 <id>.json，扫描器会立刻把它当成一个现成实例。
                    // 登记完成前先挂「正在装」标记挡住它，写完登记再撤。
                    InstallMark.mark(copyDir)
                    val oldId = effectiveVersionId
                    effectiveVersionId = newId
                    copyIndex = allocation.copyIndex
                    // 四个加载器结果里都存着旧目录的绝对路径，界面和 E2E 会打印它们，
                    // 复制之后这些路径已经过期了，一起指到新目录，免得日志与现场对不上。
                    val newJson = copyDir.child(newId + ".json")
                    fabric = fabric?.copy(versionId = newId, jsonFile = newJson)
                    forge = forge?.copy(versionId = newId, jsonFile = newJson)
                    neoforge = neoforge?.copy(versionId = newId, jsonFile = newJson)
                    quilt = quilt?.copy(versionId = newId, jsonFile = newJson)
                    legacyFabric = legacyFabric?.copy(versionId = newId, jsonFile = newJson)
                    onProgress(StepProgress(InstallStep.REGISTERING, strings.oneClickCopiedFrom(oldId, newId)))
                }
            }

            // ⑥ 登记实例
            onProgress(StepProgress(InstallStep.REGISTERING, strings.oneClickRegistering))
            val loaderVersion = fabric?.loaderVersion ?: forge?.forgeVersion ?: neoforge?.neoforgeVersion
                ?: quilt?.loaderVersion ?: legacyFabric?.loaderVersion
            val loaderKind = when {
                fabric != null -> LoaderKind.FABRIC
                forge != null -> LoaderKind.FORGE
                neoforge != null -> LoaderKind.NEOFORGE
                quilt != null -> LoaderKind.QUILT
                legacyFabric != null -> LoaderKind.LEGACY_FABRIC
                else -> LoaderKind.VANILLA
            }
            val baseName = when {
                fabric != null -> FabricMeta.displayName(plan.gameVersion, fabric.loaderVersion)
                forge != null -> ForgeMeta.displayName(plan.gameVersion, forge.forgeVersion)
                // NeoForge 的版本号自身就带着 MC 版本语义，不再重复原版号
                neoforge != null -> NeoForgeMeta.displayName(neoforge.neoforgeVersion)
                quilt != null -> QuiltMeta.displayName(plan.gameVersion, quilt.loaderVersion)
                legacyFabric != null ->
                    LegacyFabricMeta.displayName(plan.gameVersion, legacyFabric.loaderVersion)
                else -> plan.versionId
            }
            // 复制出来的第二份实例要跟第一份在列表里区分得开：名字后加 (2)、(3)…
            // 用户自己起了名字也加后缀 —— 两个实例叫同一个名字在列表里同样分不清。
            val copySuffixText = copyIndex?.let { " (" + it + ")" }.orEmpty()
            val customName = instanceName?.trim()?.takeIf { it.isNotEmpty() }
            val displayName = (customName ?: baseName) + copySuffixText
            val instance = Instance(
                id = effectiveVersionId,
                name = displayName,
                gameVersion = plan.gameVersion,
                loader = loaderKind,
                loaderVersion = loaderVersion,
                directory = DownloadPlanner.versionDir(gameDir, effectiveVersionId).text,
                javaPath = java.path,
                memoryMb = Instance.clampMemoryMb(memoryMb),
                registered = true,
                // 新装的实例跟着设置里的「新建实例默认隔离」走，见 Instance.isolatedFollowsDefault。
                isolatedFollowsDefault = true,
            )
            try {
                instances.save(instance)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withContext failed(
                    InstallStep.REGISTERING,
                    strings.oneClickRegisterFailed(describe(e, strings)),
                    e,
                    hint = strings.oneClickRegisterFailedHint,
                )
            }

            onProgress(StepProgress(InstallStep.DONE, strings.oneClickDone, done = 1L, total = 1L))
            val result = InstallOutcome(
                instance = instance,
                versionId = effectiveVersionId,
                java = java,
                javaInstalled = javaInstalled,
                downloadReport = report,
                elapsedMs = System.currentTimeMillis() - startedAt,
                fabric = fabric,
                forge = forge,
                neoforge = neoforge,
                quilt = quilt,
                legacyFabric = legacyFabric,
            )
            successfulDirs = buildList {
                add(DownloadPlanner.versionDir(gameDir, effectiveVersionId))
                if (loader != null) add(DownloadPlanner.versionDir(gameDir, plan.versionId))
            }
            finished = true
            Outcome.Ok(result)
        } finally {
            vanillaDir?.let { InstallMark.clear(it) }
            copiedDir?.let { InstallMark.clear(it) }
            // 收尾一律按归属表：成功只保留登记目录；失败/取消只删本任务新建、且此刻没有别的
            // 活动任务在用的版本目录，并清掉本任务新建的 .part 暂存。别的并发任务建的目录与
            // 共享 libraries/assets 不归这次清理管。
            withContext(NonCancellable) {
                scope.finish(success = finished, keepDirs = successfulDirs)
            }
        }
    }
    }

    /**
     * 把一次失败收成终态。
     *
     * [FailureReason.stage] 直接用 [InstallStep.label] —— 它本来就是给界面看的人话
     * （「下载游戏文件」「补 Java」），不是 `STEP_03` 那种要给维护者翻译的编号。
     * 这样界面不必再造一张「步骤英文名 → 中文」的对照表，步骤名只有一处定义。
     */
    private fun failed(
        step: InstallStep,
        message: String,
        cause: Throwable? = null,
        hint: String? = null,
    ): Outcome.Failed = Outcome.Failed(
        FailureReason(stage = step.name, message = message, cause = cause, hint = hint),
    )

    private fun describe(error: Throwable, strings: UiStrings): String =
        error.message?.takeIf { it.isNotBlank() }
            ?: (error::class.simpleName ?: strings.installerUnknownError)
}

/**
 * 清理一组**明确属于本次安装**的版本目录（[finalVersionDir]、[copiedDir]）。
 *
 * 不再扫描 versions/ 下「装之前不存在」的所有目录：并发安装时那是别的任务刚建出来的，
 * 删掉它们会留下缺少 json 的半成品版本目录。归属登记与跨任务保护由 [InstallScope] 负责；
 * 这个函数留给直接调用方与单测，只按传入的目录删，并且仍然拒绝 versions/ 本身与老目录。
 */
internal fun removeVersionDirsCreatedByInstall(
    gameDir: FsPath,
    finalVersionDir: FsPath?,
    copiedDir: FsPath?,
    preexistingVersionIds: Set<String>,
) {
    val versionsRoot = gameDir.child(InstanceLayouts.VERSIONS_DIR_NAME)
    val rootText = versionsRoot.text
    buildList {
        finalVersionDir?.let { add(it) }
        copiedDir?.let { add(it) }
    }
        // 候选一律收在 versions/ 的直接子目录里：版本号传空时算出来的就是 versions/ 本身，
        // 不加这一层会把整个 versions 目录连它的所有实例一起删掉。
        .filter { LocalFiles.isDirectory(it) }
        .filter { it.parent?.text == rootText }
        .filter { it.name !in preexistingVersionIds }
        .distinctBy { it.text }
        .forEach { dir ->
            InstallMark.clear(dir)
            LocalFiles.deleteTree(dir)
        }
}
