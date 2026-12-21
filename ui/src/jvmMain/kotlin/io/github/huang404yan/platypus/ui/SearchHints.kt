package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.search.SearchKeywords
import io.github.huang404yan.platypus.core.engine.search.SearchTerm

/**
 * 搜索框下方的辅助内容：没填词时给几个常用词，中文搜空了时说明下一步。
 *
 * 中文查询本身不需要在这里翻译 —— [SearchKeywords.searchWord] 已经在发出请求前换成了
 * 英文，用户敲中文点搜索就直接拿到结果。所以本组件只在两种时刻出现：
 *
 * 1. 搜索框是空的：给这一类里常用的词，省得用户对着空框想；
 * 2. 中文查询搜空了：说明 Modrinth 只认英文，并给一个把叫法报给我们的入口。
 *
 * 曾经的设计是「一看到中文就常驻提示 + 可点的英文候选」，那等于把词库该干的活推回给用户：
 * 不点候选就没有结果。现在只在真的没结果时出现。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChineseSearchHint(
    query: String,
    kind: SearchTerm.Kind,
    /** 已经搜过一轮、结果确实为空，且不是网络/解析这类失败（那种由页面自己报错）。 */
    noResults: Boolean,
    onPick: (String) -> Unit,
    onFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalUiStrings.current
    if (query.isBlank()) {
        PopularWords(kind, onPick, modifier)
        return
    }
    if (!noResults || !SearchKeywords.looksCjk(query)) return

    // 词库里有这条叫法，说明已经按它对应的英文词搜过了还没结果；
    // 没有则意味着这一串压根没发出去 —— 两种情况的下一步不一样，别写成一句。
    val translated = SearchKeywords.translate(query, kind, limit = 1).firstOrNull()

    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(
                if (translated == null) {
                    strings[UiText.SEARCH_HINT_NO_TERM]
                } else {
                    strings[UiText.SEARCH_HINT_TRIED]
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                if (translated == null) {
                    strings[UiText.SEARCH_HINT_MODRINTH_NOTE]
                } else {
                    strings.searchModrinthTried(translated)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onFeedback) {
                Text(strings[UiText.SEARCH_HINT_FEEDBACK])
            }
        }
    }
}


/** 反馈入口：把词库缺的中文叫法报给我们。放在这里而不是各页各拼一次，URL 只写一遍。 */
internal fun searchFeedbackUrl(): String = Brand.HOMEPAGE + "/issues"

/** 反馈打开后的确认话术。 */
internal fun searchFeedbackOpened(strings: UiStrings = UiStringsZhCn): String =
    strings[UiText.SEARCH_FEEDBACK_OPENED]

/** 打开反馈页并把结果说成一句话。页面拿不到后端时只提示一句，不假装成功。 */
internal fun openSearchFeedback(
    shell: SystemShell?,
    strings: UiStrings = UiStringsZhCn,
    onNotice: (String) -> Unit,
) {
    onNotice(shellNotice(openUrl(shell, searchFeedbackUrl(), strings), searchFeedbackOpened(strings), strings))
}

/** 还没想好搜什么时给几个起点：比一句「输入名字后点搜索」更能让人动手。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PopularWords(
    kind: SearchTerm.Kind,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalUiStrings.current
    val popular = SearchKeywords.popular(kind)
    if (popular.isEmpty()) return
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(
                strings[UiText.SEARCH_HINT_POPULAR],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                popular.forEach { term ->
                    AssistChip(
                        onClick = { onPick(term.en) },
                        label = { Text(strings.searchTermChip(term.zh, term.en)) },
                    )
                }
            }
        }
    }
}
