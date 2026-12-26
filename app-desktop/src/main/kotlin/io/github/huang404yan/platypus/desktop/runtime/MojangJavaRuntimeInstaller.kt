package io.github.huang404yan.platypus.desktop.runtime

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureText
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeComponents
import io.github.huang404yan.platypus.core.engine.runtime.MOJANG_RUNTIME_INDEX_URL
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeEntry
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeIndex
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimePlan
import io.github.huang404yan.platypus.core.engine.runtime.javaExecutableInRuntime
import io.github.huang404yan.platypus.core.engine.runtime.parseRuntimeIndex
import io.github.huang404yan.platypus.core.engine.runtime.planRuntimeManifest
import io.github.huang404yan.platypus.core.engine.runtime.runtimeJavaProblem
import io.github.huang404yan.platypus.core.engine.runtime.runtimePlanProblem
import io.github.huang404yan.platypus.core.engine.runtime.runtimePlatform
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun <T> loadRuntimeOrInstallFailure(
    read: suspend () -> T,
    describe: (Throwable) -> String,
): T =
    try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw JavaRuntimeInstallException(describe(e), e)
    }

/**
 * 从 Mojang 官方 runtime 清单装一个 JRE 到 <runtimeRoot>/<component>。
 *
 * runtimeRoot 默认是 `<gameRoot>/runtime`（老位置，只给没有启动器目录的无头场景用），
 * 桌面端会传启动器自己的 `java/`（[runtimeRootOverride]，见 [ManagedJava.rootOf]）：
 * 这样卸载/换游戏目录都不会把那份 150 MB 的运行时带走或弄丢，也不会和 jpackage
 * 自带的 `runtime/`（启动器自己的 JRE）撞在一起。
 *
 * 只用官方 raw 文件（manifest 里 `downloads.raw` 就是成品），不解压 lzma——实测 gamma 的
 * 486 个条目里有 file 条目没有 lzma 键，走 lzma 会直接 KeyError；raw 全量约 150 MB。
 *
 * 安装是幂等的：[javaExecutable] 已存在就当作装好（HttpDownloader 也会按 sha1 跳过已下载文件）。
 */
class MojangJavaRuntimeInstaller(
    private val gameRoot: FsPath,
    private val indexUrl: String = MOJANG_RUNTIME_INDEX_URL,
    private val parallelism: Int = 16,
    private val platform: String = runtimePlatform(),
    /**
     * 运行时根目录，覆盖默认的 `<gameRoot>/runtime`。
     *
     * 桌面端把它指到启动器目录下的 `java/`（安装版 = 安装目录，便携版 = 解压出来的文件夹）：
     * Java 是启动器的东西，不该散落在被启动的游戏目录里；也不能用 `runtime/`，那是
     * jpackage app-image 里启动器自己 JRE 的位置。
     */
    private val runtimeRootOverride: FsPath? = null,
    /** 界面语言：失败原因会原样进 FailureReason，得跟着界面语言走。 */
    private val strings: UiStrings = UiStringsZhCn,
    /** 下载偏好（源排序 + 并发数），由装配根注入。 */
    private val preferences: DownloadPreferences = DownloadPreferences(),
) {

    /** 上次失败的原因，供 UI 直接展示（成功时为 null）。 */
    @Volatile
    var lastFailure: String? = null
        private set

    val runtimeRoot: FsPath get() = runtimeRootOverride ?: gameRoot.child("runtime")

    /**
     * 确保 [major] 版本的运行时可用，返回 java 可执行文件。
     *
     * @param component 版本 json 里的 javaVersion.component；为空时按主版本号兜底映射
     */
    suspend fun ensure(
        major: Int,
        component: String? = null,
        onProgress: (Float) -> Unit = {},
    ): FsPath = withContext(Dispatchers.IO) {
        lastFailure = null
        val resolved = resolveComponent(major, component)
            ?: throw JavaRuntimeInstallException(strings.javaNoOfficialRuntime(major))
        val runtimeDir = runtimeRoot.child(resolved)
        val existing = javaExecutableInRuntime(runtimeDir, platform)
        if (LocalFiles.isFile(existing)) {
            onProgress(1f)
            return@withContext existing
        }

        val index = loadRuntimeOrInstallFailure(
            read = { parseRuntimeIndex(fetchText(indexUrl), strings) },
            describe = { error ->
                val message = strings.javaRuntimeIndexFetchFailed(error.message.orEmpty())
                lastFailure = message
                message
            },
        )
        val entry = index.find(platform, resolved)
            ?: throw JavaRuntimeInstallException(
                strings.javaRuntimeIndexMissing(platform, resolved, major),
            )

        onProgress(0.02f)
        val manifest = loadRuntimeOrInstallFailure(
            read = { fetchText(entry.manifestUrl) },
            describe = { error ->
                val message = strings.javaRuntimeManifestFetchFailed(resolved, error.message.orEmpty())
                lastFailure = message
                message
            },
        )
        val plan = planRuntimeManifest(manifest, resolved, runtimeDir, platform, strings)
        runtimePlanProblem(resolved, plan, strings)?.let {
            lastFailure = it
            throw JavaRuntimeInstallException(it)
        }

        plan.directories.forEach { LocalFiles.makeDirs(FsPath(it)) }
        onProgress(0.05f)
        val report = HttpDownloader(preferences = preferences, parallelism = parallelism, strings = strings).download(plan.files) { progress ->
            onProgress(scale(progress, plan))
        }
        if (!report.ok) {
            lastFailure = strings.javaRuntimeDownloadIncomplete(
                resolved,
                report.failures.size,
                DownloadFailureText.describe(report.failures, DownloadFailureText.INSTALL_MAX_LISTED, strings),
            )
            throw JavaRuntimeInstallException(lastFailure!!)
        }

        val java = FsPath(plan.javaExecutable)
        runtimeJavaProblem(java, strings)?.let {
            lastFailure = strings.javaRuntimeJavaProblem(resolved, it)
            throw JavaRuntimeInstallException(lastFailure!!)
        }
        onProgress(1f)
        java
    }

    /**
     * 拉整份运行时索引原文并解析，给「下载 Java」那张表用。
     *
     * 与 [ensure] 分开是因为列表页要一眼看到「这台机器能装哪几个」，
     * 而 [ensure] 是「装一个确定的」，两者的失败处理与进度语义都不一样。
     * 失败时记 [lastFailure] 并抛 [JavaRuntimeInstallException]，界面照常显示错误文案。
     */
    suspend fun loadIndex(): JavaRuntimeIndex = withContext(Dispatchers.IO) {
        lastFailure = null
        loadRuntimeOrInstallFailure(
            read = { parseRuntimeIndex(fetchText(indexUrl), strings) },
            describe = { error ->
                val message = strings.javaRuntimeIndexFetchFailed(error.message ?: error.javaClass.simpleName)
                lastFailure = message
                message
            },
        )
    }

    /** 组件 id：优先用版本 json 里的，其次按主版本兜底。 */
    fun resolveComponent(major: Int, component: String?): String? {
        val trimmed = component?.trim().orEmpty()
        return when {
            trimmed.isNotEmpty() -> trimmed
            else -> JavaRuntimeComponents.componentForMajor(major)
        }
    }

    private fun scale(progress: DownloadProgress, plan: JavaRuntimePlan): Float {
        val done = if (progress.totalBytes > 0) {
            progress.completedBytes.toFloat() / progress.totalBytes
        } else if (progress.totalFiles > 0) {
            progress.completedFiles.toFloat() / progress.totalFiles
        } else {
            0f
        }
        return (0.05f + 0.95f * done).coerceIn(0f, 1f)
    }

    private fun fetchText(url: String): String {
        // 空壳包里清单地址是空串（没填镜像根）；这时候说清楚，别让 URI("") 抛一句看不懂的异常。
        if (url.isBlank()) throw IOException(Endpoints.SHELL_HINT)
        var connection: HttpURLConnection? = null
        try {
            connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val code = connection.responseCode
            if (code !in 200..299) throw IOException(strings.javaRuntimeHttpError(code, url))
            return connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val USER_AGENT = "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"
    }
}

/** 自动补 Java 失败时抛这个，message 直接拿去显示给用户。 */
class JavaRuntimeInstallException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
