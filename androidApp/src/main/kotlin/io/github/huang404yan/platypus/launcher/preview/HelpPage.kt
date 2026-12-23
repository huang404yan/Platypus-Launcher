package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 手机上的帮助页：宽屏左边八章目录、右边正文，窄屏切换成横向章节条加单列正文。
 */
@Composable
internal fun HelpPage() {
    val strings = LocalUiStrings.current
    val chapters = strings.androidHelpChapters()
    var current by remember { mutableStateOf(chapters.first().id) }
    val chapter = chapters.firstOrNull { it.id == current } ?: chapters.first()
    val body: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier = modifier.verticalScroll(rememberScrollState()),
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 560.dp
        if (compact) {
            Column(Modifier.fillMaxSize()) {
                Text(
                    text = strings[UiText.SUB_HELP],
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = Space.SM),
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = Space.SM),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    items(chapters, key = { it.id }) { item ->
                        val selected = item.id == current
                        Box(
                            modifier = Modifier
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                                    RoundedCornerShape(8.dp),
                                )
                                .touchTargetClickable { current = item.id }
                                .padding(horizontal = Space.MD, vertical = Space.SM),
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
                body(Modifier.weight(1f).fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.width(210.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(Space.XS),
                ) {
                    item {
                        Text(
                            text = strings[UiText.SUB_HELP],
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = Space.SM),
                        )
                    }
                    items(chapters, key = { it.id }) { item ->
                        val selected = item.id == current
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        Color.Transparent
                                    },
                                    MaterialTheme.shapes.small,
                                )
                                .touchTargetClickable { current = item.id }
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
                body(Modifier.weight(1f).fillMaxHeight().padding(start = Space.XL))
            }
        }
    }
}
