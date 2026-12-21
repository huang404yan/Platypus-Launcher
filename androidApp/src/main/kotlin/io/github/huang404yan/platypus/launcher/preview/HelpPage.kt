package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 手机上的帮助页。
 *
 * 内容只讲安卓这条线能做的事 —— 桌面那份帮助（ui/HelpPage.kt）里有一半是「装 Forge」
 * 「开服」「备份存档」这类手机上没有的东西，照搬过来会让读者找不着北。
 *
 * 分成两栏：左边八章目录，右边一段可滚的正文。横屏两千多像素宽，左右分栏比一个
 * 长条往下滚更容易「我在第几章」；竖屏也照这个比例分，不会挤成一列。
 */
@Composable
internal fun HelpPage() {
    val strings = LocalUiStrings.current
    val chapters = strings.androidHelpChapters()
    var current by remember { mutableStateOf(chapters.first().id) }
    val chapter = chapters.firstOrNull { it.id == current } ?: chapters.first()
    Row(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .width(210.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            Text(
                text = strings[UiText.SUB_HELP],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = Space.SM),
            )
            chapters.forEach { item ->
                val selected = item.id == current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent,
                            MaterialTheme.shapes.small,
                        )
                        .clickable { current = item.id }
                        .padding(horizontal = Space.MD, vertical = Space.SM),
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .padding(start = Space.XL)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
            Text(
                text = chapter.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            if (chapter.intro.isNotEmpty()) {
                Text(
                    text = chapter.intro,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            chapter.sections.forEach { section ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = Space.LG, vertical = Space.MD),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    Text(
                        text = section.heading,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    section.lines.forEachIndexed { index, line ->
                        // 以「1. 」「2. 」开头的行是步骤，缩进一格并单列，读起来是清单；
                        // 其余当普通段落。这样数据里只写文本，不用给每行标类型。
                        val numbered = line.length > 2 && line[0] in '0'..'9' && line[1] == '.'
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (numbered) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(start = if (numbered) Space.MD else 0.dp),
                        )
                    }
                }
            }
            if (chapter.note.isNotEmpty()) {
                Text(
                    text = chapter.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = Space.LG),
                )
            }
        }
    }
}
