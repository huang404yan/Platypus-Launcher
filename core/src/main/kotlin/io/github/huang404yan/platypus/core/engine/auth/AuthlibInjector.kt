package io.github.huang404yan.platypus.core.engine.auth

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import java.io.IOException

/**
 * authlib-injector 的一次发布（官方 latest.json 的内容）。
 *
 * [sha256] 是官方给的 jar 校验值。**空串表示上游没给**（个别镜像不返 checksums），
 * 这时候仍然要下，只是没法强校验 —— 由调用方在提示里说明。
 */
data class AuthlibInjectorBuild(
    val version: String,
    val buildNumber: Long = 0L,
    val downloadUrl: String,
    val sha256: String = "",
    val releaseTime: String = "",
)

/**
 * authlib-injector：让原版客户端认外置登录服务的 javaagent。
 *
 * 它做的事很简单也很难替代：游戏里的 authlib（负责「我是谁」的那一块）只认 Mojang 的
 * Yggdrasil，而 authlib-injector 在类加载期把 authentication host 改写成你的服务端地址。
 * 所以外置登录不是「我们自己发 HTTP 就完了」，**必须把这个 jar 挂进 JVM**：
 *
 *     java -javaagent:authlib-injector.jar=<认证服务器地址> -Dauthlibinjector.yggdrasil.prefetched=<base64> ...
 *
 * 少了这一行，游戏照样用正版验证去连那个私服，进不去。
 *
 * 为什么自己下而不是打进安装包：它是 GPL 分发的第三方 jar，跟着我们的安装包走既有许可
 * 上的麻烦，也失去独立升级的能力；这个 jar 只有几十 KB，第一次用外置登录时下一份即可。
 */
object AuthlibInjector {

    /** 官方发布入口。空壳包里是用户填的镜像根，没填就是空串。 */
    val LATEST_URL: String get() = Endpoints.join(Endpoints.authlibInjector(), "/artifact/latest.json")

    /** BMCLAPI 的镜像。实测与本文件的 sha256 完全一致（2026-11-15 核对）。 */
    val LATEST_URL_MIRROR: String
        get() = Endpoints.join(Endpoints.bmclapi(), "/mirrors/authlib-injector/artifact/latest.json")

    /** jar 文件名。故意不带版本号：启动参数里写死了路径，换版本时不该改参数。 */
    const val JAR_NAME = "authlib-injector.jar"

    /** 发请求走统一的那一层；UA 与超时用它的默认值。 */
    private val http: Http = JvmHttp(userAgent = YggdrasilClient.USER_AGENT)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** jar 落在哪：<gameRoot>/platypus/authlib-injector/authlib-injector.jar。 */
    fun jarOf(gameRoot: FsPath): FsPath = gameRoot.child("platypus").child("authlib-injector").child(JAR_NAME)

    /** 已经下好了吗（只判文件在不在，校验交给 [verify]）。 */
    fun isInstalled(jar: FsPath): Boolean = LocalFiles.isFile(jar) && LocalFiles.sizeOrZero(jar) > 0

    /** 解析 latest.json。 */
    fun parseBuild(text: String, strings: UiStrings = UiStringsZhCn): AuthlibInjectorBuild {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrElse {
            throw YggdrasilException(strings.authlibNotJson(text.take(120)), it)
        }
        val url = root.str("download_url")
            ?: throw YggdrasilException(strings.authlibNoDownloadUrl)
        return AuthlibInjectorBuild(
            version = root.str("version").orEmpty(),
            buildNumber = runCatching { root["build_number"]?.jsonPrimitive?.longOrNull }.getOrNull() ?: 0L,
            downloadUrl = url,
            sha256 = runCatching {
                root["checksums"]?.jsonObject?.str("sha256")
            }.getOrNull().orEmpty(),
            releaseTime = root.str("release_time").orEmpty(),
        )
    }

    /** 拉最新版本信息；官方源失败时退到镜像。 */
    suspend fun latest(strings: UiStrings = UiStringsZhCn): AuthlibInjectorBuild = withContext(Dispatchers.IO) {
        // 空壳包里两个地址都可能是空串（没填镜像根时），过滤掉再试，否则会去 openConnection("")。
        val urls = listOf(LATEST_URL, LATEST_URL_MIRROR).filter { it.isNotBlank() }.distinct()
        if (urls.isEmpty()) throw YggdrasilException(Endpoints.SHELL_HINT)
        var last: Exception? = null
        for (url in urls) {
            try {
                return@withContext parseBuild(fetchText(url, strings), strings)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
            }
        }
        throw YggdrasilException(
            strings.authlibFetchFailed(last?.message ?: strings.authlibUnknownReason),
            last,
        )
    }

    /**
     * 准备 jar：没有就下，有就校验。
     *
     * 校验失败会删掉重下一次 —— 半截文件留在盘上，每次启动都会失败，而用户看到的
     * 只是「游戏起不来」，查不出是这个 jar 坏了。
     */
    suspend fun ensure(
        jar: FsPath,
        onProgress: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
    ): FsPath = withContext(Dispatchers.IO) {
        if (isInstalled(jar) && verify(jar, "")) {
            onProgress(strings.authlibAlreadyThere)
            return@withContext jar
        }
        onProgress(strings.authlibCheckingVersion)
        val build = latest(strings)
        val expected = build.sha256
        if (isInstalled(jar) && verify(jar, expected)) {
            onProgress(strings.authlibVersionThere(build.version))
            return@withContext jar
        }
        onProgress(strings.authlibDownloading(build.version))
        if (LocalFiles.isFile(jar) && LocalFiles.delete(jar) !is Outcome.Ok) {
            throw IOException(strings.authlibOldDeleteFailed(jar.text))
        }
        val parent = jar.parent
        if (parent != null && LocalFiles.makeDirs(parent) !is Outcome.Ok) {
            throw IOException(strings.authlibMkdirFailed(parent.text))
        }
        val report = HttpDownloader(preferences = preferences, parallelism = 1, strings = strings).download(
            listOf(
                DownloadItem(
                    url = build.downloadUrl,
                    target = jar.text,
                    mirrors = listOf(mirrorOf(build.downloadUrl)),
                ),
            ),
        ) { progress ->
            if (progress.totalBytes > 0) {
                val percent = (progress.completedBytes * 100 / progress.totalBytes).toInt()
                onProgress(strings.authlibDownloadPercent(percent))
            }
        }
        if (!report.ok) {
            throw YggdrasilException(
                strings.authlibDownloadFailed(report.failures.firstOrNull()?.reason ?: strings.authlibUnknownReason),
            )
        }
        if (!verify(jar, expected)) {
            LocalFiles.delete(jar)
            throw YggdrasilException(strings.authlibVerifyFailed)
        }
        onProgress(strings.authlibReady)
        jar
    }

    /** 校验 jar。期望值为空时只判「不是空文件」。 */
    fun verify(jar: FsPath, expectedSha256: String): Boolean {
        if (!LocalFiles.isFile(jar) || LocalFiles.sizeOrZero(jar) <= 0) return false
        if (expectedSha256.isBlank()) return true
        val actual = runCatching { sha256Of(jar) }.getOrNull() ?: return false
        return actual.equals(expectedSha256, ignoreCase = true)
    }

    /**
     * 组装挂载 authlib-injector 用的 JVM 参数。
     *
     * 三个参数缺一不可：
     * 1. `-javaagent:<jar>=<apiRoot>` —— 把认证地址改写成这个服务端。**必须是 http(s) 的
     *    完整地址**，不能带结尾斜杠（authlib-injector 会自己拼 /authserver/...）。
     * 2. `-Dauthlibinjector.yggdrasil.prefetched=<base64>` —— 把服务端元数据直接喂给它，
     *    省掉启动时的一次请求。没有元数据（比如离线摸不到）就不加，游戏自己拉。
     * 3. `-Dauthlibinjector.side=client` —— 明确当前是客户端。不写时它靠猜，
     *    在服务端环境下会猜错。
     *
     * 路径里带空格要加引号：Windows 上「我的 游戏」这种目录很常见，不加引号 java 会把
     * 空格后面的部分当成另一个参数。
     */
    fun jvmArgs(jar: FsPath, apiRoot: String, metadata: YggdrasilMetadata? = null): List<String> {
        val root = apiRoot.trim().trimEnd('/')
        if (root.isEmpty()) return emptyList()
        val args = mutableListOf<String>()
        val jarPath = jar.text
        args += if (jarPath.contains(' ')) {
            "-javaagent:\"" + jarPath + "\"=" + root
        } else {
            "-javaagent:" + jarPath + "=" + root
        }
        val prefetched = metadata?.prefetched.orEmpty()
        if (prefetched.isNotBlank()) {
            args += "-Dauthlibinjector.yggdrasil.prefetched=" + prefetched
        }
        args += "-Dauthlibinjector.side=client"
        return args
    }

    /** 主地址的镜像写法；不是官方地址就返回空串。 */
    private fun mirrorOf(url: String): String {
        val official = Endpoints.authlibInjector()
        if (official.isEmpty() || !url.startsWith(official + "/")) return ""
        val mirrorRoot = Endpoints.join(Endpoints.bmclapi(), "/mirrors/authlib-injector")
        if (mirrorRoot.isEmpty()) return ""
        return mirrorRoot + url.removePrefix(official)
    }

    /**
     * 拉一份文本。非 2xx 抛 [IOException]（文案仍是 "HTTP 状态码"，[latest] 会把两个源的
     * 最后一条原因拼进给人看的消息里，所以这里保持短、不带地址）。
     */
    private suspend fun fetchText(url: String, strings: UiStrings): String {
        val outcome = http.execute(HttpRequest(url = url, headers = mapOf("Accept" to "application/json")))
        return when (outcome) {
            is Outcome.Ok -> {
                val response = outcome.value
                if (!response.ok) throw IOException("HTTP " + response.status)
                response.text
            }
            is Outcome.Failed -> throw IOException(outcome.reason.message, outcome.reason.cause)
            Outcome.Cancelled -> throw CancellationException(strings.authlibFetchCancelled)
        }
    }

    private fun sha256Of(file: FsPath): String =
        (LocalFiles.digest(file, "SHA-256") as? Outcome.Ok)?.value ?: ""

    private fun JsonObject.str(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } }.getOrNull()
}
