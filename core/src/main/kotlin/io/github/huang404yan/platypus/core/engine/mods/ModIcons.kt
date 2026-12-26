package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.AtomicFiles
import io.github.huang404yan.platypus.core.platform.fs.ZipReader
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import io.github.huang404yan.platypus.core.engine.a4AttemptOrNull
import java.security.MessageDigest

/**
 * 模组图标的抓取与缓存（联网拉 Modrinth 的 icon_url、或从本地 jar 里抽 icon.png）。
 *
 * 为什么单独一个类：图标是「有一张更好看，没有也不能出错」的东西 —— 断网、作者没传图、
 * jar 里没图标都是常态。把它和 ModScanner 分开，调用方用 runCatching 包一层就完事，
 * 不会因为一张图失败把整页模组清单带下去。
 *
 * 缓存落盘在系统临时目录（[defaultCacheDir]）：图标是纯粹的派生数据，重建零成本，
 * 不值得塞进游戏目录或用户文档里跟着备份走。键是 URL / jar 内容的摘要，所以换了链接自然失效。
 *
 * 返回 [FsPath] 而不是 `File`：界面拿到它只是往 `Image` 里塞，本来也不需要 JDK 那个类型。
 */
object ModIcons {

    /** 单张图的上限，超过就当成坏数据丢掉 —— 正常图标是 64~512 像素的 png，几十 KB。 */
    const val MAX_BYTES: Long = 2L * 1024L * 1024L

    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 15000

    /** 发请求走统一的那一层。 */
    private val http: Http = JvmHttp(userAgent = ModrinthMeta.DEFAULT_USER_AGENT)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val imageSuffixes = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif")

    /** 默认缓存目录：<tmpdir>/platypus-mod-icons/icons。 */
    fun defaultCacheDir(): FsPath {
        val temporary = System.getProperty("java.io.tmpdir") ?: "."
        return fsPathOf(temporary).child("platypus-mod-icons").child("icons")
    }

    /** 网络图标的缓存文件名：URL 的 sha1，扩展名无所谓 —— 界面解码靠内容不靠后缀。 */
    fun cachedFileForUrl(cacheDir: FsPath, url: String): FsPath = cacheDir.child(sha1Hex(url) + ".img")

    /** 缓存目录可能还没建过（第一次装模组、或者临时目录被清过），写之前补一下。 */
    private fun ensureDir(cacheDir: FsPath): Boolean =
        LocalFiles.isDirectory(cacheDir) ||
            (LocalFiles.makeDirs(cacheDir) is Outcome.Ok)

    /**
     * 取一张网络图标：命中缓存直接返回，否则下载后落盘。
     * 失败（断网、404、不是图）返回 null，由调用方画占位图。
     */
    suspend fun fetch(url: String, cacheDir: FsPath, strings: UiStrings = UiStringsZhCn): FsPath? {
        if (url.isBlank()) return null
        if (!ensureDir(cacheDir)) return null
        val target = cachedFileForUrl(cacheDir, url)
        if (LocalFiles.isFile(target) && LocalFiles.lengthOrZero(target) > 0L) return target
        val bytes = try {
            download(url, strings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return null
        if (bytes.isEmpty()) return null
        return writeAtomically(target, bytes)
    }

    /**
     * 从一个模组 jar 里抽图标。
     *
     * 顺序照着生态里的实际写法来：fabric.mod.json 的 icon 字段（有的模块把它写成对象 map）→
     * 根目录 icon.png → assets/<modId>/icon.png → assets/<modId>/textures/icon.png。
     * 都没有就返回 null —— Forge 的 mods.toml 没有图标约定，很多老模组确实一张图都没有。
     */
    suspend fun fromJar(jar: FsPath, modId: String?, cacheDir: FsPath): FsPath? {
        if (!LocalFiles.isFile(jar)) return null
        if (!ensureDir(cacheDir)) return null
        val key = sha1Hex(
            jar.text + "|" + LocalFiles.lengthOrZero(jar) + "|" + LocalFiles.lastModifiedOrZero(jar),
        )
        val target = cacheDir.child(key + ".img")
        if (LocalFiles.isFile(target) && LocalFiles.lengthOrZero(target) > 0L) return target
        val bytes = a4AttemptOrNull { iconBytesOf(jar, modId) } ?: return null
        if (bytes.isEmpty()) return null
        return writeAtomically(target, bytes)
    }

    private fun iconBytesOf(jar: FsPath, modId: String?): ByteArray? {
        val reader = LocalFiles.openZipReader(jar) ?: return null
        return reader.use { zip ->
            val declared = runCatching { declaredIconPath(zip) }.getOrNull()
            val candidates = buildList {
                declared?.let { add(it) }
                add("icon.png")
                modId?.takeIf { it.isNotBlank() }?.let {
                    add("assets/" + it + "/icon.png")
                    add("assets/" + it + "/textures/icon.png")
                    add("assets/" + it + "/textures/gui/icon.png")
                }
            }
            for (path in candidates) {
                val bytes = zip.readBytes(path) ?: continue
                if (bytes.size > MAX_BYTES) continue
                return@use bytes
            }
            // fabric.mod.json 写了路径但拼错、或者只写了目录名时，退一步按 assets/*/icon.png 找
            zip.entries()
                .firstOrNull { !it.isDirectory && it.name.endsWith("/icon.png") && it.size <= MAX_BYTES }
                ?.let { zip.readBytes(it.name) }
        }
    }

    private fun declaredIconPath(zip: ZipReader): String? {
        val text = zip.readText("fabric.mod.json") ?: return null
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        return when (val icon = root["icon"]) {
            is JsonPrimitive -> icon.content.takeIf { it.isNotBlank() }
            is JsonObject -> icon.values.filterIsInstance<JsonPrimitive>()
                .map { it.content }
                .firstOrNull { it.isNotBlank() }
            else -> null
        }?.takeIf { path -> imageSuffixes.any { path.endsWith(it, ignoreCase = true) } }
    }

    /**
     * 拉一张图。**上限交给 [Http.download] 的 maxBytes**，这里不再自己数字节 ——
     * 原来那段循环是「读一点算一点，超了就抛」，现在由平台层统一做，行为一致。
     */
    private suspend fun download(url: String, strings: UiStrings): ByteArray {
        val outcome = http.download(
            HttpRequest(
                url = url,
                headers = mapOf(
                    "Accept" to "image/png,image/jpeg,image/webp,image/gif,*/*",
                ),
                connectTimeoutMillis = CONNECT_TIMEOUT_MS,
                readTimeoutMillis = READ_TIMEOUT_MS,
            ),
            maxBytes = MAX_BYTES,
        )
        val binary = when (outcome) {
            is Outcome.Ok -> outcome.value
            is Outcome.Failed -> throw IllegalStateException(outcome.reason.message, outcome.reason.cause)
            Outcome.Cancelled -> throw CancellationException(strings.iconFetchCancelled)
        }
        if (!binary.ok) throw IllegalStateException("HTTP " + binary.status)
        return binary.bytes
    }

    /**
     * 整个文件一次换上：中途被杀掉不会留下半张图片让下次当成缓存命中。
     *
     * 失败返 null 是**对的语义**（图标是「有更好、没有也行」），所以这里不把失败往上报。
     */
    private fun writeAtomically(target: FsPath, bytes: ByteArray): FsPath? =
        when (AtomicFiles.write(target.toFile(), bytes)) {
            is Outcome.Ok -> target
            is Outcome.Failed -> null
            Outcome.Cancelled -> null
        }

    private fun sha1Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            builder.append("0123456789abcdef"[value ushr 4])
            builder.append("0123456789abcdef"[value and 0x0F])
        }
        return builder.toString()
    }
}
