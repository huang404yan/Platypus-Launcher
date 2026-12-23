package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.ForeignGameRoots

@Composable
internal fun ImportFromDialog(
    found: List<ForeignGameRoots.Found>,
    scanning: Boolean,
    axolotlFound: List<FsPath>,
    axolotlScanning: Boolean,
    axolotlConverting: Boolean,
    axolotlMessage: String,
    onDismiss: () -> Unit,
    onPick: (FsPath) -> Unit,
    onPickAxolotl: (FsPath) -> Unit,
) {
    val strings = LocalUiStrings.current
    val scanningAny = scanning || axolotlScanning
    val locked = axolotlConverting || scanningAny
    AlertDialog(
        onDismissRequest = { if (!locked) onDismiss() },
        title = { Text(strings[UiText.IMPORT_DIRECTORY_TITLE]) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Text(
                    when {
                        scanningAny -> strings[UiText.IMPORT_DIRECTORY_SCANNING]
                        found.isEmpty() && axolotlFound.isEmpty() && axolotlMessage.isBlank() -> strings[UiText.IMPORT_DIRECTORY_NONE]
                        else -> strings[UiText.IMPORT_DIRECTORY_FOUND_NOTE]
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (found.isNotEmpty()) {
                    Text(
                        strings.importCategoryStandardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    found.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.source.labelOf(strings),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    item.path.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = Space.XS),
                                )
                            }
                            TextButton(onClick = { onPick(item.path) }, enabled = !locked) {
                                Text(strings[UiText.IMPORT_FROM_USE])
                            }
                        }
                    }
                }
                if (axolotlFound.isNotEmpty()) {
                    Text(
                        strings.importCategoryAxolotlTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    axolotlFound.forEach { root ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            Text(
                                root.text,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(
                                onClick = { onPickAxolotl(root) },
                                enabled = !locked,
                            ) {
                                Text(if (axolotlConverting) strings.axolotlConverting else strings.axolotlConvert)
                            }
                        }
                    }
                }
                if (axolotlMessage.isNotBlank()) {
                    Text(
                        axolotlMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !locked) {
                Text(strings[UiText.IMPORT_FROM_CLOSE])
            }
        },
    )
}
