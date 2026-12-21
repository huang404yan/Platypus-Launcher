package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.update.ReleaseInfo
import io.github.huang404yan.platypus.core.engine.update.UpdateChecker
import kotlinx.coroutines.launch

/**
 * 检查更新（安卓版）。
 *
 * 与桌面 `ui/UpdateSection.kt` 是同一套结论、同一套状态机，差别只有出货方式：
 * 桌面推 .msi / .zip，手机上只有一个 .apk，装法也变成「用浏览器下完再点开安装包」。
 *
 * 仍然只回答「有没有新版、去哪下」：不在应用内下载，也不自己触发安装。
 * 安卓侧自己装自己的 apk 需要 `REQUEST_INSTALL_PACKAGES`，那是比「检查一下」重得多
 * 的权限；用户手动点一次安装包，路径短、心态清楚。
 *
 * 进关于页自动查一次。查失败只在原地写一句原因，不弹窗：来这一页多半只是想看版本号。
 */
@Composable
internal fun UpdateSection() {
    val strings = LocalUiStrings.current
    var state by remember { mutableStateOf<AndroidUpdateUiState>(AndroidUpdateUiState.Idle) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun check() {
        if (state == AndroidUpdateUiState.Checking) return
        state = AndroidUpdateUiState.Checking
        scope.launch {
            state = when (val done = UpdateChecker.check(strings = strings)) {
                is Outcome.Ok -> {
                    val latest = done.value.latest
                    if (latest != null) AndroidUpdateUiState.Available(latest) else AndroidUpdateUiState.UpToDate
                }
                is Outcome.Failed -> AndroidUpdateUiState.Failed(describe(done.reason))
                // 用户切走页面不是一次失败：什么都不写，下次进来会重新查
                Outcome.Cancelled -> AndroidUpdateUiState.Idle
            }
        }
    }

    LaunchedEffect(Unit) { check() }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings[UiText.UPDATE_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    when (state) {
                        AndroidUpdateUiState.Idle, AndroidUpdateUiState.UpToDate ->
                            strings[UiText.UPDATE_STATUS_UP_TO_DATE]
                        AndroidUpdateUiState.Checking -> strings[UiText.UPDATE_STATUS_CHECKING]
                        is AndroidUpdateUiState.Available -> strings[UiText.UPDATE_STATUS_AVAILABLE]
                        is AndroidUpdateUiState.Failed -> strings[UiText.UPDATE_STATUS_FAILED]
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when (state) {
                        is AndroidUpdateUiState.Available -> MaterialTheme.colorScheme.primary
                        is AndroidUpdateUiState.Failed -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            when (val current = state) {
                AndroidUpdateUiState.Idle -> Text(
                    strings[UiText.UPDATE_IDLE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                AndroidUpdateUiState.Checking -> Text(
                    strings.updateChecking(Brand.version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                AndroidUpdateUiState.UpToDate -> Text(
                    strings.updateUpToDate(Brand.version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                is AndroidUpdateUiState.Failed -> Text(
                    current.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )

                is AndroidUpdateUiState.Available -> {
                    val release = current.release
                    Text(
                        strings.updateAvailable(release.version, Brand.version),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (release.publishedAt.isNotBlank()) {
                        Text(
                            strings.updatePublishedOn(release.publishedAt.substringBefore('T')),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (release.body.isNotBlank()) {
                        Text(
                            summarizeRelease(release.body, strings),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                        val apk = release.assetWith("apk")
                        if (apk != null) {
                            Button(onClick = { openUrl(context, apk.downloadUrl, strings) }) {
                                Text(strings.updateDownloadApk(sizeText(apk.size, strings)))
                            }
                            Text(
                                strings.androidUpdateInstallNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                strings.androidUpdateNoApk,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { openUrl(context, release.htmlUrl.ifBlank { Brand.HOMEPAGE }, strings) }) {
                            Text(strings[UiText.UPDATE_OPEN_RELEASES])
                        }
                    }
                }
            }

            TextButton(onClick = { check() }, enabled = state != AndroidUpdateUiState.Checking) {
                Text(
                    if (state is AndroidUpdateUiState.Available) {
                        strings[UiText.UPDATE_CHECK_AGAIN]
                    } else {
                        strings[UiText.UPDATE_CHECK_NOW]
                    },
                )
            }
            Text(
                strings.androidUpdateSelfReplaceNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private sealed interface AndroidUpdateUiState {
    data object Idle : AndroidUpdateUiState
    data object Checking : AndroidUpdateUiState
    data object UpToDate : AndroidUpdateUiState
    data class Available(val release: ReleaseInfo) : AndroidUpdateUiState
    data class Failed(val message: String) : AndroidUpdateUiState
}

/** 发布说明通常很长，这里只留开头几行，剩下的去发布页看。 */
private fun summarizeRelease(body: String, strings: UiStrings = UiStringsZhCn): String {
    val lines = body.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val head = lines.take(6).joinToString("\n")
    return if (lines.size > 6) strings.updateMoreLines(head, lines.size - 6) else head
}

/** 失败那一行显示什么：原因是一句，建议跟上；没有建议就只显示原因。 */
private fun describe(reason: FailureReason): String {
    val message = reason.message.trim()
    val hint = reason.hint?.trim().orEmpty()
    return if (hint.isNotEmpty()) message + " " + hint else message
}

private fun sizeText(bytes: Long, strings: UiStrings = UiStringsZhCn): String = when {
    bytes <= 0L -> strings[UiText.UPDATE_SIZE_UNKNOWN]
    bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0)
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> bytes.toString() + " B"
}


