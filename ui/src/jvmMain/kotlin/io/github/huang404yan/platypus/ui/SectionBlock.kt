package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 页面分区的承载（docs/94 R6，docs/76 的分区承载口径），LaunchPage 与
 * DownloadsPage 等页共用：完整档给每类元素一张 surface 卡——页面 background →
 * 容器底 → 卡片 surface 走满三层底色；简洁档单层不铺底，块与块之间由调用方
 * 画一条 1dp outlineVariant 分隔线分界。两档差异只写在这一个组件里。
 */
@Composable
internal fun SectionBlock(
    mode: UiMode,
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    @Composable
    fun SectionTitle() {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
    if (mode == UiMode.FULL) {
        Card(
            modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                Modifier.padding(Space.MD),
                verticalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                SectionTitle()
                content()
            }
        }
    } else {
        Column(
            modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            SectionTitle()
            content()
        }
    }
}

/**
 * 简洁档的分区界线：完整档靠卡片底色分界，不画线。
 * 各页共用这一处实现，线色取 outlineVariant 本体，不再各自复制降 alpha 的版本。
 */
@Composable
internal fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}
