package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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

internal enum class ImportCategory { STANDARD, AXOLOTL }

@Composable
internal fun ImportFromDialog(
    category: ImportCategory?,
    found: List<Pair<FsPath, String>>,
    scanning: Boolean,
    axolotlFound: List<FsPath>,
    axolotlScanning: Boolean,
    axolotlConverting: Boolean,
    axolotlMessage: String,
    onPickCategory: (ImportCategory) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onPick: (FsPath) -> Unit,
    onPickAxolotl: (FsPath) -> Unit,
) {
    val strings = LocalUiStrings.current
    AlertDialog(
        onDismissRequest = { if (!axolotlConverting) onDismiss() },
        title = { Text(strings[UiText.IMPORT_FROM_TITLE]) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                when (category) {
                    null -> {
                        Text(
                            strings.importCategoryPrompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ImportCategoryOption(
                            title = strings.importCategoryStandardTitle,
                            body = strings.importCategoryStandardBody,
                            onClick = { onPickCategory(ImportCategory.STANDARD) },
                        )
                        ImportCategoryOption(
                            title = strings.importCategoryAxolotlTitle,
                            body = strings.importCategoryAxolotlBody,
                            onClick = { onPickCategory(ImportCategory.AXOLOTL) },
                        )
                    }

                    ImportCategory.STANDARD -> {
                        Text(
                            when {
                                scanning -> strings[UiText.IMPORT_FROM_SCANNING]
                                found.isEmpty() -> strings.androidImportNoneFound
                                else -> strings.androidImportFoundNote
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        found.forEach { (path, label) ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = Space.XS),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.SM),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        path.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = { onPick(path) }) { Text(strings[UiText.IMPORT_FROM_USE]) }
                            }
                        }
                    }

                    ImportCategory.AXOLOTL -> {
                        Text(
                            when {
                                axolotlScanning -> strings.axolotlScanning
                                axolotlFound.isEmpty() -> strings.axolotlNone
                                else -> strings.axolotlFoundNote
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        axolotlFound.forEach { root ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = Space.XS),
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
                                OutlinedButton(
                                    onClick = { onPickAxolotl(root) },
                                    enabled = !axolotlConverting && !axolotlScanning,
                                ) {
                                    Text(if (axolotlConverting) strings.axolotlConverting else strings.axolotlConvert)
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
                }
            }
        },
        dismissButton = if (category != null) {
            {
                TextButton(onClick = onBack, enabled = !axolotlConverting) {
                    Text(strings.importCategoryBack)
                }
            }
        } else {
            null
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !axolotlConverting) {
                Text(strings[UiText.IMPORT_FROM_CLOSE])
            }
        },
    )
}

@Composable
private fun ImportCategoryOption(title: String, body: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Space.MD),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
