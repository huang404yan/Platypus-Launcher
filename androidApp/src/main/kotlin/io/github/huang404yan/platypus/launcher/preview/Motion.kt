package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 动效的三个时长，这一端只在这里定（桌面 ui/Motion.kt 是同一套数字）。
 *
 * 为什么只留三档：动效一旦按处各写一个数字，同一个「出现」在不同页有不同快慢，
 * 用户会以为是卡顿。三档够覆盖所有情形 —— 小事（颜色、按下）走 FAST，
 * 常规（换页、换二级项、列表增删）走 BASE，整页入栈走 SLOW。
 *
 * 手机上还有一个额外约束：低端机每帧的时间预算比桌面紧得多，
 * 所以这里不出现超过 300ms 的动画，长一点的那种「仪式感」在手机上会直接变成等待。
 */
internal object Motion {
    /** 按下、选中变色这类「跟着手指走」的变化。 */
    const val FAST = 120

    /** 换页、换二级项、列表增删。超过 200ms 就会觉得每一步都在等。 */
    const val BASE = 180

    /** 二级项整块换掉。它承载的是「换了一层」，稍慢一点才看得出方向。 */
    const val SLOW = 240

    /** 换页时新内容沿行进方向推入的固定距离。 */
    val SHIFT_IN = 12.dp

    /** 换页时旧内容退让的固定距离，比入场短一档。 */
    val SHIFT_OUT = 8.dp

    /** 减速曲线：进场用它，起点快、收尾稳，看起来像「滑到位」而不是「弹出来」。 */
    val decelerate: Easing = LinearOutSlowInEasing

    /** 标准曲线：进出都合用的对称曲线。 */
    val standard: Easing = FastOutSlowInEasing
}

/**
 * 「少动一点」的开关。
 *
 * true 时**根本不建动画**：该变的颜色、该换的内容直接给目标值。
 * 2026-11-22 用户口径：「不是全面取消动画，是勾选了减少动画才完全去除动画来达到释放性能」。
 *
 * 早先这里是把时长压到 1ms —— 看着是「瞬间到位」，可每一帧仍然在插值、在重组，
 * 该省的 CPU 一点没省，用户还会觉得「勾了跟没勾一样」。
 *
 * 对手机来说这个开关比桌面更有用：省电模式、老机型、晕动症都会希望界面别晃。
 * 值与桌面共用 settings.json 里的 reduceMotion 字段，两边来回拷目录时读的是同一个。
 */
internal val LocalReduceMotion = compositionLocalOf { false }

/** 按当前开关折算后的时长：正常时是 [millis]，关掉动效时是 1ms（不是 0，0 会跳过动画回调）。 */
@Composable
internal fun motionMillis(millis: Int): Int = if (LocalReduceMotion.current) 1 else millis

/**
 * 各处动画统一用这个取 spec，别自己写 tween(数字)。
 *
 * 泛型是为了同时服务 animateIntOffsetAsState 这类拆不开的调用 ——
 * 能换成 [motionColorAsState] / [motionFloatAsState] / [motionDpAsState] 的都用那几个。
 */
@Composable
internal fun <T> motionTween(
    millis: Int = Motion.BASE,
    easing: Easing = Motion.standard,
): TweenSpec<T> = tween(durationMillis = motionMillis(millis), easing = easing)

/**
 * 颜色变化：关掉动效时直接返回目标色，不建动画状态。
 *
 * 返回值仍是 [State]，所以调用点写法和 animateColorAsState 完全一样（`val bg by ...`）。
 */
@Composable
internal fun motionColorAsState(
    targetValue: Color,
    millis: Int = Motion.FAST,
    label: String,
): State<Color> = if (LocalReduceMotion.current) {
    rememberUpdatedState(targetValue)
} else {
    animateColorAsState(targetValue, motionTween(millis), label = label)
}

/** 数值（0..1 的进度、透明度之类）变化：关掉动效时直接返回目标值。 */
@Composable
internal fun motionFloatAsState(
    targetValue: Float,
    millis: Int = Motion.FAST,
    label: String,
): State<Float> = if (LocalReduceMotion.current) {
    rememberUpdatedState(targetValue)
} else {
    animateFloatAsState(targetValue, motionTween(millis), label = label)
}

/** 尺寸变化：关掉动效时直接返回目标值。 */
@Composable
internal fun motionDpAsState(
    targetValue: Dp,
    millis: Int = Motion.BASE,
    easing: Easing = Motion.standard,
    label: String,
): State<Dp> = if (LocalReduceMotion.current) {
    rememberUpdatedState(targetValue)
} else {
    animateDpAsState(targetValue, motionTween(millis, easing), label = label)
}

/**
 * 一层的显示 / 隐藏：关掉动效时直接挂上或摘掉，不做淡入淡出。
 *
 * 这条在手机上比桌面更要紧 —— AnimatedVisibility 关掉之后仍然会为「进入 / 退出」
 * 保留一帧过渡状态，等于多量一次布局。
 */
@Composable
internal fun MotionFade(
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

/** 内容整体换掉（换页、换二级项）：关掉动效时直接画新的那一份。 */
@Composable
internal fun <T> MotionCrossfade(
    target: T,
    millis: Int = Motion.BASE,
    label: String,
    content: @Composable (T) -> Unit,
) {
    if (LocalReduceMotion.current) {
        content(target)
    } else {
        Crossfade(targetState = target, animationSpec = tween(millis), label = label) { shown ->
            content(shown)
        }
    }
}
