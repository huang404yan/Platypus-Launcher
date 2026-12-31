package io.github.huang404yan.platypus.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 动效的三个时长，全仓只在这里定。
 *
 * 为什么只留三档：动效一旦按处各写一个数字，同一个「出现」在不同页有不同快慢，
 * 用户会以为是卡顿。三档够覆盖所有情形 —— 小事（颜色、悬停）走 FAST，
 * 常规（换页、换二级项、列表增删）走 BASE，整页入栈走 SLOW。
 */
object Motion {
    /** 悬停、按下、选中变色这类「跟着手指走」的变化。 */
    const val FAST = 120

    /** 换页、换二级项、列表增删。超过 200ms 就会觉得每一步都在等。 */
    const val BASE = 180

    /** 副页面整页入栈出栈。它承载的是「换了一层」，稍慢一点才看得出方向。 */
    const val SLOW = 260

    /** 换页时新内容沿行进方向推入的距离；用绝对 dp，不随窗口宽度变长。 */
    val SHIFT_IN = 12.dp

    /** 换页时旧内容退让、副页面回退的距离；和 SHIFT_IN 分开才能让退出快一档。 */
    val SHIFT_OUT = 8.dp

    /** 减速曲线：进场用它，起点快、收尾稳，看起来像「滑到位」而不是「弹出来」。 */
    val decelerate: Easing = LinearOutSlowInEasing

    /** 标准曲线：进出都合用的对称曲线。 */
    val standard: Easing = FastOutSlowInEasing
}

/**
 * 这一棵树要不要动效。喂值的地方只有一处：`App.kt` 里的
 * `CompositionLocalProvider(LocalReduceMotion provides UiPolicy.reducesMotion(uiMode))`。
 *
 * true 时所有过渡都不建：不是把时长压到 1ms，而是根本不进入动画 —— 颜色、尺寸直接取目标值，
 * 出现消失跟着状态立刻切换。压到 1ms 那套（preview.25 及以前）动画机器照样每帧插值、
 * 照样触发重组，只是快得看不出来，性能一点没省下来（2026-11-22 用户口径：
 * 「勾选了减少动画才完全去除动画来达到释放性能」）。
 *
 * 谁决定这个值：界面模式那一档。简洁档不留动效（它兼作性能档），完整档留。
 * 原先还有一格独立的「少动一点」勾选框，2026-11-22 删掉了 —— 两个开关叠在一起，
 * 用户勾哪个都看不出差别（m07326）。以后重新规划动效，从这里往下改，不用再回调
 * 第二个并行开关。
 */
val LocalReduceMotion = compositionLocalOf { false }

/** 按当前档位折算后的时长：正常时是 [millis]，不留动效时是 1ms（不是 0，0 会跳过动画回调）。 */
@Composable
fun motionMillis(millis: Int): Int = if (LocalReduceMotion.current) 1 else millis

/**
 * 各处动画统一用这个取 spec，别自己写 tween(数字)。
 *
 * 泛型是为了同时服务 animateFloatAsState / animateDpAsState / animateColorAsState /
 * animateIntOffsetAsState 这几种不同的值类型 —— 它们的 spec 只差不带类型的 TweenSpec<T>。
 *
 * 不留动效时这里只给 1ms，是给「实在拆不掉的那几处」兜底；新写的调用点请优先用
 * [motionColorAsState] / [motionFloatAsState] / [motionDpAsState] / [MotionFade] /
 * [MotionCrossfade]，那些在不留动效时连动画都不建。
 */
@Composable
fun <T> motionTween(
    millis: Int = Motion.BASE,
    easing: Easing = Motion.standard,
): TweenSpec<T> = tween(durationMillis = motionMillis(millis), easing = easing)

/**
 * 颜色过渡。不留动效时返回一个「重组即目标值」的 State，连动画都不建。
 *
 * 用法与 animateColorAsState 一样可以 by 解构，所以调用点改个名字就行。
 */
@Composable
fun motionColorAsState(
    targetValue: Color,
    millis: Int = Motion.FAST,
    label: String,
): State<Color> =
    if (LocalReduceMotion.current) {
        rememberUpdatedState(targetValue)
    } else {
        animateColorAsState(targetValue = targetValue, animationSpec = motionTween(millis), label = label)
    }

/** 浮点过渡（透明度、悬停描边那类）。不留动效时直接给目标值。 */
@Composable
fun motionFloatAsState(
    targetValue: Float,
    millis: Int = Motion.FAST,
    label: String,
): State<Float> =
    if (LocalReduceMotion.current) {
        rememberUpdatedState(targetValue)
    } else {
        animateFloatAsState(targetValue = targetValue, animationSpec = motionTween(millis), label = label)
    }

/** 尺寸过渡（左侧启用竖条那类）。不留动效时直接给目标值。 */
@Composable
fun motionDpAsState(
    targetValue: Dp,
    millis: Int = Motion.BASE,
    easing: Easing = Motion.standard,
    label: String,
): State<Dp> =
    if (LocalReduceMotion.current) {
        rememberUpdatedState(targetValue)
    } else {
        animateDpAsState(
            targetValue = targetValue,
            animationSpec = motionTween(millis, easing),
            label = label,
        )
    }

/**
 * 出现 / 消失。不留动效时内容跟着 visible 直接进出，不建 AnimatedVisibility。
 *
 * 为什么要自己包一层而不是继续用 AnimatedVisibility：只要那个组件在场，
 * 它就会为进出各跑一条动画、每帧重组内容；而要性能的人要的是这层开销完全没有。
 */
@Composable
fun MotionFade(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn(tween(Motion.BASE)),
    exit: ExitTransition = fadeOut(tween(Motion.FAST)),
    content: @Composable () -> Unit,
) {
    if (LocalReduceMotion.current) {
        if (visible) content()
    } else {
        AnimatedVisibility(visible = visible, modifier = modifier, enter = enter, exit = exit) {
            content()
        }
    }
}

/** 同一块地方换内容（二级项、提示文字）。不留动效时直接画新内容。 */
@Composable
fun <T> MotionCrossfade(
    target: T,
    millis: Int = Motion.BASE,
    label: String,
    content: @Composable (T) -> Unit,
) {
    if (LocalReduceMotion.current) {
        content(target)
    } else {
        Crossfade(targetState = target, animationSpec = tween(motionMillis(millis)), label = label) {
            content(it)
        }
    }
}

/**
 * 尺寸变化过渡（卡片高度随内容长出来那类）。不留动效时不挂 `animateContentSize`，高度一步到位。
 *
 * 为什么要包一层：`animateContentSize` 按尺寸逐帧跑，卡片每变一次都要重组一整段；
 * 给它 0ms 也照样注册动画、照样在中间帧算一次布局。
 */
@Composable
fun MotionResize(millis: Int = Motion.SLOW): Modifier =
    if (LocalReduceMotion.current) Modifier else Modifier.animateContentSize(tween(millis))

/**
 * 不确定进度条那束高光的位置（0..1）。不留动效时固定 0.5，不建无限动画。
 *
 * 无限循环动画是整页里最费的一处：它只要在场就一直按帧推进，用户切到别的页也不停。
 * 关掉时仍停在中间画一束静止的高光 —— 意思还是「这个阶段总进度未知」，只是不动。
 */
@Composable
fun motionIndeterminate(millis: Int = INDETERMINATE_MILLIS, label: String): Float =
    if (LocalReduceMotion.current) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = label)
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = millis, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = label + "Position",
        )
        animated
    }

/** 不确定进度条来回一趟的时长。全仓只在这里定。 */
const val INDETERMINATE_MILLIS = 1200

/**
 * 不确定进度条的秒数文本（简洁档专用反馈）。
 *
 * 不留动效时高光不建无限动画、停在原地，用户分不清「卡住」与「在下」——
 * 改用每 1 秒换一次的秒数文字告诉用户「还在下」（docs/76 拍板 2：换字一次
 * 只是一次文本重组，且截到任何一帧都认得出在下，不违反「反馈不依赖时间」）。
 * 留动效时返回 null：高光自己在动，不必再叠一行字。
 *
 * 秒数由调用方步进（LaunchedEffect + delay(1000)，跟着页面可见性走），
 * 这里只负责判档与取字。
 */
@Composable
fun indeterminateText(seconds: Long, text: (Long) -> String): String? =
    if (LocalReduceMotion.current) text(seconds) else null

/**
 * 列表项增删挪位的动画。不留动效时不挂 `animateItem`。
 *
 * `animateItem` 没有接收 spec 的入口，给它 0ms 会让它在中间帧上闪一下，所以只能整条不挂。
 */
@Composable
fun LazyItemScope.MotionItem(): Modifier =
    if (LocalReduceMotion.current) Modifier else Modifier.animateItem()
