package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.server.ServerAdvice

/**
 * 服务端报错横幅上的那几行字。
 *
 * 抽成纯函数与存档页、陶瓦、服务器状态那几处同一个理由：这些句子决定用户看到的
 * 是「缺前置模组」还是「起不来，自己看日志」，而 Compose 里的分支没人会读第二遍。
 */

/**
 * 横幅首行：认出几个原因。
 *
 * 一个都没认出时返回空串 —— 调用方据此不画横幅，而不是画一个空盒子。
 */
internal fun serverAdviceHeadline(
    advices: List<ServerAdvice.Advice>,
    strings: UiStrings = UiStringsZhCn,
): String = when (advices.size) {
    0 -> ""
    1 -> strings[UiText.ADVICE_HEADLINE_ONE]
    else -> strings.adviceHeadlineMany(advices.size)
}

/**
 * 每一条的正文：`缺前置模组 · 发生了什么 → 下一步做什么`。
 *
 * 用 ` · ` 而不是换行，是为了让一屏能放下三条；`→` 把「是什么」与「怎么办」分开，
 * 用户扫一眼就知道该读哪半句。
 */
internal fun serverAdviceLine(
    advice: ServerAdvice.Advice,
    strings: UiStrings = UiStringsZhCn,
): String = advice.title(strings) + " · " + advice.detail + " → " + advice.action

/** 整段横幅文本，一行标题加每条一行；没认出原因时是空列表。 */
internal fun serverAdviceLines(
    advices: List<ServerAdvice.Advice>,
    strings: UiStrings = UiStringsZhCn,
): List<String> {
    if (advices.isEmpty()) return emptyList()
    return listOf(serverAdviceHeadline(advices, strings)) + advices.map { serverAdviceLine(it, strings) }
}
