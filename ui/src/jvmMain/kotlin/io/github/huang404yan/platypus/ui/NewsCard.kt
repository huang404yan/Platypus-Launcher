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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.github.huang404yan.platypus.core.engine.news.NewsItemTranslation
import io.github.huang404yan.platypus.core.engine.news.NewsLoader
import io.github.huang404yan.platypus.core.engine.news.NewsSnapshot
import io.github.huang404yan.platypus.core.engine.news.NewsTranslator
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames
import java.time.Year

/** 配图高度：官方给的是横幅比例，固定高度 + 裁切比留黑边好看。 */
private val NEWS_IMAGE_HEIGHT = 132.dp

/**
 * 启动页信息区的新闻卡片（H20，自「更多 → 新闻」页迁来）。
 *
 * 三件用户可控的事都在这里：显示与否、收起与否（状态由上层写进设置）、是否翻译（H15，
 * 只发公开新闻文本，失败回退原文并保留原文/译文切换）。收起或关闭时不联网拉取。
 */
@Composable
internal fun NewsCard(
    backend: LauncherBackend? = null,
    showNews: Boolean = true,
    collapsed: Boolean = false,
    onCollapsedChange: (Boolean) -> Unit = {},
    translateEnabled: Boolean = false,
    translateTargetLanguage: String? = null,
    translator: NewsTranslator? = null,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.FULL,
) {
    // 关闭后卡片不画、不进入任何 Effect，因此不会联网拉新闻。
    if (!showNews) return
    val strings = LocalUiStrings.current
    var snapshot by remember { mutableStateOf<NewsSnapshot?>(null) }
    var failure by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf("") }
    var reloadTick by remember { mutableStateOf(0) }
    var translating by remember { mutableStateOf(false) }
    var translations by remember { mutableStateOf<Map<String, NewsItemTranslation>>(emptyMap()) }
    var translateFailed by remember { mutableStateOf(false) }
    var showTranslation by remember { mutableStateOf(true) }

    LaunchedEffect(collapsed, reloadTick) {
        if (collapsed) return@LaunchedEffect
        loading = true
        failure = ""
        when (val done = NewsLoader.load(strings = strings)) {
            is Outcome.Ok -> {
                snapshot = done.value
                failure = ""
            }
            is Outcome.Failed -> {
                // 重试没成不该连已经看到的都抹掉：旧内容留着，只多一句提示。
                failure = describeFailure(done.reason.message, done.reason.hint)
            }
            Outcome.Cancelled -> Unit
        }
        loading = false
    }

    LaunchedEffect(snapshot, collapsed, translateEnabled, translateTargetLanguage, translator) {
        val current = snapshot
        if (collapsed) return@LaunchedEffect
        if (!translateEnabled || translateTargetLanguage == null || translator == null || current == null || current.isEmpty) {
            translations = emptyMap()
            translateFailed = false
            translating = false
            return@LaunchedEffect
        }
        translating = true
        translateFailed = false
        val result = LinkedHashMap<String, NewsItemTranslation>()
        var anyFailed = false
        for (item in current.items) {
            val one = translator.translateItem(item, translateTargetLanguage, enabled = true)
            result[item.id] = one
            if (one.failed) anyFailed = true
        }
        translations = result
        translateFailed = anyFailed
        translating = false
    }

    SectionBlock(uiMode) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                strings[UiText.NEWS_TITLE],
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            if (!collapsed) {
                OutlinedButton(onClick = { reloadTick += 1 }, enabled = !loading) {
                    Text(strings[UiText.NEWS_REFRESH])
                }
                Spacer(Modifier.width(Space.SM))
            }
            TextButton(onClick = { onCollapsedChange(!collapsed) }) {
                Text(strings[if (collapsed) UiText.NEWS_EXPAND else UiText.NEWS_COLLAPSE])
            }
        }
        if (collapsed) return@SectionBlock
        Text(
            strings[UiText.NEWS_INTRO],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (translateEnabled && translateTargetLanguage != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                TranslationChoice(
                    label = strings[UiText.NEWS_ORIGINAL],
                    selected = !showTranslation,
                    onClick = { showTranslation = false },
                )
                TranslationChoice(
                    label = strings[UiText.NEWS_TRANSLATED],
                    selected = showTranslation,
                    onClick = { showTranslation = true },
                )
                if (translating) {
                    Text(
                        strings[UiText.NEWS_TRANSLATING],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                strings[UiText.NEWS_MACHINE_NOTE],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (translateFailed) {
                Text(
                    strings[UiText.NEWS_TRANSLATE_FAILED],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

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
                Spacer(Modifier.width(Space.SM))
                Text(strings[UiText.NEWS_LOADING], style = MaterialTheme.typography.bodySmall)
            }
            current == null && failure.isNotBlank() -> {
                Text(strings[UiText.NEWS_FAIL_TITLE], style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(failure, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                Text(
                    strings[UiText.NEWS_FAIL_NOTE],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            current == null -> {
                Text(strings[UiText.NEWS_FAIL_TITLE], style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    strings[UiText.NEWS_FAIL_RETRY],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            current.isEmpty -> {
                Text(strings[UiText.NEWS_EMPTY_TITLE], style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    strings[UiText.NEWS_EMPTY_NOTE],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                if (failure.isNotBlank()) {
                    Text(failure, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                val thisYear = remember { Year.now().value }
                current.items.forEachIndexed { index, item ->
                    if (index > 0) NewsDivider()
                    val translation = if (showTranslation) translations[item.id] else null
                    NewsItemBlock(
                        item = item,
                        translation = translation,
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

/** 原文/译文切换的一格：选中的用描边按钮，未选中的用文字按钮。 */
@Composable
private fun TranslationChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        OutlinedButton(onClick = onClick) { Text(label) }
    } else {
        TextButton(onClick = onClick) { Text(label) }
    }
}

/** 一条新闻：配图（有才画）+ 日期 + 标题 + 摘要 + 阅读全文；有译文时按切换显示。 */
@Composable
private fun NewsItemBlock(
    item: NewsItem,
    translation: NewsItemTranslation?,
    thisYear: Int,
    strings: UiStrings,
    onOpenLink: (String) -> Unit,
) {
    val placeholder = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val shownTitle = translation?.title?.takeIf { it.isNotBlank() } ?: item.title
    val shownSummary = translation?.summary?.takeIf { it.isNotBlank() } ?: item.summary
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        if (item.hasImage) {
            val bitmap = rememberNewsImage(item.imageUrl)
            val shape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier.fillMaxWidth().height(NEWS_IMAGE_HEIGHT).background(placeholder, shape),
            ) {
                if (bitmap != null) {
                    Image(
                        painter = BitmapPainter(bitmap),
                        // 标题已经在下面一行念出来了，图这里不重复一遍。
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(NEWS_IMAGE_HEIGHT).background(placeholder, shape),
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
        Text(shownTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (shownSummary.isNotBlank()) {
            Text(shownSummary, style = MaterialTheme.typography.bodyMedium)
        }
        if (item.link.isNotBlank()) {
            TextButton(onClick = { onOpenLink(item.link) }) { Text(strings[UiText.NEWS_READ_MORE]) }
        }
    }
}

/** 卡片内部的分区界线：完整档与简洁档都用它（卡片里不再放卡片，docs/94 R6）。 */
@Composable
private fun NewsDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}


