package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 从崩溃报告里读出一句「所以该怎么办」。
 *
 * 与 [LaunchDiagnosis] 分工：那边看**启动日志**（进程怎么死的），这边看**报告本身**
 * （`Description:` 说明游戏当时在干什么、堆栈指向哪个类）。报告里常有的是「死在 ticking 实体上」
 * 这种信息，日志里反而没有 —— 所以两张表都要跑，缺一张就会漏掉一半的崩溃。
 *
 * 纯字符串匹配，不读盘不起进程，方便单测。
 */
object CrashAdvice {

    /**
     * `Description:` 句首 → 建议。顺序即优先级，越具体的动作越靠前。
     *
     * 用 `startsWith` 而不是 `contains`：原版与加载器写的 Description 都是固定句式
     * （`Ticking entity`、`Exception in server tick loop`），查子串会让 `Rendering overlay`
     * 之类的短句去命中长句，规则一多就互相抢。
     *
     * 每条都只说「先做什么」，不下定论：光凭一个 Description 判不出是哪个模组。
     */
    private val DESCRIPTION_RULES: List<Pair<String, (UiStrings) -> String>> = listOf(
        "Rendering overlay" to { it.crashDescRenderingScreen },
        "Rendering screen" to { it.crashDescRenderingScreen },
        "Rendering level" to { it.crashDescRenderingLevel },
        "Rendering entity" to { it.crashDescRenderingEntity },
        "Rendering particle" to { it.crashDescRenderingParticle },
        // 长的写前面：`Ticking block entity` 也以「Ticking」开头，先比长的才不会认错。
        "Ticking block entity" to { it.crashDescTickingBlockEntity },
        "Ticking memory connection" to { it.crashDescTickingConnection },
        "Loading entity NBT" to { it.crashDescEntityNbt },
        "Exception in server tick loop" to { it.crashDescServerTick },
        "Initializing game" to { it.crashDescInitializing },
    )

    /** 报告里一条线索都对不上时的兜底，别让界面留一片空白。 */
    fun fallback(strings: UiStrings = UiStringsZhCn): String = strings.crashAdviceFallback

    /**
     * @param text 报告头部原文（[CrashReports] 只读前 256 KB，够用）。
     * @param description `Description:` 后面那句话，没有就是空串。
     */
    fun advise(
        text: String,
        description: String,
        strings: UiStrings = UiStringsZhCn,
    ): String {
        // 先跑启动日志那套规则：`Incompatible mods found` 这种异常类名比 Description 具体得多。
        // reached 固定传 true —— 报告是崩溃之后才写出来的，说明游戏当时确实跑起来了，
        // 「离线 401 是必然噪声」那条规则在这里只会误导（它排在第九位，前面的规则先命中就没事）。
        LaunchDiagnosis.matchRules(text, reached = true, strings = strings)?.let { return it }
        val head = description.trim()
        if (head.isNotEmpty()) {
            DESCRIPTION_RULES
                .firstOrNull { (prefix, _) -> head.startsWith(prefix, ignoreCase = true) }
                ?.let { return it.second(strings) }
        }
        return fallback(strings)
    }
}
