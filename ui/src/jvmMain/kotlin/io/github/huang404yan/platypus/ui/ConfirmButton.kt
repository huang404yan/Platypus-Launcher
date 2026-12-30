package io.github.huang404yan.platypus.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.ui.ConfirmArm
import kotlinx.coroutines.delay

/**
 * 「移除」这类**只删登记、不动磁盘**的按钮：点一下变「确认移除？」，再点才执行。
 *
 * 判断在 core 的 [ConfirmArm]，这里只管三件事：把字换过来、到点自己换回去、禁用时清掉状态。
 * 六处入口（实例卡、两处服务端列表、两端账户、安卓服务端）共用同一套规矩，
 * 免得一处改了另一处忘了。
 *
 * 和确认框的分工写在这里，省得以后有人纠结为什么这个不弹框：真删磁盘（删实例、删存档）
 * 不可逆，弹框值得；这里文件都还在、随时能加回来，拦一下够了，弹框只会让常用操作变慢。
 *
 * [targetKey] 是这一行的标识（实例用目录、服务端用 id、账户用 key）；[armedKey] 与
 * [onArmedChange] 由页面持有 —— 一页里十几行共用一份状态，同一时刻只有一行在等确认。
 */
@Composable
internal fun ArmedTextRemoveButton(
    targetKey: String?,
    armedKey: String?,
    onArmedChange: (String?) -> Unit,
    plainLabel: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ArmedRemoveButtonCore(targetKey, armedKey, onArmedChange, plainLabel, modifier, enabled, true, onClick)
}

/** 同上，外框按钮版：和「详情」「删除文件…」并排的那些行用这个才齐。 */
@Composable
internal fun ArmedOutlinedRemoveButton(
    targetKey: String?,
    armedKey: String?,
    onArmedChange: (String?) -> Unit,
    plainLabel: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ArmedRemoveButtonCore(targetKey, armedKey, onArmedChange, plainLabel, modifier, enabled, false, onClick)
}

/**
 * 文字兜一个最小宽度：「移除」和「确认移除？」差三个字，不兜的话点下去按钮变宽，
 * 右边并排的按钮整排跟着挪 —— 手指还没抬起来位置就变了。88dp 够放下五个汉字，
 * 也比最长的「从列表里去掉」略宽一点，换字的时候不会跳。
 * 英文等更长的标签由实际测量补齐，这里只是下限。
 */
private val MinLabelWidth = 88.dp

@Composable
private fun ArmedRemoveButtonCore(
    targetKey: String?,
    armedKey: String?,
    onArmedChange: (String?) -> Unit,
    plainLabel: String,
    modifier: Modifier,
    enabled: Boolean,
    textStyle: Boolean,
    onClick: () -> Unit,
) {
    val armed = ConfirmArm.resolve(armedKey, targetKey)

    // 到点自己换回去：两段式没有取消按钮，挂着不动就等于没有退路。
    // 键里带上 targetKey，换一行是重新计时，不是接着上一行剩的时间。
    LaunchedEffect(armedKey, targetKey) {
        if (armed) {
            delay(ConfirmArm.WINDOW_MILLIS)
            onArmedChange(null)
        }
    }
    // 按钮中途被禁用（联机页开服时「从列表去掉」会禁用）要顺手清掉确认状态，
    // 否则状态卡在那儿，等它重新可用时第一下就直接执行了。
    LaunchedEffect(enabled) {
        if (!enabled && armed) onArmedChange(null)
    }

    val strings = LocalUiStrings.current
    // 最小宽按两端真实标签量出来：中文有 88dp 兜底，英文「Remove from list」这类长标签
    // 点下换成确认文案时也不会收窄，旁边按钮不会跟着挪。
    val labelStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val armedText = ConfirmArm.label(targetKey, targetKey, plainLabel, strings)
    val labelMinWidth = with(LocalDensity.current) {
        maxOf(
            MinLabelWidth,
            measurer.measure(AnnotatedString(plainLabel), labelStyle).size.width.toDp(),
            measurer.measure(AnnotatedString(armedText), labelStyle).size.width.toDp(),
        )
    }
    val label: @Composable () -> Unit = {
        Text(
            ConfirmArm.label(armedKey, targetKey, plainLabel, strings),
            Modifier.widthIn(min = labelMinWidth),
            style = labelStyle,
        )
    }
    val tapped: () -> Unit = {
        onArmedChange(ConfirmArm.nextArmedKey(armedKey, targetKey))
        if (armed) onClick()
    }
    if (textStyle) {
        TextButton(onClick = tapped, enabled = enabled, modifier = modifier) { label() }
    } else {
        OutlinedButton(onClick = tapped, enabled = enabled, modifier = modifier) { label() }
    }
}
