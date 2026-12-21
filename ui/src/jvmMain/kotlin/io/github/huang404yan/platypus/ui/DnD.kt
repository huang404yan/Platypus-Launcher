package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parsePath

/**
 * 把一个区域变成「能把文件拖进来」的落点。
 *
 * 三页（模组、光影 / 资源包 / 数据包、整合包）拖进来的后续动作各不相同 —— 前两页直接
 * 复制进实例，整合包只先做只读预览 —— 但**认拖拽这件事本身**是一样的：只认文件
 * （[DragData.FilesList]），文字或其他拖拽内容一律不理，进入 / 离开时回调一次，
 * 松手时把绝对路径交出去。所以收在一个地方，三页各写一遍的话必然有一处忘了
 * 把 onExited 复位，界面就停在「高亮着但其实没在拖」。
 *
 * 为什么用 rememberUpdatedState 而不是把回调塞进 remember 的 key：拖拽目标要在
 * 整个拖拽过程中保持同一个对象（换对象等于把拖拽状态丢了），而回调每帧都可能是新的
 * lambda。holder 让它既稳定又拿得到最新值。
 *
 * [enabled] 为假时不认拖拽（比如还没选实例、正在复制上一个文件）—— 但节点仍挂着，
 * 上下线节点会让正在进行的拖拽事件凭空消失。
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.dropZone(
    enabled: Boolean,
    onDragChange: (Boolean) -> Unit,
    onFiles: (List<FsPath>) -> Unit,
): Modifier {
    val liveEnabled = rememberUpdatedState(enabled)
    val liveChange = rememberUpdatedState(onDragChange)
    val liveFiles = rememberUpdatedState(onFiles)

    val target = remember {
        object : DragAndDropTarget {
            override fun onStarted(event: DragAndDropEvent) {
                liveChange.value(true)
            }

            override fun onEntered(event: DragAndDropEvent) {
                liveChange.value(true)
            }

            override fun onExited(event: DragAndDropEvent) {
                liveChange.value(false)
            }

            override fun onEnded(event: DragAndDropEvent) {
                liveChange.value(false)
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                // 松手之后不会再有 onExited，高亮得自己收。
                liveChange.value(false)
                val list = event.dragData() as? DragData.FilesList ?: return false
                val paths = runCatching { list.readFiles() }.getOrNull().orEmpty()
                    .filter { it.isNotBlank() }
                    .map { parsePath(it) }
                if (paths.isEmpty()) return false
                liveFiles.value(paths)
                return true
            }
        }
    }

    return dragAndDropTarget(
        shouldStartDragAndDrop = { event ->
            liveEnabled.value && event.dragData() is DragData.FilesList
        },
        target = target,
    )
}

/**
 * 拖到落点上时的那一条提示。
 *
 * 摆在页面最上面而不是画一个半透明遮罩：遮罩会盖住用户正在看的清单，
 * 而这里要说的话（"松手就放进 mods/"）只需要一行。
 */
@Composable
internal fun DropHint(text: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(horizontal = Space.MD, vertical = Space.MD)) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/**
 * 拖进来的一批路径里，后缀对得上的那些。
 *
 * 拖拽没有「文件类型过滤器」可用 —— 用户能把任意文件拖过来，落点只能自己筛。
 * 后缀比较不区分大小写（Windows 上 `.JAR` 和 `.jar` 是同一个东西）。有的清单带点
 * （[io.github.huang404yan.platypus.core.engine.mods.LocalKind.suffixes]）、有的不带
 * （[io.github.huang404yan.platypus.core.engine.install.ModpackImporter.SUPPORTED_EXTENSIONS]），
 * 这里两种都收，比较前统一去掉点。
 */
internal fun matchingSuffixes(paths: List<FsPath>, suffixes: List<String>): List<FsPath> {
    val wanted = suffixes.map { it.removePrefix(".").lowercase() }.toSet()
    return paths.filter { path ->
        val dot = path.name.lastIndexOf('.')
        dot > 0 && dot < path.name.lastIndex && path.name.substring(dot + 1).lowercase() in wanted
    }
}
