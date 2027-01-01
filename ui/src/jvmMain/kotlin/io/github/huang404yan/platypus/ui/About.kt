package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.Credit
import io.github.huang404yan.platypus.core.CreditKind
import io.github.huang404yan.platypus.core.Credits
import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.system.SystemShell
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/**
 * 关于页。免责声明必须在这里完整出现一次，
 * 措辞取自 core 的 Brand，不在界面里另写一份。
 *
 * 致谢段与 NOTICE 同源（都在 core 的 Credits 里）：有项目真的被搬了代码时，
 * 改一处就够，不会出现「关于页说没抄、NOTICE 里却写着抄了」这种自相矛盾。
 */
@Composable
fun AboutPage(
    backend: LauncherBackend? = null,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层。分段界线沿用页面既有的 HorizontalDivider，不另画。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val shell = backend?.systemShell
    val strings = LocalUiStrings.current
    var notice by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(strings[UiText.ABOUT_TITLE], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        Text(
            if (Brand.isPreview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            if (Brand.isPreview) Brand.PREVIEW_NAME_EN else Brand.NAME_EN,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            if (Brand.isPreview) Brand.PREVIEW_SLOGAN else Brand.SLOGAN,
            style = MaterialTheme.typography.bodyMedium,
        )

        Spacer(Modifier.height(Space.XS))
        HorizontalDivider()

        InfoRow(strings[UiText.ABOUT_VERSION_LABEL], Brand.version)
        InfoRow(
            strings[UiText.ABOUT_CHANNEL_LABEL],
            when {
                // 空壳包要单独说出来：它看着和完整版一模一样，只有下载页是空的，
                // 不在这里写明「这个包不带服务地址」，用户只会以为它坏了。
                Endpoints.shell -> strings[UiText.ABOUT_CHANNEL_SHELL]
                Brand.isPreview -> strings[UiText.ABOUT_CHANNEL_PREVIEW]
                else -> strings[UiText.ABOUT_CHANNEL_STABLE]
            },
        )
        if (Endpoints.shell) {
            Text(
                Endpoints.SHELL_HINT,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoRow(strings[UiText.ABOUT_LICENSE_LABEL], "Apache-2.0")
        // 仓库地址以前只是一段能选中的文字。用户 2026-11-25 要求「关于页贴出项目地址」，
        // 贴在页面上还不够 —— 得能点开，否则还要人手抄一遍。
        InfoRowLink(strings[UiText.ABOUT_REPO_LABEL], Brand.HOMEPAGE) { notice = openUrlNotice(shell, it, strings) }

        Spacer(Modifier.height(Space.XS))
        DownloadGuide(strings, uiMode = uiMode) { notice = openUrlNotice(shell, it, strings) }

        // 绿色 zip 版不显示检查更新（更新包体不好用）；安装版保留。
        if (backend?.isInstalledEdition != false) {
            Spacer(Modifier.height(Space.XS))
            UpdateSection(uiMode = uiMode) { notice = openUrlNotice(shell, it, strings) }
        }

        Spacer(Modifier.height(Space.XS))
        HorizontalDivider()

        CreditsSection(strings) { notice = openUrlNotice(shell, it, strings) }

        Spacer(Modifier.height(Space.XS))
        HorizontalDivider()

        DonateSection(strings, uiMode = uiMode) { notice = openUrlNotice(shell, it, strings) }

        Spacer(Modifier.height(Space.XS))
        HorizontalDivider()

        Text(strings[UiText.ABOUT_DISCLAIMER_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    Brand.DISCLAIMER_ZH,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    Brand.DISCLAIMER_EN,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        NoticeFade(notice) { shown ->
            Text(
                shown,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 怎么下载。
 *
 * 编译好的包只在发布页，仓库里只有源码 —— 这件事必须写在关于页里，
 * 因为拿到包的人不一定回过仓库，而「想换个版本 / 想给朋友的电脑装一份」的人一定会来这一页找。
 *
 * 两条产品线各讲一句就够，展开讲放在 README 与发布说明里：
 * 正式版是完整包（内置应用 ID 与服务地址），孵化版发布出去的是空壳（两样都得自己填）。
 * 安卓的孵化版（开源版）不发产物、只公开源码，所以这里只提一句怎么拿源码，不指向发布页。
 */
@Composable
private fun DownloadGuide(strings: UiStrings, uiMode: UiMode = UiMode.FULL, onOpenUrl: (String) -> Unit) {
    val body: @Composable () -> Unit = {
        Text(
            strings[UiText.ABOUT_DOWNLOAD_INTRO],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            strings[UiText.ABOUT_DOWNLOAD_DESKTOP],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            strings[UiText.ABOUT_DOWNLOAD_ANDROID],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { onOpenUrl(Brand.RELEASES) }) {
            Text(strings[UiText.ABOUT_OPEN_RELEASES])
        }
    }
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(strings[UiText.ABOUT_DOWNLOAD_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            body()
        }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(strings[UiText.ABOUT_DOWNLOAD_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                body()
            }
        }
    }
}

/**
 * 用系统默认浏览器打开一个网址，返回一句可以直接显示的提示。
 *
 * 打不开时不再「什么都不做」：地址仍印在按钮上，但用户点了没反应会以为按钮坏了。
 * 现在至少说一句为什么，并把地址再贴一遍。
 */
private fun openUrlNotice(shell: SystemShell?, url: String, strings: UiStrings): String {
    if (url.isBlank()) return strings[UiText.ABOUT_NO_URL]
    return shellNotice(openUrl(shell, url, strings), strings.aboutOpenedIn(url), strings)
}

/**
 * 开源致谢。按 CreditKind 分组（真的用了代码 / 设计参考 / 格式与协议 / 运行时依赖与资产），
 * 每组都带一句「这一类是什么」，否则用户看到 GPL-3.0 会以为自己装了个 GPL 启动器。
 */
@Composable
private fun CreditsSection(strings: UiStrings, onOpenUrl: (String) -> Unit) {
    Text(strings[UiText.ABOUT_CREDITS_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Text(
        Credits.INTRO_ZH,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    for (kind in CreditKind.entries) {
        val group = Credits.of(kind)
        if (group.isEmpty()) continue
        Text(
            strings.aboutKindGroup(kind.labelOf(strings), group.size),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = Space.XS),
        )
        Text(
            strings[
                when (kind) {
                    CreditKind.CODE -> UiText.ABOUT_KIND_CODE
                    CreditKind.REFERENCE -> UiText.ABOUT_KIND_REFERENCE
                    CreditKind.SPEC -> UiText.ABOUT_KIND_SPEC
                    CreditKind.LIBRARY -> UiText.ABOUT_KIND_LIBRARY
                },
            ],
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                for (item in group) {
                    CreditCard(item, strings, onOpenUrl)
                }
            }
        }
    }
}

@Composable
private fun CreditCard(item: Credit, strings: UiStrings, onOpenUrl: (String) -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    item.license,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.note.isNotBlank()) {
                Text(
                    item.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.licenseUrl.isNotBlank()) {
                // 自定义许可的条款全文：光写「按对方许可」读者没法核对，得能点开。
                TextButton(
                    onClick = { onOpenUrl(item.licenseUrl) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) {
                    Text(
                        strings.aboutLicenseTerms(item.licenseUrl),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (item.url.isNotBlank()) {
                // 地址本身也印出来：链接会失效，看得见才抄得下来。
                TextButton(
                    onClick = { onOpenUrl(item.url) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) {
                    Text(
                        item.url,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

/**
 * 打赏入口。
 *
 * 两件事必须分开摆，别混成一句「感谢支持」：
 * 1. 参考过的项目，原作者自己开的入口 —— 这是别人的，我们只是把路指出来。**只增不减**：
 *    后来的人可以给更多条目补上，但已经写在这儿的不能删、不能改成不可点的纯文字。
 * 2. 本项目自己的入口 —— 没开户就明说「暂未开设」，不画空按钮。
 *
 * 为什么不用一个通用的「捐赠」按钮：用户点进去得知道钱进了谁的口袋。
 * 把所有人的链接并排放在一起、标清名字，比藏在一个二级弹窗里诚实。
 */
@Composable
private fun DonateSection(strings: UiStrings, uiMode: UiMode = UiMode.FULL, onOpenUrl: (String) -> Unit) {
    Text(strings[UiText.ABOUT_DONATE_TITLE], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Text(
        strings[UiText.ABOUT_DONATE_INTRO],
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val withDonate = Credits.items.filter { it.donateUrl.isNotBlank() }
    if (withDonate.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.XS), modifier = Modifier.padding(top = Space.XS)) {
            for (item in withDonate) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onOpenUrl(item.donateUrl) }) {
                        Text(strings[UiText.ABOUT_DONATE_GO])
                    }
                }
            }
        }
    }

    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth().padding(top = Space.XS), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
            Text(strings[UiText.ABOUT_SELF_TITLE], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            if (Brand.SELF_DONATE_URL.isBlank()) {
                // 没开户就直说。留一个灰按钮或者「即将上线」都算骗点击。
                Text(
                    Brand.SELF_DONATE_NONE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TextButton(onClick = { onOpenUrl(Brand.SELF_DONATE_URL) }) {
                    Text(strings[UiText.ABOUT_SELF_DONATE])
                }
            }
        }
    } else {
        Card(
            Modifier.fillMaxWidth().padding(top = Space.XS),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                Text(strings[UiText.ABOUT_SELF_TITLE], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (Brand.SELF_DONATE_URL.isBlank()) {
                    Text(
                        Brand.SELF_DONATE_NONE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    TextButton(onClick = { onOpenUrl(Brand.SELF_DONATE_URL) }) {
                        Text(strings[UiText.ABOUT_SELF_DONATE])
                    }
                }
            }
        }
    }
}

/** 一行「标签 + 可点链接」。地址本身也显示出来，因为链接会失效，看得见才抄得下来。 */
@Composable
private fun InfoRowLink(label: String, url: String, onOpenUrl: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { onOpenUrl(url) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text(url, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
