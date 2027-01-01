package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.guide.EmptyGuide

/**
 * 列表空着时的那张引导卡：一句标题、一句为什么空、最多三条下一步，右下角一颗能直接点的按钮。
 *
 * 以前这里只有一行灰字（`Hint`）。灰字说的是「现在是什么样」，没说「那我该干什么」——
 * 第一次打开启动器的人盯着「还没有扫描」会先去找设置。这张卡把下一步做成按钮，
 * 点完就落在真正要做的那个动作上，不用回头找。
 *
 * 卡片的形状与 [ServerStatusCard] 一致（surfaceVariant 底、圆角、内边距 14dp），
 * 两处空状态与诊断卡在同一页里并排时不会一个像卡片一个像一段字。
 */
@Composable
internal fun EmptyGuideCard(
    card: EmptyGuide.Card,
    modifier: Modifier = Modifier,
    uiMode: UiMode = UiMode.DEFAULT,
    onAction: (EmptyGuide.Action) -> Unit = {},
) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (uiMode == UiMode.SIMPLE) Color.Transparent
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.LG),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(
                card.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                card.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (card.steps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    card.steps.forEachIndexed { index, step ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            // 步骤用数字而不是圆点：三步以内的顺序是有意义的（先确认目录再点扫描），
                            // 圆点会让人以为三条可以随便挑一条做。
                            Text(
                                (index + 1).toString() + ".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                step,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (card.hasAction) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    OutlinedButton(onClick = { onAction(card.action) }) { Text(card.actionLabel) }
                }
            }
        }
    }
}
