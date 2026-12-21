package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.server.CommandSend
import io.github.huang404yan.platypus.core.engine.server.ServerAdvice
import io.github.huang404yan.platypus.core.engine.server.ServerConsoleState
import kotlinx.coroutines.launch

/**
 * 两条命令通道的名字，与 core 的 ServerRuntime 里那两个常量一致。
 *
 * 界面不 import core 的私有常量：它俩只是 state.channel 的取值，界面上要判断的只有
 * 「是不是 RCON」，所以只认这一个，其余一律按标准输入说。
 */
private const val RCON_CHANNEL_NAME = "RCON"

/**
 * 控制台卡片：日志、命令输入、停止。
 *
 * 只在有活动会话（跑过或正在跑）时由页面渲染，不占常驻空间。
 */
@Composable
internal fun ServerConsoleCard(
    state: ServerConsoleState,
    onStop: () -> Unit,
    /** suspend：命令可能走 RCON，回执最长要等 8 秒。 */
    onSend: suspend (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Text(
                    strings[
                        when {
                            state.starting -> UiText.CONSOLE_TITLE_STARTING
                            state.running -> UiText.CONSOLE_TITLE_RUNNING
                            else -> UiText.CONSOLE_TITLE_STOPPED
                        }
                    ],
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (state.running) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                state.exitCode?.let { code ->
                    Text(
                        strings.consoleExitCode(code),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (state.running) {
                    Button(onClick = onStop) { Text(strings[UiText.CONSOLE_STOP]) }
                }
            }
            Text(
                state.dir,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.channel.isNotBlank()) {
                // 把通道写出来是有用的：走标准输入时命令只有**这个**进程收得到，
                // 用户拿同一个目录另开一个服、在控制台里发命令却没反应，就是因为这个。
                Text(
                    strings.consoleChannel(state.channel != RCON_CHANNEL_NAME),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 认得出的原因直接摆在日志上面：让人贴一屏日志来问，是最费时的支持场景。
            // 一条都认不出时不画横幅 —— 画一个空盒子只会让人以为漏读了什么。
            val advices = remember(state.lines, strings) { ServerAdvice.inspect(state.lines, strings = strings) }
            if (advices.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(8.dp))
                        .padding(Space.MD),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(
                            serverAdviceHeadline(advices, strings),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        advices.forEach { advice ->
                            Text(
                                serverAdviceLine(advice, strings),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(Space.SM),
            ) {
                if (state.lines.isEmpty()) {
                    Text(
                        strings[UiText.CONSOLE_NO_OUTPUT],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    AutoScrollLogList(
                        itemCount = state.lines.size,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(Space.XS),
                    ) {
                        items(state.lines) { line ->
                            Text(
                                line,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
            NoticeFade(state.notice) { shown ->
                Text(
                    shown,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = state.running,
                    placeholder = { Text(strings[UiText.CONSOLE_INPUT_PLACEHOLDER]) },
                )
                Button(
                    onClick = {
                        val command = input
                        input = ""
                        // 不在事件线程上等回执：拉进协程，按钮按下立刻回弹。
                        scope.launch { onSend(command) }
                    },
                    enabled = state.running && input.isNotBlank(),
                ) { Text(strings[UiText.CONSOLE_SEND]) }
            }
            Text(
                strings[UiText.CONSOLE_COMMON_HINTS],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
