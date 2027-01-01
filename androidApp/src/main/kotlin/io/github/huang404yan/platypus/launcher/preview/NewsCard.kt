package io.github.huang404yan.platypus.launcher.preview

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

/** 配图高度：与桌面端同一张卡片同一尺寸。 */
private val NEWS_IMAGE_HEIGHT = 132.dp

/**
 * 安卓主页上的新闻卡片（H20）：与桌面启动页信息区同一套内容与开关。
 *
 * 关闭时调用方根本不画这张卡，因此不会联网；收起时只画标题栏，也不拉取。
 */
@Composable
internal fun AndroidNewsCard(
    collapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
    translateEnabled: Boolean,
    translateTargetLanguage: String?,
    translator: NewsTranslator?,
) {
    val strings = LocalUiStrings.current
    val context = LocalContext.current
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
                failure = describeFailure(done.reason.message, done.reason.hint, strings)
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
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
            if (!collapsed) {
                Text(
                    strings[UiText.NEWS_INTRO],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (translateEnabled && translateTargetLanguage != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        NewsTranslationChoice(
                            label = strings[UiText.NEWS_ORIGINAL],
                            selected = !showTranslation,
                            onClick = { showTranslation = false },
                        )
                        NewsTranslationChoice(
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
                                    contentDescription = AccessibleNames.progress(
                                        strings[UiText.NEWS_LOADING_ACCESSIBLE],
                                        strings,
                                    )
                                },
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(Space.SM))
                        Text(strings[UiText.NEWS_LOADING], style = MaterialTheme.typography.bodySmall)
                    }
                    current == null && failure.isNotBlank() -> Column(
                        verticalArrangement = Arrangement.spacedBy(Space.XS),
                    ) {
                        Text(
                            strings[UiText.NEWS_FAIL_TITLE],
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(failure, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Text(
                            strings[UiText.NEWS_FAIL_NOTE],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    current == null -> Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(
                            strings[UiText.NEWS_FAIL_TITLE],
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            strings[UiText.NEWS_FAIL_RETRY],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    current.isEmpty -> Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                        Text(
                            strings[UiText.NEWS_EMPTY_TITLE],
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            strings[UiText.NEWS_EMPTY_NOTE],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        if (failure.isNotBlank()) {
                            Text(
                                failure,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        val thisYear = remember { Year.now().value }
                        current.items.forEachIndexed { index, item ->
                            if (index > 0) HorizontalDivider()
                            val translation = if (showTranslation) translations[item.id] else null
                            NewsItemBlock(
                                item = item,
                                translation = translation,
                                thisYear = thisYear,
                                strings = strings,
                                onOpenLink = { url ->
                                    notice = shellNotice(
                                        openUrl(context, url, strings),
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
                    Text(
                        notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsTranslationChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        OutlinedButton(onClick = onClick) { Text(label) }
    } else {
        TextButton(onClick = onClick) { Text(label) }
    }
}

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
            val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = item.imageUrl) {
                value = if (item.imageUrl.isBlank()) {
                    null
                } else {
                    val bytes = NewsLoader.image(item.imageUrl)
                    if (bytes == null) null else decodeNewsBitmap(bytes)
                }
            }
            val shape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier.fillMaxWidth().height(NEWS_IMAGE_HEIGHT).background(placeholder, shape),
            ) {
                if (bitmap != null) {
                    Image(
                        painter = BitmapPainter(bitmap!!),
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

/** 图片解码拆成非 suspend 助手：解码失败只画占位，不让一条配图影响整张卡片。 */
private fun decodeNewsBitmap(bytes: ByteArray): ImageBitmap? =
    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
