package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 服务端 `list` 命令的回执解析，以及由它派生的踢人命令。
 *
 * 为什么要有这一层：联机页想要「谁在线、把谁踢了」，但原版只有一条 `list` 命令，
 * 回执是给人看的字符串。把解析规则放在 core 而不是界面里，是因为格式随版本变过一次
 * （1.13 之前是 `2/20`，之后是 `2 of a max of 20`），而这条规则要能单独测。
 *
 * 陶瓦联机没有这条路：它的协议只有房间状态，没有成员表（见 engine/lan 的 Terracotta），
 * 所以「踢人」只对**自己开的服务端**成立。
 */
data class OnlinePlayers(
    /** 在线玩家名，按回执里的顺序。 */
    val names: List<String>,
    /** 服务端报的人数上限；回执里没有就为 null（不猜一个 20）。 */
    val max: Int? = null,
) {
    val online: Int get() = names.size

    /**
     * 给界面看的一行：知道上限就写成「2 / 20 人在线」。
     *
     * 句子本身归 [UiStrings]（英文要换单复数），这里只转手。
     * 默认参数保住只关心数字的老调用点与测试。
     */
    fun capacity(strings: UiStrings = UiStringsZhCn): String =
        strings.linkPlayersCapacityLine(online, max)
}

/** [ServerOnline.parseList] 的三种结局。 */
sealed interface OnlineParse {
    /** 认出来了。注意 `names` 可能为空 —— 那是没人上线，不是解析失败。 */
    data class Ok(val players: OnlinePlayers) : OnlineParse

    /** 不认得的回执。原文带回去，界面原样贴出来，不假装「没人在线」。 */
    data class Unknown(val reply: String) : OnlineParse

    /** 回执是空的（刚连上、命令还没跑到，或这条命令走标准输入没有回执）。 */
    data object Empty : OnlineParse
}

object ServerOnline {

    /**
     * `There are 2 of a max of 20 players online: Steve, Alex`（1.13 起）
     * 与 `There are 2/20 players online: Steve, Alex`（1.13 之前）。
     *
     * 用 find 而不是整串匹配：带插件前缀/颜色的服务端会在前面多出东西，
     * 只要这句在回执里出现过就该认得出。
     */
    // "1/10" 中间没有空格，"2 of a max of 20" 有，空格要可选，否则老版回执一条都认不出。
    private val COUNT = Regex("""There are (\d+) ?(?:of a max of |/)(\d+) players? online""")

    /** 服务端有时把颜色代码一起吐出来（§c 这类），名单里不该带。 */
    private val COLOR = Regex("\u00a7.")

    /** 名字只允许这些字符 —— 拼进 RCON 命令前必须过这一关。 */
    private val NAME = Regex("[A-Za-z0-9_]{1,16}")

    /**
     * 解析 `list` 的回执。
     *
     * 没人时服务端给的是 `There are 0 of a max of 20 players online:`（冒号后面空着），
     * 所以按「冒号后面还有没有东西」区分「没人」与「解析不出来」，不能把空名单当失败。
     */
    fun parseList(reply: String): OnlineParse {
        val cleaned = COLOR.replace(reply, "")
        if (cleaned.isBlank()) return OnlineParse.Empty
        val found = COUNT.find(cleaned) ?: return OnlineParse.Unknown(reply.trim())
        val max = found.groupValues[2].toIntOrNull()
        val rest = cleaned.substring(found.range.last + 1).removePrefix(":")
        val names = rest
            .split(',', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && NAME.matches(it) }
        return OnlineParse.Ok(OnlinePlayers(names = names, max = max))
    }

    /**
     * 踢人的命令原文。
     *
     * 名字虽然来自服务端回执，仍然要校验：它会被拼进一条 RCON 命令，
     * 而 RCON 不区分「命令里的参数」和「下一条命令」—— 名字里若混进换行就变成命令注入。
     * 合法用户名必然匹配 [NAME]（Java 版只允许字母数字下划线、最长 16），
     * 所以校验不通过就是数据有问题，宁可拒绝也不发。
     */
    fun kickCommand(name: String): String? {
        val trimmed = name.trim()
        return if (NAME.matches(trimmed)) "kick " + trimmed else null
    }
}
