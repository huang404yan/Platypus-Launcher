package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight

/**
 * 页面分区的承载（docs/94 R6，docs/76 的分区承载口径），LaunchPage 与
 * DownloadsPage 等页共用：给每类元素一张 surface 卡——页面 background →
 * 容器底 → 卡片 surface 走满三层底色。
 */
@Composable
internal fun SectionBlock(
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
}
