package io.github.huang404yan.platypus.core.engine.launch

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
    private val DESCRIPTION_RULES: List<Pair<String, String>> = listOf(
        "Rendering overlay" to
            "渲染某个界面时崩了：先把光影关掉、把最近装的界面类模组（物品管理器、小地图）停用再试。",
        "Rendering screen" to
            "渲染某个界面时崩了：先把光影关掉、把最近装的界面类模组（物品管理器、小地图）停用再试。",
        "Rendering level" to
            "渲染世界时崩了：多半是光影、着色器或显卡驱动，先把光影关掉再试。",
        "Rendering entity" to
            "渲染某个实体时崩了：那个实体所属的模组最可疑，先把它的模型/皮肤相关模组停用。",
        "Rendering particle" to
            "渲染粒子时崩了：粒子相关的模组或光影最可疑。",
        // 长的写前面：`Ticking block entity` 也以「Ticking」开头，先比长的才不会认错。
        "Ticking block entity" to
            "某个方块实体在每帧更新时抛了异常：堆栈里第一个非原版类所属的模组最可疑。",
        "Ticking memory connection" to
            "处理网络包时抛了异常：通常是联机相关模组，或服务端那边的问题。",
        "Loading entity NBT" to
            "读取实体存档数据时崩了：这个实体多半来自已被删掉或降级的模组，装回那个模组，或删掉该实体再进。",
        "Exception in server tick loop" to
            "服务端主循环抛了异常：看堆栈里第一个非原版类，通常是那个模组或它的配置。",
        "Initializing game" to
            "游戏初始化阶段就崩了：先核对 Java 大版本对不对、前置模组齐不齐。",
    )

    /** 报告里一条线索都对不上时的兜底，别让界面留一片空白。 */
    const val FALLBACK: String =
        "报告里没写清直接原因。贴出去问之前，先试一步：停用最近装的那个模组。"

    /**
     * @param text 报告头部原文（[CrashReports] 只读前 256 KB，够用）。
     * @param description `Description:` 后面那句话，没有就是空串。
     */
    fun advise(text: String, description: String): String {
        // 先跑启动日志那套规则：`Incompatible mods found` 这种异常类名比 Description 具体得多。
        // reached 固定传 true —— 报告是崩溃之后才写出来的，说明游戏当时确实跑起来了，
        // 「离线 401 是必然噪声」那条规则在这里只会误导（它排在第九位，前面的规则先命中就没事）。
        LaunchDiagnosis.matchRules(text, reached = true)?.let { return it }
        val head = description.trim()
        if (head.isNotEmpty()) {
            DESCRIPTION_RULES
                .firstOrNull { (prefix, _) -> head.startsWith(prefix, ignoreCase = true) }
                ?.let { return it.second }
        }
        return FALLBACK
    }
}
