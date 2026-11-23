package io.github.huang404yan.platypus.core.mods

import io.github.huang404yan.platypus.core.Endpoints
import java.io.File
import java.io.IOException

/**
 * 直接对 Modrinth 发 HTTP 的两个小函数。

 * 为什么单独有这个文件：[ModrinthMeta] 只拼地址、只解析文本，不碰网络；网络这段以前住在
 * 旧的 `ModInstaller` 里，导致「想查一次 Modrinth」就得先认一个安装器。搬出来之后，
 * 搜索、升级检查、冲突检查、整合包浏览各自直接用它，删掉安装器也不牵连它们。
 *
 * 这仍然是 engine 层的东西（会发请求、会抛 IOException），不是契约层 —— 契约层不许 import
 * `java.*`。等平台层立起来，它会变成 `Http` 接口背后的一个实现。
 */
internal object ModrinthHttp {

    /**
     * POST 一小段 JSON 并读回文本。
     *
     * 只有 `/version_files` 用它：Modrinth 的反查接口是 POST，且请求体就是一串 sha1，
     * 用不到完整的序列化框架。响应体大小有限（只回命中的那些），30 秒读超时够。
     */
    fun postJson(url: String, body: String): String {
        // 空壳包没填镜像根时 url 是空串，直接给中文说明，不要拿空地址去 openConnection。
        if (url.isBlank()) throw IOException(Endpoints.SHELL_HINT)
        val connection = connect(url)
        return try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", ModrinthMeta.DEFAULT_USER_AGENT)
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Modrinth 返回 HTTP " + code + "：" + url)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("读 " + url + " 失败：" + (e.message ?: e::class.simpleName))
        } finally {
            connection.disconnect()
        }
    }

    fun fetchText(url: String): String {
        if (url.isBlank()) throw IOException(Endpoints.SHELL_HINT)
        val connection = connect(url)
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", ModrinthMeta.DEFAULT_USER_AGENT)
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Modrinth 返回 HTTP " + code + "：" + url)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("读 " + url + " 失败：" + (e.message ?: e::class.simpleName))
        } finally {
            connection.disconnect()
        }
    }

    private fun connect(url: String): java.net.HttpURLConnection = try {
        @Suppress("DEPRECATION")
        java.net.URL(url).openConnection() as java.net.HttpURLConnection
    } catch (e: Exception) {
        throw IOException("连不上 " + url + "：" + (e.message ?: e::class.simpleName))
    }

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
}
