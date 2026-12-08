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

/**
 * 关于页。免责声明必须在这里完整出现一次，
 * 措辞取自 core 的 Brand，不在界面里另写一份。
 *
 * 致谢段与 NOTICE 同源（都在 core 的 Credits 里）：有项目真的被搬了代码时，
 * 改一处就够，不会出现「关于页说没抄、NOTICE 里却写着抄了」这种自相矛盾。
 */
@Composable
fun AboutPage(backend: LauncherBackend? = null) {
    val shell = backend?.systemShell
    var notice by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("关于", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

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

        Spacer(Modifier.height(4.dp))
        HorizontalDivider()

        InfoRow("版本", Brand.version)
        InfoRow(
            "通道",
            when {
                // 空壳包要单独说出来：它看着和完整版一模一样，只有下载页是空的，
                // 不在这里写明「这个包不带服务地址」，用户只会以为它坏了。
                Endpoints.shell -> "孵化版 · 开源版（空壳，不含下载与搜索服务地址）"
                Brand.isPreview -> "孵化版（Platypus Preview）"
                else -> "正式版（Platypus Launcher）"
            },
        )
        if (Endpoints.shell) {
            Text(
                Endpoints.SHELL_HINT,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoRow("协议", "Apache-2.0")
        // 仓库地址以前只是一段能选中的文字。用户 2026-11-25 要求「关于页贴出项目地址」，
        // 贴在页面上还不够 —— 得能点开，否则还要人手抄一遍。
        InfoRowLink("仓库", Brand.HOMEPAGE) { notice = openUrlNotice(shell, it) }

        Spacer(Modifier.height(4.dp))
        DownloadGuide { notice = openUrlNotice(shell, it) }

        Spacer(Modifier.height(4.dp))
        UpdateSection { notice = openUrlNotice(shell, it) }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider()

        CreditsSection { notice = openUrlNotice(shell, it) }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider()

        DonateSection { notice = openUrlNotice(shell, it) }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider()

        Text("免责声明", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
private fun DownloadGuide(onOpenUrl: (String) -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("怎么下载", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "编译好的包只放在发布页，仓库里只有源码。桌面端（Windows / Linux）与安卓端都在同一页。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "桌面端分两条线。正式版是完整包，内置应用 ID 与服务地址，装完就能联网。" +
                    "孵化版发布出去的那一份是空壳，应用 ID 与下载地址都得自己填；" +
                    "填过一次就一直记住，程序升级不会冲掉。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "安卓端以正式版为主，另一条线也是孵化版（也就是开源版），只公开源码、不发安装包，想要就自己编一份。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { onOpenUrl(Brand.RELEASES) }) {
                Text("打开发布页")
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
private fun openUrlNotice(shell: SystemShell?, url: String): String {
    if (url.isBlank()) return "这里没有填地址。"
    return shellNotice(openUrl(shell, url), "已用默认浏览器打开：" + url)
}

/**
 * 开源致谢。按 CreditKind 分组（真的用了代码 / 设计参考 / 格式与协议 / 运行时依赖与资产），
 * 每组都带一句「这一类是什么」，否则用户看到 GPL-3.0 会以为自己装了个 GPL 启动器。
 */
@Composable
private fun CreditsSection(onOpenUrl: (String) -> Unit) {
    Text("开源致谢", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Text(
        Credits.INTRO_ZH,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    for (kind in CreditKind.entries) {
        val group = Credits.of(kind)
        if (group.isEmpty()) continue
        Text(
            "${kind.label} · ${group.size}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            kindExplanation(kind),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (item in group) {
                    CreditCard(item, onOpenUrl)
                }
            }
        }
    }
}

@Composable
private fun CreditCard(item: Credit, onOpenUrl: (String) -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        "许可条款：" + item.licenseUrl,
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
private fun DonateSection(onOpenUrl: (String) -> Unit) {
    Text("打赏", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Text(
        "以下入口都是各位原作者自己公开的。这个启动器的设计参考了他们的作品，觉得好用请直接支持他们。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val withDonate = Credits.items.filter { it.donateUrl.isNotBlank() }
    if (withDonate.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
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
                        Text("去支持")
                    }
                }
            }
        }
    }

    Card(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("本项目", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            if (Brand.SELF_DONATE_URL.isBlank()) {
                // 没开户就直说。留一个灰按钮或者「即将上线」都算骗点击。
                Text(
                    Brand.SELF_DONATE_NONE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TextButton(onClick = { onOpenUrl(Brand.SELF_DONATE_URL) }) {
                    Text("支持鸭嘴兽")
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

/** 每一类致谢到底意味着什么 —— 尤其要让用户分清「GPL 代码没进这个项目」。 */
private fun kindExplanation(kind: CreditKind): String = when (kind) {
    CreditKind.CODE -> "这些项目的实现被用进了本项目，版权归原作者，按各自的许可使用；本项目的修改同样以 Apache-2.0 发布。"
    CreditKind.REFERENCE -> "只看过它们的文档、issue 与源码来理解问题怎么解，代码是自己重写的；上面这些项目的 GPL 或专有代码没有进入本项目。"
    CreditKind.SPEC -> "用的是公开的接口、数据格式或社区约定，没有链接也没有修改对方的代码。"
    CreditKind.LIBRARY -> "运行时要用的第三方库与资产，各自保留原版权与许可；其中由用户自己触发的下载不进安装包。"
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
