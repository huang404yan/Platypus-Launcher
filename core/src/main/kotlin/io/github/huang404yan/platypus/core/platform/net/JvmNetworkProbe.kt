package io.github.huang404yan.platypus.core.platform.net

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.net.HostResolution
import io.github.huang404yan.platypus.core.contract.net.NetworkProbe
import io.github.huang404yan.platypus.core.contract.net.NetworkProbeText
import io.github.huang404yan.platypus.core.contract.net.ProxyInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.URI
import java.net.UnknownHostException

/**
 * [NetworkProbe] 在 JVM 上的实现。
 *
 * 两件事都只问本机、不联网：解析走 `InetAddress.getAllByName`（这一步会发 DNS 查询，
 * 但那是「本机 DNS 通不通」的唯一判据），代理走 `ProxySelector.getDefault()`。
 *
 * 为什么不放 `engine`：这两个 API 都在 `java.net` 里，`checkEngineImports` 明确不许
 * engine 自己碰；判据（什么时候算坏、坏在哪一步）在 engine 的 `NetworkDiagnosis` 里，
 * 这里只负责「把事实取回来」。
 *
 * 话术跟着界面语言走，由端上经 [NetworkProbeTextProvider] 装。
 */
class JvmNetworkProbe(
    private val text: NetworkProbeText = NetworkProbeTextProvider.text,
) : NetworkProbe {

    override suspend fun resolve(host: String): Outcome<HostResolution> {
        val cleaned = host.trim()
        if (cleaned.isBlank()) {
            return Outcome.Failed(
                FailureReason(
                    stage = text.stageResolveHost,
                    message = text.hostEmpty,
                    hint = text.hostEmptyHint,
                ),
            )
        }
        val startedAt = System.nanoTime()
        return try {
            // 解析会阻塞在 DNS 上（最长可达系统超时），必须挪出调用方线程。
            val addresses = withContext(Dispatchers.IO) {
                InetAddress.getAllByName(cleaned).map { it.hostAddress }.filter { it.isNotBlank() }
            }
            val millis = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(1L)
            Outcome.Ok(HostResolution(cleaned, addresses, millis))
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            Outcome.Failed(
                FailureReason(
                    stage = text.stageResolveHost,
                    message = text.unknownHost(cleaned, e.message ?: text.noAddress),
                    cause = e,
                    hint = text.unknownHostHint,
                ),
            )
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = text.stageResolveHost,
                    message = text.resolveFailed(cleaned, e.message ?: e.javaClass.simpleName.orEmpty()),
                    cause = e,
                    hint = text.resolveFailedHint,
                ),
            )
        }
    }

    override fun proxyInfo(): ProxyInfo {
        val selector = try {
            ProxySelector.getDefault()
        } catch (e: Exception) {
            return ProxyInfo(ProxyInfo.Kind.UNKNOWN, e.message.orEmpty())
        } ?: return ProxyInfo(ProxyInfo.Kind.DIRECT)

        // 用一个固定的 https 地址问：ProxySelector 按「目标地址」给代理，问 http 与 https
        // 在某些系统上会给出不同答案（PAC 脚本里就能这么写），诊断要问的是「下游戏文件走哪条」。
        val target = try {
            URI("https://piston-meta.mojang.com")
        } catch (e: Exception) {
            return ProxyInfo(ProxyInfo.Kind.UNKNOWN, e.message.orEmpty())
        }
        val proxies = try {
            selector.select(target)
        } catch (e: Exception) {
            return ProxyInfo(ProxyInfo.Kind.UNKNOWN, e.message.orEmpty())
        }
        if (proxies.isNullOrEmpty()) return ProxyInfo(ProxyInfo.Kind.DIRECT)

        // 第一条就是 JVM 真正会用的那条；后面的只是备选，界面上报第一条就够。
        val first = proxies.first()
        val address = first.address()
        return when (first.type()) {
            Proxy.Type.DIRECT -> ProxyInfo(ProxyInfo.Kind.DIRECT)
            Proxy.Type.HTTP -> ProxyInfo(ProxyInfo.Kind.HTTP, describe(address))
            Proxy.Type.SOCKS -> ProxyInfo(ProxyInfo.Kind.SOCKS, describe(address))
            else -> ProxyInfo(ProxyInfo.Kind.UNKNOWN, describe(address))
        }
    }

    /** `host:port`；拿不到 port 就只给 host。系统代理里 host 为空是「没配」，按直连处理。 */
    private fun describe(address: java.net.SocketAddress?): String {
        val socket = address as? java.net.InetSocketAddress ?: return ""
        val host = socket.hostString
        if (host.isBlank()) return ""
        return if (socket.port > 0) host + ":" + socket.port else host
    }
}
