package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults
import io.github.huang404yan.platypus.core.engine.launch.GameLanguage

/**
 * 「启动设置」：进游戏前要定下来的那几件事 —— 目录、内存、Java。
 *
 * 离线用户名那张卡删掉了（2026-11-15）：名字是**每一次启动**才确定的东西，
 * 跟「这一局用谁的身份」是同一件事，所以挪到启动页左栏那三格底下填。
 * 留在设置页只会让人以为得先去注册一个名字才能玩。
 *
 * 内存这一块是一条滑条、一排常用档位，外加一个「自动」开关（2026-11-16 两次改动叠出来的）。
 *
 * 先是把假的「自动分配」删了：那个开关在 core 里没有任何读取方，勾上也不会改变 -Xmx，
 * 留着只会让人以为它在起作用。后来发现「自动」这个需求本身是真的 —— 启动器发给别人用，
 * 写死 2048 MB 在 8 GB 机器上会爆、在 64 GB 机器上浪费 —— 于是换成一个**真算**的自动：
 * 取物理内存的四成，见 [io.github.huang404yan.platypus.core.engine.instance.MemoryDefaults]。
 * 差别在于这个自动值真的会写进 defaultMemoryMb 并在启动时落到实例上，而不是一个死开关。
 *
 * 「内存优化」那个勾选框删了（同一天）：它在 core 里同样没有任何读取方，勾上不会往
 * JVM 参数里加哪怕一条 —— 一个勾了没反应的勾比没有更糟。真要做优化参数，得先让启动链
 * 认它，再回来加界面。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LaunchTab(
    backend: LauncherBackend?,
    /** 这一页的临时提示：把文字与「是不是错误」一起写回上层那行 notice。 */
    onNotice: (text: String, isError: Boolean) -> Unit,
    gameRoot: String,
    onGameRootChange: (String) -> Unit,
    memoryText: String,
    onMemoryChange: (String) -> Unit,
    memoryAuto: Boolean,
    autoMemoryMb: Int,
    onMemoryAutoChange: (Boolean) -> Unit,
    /** 内存值显示单位偏好（AUTO / MB / GB），只管显示，不影响写入的数。 */
    memoryUnit: String,
    onMemoryUnitChange: (String) -> Unit,
    defaultIsolation: Boolean,
    onDefaultIsolationChange: (Boolean) -> Unit,
    gameLanguage: String,
    onGameLanguageChange: (String) -> Unit,
    loaded: Boolean,
    onResetDefaults: () -> Unit,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。默认完整档：未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_ROOT_TITLE],
            strings[UiText.SETTINGS_LAUNCH_ROOT_HINT],
            uiMode = uiMode,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                OutlinedTextField(
                    value = gameRoot,
                    onValueChange = onGameRootChange,
                    modifier = Modifier.weight(1f),
                    label = { Text(strings[UiText.SETTINGS_LAUNCH_ROOT_LABEL]) },
                    singleLine = true,
                    enabled = loaded,
                    placeholder = { Text(strings[UiText.SETTINGS_LAUNCH_ROOT_PLACEHOLDER]) },
                )
                OutlinedButton(
                    onClick = {
                        pickDirectory(backend?.filePickers, strings[UiText.SETTINGS_LAUNCH_ROOT_PICK_TITLE], gameRoot, onFailure = { onNotice(it, true) })
                            ?.let { onGameRootChange(it.text) }
                    },
                    enabled = loaded,
                ) { Text(strings[UiText.SETTINGS_LAUNCH_PICK]) }
            }
        }

        // 换盘单独一张卡：它不是「改个默认值」，而是一次几十 G 的文件搬运，
        // 放在同一个卡里会让人以为填完路径再点保存就搬完了。
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        GameRootRelocationCard(
            backend = backend,
            currentRoot = gameRoot,
            onRelocated = { newRoot ->
                // 搬迁自己已经把设置写过了（见 rewriteAfterRelocation），这里只更新界面上的那一格。
                onGameRootChange(newRoot)
            },
            onNotice = onNotice,
            enabled = loaded,
            uiMode = uiMode,
        )

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_MEMORY_TITLE],
            strings[UiText.SETTINGS_LAUNCH_MEMORY_HINT],
            uiMode = uiMode,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.SETTINGS_LAUNCH_MEMORY_AUTO], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (SystemMemory.totalMb > 0) {
                            strings.memoryAutoLine(
                                SystemMemory.totalMb / 1024,
                                autoMemoryMb,
                                memoryPresetLabel(autoMemoryMb),
                                MemoryDefaults.AUTO_PERCENT,
                            )
                        } else {
                            strings.memoryNoTotalLine(autoMemoryMb)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = memoryAuto, onCheckedChange = onMemoryAutoChange, enabled = loaded)
            }
            MemorySlider(
                valueMb = memoryText.trim().toIntOrNull() ?: autoMemoryMb,
                onChange = { onMemoryChange(it.toString()) },
                // 自动模式下这条滑条只是把算出来的数画出来，不让拖 —— 拖了就该切成手动，
                // 而「拖一下就悄悄改掉另一个开关」比灰着更难理解。
                enabled = loaded && !memoryAuto,
                showPresets = !memoryAuto,
            )
            // 显示单位三选一（2026-12-31 走查反馈）：习惯 GB 与习惯 MB 的人各选各的。
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                listOf(
                    "AUTO" to UiText.SETTINGS_MEMORY_UNIT_AUTO,
                    "MB" to UiText.SETTINGS_MEMORY_UNIT_MB,
                    "GB" to UiText.SETTINGS_MEMORY_UNIT_GB,
                ).forEach { (raw, key) ->
                    if (memoryUnit == raw) {
                        Button(onClick = { }, enabled = false) { Text(strings[key]) }
                    } else {
                        OutlinedButton(onClick = { onMemoryUnitChange(raw) }, enabled = loaded) {
                            Text(strings[key])
                        }
                    }
                }
            }
            Text(
                if (memoryAuto) {
                    strings[UiText.SETTINGS_LAUNCH_MEMORY_AUTO_HINT]
                } else {
                    strings.memoryManualHint(Instance.MIN_MEMORY_MB, Instance.MAX_MEMORY_MB)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_ISOLATION_TITLE],
            strings[UiText.SETTINGS_LAUNCH_ISOLATION_HINT],
            uiMode = uiMode,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.MD),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings[UiText.SETTINGS_LAUNCH_ISOLATION_ON], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (defaultIsolation) {
                            strings[UiText.SETTINGS_LAUNCH_ISOLATION_ON_NOTE]
                        } else {
                            strings[UiText.SETTINGS_LAUNCH_ISOLATION_OFF_NOTE]
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = defaultIsolation,
                    onCheckedChange = onDefaultIsolationChange,
                    enabled = loaded,
                )
            }
        }

        SettingCard(
            strings[UiText.SETTINGS_LAUNCH_LANGUAGE_TITLE],
            strings[UiText.SETTINGS_LAUNCH_LANGUAGE_HINT],
            uiMode = uiMode,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    // 启动器自己只有中文界面，没有「跟随启动器语言」这回事 —— 这一格能跟随的
                    // 只有操作系统的语言，所以文案得说清楚，否则用户会以为跟着界面走。
                    if (gameLanguage.isBlank()) {
                        strings.gameLanguageFollowLine(
                            GameLanguage.systemDefault(),
                            GameLanguage.labelOf(GameLanguage.systemDefault()),
                        )
                    } else {
                        strings.gameLanguageFixedLine(gameLanguage, GameLanguage.labelOf(gameLanguage))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    val options = listOf(GameLanguage.Choice("", strings[UiText.SETTINGS_LAUNCH_LANGUAGE_FOLLOW])) + GameLanguage.CHOICES
                    options.forEach { choice ->
                        val picked = choice.id == gameLanguage
                        if (picked) {
                            Button(onClick = { onGameLanguageChange(choice.id) }, enabled = loaded) {
                                Text(choice.label)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onGameLanguageChange(choice.id) },
                                enabled = loaded,
                            ) { Text(choice.label) }
                        }
                    }
                }
            }
        }

        OutlinedButton(onClick = onResetDefaults, enabled = loaded) {
            Text(strings[UiText.SETTINGS_RESET])
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与 SettingsPage 同款，跨文件不可见只好各复制一份）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}
