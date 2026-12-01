package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.net.DEFAULT_SERVER_PING_PORT
import io.github.huang404yan.platypus.core.contract.net.ServerPinger
import io.github.huang404yan.platypus.core.contract.net.ServerStatus
import io.github.huang404yan.platypus.core.engine.server.ServerStatusReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 「查一下这个服现在什么状态」。
 *
 * 为什么不并进下面的「装过的服务端」卡：那张卡管的是**本机**装了什么，而这一张
 * 问的是**远端**某个服开没开、几个人。一个是磁盘上的东西，一个是网络上的东西，
 * 混在一起会让「从列表里去掉」这种按钮出现在一个远程服务器旁边。
 *
 * 也不并进诊断页：诊断页问的是「这台机器能不能上网」，这里问的是「某一个游戏服
 * 现在怎么样」—— 同一个域名在诊断里解析得出来、这个服没开，是两件互不相干的事。
 */
@Composable
internal fun ServerStatusCard(
    pinger: ServerPinger?,
    initialAddress: String = "",
) {
    var addressText by remember { mutableStateOf(initialAddress) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Outcome<ServerStatus>?>(null) }
    var parseError by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun query() {
        if (busy) return
        val target = ServerStatusReader.parseAddress(addressText)
        if (target == null) {
            parseError = "地址填得不对。写成 play.example.com 或 play.example.com:25566，" +
                "IPv6 要加方括号，例如 [::1]:25565。"
            return
        }
        parseError = ""
        busy = true
        scope.launch {
            try {
                val reply = pinger?.ping(target.first, target.second)
                result = when (reply) {
                    null -> Outcome.Failed(
                        FailureReason(
                            stage = "查询服务器状态",
                            message = "这个界面拿不到服务器查询的实现。",
                            hint = "桌面端才会装配它；如果这是桌面端，说明后端没接上。",
                        ),
                    )
                    else -> when (val done = reply) {
                        is Outcome.Ok -> ServerStatusReader.read(done.value)
                        is Outcome.Failed -> done
                        Outcome.Cancelled -> Outcome.Cancelled
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result = Outcome.Failed(
                    FailureReason(
                        stage = "查询服务器状态",
                        message = "查询失败：" + (e.message ?: e.javaClass.simpleName),
                    ),
                )
            } finally {
                busy = false
            }
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "查一个服务器",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "填地址就能看到它在不在、几个人在线、MOTD 写了什么、延迟多少。" +
                    "这一问走的是游戏自己的状态协议，不问本机 DNS —— 那个在「更多 → 诊断」里。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = addressText,
                    onValueChange = { addressText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("服务器地址") },
                    placeholder = { Text("play.example.com:" + DEFAULT_SERVER_PING_PORT) },
                    singleLine = true,
                    enabled = !busy,
                )
                OutlinedButton(onClick = { query() }, enabled = !busy) {
                    Text(if (busy) "查询中…" else "查询")
                }
            }
            if (parseError.isNotBlank()) {
                Text(
                    parseError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val shown = result
            if (shown != null) {
                when (shown) {
                    is Outcome.Ok -> {
                        Text(
                            serverStatusSummary(shown.value),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            serverStatusMotd(shown.value),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            shown.value.address + " · 协议 " + shown.value.protocol +
                                if (shown.value.hasIcon) " · 带图标" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is Outcome.Failed -> Text(
                        describeFailure(shown.reason.message, shown.reason.hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Outcome.Cancelled -> Text(
                        serverStatusText(shown),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
