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
import androidx.compose.runtime.getValue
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
 * 各处动画统一用这个取 spec，别自己写 tween(数字)。
 *
 * 泛型是为了同时服务 animateFloatAsState / animateDpAsState / animateColorAsState /
 * animateIntOffsetAsState 这几种不同的值类型 —— 它们的 spec 只差不带类型的 TweenSpec<T>。
 */
@Composable
fun <T> motionTween(
    millis: Int = Motion.BASE,
    easing: Easing = Motion.standard,
): TweenSpec<T> = tween(durationMillis = millis, easing = easing)

/** 颜色过渡。用法与 animateColorAsState 一样可以 by 解构，所以调用点改个名字就行。 */
@Composable
fun motionColorAsState(
    targetValue: Color,
    millis: Int = Motion.FAST,
    label: String,
): State<Color> =
    animateColorAsState(targetValue = targetValue, animationSpec = motionTween(millis), label = label)

/** 浮点过渡（透明度、悬停描边那类）。 */
@Composable
fun motionFloatAsState(
    targetValue: Float,
    millis: Int = Motion.FAST,
    label: String,
): State<Float> =
    animateFloatAsState(targetValue = targetValue, animationSpec = motionTween(millis), label = label)

/** 尺寸过渡（左侧启用竖条那类）。 */
@Composable
fun motionDpAsState(
    targetValue: Dp,
    millis: Int = Motion.BASE,
    easing: Easing = Motion.standard,
    label: String,
): State<Dp> =
    animateDpAsState(
        targetValue = targetValue,
        animationSpec = motionTween(millis, easing),
        label = label,
    )

/** 出现 / 消失。 */
@Composable
fun MotionFade(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn(tween(Motion.BASE)),
    exit: ExitTransition = fadeOut(tween(Motion.FAST)),
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visible = visible, modifier = modifier, enter = enter, exit = exit) {
        content()
    }
}

/** 同一块地方换内容（二级项、提示文字）。 */
@Composable
fun <T> MotionCrossfade(
    target: T,
    millis: Int = Motion.BASE,
    label: String,
    content: @Composable (T) -> Unit,
) {
    Crossfade(targetState = target, animationSpec = tween(millis), label = label) {
        content(it)
    }
}

/** 尺寸变化过渡（卡片高度随内容长出来那类）。 */
@Composable
fun MotionResize(millis: Int = Motion.SLOW): Modifier =
    Modifier.animateContentSize(tween(millis))

/** 不确定进度条那束高光的位置（0..1）。 */
@Composable
fun motionIndeterminate(millis: Int = INDETERMINATE_MILLIS, label: String): Float {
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
    return animated
}

/** 不确定进度条来回一趟的时长。全仓只在这里定。 */
const val INDETERMINATE_MILLIS = 1200

/** 列表项增删挪位的动画。 */
@Composable
fun LazyItemScope.MotionItem(): Modifier = Modifier.animateItem()
