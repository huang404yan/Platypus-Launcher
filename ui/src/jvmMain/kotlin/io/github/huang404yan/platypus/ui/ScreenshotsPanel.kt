package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.instance.formatBytes
import io.github.huang404yan.platypus.core.engine.screenshots.Screenshot
import io.github.huang404yan.platypus.core.engine.screenshots.ScreenshotSnapshot
import io.github.huang404yan.platypus.core.engine.screenshots.Screenshots
import io.github.huang404yan.platypus.core.platform.fs.toFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/** 缩略图多大：16:9，和游戏截图同一个比例，不裁掉画面边缘。 */
private val THUMB_WIDTH = 132.dp
private val THUMB_HEIGHT = 74.dp

/**
 * 一个实例的截图页：按天分组列出 `screenshots/` 里的图，点一张交给系统看图程序。
 *
 * 两处刻意的取舍：
 *
 * 1. 只读不删。本仓库没有回收站实现（见 `InstanceDeleter` 的说明），删掉就是真没了，
 *    而截图恰恰是「删错了想找回来」的东西。所以这里的路是「打开目录，用文件管理器删」，
 *    删错了还能在系统回收站里捞。
 * 2. 缩略图按需解码，读不出来就画占位。图片是唯一能让玩家一眼认出「我要的是那张」的东西，
 *    但一张坏文件不该让整页报错。
 */
@Composable
internal fun ScreenshotsPanel(
    instance: Instance,
    backend: LauncherBackend? = null,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val layout = remember(instance.directory) {
        runCatching { InstanceLayouts.of(instance) }.getOrNull()
    }
    val gameDir: FsPath = layout?.gameDir ?: parsePath(instance.directory)

    var snapshot by remember { mutableStateOf<ScreenshotSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf("") }

    fun reload() {
        scope.launch {
            loading = true
            snapshot = withContext(Dispatchers.IO) { runCatching { Screenshots.scan(gameDir) }.getOrNull() }
            loading = false
        }
    }

    LaunchedEffect(gameDir) { reload() }

    val dir = Screenshots.screenshotsDir(gameDir)

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← 返回详情") }
            Spacer(Modifier.width(8.dp))
            Text("截图", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "点一张图用系统自带的看图程序打开。启动器不删截图 —— 要删请在文件管理器里删，那样还能在回收站里找回来。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ScreenshotsCard("截图目录") {
            Text(dir.text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        notice = shellNotice(openFolder(backend?.systemShell, dir), "已打开截图目录。")
                    },
                ) { Text("打开截图目录") }
                OutlinedButton(onClick = { reload() }, enabled = !loading) { Text("刷新") }
            }
        }

        val current = snapshot
        when {
            loading && current == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    Modifier
                        .size(16.dp)
                        .semantics { contentDescription = AccessibleNames.progress("正在读截图目录") },
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("正在读截图目录…", style = MaterialTheme.typography.bodySmall)
            }
            current == null -> Text(
                "读不了截图目录。稍后点「刷新」再试一次。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            !current.exists -> ScreenshotsCard("还没有截图") {
                Text(
                    "进游戏按 F2 截一张，回来点「刷新」就能看到了。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            current.shots.isEmpty() -> ScreenshotsCard("空的") {
                Text(
                    "截图目录在，但里面没有图。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                ScreenshotsCard("共 " + current.shots.size + " 张，占 " + formatBytes(current.totalBytes)) {
                    Text(
                        "按截图时间分组，最新的在最上面。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val days = Screenshots.groupByDay(current.shots, System.currentTimeMillis())
                days.forEach { day ->
                    ScreenshotsCard(day.label + " · " + day.shots.size + " 张") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            day.shots.forEach { shot ->
                                ScreenshotTile(
                                    shot = shot,
                                    onOpen = {
                                        notice = shellNotice(openFile(backend?.systemShell, shot.file), "已交给系统打开 " + shot.name + "。")
                                    },
                                )
                            }
                        }
                    }
                }
                current.warnings.forEach { warning ->
                    Text(
                        "· " + warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }

        if (notice.isNotBlank()) {
            Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

/** 一张缩略图 + 文件名 + 尺寸与体积。整块可点，点开交给系统。 */
@Composable
private fun ScreenshotTile(shot: Screenshot, onOpen: () -> Unit) {
    // 用修改时间当缓存戳：同一路径换了内容（重截同名文件）也会重新解码。
    val bitmap = rememberIconBitmap(shot.file.toFile(), shot.lastModified)
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = Modifier
            .width(THUMB_WIDTH)
            .clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(THUMB_WIDTH, THUMB_HEIGHT)
                .background(DarkPlaceholder, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    painter = BitmapPainter(bitmap),
                    contentDescription = shot.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(THUMB_WIDTH, THUMB_HEIGHT).background(DarkPlaceholder, shape),
                )
            } else {
                Text(
                    "打不开",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            shot.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(shot.sizeText.takeIf { it.isNotBlank() }, formatBytes(shot.sizeBytes)).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 缩略图没读出来（或图是透明的）时的底色：比卡片深一点，边缘看得出来。 */
private val DarkPlaceholder = Color(0xFF2B2B2B)

@Composable
private fun ScreenshotsCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
