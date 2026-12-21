package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.launch.LogFilter

/**
 * 日志区上方那条过滤条：级别一排、来源一列、关键词一格。
 *
 * 为什么级别用 [FilterChip] 而不是下拉：这一排一共七个，横着铺开比「点开再选」少一次点击，
 * 而且当前选的是哪一档一眼看得见 —— 下拉收起之后只剩一个词，容易忘了自己还在筛。
 * 来源可能几十个（每个线程一个），用同样一排会溢出，所以来源走下拉式展开卡。
 */
@Composable
internal fun LogFilterBar(
    query: LogFilter.Query,
    sources: List<String>,
    tally: LogFilter.Tally,
    onChange: (LogFilter.Query) -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LOG_LEVEL_CHOICES.forEach { level ->
                FilterChip(
                    selected = query.minLevel == level,
                    onClick = { onChange(query.copy(minLevel = level)) },
                    label = { Text(logLevelLabel(level, strings)) },
                )
            }
        }

        val counts = logTallyText(tally, strings)
        if (counts.isNotEmpty()) {
            Text(
                counts,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogSourcePicker(
                sources = sources,
                picked = query.source,
                onPick = { onChange(query.copy(source = it)) },
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = query.keyword,
                onValueChange = { onChange(query.copy(keyword = it)) },
                singleLine = true,
                label = { Text(strings[UiText.LOG_KEYWORD_LABEL]) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                // 回车只是收起输入法：这一格是边打边筛的，没有「提交」这个动作。
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            if (query.isActive) {
                TextButton(onClick = { onChange(LogFilter.Query()) }) {
                    Text(strings[UiText.LOG_CLEAR])
                }
            }
        }
    }
}

/**
 * 来源选择：收起时是一颗按钮，点开在下面铺一张卡。
 *
 * 与下载页的 LoaderPickerRow、工具页的实例下拉同一个做法 —— Compose MP 桌面端的弹层菜单
 * 在桌面点击上不稳，而这里的选项本来也不多，铺开不占地方。
 */
@Composable
private fun LogSourcePicker(
    sources: List<String>,
    picked: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val strings = LocalUiStrings.current
    Column(modifier) {
        OutlinedButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(
                strings.logSourceButton(picked),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (!expanded) return@Column
        Card(
            Modifier.fillMaxWidth().padding(top = Space.XS),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                // 空串就是「全部」，它永远排第一：选了具体来源之后想退回去，第一眼就能找到。
                (listOf("") + sources).forEach { option ->
                    val isSelected = option == picked
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable {
                                onPick(option)
                                expanded = false
                            }
                            .padding(horizontal = Space.MD, vertical = Space.MD),
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        Text(
                            if (isSelected) "●" else "○",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            if (option.isBlank()) strings[UiText.LOG_SOURCE_ALL_OPTION] else option,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}
