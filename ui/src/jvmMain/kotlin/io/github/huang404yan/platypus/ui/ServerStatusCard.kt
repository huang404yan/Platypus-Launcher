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
import io.github.huang404yan.platypus.core.contract.net.STAGE_SERVER_PING
import io.github.huang404yan.platypus.core.engine.i18n.UiText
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
    val strings = LocalUiStrings.current
    var addressText by remember { mutableStateOf(initialAddress) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Outcome<ServerStatus>?>(null) }
    var parseError by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun query() {
        if (busy) return
        val target = ServerStatusReader.parseAddress(addressText)
        if (target == null) {
            parseError = strings[UiText.SRVSTATUS_PARSE_ERROR]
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
                            stage = STAGE_SERVER_PING,
                            message = strings[UiText.SRVSTATUS_NO_IMPL],
                            hint = strings[UiText.SRVSTATUS_NO_IMPL_HINT],
                        ),
                    )
                    else -> when (val done = reply) {
                        is Outcome.Ok -> ServerStatusReader.read(done.value, strings)
                        is Outcome.Failed -> done
                        Outcome.Cancelled -> Outcome.Cancelled
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result = Outcome.Failed(
                    FailureReason(
                        stage = STAGE_SERVER_PING,
                        message = strings.serverStatusQueryFailed(e.message ?: e.javaClass.simpleName),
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
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                strings[UiText.SRVSTATUS_TITLE],
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                strings[UiText.SRVSTATUS_INTRO],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedTextField(
                    value = addressText,
                    onValueChange = { addressText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.SRVSTATUS_ADDR_LABEL]) },
                    placeholder = { Text("play.example.com:" + DEFAULT_SERVER_PING_PORT) },
                    singleLine = true,
                    enabled = !busy,
                )
                OutlinedButton(onClick = { query() }, enabled = !busy) {
                    Text(if (busy) strings[UiText.SRVSTATUS_BUSY] else strings[UiText.SRVSTATUS_QUERY])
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
                            serverStatusSummary(shown.value, strings),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            serverStatusMotd(shown.value, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            strings.serverStatusProtocol(
                                shown.value.address,
                                shown.value.protocol,
                                shown.value.hasIcon,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is Outcome.Failed -> Text(
                        strings.reasonLine(shown.reason.message.trim(), shown.reason.hint?.trim().orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Outcome.Cancelled -> Text(
                        serverStatusText(shown, strings),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
