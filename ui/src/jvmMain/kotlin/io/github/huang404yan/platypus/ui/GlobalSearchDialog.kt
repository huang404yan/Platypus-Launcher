package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.mods.ModEntry
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.search.GlobalSearch

/**
 * 全局搜索的浮层：一个输入框 + 一份结果。
 *
 * 为什么用弹窗而不是一页：搜索是「想起了什么，随手找一下」的动作，
 * 找到就走，找不到就关掉接着干原来的事。做成一级页会把当前页面顶掉，
 * 关掉之后回不到原来的位置；做成浮层，底下的页面还在原处。
 *
 * 三条数据从外面传进来而不是自己读盘：App 那一层已经在重扫实例表了，
 * 这里再读一遍就会和底下页面看到的两份不一致（一边刚装完、一边还是旧列表）。
 */
@Composable
internal fun GlobalSearchDialog(
    instances: List<Instance>,
    mods: Map<String, List<ModEntry>>,
    loading: Boolean = false,
    onPick: (SearchTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalUiStrings.current
    var query by remember { mutableStateOf("") }
    val places = remember(strings) { searchPlaces(strings) }
    val hits = remember(query, instances, mods, places, strings) {
        GlobalSearch.search(instances, mods, places, query, strings)
    }
    val grouped = remember(hits) { GlobalSearch.group(hits) }
    val focus = remember { FocusRequester() }
    // 打开就把光标放进输入框：浮层存在的唯一目的就是打字，再点一下才给焦点是多余的一步。
    LaunchedEffect(Unit) { runCancellableCatching { focus.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings[UiText.SEARCH_DLG_TITLE]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.MD)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    singleLine = true,
                    placeholder = { Text(strings[UiText.SEARCH_DLG_PLACEHOLDER]) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    // 回车不做什么特别的事：结果是随打随出的，没有「提交」这一步。
                    // 但仍然吃掉回车，免得它冒到外层把窗口干别的。
                    keyboardActions = KeyboardActions(onDone = {}),
                )
                // 三句话各说一件事，任何时候只出一句：
                // 还没打字 → 怎么用；打完了有结果 → 找到几条；打完了没结果 → 换个词。
                val statusText = when {
                    query.isBlank() -> searchEmptyText(query, strings)
                    hits.isNotEmpty() -> searchResultHeader(hits, strings)
                    loading -> strings[UiText.SEARCH_DLG_LOADING]
                    else -> searchEmptyText(query, strings)
                }
                Text(
                    statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hits.isNotEmpty()) {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(Space.XS),
                    ) {
                        grouped.forEach { (kind, list) ->
                            item(key = "h:" + kind.name) {
                                Text(
                                    kind.labelOf(strings),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = Space.SM, bottom = Space.XS),
                                )
                            }
                            items(list, key = { kind.name + ":" + it.anchor + ":" + it.title }) { hit ->
                                SearchResultRow(hit) { target -> onPick(target) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings[UiText.SEARCH_DLG_CLOSE]) }
        },
    )
}

/** 一条结果。锚认不出来的不给点 —— 点了也去不了任何地方，不如让它安静地显示成一条说明。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchResultRow(hit: GlobalSearch.Hit, onPick: (SearchTarget) -> Unit) {
    val target = remember(hit) { searchTargetOf(hit) }
    val detail = searchHitDetail(hit)
    val clickable = if (target == null) Modifier else Modifier.clickable { onPick(target) }
    Box(
        clickable
            .fillMaxWidth()
            .background(
                if (target == null) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                RoundedCornerShape(8.dp),
            )
            .padding(horizontal = Space.SM, vertical = Space.SM),
    ) {
        TooltipArea(
            tooltip = {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = if (detail.isBlank()) hit.title else hit.title + "\n" + detail,
                        modifier = Modifier.padding(horizontal = Space.SM, vertical = Space.XS),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
            },
            delayMillis = 520,
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    hit.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.isNotBlank()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (target == null) {
                Box(Modifier.width(1.dp))
            }
        }
        }
    }
}
