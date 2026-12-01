package io.github.huang404yan.platypus.ui

/**
 * 拖动中的一行：它的列表 key 与在视口里的中心纵坐标。
 *
 * 只留这两样是因为落点判断只需要它们 —— 高度、偏移这些在算中心的时候就用掉了，
 * 传进来只会让测试多摆一堆用不上的数字。
 */
internal data class DragRow(val key: Any?, val centerY: Float)

/**
 * 松手时松在哪一行上。
 *
 * 用「离被拖行当前中心最近的那一行」而不是「中心落在谁的区间里」：行高不一致
 * （有的条目多一行「有问题」提示），区间判断在缝隙处会算漏，最近中心则总有一个答案。
 *
 * 空表返回 null —— 那一刻列表可能是空的，调用方据此什么都不做。
 */
internal fun dropTargetKey(dragCenterY: Float, rows: List<DragRow>): Any? {
    if (rows.isEmpty()) return null
    var best: Any? = null
    var bestDistance = Float.MAX_VALUE
    rows.forEach { row ->
        val distance = kotlin.math.abs(row.centerY - dragCenterY)
        if (distance < bestDistance) {
            bestDistance = distance
            best = row.key
        }
    }
    return best
}

/**
 * 被拖行此刻的中心：它原本的顶边 + 拖了多少 + 一半高度。
 *
 * 抽出来是因为手势回调里只能拿到 [dragOffset]，布局信息得另取；两个数拼在一起的样子
 * 与落点判断是同一件事的两半，分开写容易一边取顶边一边取中心。
 */
internal fun draggedCenterY(rowTop: Int, rowSize: Int, dragOffset: Float): Float =
    rowTop + dragOffset + rowSize / 2f
