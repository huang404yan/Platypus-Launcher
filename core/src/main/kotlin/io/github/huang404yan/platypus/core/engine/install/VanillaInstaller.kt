package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.launch.VersionResolver
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseAssetIndex
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.engine.version.parseVersionManifest
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException

/**
 * 把「版本号 + 目标目录」翻译成一次真实的原版（vanilla）安装。
 *
 * 只做两件事：从 Mojang 拉版本元数据（BMCLAPI 镜像兜底），交给 core 的
 * [DownloadPlanner] 生成 [DownloadItem] 清单；真正的字节搬运由
 * [io.github.huang404yan.platypus.core.engine.download.HttpDownloader] 完成。
 *
 * 所有函数都是阻塞的，调用方必须放在 Dispatchers.IO 上执行。
 */
object VanillaInstaller {

    // 这几个原来是 const val，现在全部走 [Endpoints]：空壳发布包里它们会是空串，
    // 于是「拉清单」这条路在这个包上根本发不出请求（而不是把地址留在 jar 里改一行就绕过去）。
    val MANIFEST_URL: String get() = Endpoints.join(Endpoints.pistonMeta(), "/mc/game/version_manifest_v2.json")
    val MANIFEST_MIRROR_URL: String get() = Endpoints.join(Endpoints.bmclapi(), "/mc/game/version_manifest_v2.json")

    private val BMCL: String get() = Endpoints.bmclapi()
    private val PISTON_META: String get() = Endpoints.pistonMeta()
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val USER_AGENT =
        "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"

    /** 发请求走统一的那一层。 */
    private val http: Http = JvmHttp(
        userAgent = USER_AGENT,
        defaultConnectTimeoutMillis = CONNECT_TIMEOUT_MS,
        defaultReadTimeoutMillis = READ_TIMEOUT_MS,
    )

    private val metadata: MetadataFetcher = MetadataFetcher(http)

    /** 一次安装要下载的全部文件，已经去重。 */
    data class InstallPlan(
        val versionId: String,
        val versionJsonPath: String,
        val totalBytes: Long,
        val items: List<DownloadItem>,
        /** 版本 json 里的游戏版本号（一个版本目录只对应一个游戏版本）。 */
        val gameVersion: String = "",
        /** 版本 json 的 javaVersion.majorVersion，缺省时按 GameJavaRules 推。 */
        val javaMajorVersion: Int = 8,
        /** 版本 json 的 javaVersion.component，例如 java-runtime-gamma；缺省为 null。 */
        val javaComponent: String? = null,
    ) {
        val totalFiles: Int get() = items.size
    }

    /**
     * 一次清单加载的结果。
     *
     * [fromCache] 为真是「网没通，用的是上次存的副本」，界面要照着这个改文案：
     * 同样是拿到清单，一种是正常的，另一种是降级，不能让用户以为网络好好的。
     */
    data class ManifestLoad(
        val manifest: VersionManifest,
        val fromCache: Boolean,
        /** 缓存的存盘时刻（毫秒）；[fromCache] 为假时是 0。 */
        val savedAtMillis: Long,
    )

    /** 版本清单（version_manifest_v2.json）。官方源失败时用 BMCLAPI 镜像。 */
    suspend fun loadManifest(preferences: DownloadPreferences = DownloadPreferences()): VersionManifest =
        loadManifestDetailed(preferences = preferences).manifest

    /**
     * 拉版本清单，失败时退到本地缓存。
     *
     * [cacheFile] 由调用方给（桌面端传 `ConfigFiles.manifestCache`）；不传就只用网络，
     * 行为与 [loadManifest] 一样。
     *
     * 只有「网络确实没成」才读缓存。写缓存失败不抛：清单已经在手里了，
     * 因为存不下去而报错，等于把一次成功的加载变成失败。
     */
    suspend fun loadManifestDetailed(
        cacheFile: FsPath? = null,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): ManifestLoad {
        // 空壳包里两个地址会归并成同一个（都从用户填的镜像根拼），先去重再试。
        val urls = listOf(MANIFEST_URL, MANIFEST_MIRROR_URL).filter { it.isNotBlank() }.distinct()
        try {
            val text = fetchText(urls, source = preferences.source)
            val manifest = parseVersionManifest(text)
            if (cacheFile != null) VersionManifestCache.write(cacheFile, text)
            return ManifestLoad(manifest, fromCache = false, savedAtMillis = 0L)
        } catch (e: CancellationException) {
            // 取消是用户或宿主的决定，不是「网络不通」，不能拿缓存把取消糊过去。
            throw e
        } catch (e: Exception) {
            val cached = cacheFile?.let { VersionManifestCache.read(it) }
            if (cached != null) {
                return ManifestLoad(cached.manifest, fromCache = true, savedAtMillis = cached.savedAtMillis)
            }
            throw e
        }
    }

    /**
     * 生成安装清单。
     *
     * 副作用只有一件事：把解析通过的版本 json 写进 versions 目录下同名 json——
     * 这是启动器识别实例的依据，不能只留在内存里。
     *
     * [markInstalling] 为真时顺带在这个版本目录上打一个「正在装」标记，
     * 让扫描器在装完之前不把它列成实例；标记由调用方在装完/失败/取消时撤掉，
     * 见 [io.github.huang404yan.platypus.core.engine.instance.InstallMark]。一键装会打开它，
     * 单独调 plan 的调用方保持原样（不打标记）。
     */
    suspend fun plan(
        gameDir: FsPath,
        versionId: String,
        manifest: VersionManifest? = null,
        markInstalling: Boolean = false,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        onVersionDir: (FsPath) -> Unit = {},
    ): InstallPlan {
        val requested = versionId.trim()
        require(requested.isNotEmpty()) { strings.installVersionIdEmpty }

        // 联网失败就退到磁盘上已有的那份：重装、从别的启动器搬过来的版本目录、
        // 断网时补装一次资源索引，都会走到这里。json 已经在 `versions/<id>/<id>.json`，
        // 没必要因为这一下没网就整个装不下去。
        val jsonText = firstOrFallback(
            load = { loadVersionJson(requested, manifest, strings, preferences) },
            fallback = { localVersionJson(gameDir, requested) },
        )
        val version = parseVersionJson(jsonText)
        val resolvedId = version.id.ifBlank { requested }

        val versionDir = DownloadPlanner.versionDir(gameDir, resolvedId)
        // 归属登记要先于任何落盘：调用方据此决定谁是创建者、失败时谁能删。
        onVersionDir(versionDir)
        // 先打标记再写 json：顺序反过来的话，扫描器有机会在两步之间读到刚写好的 json。
        // 从这里到 plan 返回，目录还没交给调用方，出了岔子只能自己撤标记；
        // 正常返回时标记留给调用方（一键装）在装完/失败/取消时撤。
        if (markInstalling) InstallMark.mark(versionDir)
        try {
            val jsonPath = when (val written = VersionJsonWriter.write(gameDir, resolvedId, jsonText, strings)) {
                is Outcome.Ok -> written.value
                is Outcome.Failed -> throw IOException(written.reason.message, written.reason.cause)
                is Outcome.Cancelled -> throw IOException(strings.loaderWriteProfileCancelled())
            }

            val items = mutableListOf<DownloadItem>()
            DownloadPlanner.clientJar(version, gameDir)?.let(items::add)
            DownloadPlanner.assetIndex(version, gameDir)?.let(items::add)
            items += DownloadPlanner.libraries(version, gameDir)

            val index = version.assetIndex
            if (index != null && index.url.isNotBlank()) {
                val indexText = fetchText(listOf(index.url) + mirrorsFor(index.url), strings, source = preferences.source)
                items += DownloadPlanner.assets(parseAssetIndex(indexText), gameDir)
            }

            val unique = items.distinctBy { it.target }
            val totalBytes = unique.sumOf { if (it.size > 0) it.size else 0L }
            // javaVersion 在新版本 json 里都有；老版本可能整个缺失，用游戏版本号兜底推一次。
            val declaredJava = version.javaVersion
            return InstallPlan(
                versionId = resolvedId,
                versionJsonPath = jsonPath.text,
                totalBytes = totalBytes,
                items = unique,
                gameVersion = resolvedId,
                javaMajorVersion = declaredJava?.majorVersion?.takeIf { it > 0 }
                    ?: GameJavaRules.requiredMajor(resolvedId),
                javaComponent = declaredJava?.component?.takeIf { it.isNotBlank() },
            )
        } catch (e: Exception) {
            if (markInstalling) InstallMark.clear(versionDir)
            throw e
        }
    }

    /** 并发下载清单里的所有文件；失败项由调用方决定是否重试。 */
    suspend fun download(
        items: List<DownloadItem>,
        parallelism: Int = HttpDownloader.DEFAULT_PARALLELISM,
        preferences: DownloadPreferences = DownloadPreferences(),
        onProgress: (DownloadProgress) -> Unit = {},
    ): DownloadReport {
        // 先把所有目标目录建好：HttpDownloader 内部是「检查不存在 → mkdirs」，多线程同时命中同一个
        // 新目录时后到的那个 mkdirs 会返回 false，被误报成「无法创建目录」（1.20.1 实测 1/3641 命中）。
        // 这里串行预建目录，规避该竞态。
        items.mapNotNull { fsPathOf(it.target).parent }.distinct().forEach { LocalFiles.makeDirs(it) }
        return HttpDownloader(preferences = preferences, parallelism = parallelism).download(items, onProgress)
    }

    /**
     * 拉某个版本的 json 原文（Mojang 主源，BMCLAPI 兜底）。
     *
     * 单独开这个口子是给 [ServerInstaller] 用的：服务端只要版本 json 里的
     * `downloads.server`，不需要客户端那一整套文件清单，用 [plan] 会白写
     * `versions/<id>/<id>.json` 到游戏目录里 —— 那不是用户装服务端的地方。
     */
    suspend fun loadVersionJson(
        versionId: String,
        manifest: VersionManifest? = null,
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): String {
        val requested = versionId.trim()
        require(requested.isNotEmpty()) { strings.installVersionIdEmpty }
        val source = versionJsonSourceFor(requested, manifest) { loadManifest(preferences = preferences) }
        val fetched = metadata.fetchTextFrom(source.urls, strings, source = preferences.source)
        verifyVersionJsonSha1(requested, source.expectedSha1, source.officialUrl, fetched.url, fetched.text, strings)
        return fetched.text
    }

    /**
     * 版本 json 的下载候选与官方校验值。
     *
     * [expectedSha1] 是清单条目自带的 sha1 —— version_manifest_v2 里每个版本都写着
     * 它指向的那个 json 文件的哈希；[officialUrl] 是清单条目的官方地址。镜像与
     * BMCLAPI 兜底会改写 json 里的下载地址，字面与官方必然不同，所以只有命中
     * 官方地址的那份才可信地校验 sha1。
     */
    internal data class VersionJsonSource(
        val urls: List<String>,
        val expectedSha1: String?,
        val officialUrl: String?,
    )

    /** 调用方没带清单（一键装默认如此）或清单里没有这个版本时，先尽力拉一次清单拿官方 json 地址；清单拉不到不拦路，仍退回 BMCLAPI 单版本接口。 */
    internal suspend fun versionJsonSourceFor(
        id: String,
        manifest: VersionManifest?,
        loadManifest: suspend () -> VersionManifest,
    ): VersionJsonSource {
        var resolved = manifest
        if (resolved?.find(id)?.url.isNullOrBlank() != false) {
            resolved = try {
                loadManifest()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                resolved
            }
        }
        val entry = resolved?.find(id)
        return VersionJsonSource(
            urls = versionJsonUrls(id, resolved),
            expectedSha1 = entry?.sha1?.takeIf { it.isNotBlank() },
            officialUrl = entry?.url?.takeIf { it.isNotBlank() },
        )
    }

    internal suspend fun versionJsonUrlsFor(
        id: String,
        manifest: VersionManifest?,
        loadManifest: suspend () -> VersionManifest,
    ): List<String> = versionJsonSourceFor(id, manifest, loadManifest).urls

    /**
     * 官方直连的版本 json 要与清单条目的 sha1 对上。镜像与 BMCLAPI 兜底会改写
     * json 里的下载地址，字面与官方不同，只对命中官方地址的那份校验；
     * 清单条目没给 sha1 时维持现状不拦。
     */
    internal fun verifyVersionJsonSha1(
        versionId: String,
        expected: String?,
        officialUrl: String?,
        fetchedUrl: String,
        text: String,
        strings: UiStrings,
    ) {
        if (expected.isNullOrBlank() || officialUrl.isNullOrBlank() || fetchedUrl != officialUrl) return
        val actual = runCatching {
            MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }.getOrNull() ?: return
        if (!actual.equals(expected, ignoreCase = true)) {
            throw IOException(strings.installVersionJsonChecksumMismatch(versionId))
        }
    }

    /**
     * 磁盘上 `versions/<id>/<id>.json` 的原文，没有就返回 null。
     *
     * 只认这个精确位置：同一个版本号在启动器里就对应这一个目录（加载器版本也各有自己的 id），
     * 靠「文件名里带这个号」去猜会在一堆同类版本里挑错一个，那比直接失败更糟。
     */
    private fun localVersionJson(gameDir: FsPath, versionId: String): String? {
        val file = VersionResolver.jsonFile(gameDir, versionId)
        if (!LocalFiles.exists(file)) return null
        return (LocalFiles.readText(file) as? Outcome.Ok)?.value?.takeIf { it.isNotBlank() }
    }

    private fun versionJsonUrls(id: String, manifest: VersionManifest?): List<String> {
        val urls = mutableListOf<String>()
        val entry = manifest?.find(id)
        if (entry != null && entry.url.isNotBlank()) {
            urls += entry.url
            urls += mirrorsFor(entry.url)
        }
        // 手填的版本号可能不在清单里（或被过滤掉了），BMCLAPI 的单版本接口能兜住。
        if (BMCL.isNotEmpty()) urls += BMCL + "/version/" + id + "/json"
        return urls.filter { it.isNotBlank() }.distinct()
    }

    /** Mojang 源 → BMCLAPI 镜像。只作为备选，不改变主地址。 */
    fun mirrorsFor(url: String): List<String> {
        // 空壳包里 PISTON_META / BMCL 都是空串，不能拿 startsWith 去比（空前缀恒成立，
        // 会把任何地址都当成 Mojang 源的）。这时只走 DownloadPlanner 那条前缀表。
        val pistonMeta = PISTON_META
        if (pistonMeta.isNotEmpty() && url.startsWith(pistonMeta)) {
            val mirror = Endpoints.use(pistonMeta)
            if (mirror.isNotEmpty()) return listOf(mirror + url.removePrefix(pistonMeta))
        }
        return DownloadPlanner.mirrorOf(url)
    }

    /**
     * 候选地址交给 [MetadataFetcher]：按下载源偏好排序，失败换下一个地址，可重试的失败隔一下再轮一次。
     * 全部失败时抛 [IOException] 并列出试过的地址。
     */
    suspend fun fetchText(
        urls: List<String>,
        strings: UiStrings = UiStringsZhCn,
        source: DownloadSource = DownloadSource.DEFAULT,
    ): String = metadata.fetchText(urls, strings, source)
}

/**
 * 先试 [load]；它抛非取消异常时改用 [fallback]，两样都拿不到就把原异常抛出去。
 *
 * 取消必须原样穿透：`CancellationException` 是「用户改了主意」或「宿主被关了」，
 * 拿磁盘上的旧文件把取消糊过去，会让切页、关窗这类操作卡在原地等下完。
 *
 * 单独抽出来是为了能测：真去联网的路径在测试里没法稳定复现，
 * 「失败之后到底退到哪儿」这件事却必须有断言看着。
 */
internal inline fun <T> firstOrFallback(load: () -> T, fallback: () -> T?): T =
    try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        fallback() ?: throw e
    }
