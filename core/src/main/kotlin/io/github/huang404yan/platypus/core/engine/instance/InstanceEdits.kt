package io.github.huang404yan.platypus.core.engine.instance

/**
 * 实例设置的「输入框文字 → 可保存的实例」这一步，抽出来放 core。
 *
 * 为什么值得单独一个文件：桌面详情页、安卓详情页都要做同一件事——
 * 把三个输入框的原文（内存、JVM 参数、Java 路径）变成 [Instance]，
 * 其中「内存必须是整数」「夹到 512–32768」「参数一行一个、空行丢掉」三条规则
 * 只要有一端写歪，两端就会在同一个 instances.json 里写出不同的值。
 * 抽成纯函数之后还有第二个好处：它能在 core 里单测，而 Composable 里的
 * 内联 save() 测不了——本轮之前这段逻辑就是测不到的。
 */
sealed interface InstanceEditResult {

    /**
     * 可以保存了。
     *
     * @param instance 合并好输入的实例（registered 恒为 true：写进登记文件就是登记）
     * @param memoryWasClamped 用户填的内存在合法范围外、被改过；界面该说明一句，
     *   否则用户填 999999 看到「已保存」会以为自己填的生效了
     * @param lockedRefused 这一版上了锁、用户的改动**没有生效**；[instance] 仍是原来那份。
     *   和 [Invalid] 的区别：输入本身没错，只是这一版不让改，界面该说「先解锁」而不是
     *   「重填一下」。单列一个标记而不是直接返回失败，是为了调用方能拿到原实例继续渲染。
     */
    data class Ok(
        val instance: Instance,
        val memoryWasClamped: Boolean,
        val lockedRefused: Boolean = false,
    ) : InstanceEditResult

    /** 输入不合法，[message] 是可以直接显示的整句。 */
    data class Invalid(val message: String) : InstanceEditResult
}

object InstanceEdits {

    /** 「内存要填整数，单位 MB。」——三个调用点共用同一句话，免得说法不一致。 */
    const val BAD_MEMORY_MESSAGE = "内存要填整数，单位 MB。"

    /** 实例上了锁时的提示，桌面与安卓共用：说清楚「不是填错了」，而是要去解锁。 */
    const val LOCKED_MESSAGE = "这一版被锁上了，先解锁再改设置。"

    /**
     * 参数输入框是「一行一个」。空行与首尾空格丢掉：
     * 用户从别处粘贴常常带空行，原样传给 java 会变成空串参数，启动直接报错。
     *
     * JVM 参数与游戏参数用的是同一套规矩 —— 两边都只是「一串字符串」，差别只在于
     * 送进 java 的命令行还是送进游戏。分成两个函数会让空行处理迟早走岔。
     */
    fun argsOf(text: String): List<String> =
        text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

    /** 旧名字，留给还在调它的地方；行为与 [argsOf] 完全一样。 */
    fun jvmArgsOf(text: String): List<String> = argsOf(text)

    /**
     * 把输入框的原文合并进 [instance]。
     *
     * 只改这几项，其余字段（id / directory / loader / createdAt…）原样保留——
     * 详情页只负责改设置，不负责搬家。
     *
     * 实例上了锁（[Instance.locked]）就一项都不改，原样返回并置 [InstanceEditResult.Ok.lockedRefused]。
     *
     * @param isolated 版本隔离开关的新值；传 null 表示这次不改它（调用方没提供开关时
     *   必须传 null —— 传 false 会把每一个没渲染开关的端上的隔离悄悄关掉）
     * @param isolatedFollowsDefault 这个实例的隔离是不是「跟随设置里的默认」；传 null
     *   表示这次不改它。为 true 时 [isolated] 存的那份不作数（但照样写进去，
     *   用户把「跟随」关掉的那一刻要有一个能回退的数）
     * @param gameArgsText 额外游戏参数框的原文；传 null 表示这次不改它 —— 只渲染了
     *   JVM 参数框的老调用点不能顺手把游戏参数清空
     * @param note 备注框的原文；传 null 表示这次不改它。走 [normalizeNote] 归一化
     *   （换行统一、去首尾空白、按上限截断），空串就是清掉备注
     */
    fun fromInput(
        instance: Instance,
        memoryText: String,
        jvmArgsText: String,
        javaPath: String,
        isolated: Boolean? = null,
        isolatedFollowsDefault: Boolean? = null,
        gameArgsText: String? = null,
        note: String? = null,
    ): InstanceEditResult {
        // 锁着就先拦：输入合法性不必再报，这一版根本不让改。
        // 放在最前面而不是最后「改完再丢掉」，是为了不让调用方白跑一遍保存。
        if (instance.locked) {
            return InstanceEditResult.Ok(
                instance = instance,
                memoryWasClamped = false,
                lockedRefused = true,
            )
        }
        val parsed = memoryText.trim().toIntOrNull()
            ?: return InstanceEditResult.Invalid(BAD_MEMORY_MESSAGE)
        val clamped = Instance.clampMemoryMb(parsed)
        return InstanceEditResult.Ok(
            instance = instance.copy(
                javaPath = javaPath.trim().ifBlank { null },
                memoryMb = clamped,
                extraJvmArgs = argsOf(jvmArgsText),
                extraGameArgs = gameArgsText?.let { argsOf(it) } ?: instance.extraGameArgs,
                isolated = isolated ?: instance.isolated,
                isolatedFollowsDefault = isolatedFollowsDefault ?: instance.isolatedFollowsDefault,
                note = note?.let { normalizeNote(it) } ?: instance.note,
                registered = true,
            ),
            // 只比数值，不比文字：填 " 4096 " 与 "4096" 是一回事，不该提示「被改过」
            memoryWasClamped = clamped != parsed,
        )
    }

    /** 保存成功后的提示句，两端共用。 */
    fun savedMessage(result: InstanceEditResult.Ok): String {
        val instance = result.instance
        val extra = buildString {
            if (instance.extraJvmArgs.isNotEmpty()) append("，").append(instance.extraJvmArgs.size).append(" 个 JVM 参数")
            if (instance.extraGameArgs.isNotEmpty()) append("，").append(instance.extraGameArgs.size).append(" 个游戏参数")
        }
        return "已保存：" + instance.memoryMb + " MB" + extra
    }
}
