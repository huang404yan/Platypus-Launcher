package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiText


/**
 * 帮助页：给玩家看的说明书。
 *
 * 与本地那五十多篇开发记录（docs/，不进仓库）的区别：那些写给改代码的人看（为什么这么设计、
 * 当时差在哪、协议字段怎么排）；这一页写给**打开启动器的人**看，只回答「我要做这件事，
 * 该点哪里」。两份东西都必要，但不能互相替代 —— 开发记录里一句「parseMcbbs 第一步查
 * addons[game]」对玩家毫无意义，而「整合包装完在启动页的版本选择里」这句话在开发记录里又太浅。
 *
 * 章节列表为什么从左侧栏挪到页面顶部：改版后一级项只有五项，「更多」下面还挂着
 * 「关于」与「诊断」，八章要是都摊进左列，左列会变成十几行，把「关于」挤到看不见。
 * 章节是「读完一章换下一章」的线性阅读，横排 chips 比竖排列表更贴这个动作。
 *
 * ## 正文为什么不在这个文件里
 *
 * 这 8 章、25 节、82 行字是这个应用里最长的一段文案，而它讲的全是「按钮在哪」——
 * 界面一动它就跟着过期。把它跟排版放在一起，改一句文案要翻到 3000 行之外；更要紧的是
 * 它得一语一份。所以正文搬进了 core 的 [io.github.huang404yan.platypus.core.engine.i18n.HelpChapterText]，
 * 这里只留两样东西：见 [helpChapters] 与各章的「去这里」跳哪。
 */

/** 手册的一小节：一个标题加若干行正文。 */
data class HelpSection(val heading: String, val lines: List<String>)

/**
 * 手册的一章。
 *
 * @param target 点「去这里」要去的地方；null 表示这一章没有对应的页面可去。
 *   类型是 [NavTarget] 而不是 [Page]：有两章要去的是副页面（版本选择、版本设置），
 *   只在顶部五项里打转的话，用户看完「存档怎么备」还是找不到那一页。
 */
data class HelpChapter(
    val id: String,
    val label: String,
    val title: String,
    val intro: String,
    val sections: List<HelpSection>,
    val target: NavTarget? = null,
)

const val HELP_TAB_START = "start"
const val HELP_TAB_INSTALL = "install"
const val HELP_TAB_ACCOUNT = "account"
const val HELP_TAB_LAUNCH = "launch"
const val HELP_TAB_LINK = "link"
const val HELP_TAB_SERVER = "server"
const val HELP_TAB_SAVES = "saves"
const val HELP_TAB_PROBLEM = "problem"

/**
 * 章节 id → 「去这里」按钮的落点。
 *
 * 只留这一张表在这里，是因为 [NavTarget] 属于界面层的导航结构，core 那一层
 * 不该知道主界面是用顶部五项还是抽屉摆页面的。id 与 core 手册里的一致；
 * 表里没有的章（现在没有）就没有「去这里」按钮，页面不会因为缺一行而画错。
 */
private fun helpTargetOf(id: String): NavTarget? = when (id) {
    HELP_TAB_START -> NavTarget.Tab(Page.DOWNLOAD, DOWNLOAD_TAB_VANILLA)
    HELP_TAB_INSTALL -> NavTarget.Tab(Page.DOWNLOAD, DOWNLOAD_TAB_MODS)
    HELP_TAB_ACCOUNT -> NavTarget.Tab(Page.SETTINGS, SETTINGS_TAB_ACCOUNT)
    HELP_TAB_LAUNCH -> NavTarget.Tab(Page.LAUNCH)
    HELP_TAB_LINK -> NavTarget.Tab(Page.LINK)
    HELP_TAB_SERVER -> NavTarget.Tab(Page.DOWNLOAD, DOWNLOAD_TAB_SERVER)
    HELP_TAB_SAVES -> NavTarget.InstanceSelect
    HELP_TAB_PROBLEM -> NavTarget.Tab(Page.MORE, MORE_TAB_ABOUT)
    else -> null
}

/**
 * 手册：正文从 core 取，跳转落点由 [helpTargetOf] 补上。
 *
 * @param strings 用哪一份语言；给默认值是为了让测试与预览不必先造一个 CompositionLocal。
 */
fun helpChapters(strings: UiStrings = UiStringsZhCn): List<HelpChapter> =
    strings.helpChapters().map { chapter ->
        HelpChapter(
            id = chapter.id,
            label = chapter.label,
            title = chapter.title,
            intro = chapter.intro,
            sections = chapter.sections.map { HelpSection(it.heading, it.lines) },
            target = helpTargetOf(chapter.id),
        )
    }

/** 按 id 找一章；找不到退回第一章（章节 id 被外部改坏时不至于白屏）。 */
fun helpChapterOf(id: String, strings: UiStrings = UiStringsZhCn): HelpChapter {
    val chapters = helpChapters(strings)
    return chapters.firstOrNull { it.id == id } ?: chapters.first()
}

/**
 * 页脚那行「名字 v版本号」。
 *
 * 品牌名按界面语言选：中文界面写「鸭嘴兽启动器」，英文界面写 Platypus Launcher。
 * 判断依据是 strings 是不是英文那份 —— [UiStrings] 没有语言字段，而给接口加一个
 * 「我是哪种语言」的可见属性，等于邀请别处拿它做分支，那是 i18n 层最不想看到的用法。
 * 所以直接比单例：现在只有两份文案，语言再加一种时这里跟着加一行。
 */
private fun brandLineOf(strings: UiStrings): String {
    val name = if (strings === UiStringsEnUs) {
        if (Brand.isPreview) Brand.PREVIEW_NAME_EN else Brand.NAME_EN
    } else {
        if (Brand.isPreview) Brand.PREVIEW_NAME_ZH else Brand.NAME_ZH
    }
    return name + " v" + Brand.version
}

/**
 * 帮助页。
 *
 * @param onGo 点「去这里」时跳页；由上层决定怎么切页、要不要开副页面。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpPage(
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。 */
    uiMode: UiMode = UiMode.FULL,
    onGo: (NavTarget) -> Unit = {},
) {
    // 章节选中状态放在这一页里：它是「读的时候翻到哪一章」，不是要跨页记住的东西，
    // 下次从「更多」进来从头看起反而更合理。
    val strings = LocalUiStrings.current
    val chapters = helpChapters(strings)
    var current by remember { mutableStateOf(HELP_TAB_START) }
    val chapter = helpChapterOf(current, strings)
    // P1-12：阅读宽度限宽居中，长行不再横跨整个宽窗口。
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier
            .widthIn(max = PAGE_MAX_WIDTH)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        // P2-1：标题缩成一行；P1-11：导读正文用 bodyMedium。
        Text(
            strings[UiText.SUB_HELP],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            strings[UiText.HELP_INTRO],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // P1-10：8 个章节 chip 自动换行，窄窗口不再被裁掉右半边。
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = Space.XS),
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            chapters.forEach { item ->
                val selected = item.id == current
                Text(
                    item.label,
                    Modifier
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                Color.Transparent
                            },
                            MaterialTheme.shapes.small,
                        )
                        .clickable { current = item.id }
                        .padding(horizontal = Space.MD, vertical = Space.SM),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        Spacer(Modifier.height(Space.XS))
        Text(
            chapter.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            chapter.intro,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        chapter.sections.forEachIndexed { index, section ->
            if (uiMode == UiMode.SIMPLE && index > 0) SimpleSectionDivider()
            HelpSectionCard(section, uiMode = uiMode)
        }
        val target = chapter.target
        if (target != null) {
            // 手册最容易失效的地方就是「看完了不知道按钮在哪」，所以能跳就让它跳。
            OutlinedButton(onClick = { onGo(target) }) {
                Text(goLabelOf(target, strings))
            }
        }
        Spacer(Modifier.height(Space.SM))
        Text(
            brandLineOf(strings),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    }
}

/** 「去这里」按钮上的字。副页面得说清是「打开哪一页」，不能只说页面名。 */
internal fun goLabelOf(target: NavTarget, strings: UiStrings): String = when (target) {
    is NavTarget.Tab -> strings.goTo(strings.pageName(target.page))
    NavTarget.InstanceSelect -> strings.goTo(strings[UiText.GO_INSTANCE_SELECT])
}

@Composable
private fun HelpSectionCard(
    section: HelpSection,
    /** 两档渲染差异（docs/94 R6）：完整档卡片承载、简洁档单层（分区界线由调用方画）。 */
    uiMode: UiMode = UiMode.FULL,
) {
    if (uiMode == UiMode.SIMPLE) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(section.heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            section.lines.forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    Text("· ", style = MaterialTheme.typography.bodyMedium)
                    Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    } else {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(Space.MD), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                Text(
                    section.heading,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                section.lines.forEach { line ->
                    Row(Modifier.fillMaxWidth()) {
                        // 「·」用普通字符而不是图标：ui 模块没有 icons 依赖，为一个列表点引一整个图标库不划算。
                        Text("· ", style = MaterialTheme.typography.bodyMedium)
                        Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与 LinkPage 同款）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}
