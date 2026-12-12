package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.news.NewsItem
import io.github.huang404yan.platypus.core.engine.news.NewsLoader
import io.github.huang404yan.platypus.core.engine.news.NewsSnapshot
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import kotlinx.coroutines.launch
import java.time.Year

/** 配图高度：官方给的是横幅比例，固定高度 + 裁切比留黑边好看。 */
private val NEWS_IMAGE_HEIGHT = 132.dp

/**
 * 「更多」下的新闻页：把官方内容站上跟 Java 版有关的公告列出来。
 *
 * ## 为什么这一页允许「什么都没有」
 *
 * 别的页面读不到东西基本都意味着本地出了问题，值得红字提醒。这里读的是别人的服务器，
 * 断网、上游改版、内容站抽风都会让它空着 —— 而**空着不影响启动游戏**。所以失败只说一句
 * 拉不到，给一个重试按钮，不摆成故障。
 *
 * ## 为什么刷新信号有两个来源
 *
 * 左列二级项右侧那个「↻」只在当前选中的是「新闻」时把 tick 加一（见 App.kt），页面据此重拉；
 * 页面里另外放一个「刷新」按钮，是因为失败时最想点的就是它，让人先回左列找一个旋转箭头，
 * 是把一步的事拆成两步。
 */
@Composable
internal fun NewsPage(
    backend: LauncherBackend? = null,
    refreshTick: Int = 0,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<NewsSnapshot?>(null) }
    var failure by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf("") }

    fun reload() {
        scope.launch {
            loading = true
            failure = ""
            when (val done = NewsLoader.load(strings = strings)) {
                is Outcome.Ok -> {
                    snapshot = done.value
                    failure = ""
                }
                is Outcome.Failed -> {
                    // 失败时把上一次的内容留着：重试没成不该连已经看到的都抹掉。
                    failure = describeFailure(done.reason.message, done.reason.hint)
                }
                Outcome.Cancelled -> Unit
            }
            loading = false
        }
    }

    // refreshTick 变化就重拉。初值 0 也会跑一次，所以不需要另一个「首次加载」。
    LaunchedEffect(refreshTick) { reload() }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                strings[UiText.NEWS_TITLE],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(12.dp))
            OutlinedButton(onClick = { reload() }, enabled = !loading) {
                Text(strings[UiText.NEWS_REFRESH])
            }
        }
        Text(
            strings[UiText.NEWS_INTRO],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val current = snapshot
        when {
            loading && current == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    Modifier
                        .size(16.dp)
                        .semantics {
                            contentDescription = AccessibleNames.progress(strings[UiText.NEWS_LOADING_ACCESSIBLE], strings)
                        },
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(strings[UiText.NEWS_LOADING], style = MaterialTheme.typography.bodySmall)
            }
            current == null && failure.isNotBlank() -> NewsCard(strings[UiText.NEWS_FAIL_TITLE]) {
                Text(failure, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Text(
                    strings[UiText.NEWS_FAIL_NOTE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            current == null -> NewsCard(strings[UiText.NEWS_FAIL_TITLE]) {
                Text(
                    strings[UiText.NEWS_FAIL_RETRY],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            current.isEmpty -> NewsCard(strings[UiText.NEWS_EMPTY_TITLE]) {
                Text(
                    strings[UiText.NEWS_EMPTY_NOTE],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                // 重试失败：旧内容还在，只是多一句提示，不让用户以为列表是刚拉的。
                if (failure.isNotBlank()) {
                    Text(failure, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                val thisYear = remember { Year.now().value }
                current.items.forEach { item ->
                    NewsItemCard(
                        item = item,
                        thisYear = thisYear,
                        strings = strings,
                        onOpenLink = { url ->
                            notice = shellNotice(
                                openUrl(backend?.systemShell, url, strings),
                                strings[UiText.NEWS_OPENED],
                                strings,
                            )
                        },
                    )
                }
                current.warnings.forEach { warning ->
                    Text(
                        strings.newsWarning(warning),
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

/** 一条新闻：配图（有才画）+ 日期 + 标题 + 摘要 + 阅读全文。 */
@Composable
private fun NewsItemCard(
    item: NewsItem,
    thisYear: Int,
    strings: UiStrings,
    onOpenLink: (String) -> Unit,
) {
    NewsCard(item.title) {
        if (item.hasImage) {
            val bitmap = rememberNewsImage(item.imageUrl)
            val shape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier.fillMaxWidth().height(NEWS_IMAGE_HEIGHT).background(NewsImagePlaceholder, shape),
            ) {
                if (bitmap != null) {
                    Image(
                        painter = BitmapPainter(bitmap),
                        // 标题已经在下面一行念出来了，图这里不重复一遍。
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(NEWS_IMAGE_HEIGHT).background(NewsImagePlaceholder, shape),
                    )
                }
            }
        }
        val dateText = item.dateText(thisYear)
        if (dateText.isNotBlank()) {
            Text(
                dateText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (item.summary.isNotBlank()) {
            Text(item.summary, style = MaterialTheme.typography.bodyMedium)
        }
        if (item.link.isNotBlank()) {
            TextButton(onClick = { onOpenLink(item.link) }) { Text(strings[UiText.NEWS_READ_MORE]) }
        }
    }
}

/** 配图没下来时的底色：和卡片拉开一点，看得出这里本该有图。 */
private val NewsImagePlaceholder = androidx.compose.ui.graphics.Color(0xFF2B2B2B)

@Composable
private fun NewsCard(title: String, content: @Composable () -> Unit) {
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
