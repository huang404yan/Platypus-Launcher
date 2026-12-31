package io.github.huang404yan.platypus.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.update.ReleaseInfo
import io.github.huang404yan.platypus.core.engine.update.UpdateChecker
import kotlinx.coroutines.launch

/**
 * 检查更新。
 *
 * 只回答「有没有新版、说明写在哪、去哪下」—— 不自动下载、更不自动替换正在跑的 exe。
 * 理由见 core 里 UpdateChecker 的 KDoc：自我替换要处理文件占用、签名校验与半途失败回滚，
 * 任何一步没做好就是一个打不开的启动器；而打不开的启动器没法再靠它自己修回来。
 *
 * 进关于页就自动查一次。查失败不当成错误弹窗，只在原地写一句原因 —— 用户来这一页
 * 多数是想看版本号，网络不通不该妨碍他。
 */
@Composable
internal fun UpdateSection(
    /** 两档渲染差异（docs/94 R6）：完整档卡片承载、简洁档单层。默认完整档：未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
    onOpenUrl: (String) -> Unit = {},
) {
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    val scope = rememberCoroutineScope()
    val strings = LocalUiStrings.current

    fun check() {
        if (state == UpdateUiState.Checking) return
        state = UpdateUiState.Checking
        scope.launch {
            state = when (val done = UpdateChecker.check(strings = strings)) {
                is Outcome.Ok -> {
                    val latest = done.value.latest
                    if (latest != null) {
                        UpdateUiState.Available(latest, done.value.zipSha256)
                    } else {
                        UpdateUiState.UpToDate(done.value.zipSha256)
                    }
                }
                is Outcome.Failed -> UpdateUiState.Failed(describe(done.reason, strings))
                // 用户切走页面不是一次失败：什么都不写，下次进来会重新查
                Outcome.Cancelled -> UpdateUiState.Idle
            }
        }
    }

    LaunchedEffect(Unit) { check() }

    val body: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(strings[UiText.UPDATE_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                when (state) {
                    UpdateUiState.Idle, is UpdateUiState.UpToDate -> strings[UiText.UPDATE_STATUS_UP_TO_DATE]
                    UpdateUiState.Checking -> strings[UiText.UPDATE_STATUS_CHECKING]
                    is UpdateUiState.Available -> strings[UiText.UPDATE_STATUS_AVAILABLE]
                    is UpdateUiState.Failed -> strings[UiText.UPDATE_STATUS_FAILED]
                },
                style = MaterialTheme.typography.labelMedium,
                color = when (state) {
                    is UpdateUiState.Available -> MaterialTheme.colorScheme.primary
                    is UpdateUiState.Failed -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        when (val current = state) {
            UpdateUiState.Idle -> Text(
                strings[UiText.UPDATE_IDLE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            UpdateUiState.Checking -> Text(
                strings.updateChecking(Brand.version),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            is UpdateUiState.UpToDate -> Text(
                strings.updateUpToDate(Brand.version),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is UpdateUiState.UpToDate -> {
                // 已是最新版也摆哈希：下载前对官方页自查不该等「有更新」才看得到（走查反馈）。
                Text(
                    strings.updateUpToDate(Brand.version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                officialZipHash(current.zipSha256, strings)
            }

            is UpdateUiState.Failed -> Text(
                current.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )

            is UpdateUiState.Available -> {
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
                        summarize(release.body, strings),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    val msi = release.assetWith("msi")
                    if (msi != null) {
                        Button(onClick = { onOpenUrl(msi.downloadUrl) }) {
                            Text(strings.updateDownloadMsi(sizeText(msi.size, strings)))
                        }
                    }
                    val zip = release.assetWith("zip")
                    if (zip != null) {
                        OutlinedButton(onClick = { onOpenUrl(zip.downloadUrl) }) {
                            Text(strings[UiText.UPDATE_DOWNLOAD_ZIP])
                        }
                    }
                    OutlinedButton(onClick = { onOpenUrl(release.htmlUrl.ifBlank { Brand.HOMEPAGE }) }) {
                        Text(strings[UiText.UPDATE_OPEN_RELEASES])
                    }
                }
                officialZipHash(current.zipSha256, strings)
            }
        }

        TextButton(onClick = { check() }, enabled = state != UpdateUiState.Checking) {
            Text(if (state is UpdateUiState.Available) strings[UiText.UPDATE_CHECK_AGAIN] else strings[UiText.UPDATE_CHECK_NOW])
        }
        Text(
            strings[UiText.UPDATE_SELF_REPLACE_NOTE],
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) { body() }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) { body() }
        }
    }
}

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val zipSha256: String? = null) : UpdateUiState
    data class Available(val release: ReleaseInfo, val zipSha256: String? = null) : UpdateUiState
    data class Failed(val message: String) : UpdateUiState
}

/** 官方 SHA256SUMS 里的 zip 哈希：只展示，让用户能和官方页公布值对上；清单拉不到就说明「暂无」，不当作错误。 */
@Composable
private fun officialZipHash(hash: String?, strings: UiStrings) {
    when (hash) {
        null -> Text(
            strings[UiText.UPDATE_HASH_NONE],
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> {
            val clipboard = LocalClipboardManager.current
            var copied by remember(hash) { mutableStateOf(false) }
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(hash))
                    copied = true
                },
            ) {
                Text(
                    if (copied) strings.updateHashCopied() else strings.updateHashClickToCopy(hash.take(8)),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

/** 发布说明通常很长，这里只留开头几行，剩下的去发布页看。 */
private fun summarize(body: String, strings: UiStrings): String {
    val lines = body.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val head = lines.take(6).joinToString("\n")
    return if (lines.size > 6) strings.updateMoreLines(head, lines.size - 6) else head
}

/** 失败那一行显示什么：原因是一句，建议跟上；没有建议就只显示原因。 */
private fun describe(reason: FailureReason, strings: UiStrings): String =
    strings.reasonLine(reason.message.trim(), reason.hint?.trim().orEmpty())

private fun sizeText(bytes: Long, strings: UiStrings): String = when {
    bytes <= 0L -> strings[UiText.UPDATE_SIZE_UNKNOWN]
    bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0)
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> bytes.toString() + " B"
}
