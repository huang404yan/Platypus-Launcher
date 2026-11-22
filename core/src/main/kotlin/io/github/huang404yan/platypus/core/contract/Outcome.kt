package io.github.huang404yan.platypus.core.contract

/**
 * 一次操作的结果。
 *
 * 全仓现在用四种方式表达失败：抛异常、返回 null、返回带 `ok` 的报告、静默吞掉。
 * 同一种失败在不同层是不同形状，调用方只能靠读实现才知道该接住异常还是判空 ——
 * 这是「改一处、坏三处」的主要来源。新写的对外能力一律返回 [Outcome]，
 * 老代码在被新接口包住时顺手转换，**不做全局批量替换**。
 *
 * [Cancelled] 与 [Failed] 必须分开：取消是用户的选择，不是错误。
 * 以前点「取消」没反应，正是因为 `CancellationException` 被 `catch (e: Exception)`
 * 当成失败处理，界面于是画了个红叉，而不是回到「没在跑」。
 */
sealed interface Outcome<out T> {

    /** 做成了。[value] 就是结果。 */
    data class Ok<T>(val value: T) : Outcome<T>

    /** 没做成。[reason] 说清卡在哪一步、为什么、下一步该怎么办。 */
    data class Failed(val reason: FailureReason) : Outcome<Nothing>

    /** 用户中途取消，或者宿主被关掉。既不是成功也不是失败，界面要回到空闲态。 */
    data object Cancelled : Outcome<Nothing>
}

/**
 * 失败的原因，给人看的。
 *
 * @param stage 卡在哪一步。用界面上的步骤名（「下载模组」「校验文件」），
 *   不要写 `STEP_03` —— 这一句会被直接显示出来，也会进日志，写代码才知道的编号
 *   等于把排查成本转给用户。
 * @param message 给人看的一句话。说清发生了什么，不要只说「失败了」。
 * @param cause 原始异常，**只用于日志与堆栈**，不往界面抛。
 * @param hint 下一步该做什么（「检查网络后重试」「把 mods 目录里同名文件删掉」），
 *   没有可操作建议时留 null，不要写「请联系管理员」这种空话。
 */
data class FailureReason(
    val stage: String,
    val message: String,
    val cause: Throwable? = null,
    val hint: String? = null,
)

val Outcome<*>.isOk: Boolean get() = this is Outcome.Ok

val Outcome<*>.isCancelled: Boolean get() = this === Outcome.Cancelled

/**
 * 成不成功都往下走一步。
 *
 * 下面这几个组合子是纯函数：不碰文件、不碰网络、不抛异常，只是把「三种终态」
 * 摊平成调用方要的形状。它们属于契约的一部分 —— 少了它们，每个调用方都要
 * 手写一遍 `when (result) { is Ok -> …; is Failed -> …; Cancelled -> … }`，
 * 而那正是这种写法要消灭的重复。
 */
inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Ok -> Outcome.Ok(transform(value))
    is Outcome.Failed -> this
    Outcome.Cancelled -> Outcome.Cancelled
}

/** 只在成功时跑 [action]，把它透传回去，方便串起来写。 */
inline fun <T> Outcome<T>.onOk(action: (T) -> Unit): Outcome<T> {
    if (this is Outcome.Ok) action(value)
    return this
}

/**
 * 只在**失败**时跑 [action]。
 *
 * 取消不触发 —— 这条最容易被写成 `if (this !is Ok)`，于是用户点了取消，界面弹一句
 * 「安装失败」。
 */
inline fun <T> Outcome<T>.onFailed(action: (FailureReason) -> Unit): Outcome<T> {
    if (this is Outcome.Failed) action(reason)
    return this
}

/** 成功取 [value]，失败取兜底值，取消也取兜底值。 */
inline fun <T> Outcome<T>.getOrElse(fallback: (FailureReason) -> T): T = when (this) {
    is Outcome.Ok -> value
    is Outcome.Failed -> fallback(reason)
    Outcome.Cancelled -> fallback(FailureReason(stage = "已取消", message = "操作被取消"))
}
