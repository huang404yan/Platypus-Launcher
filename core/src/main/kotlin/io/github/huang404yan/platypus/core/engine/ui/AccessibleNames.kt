package io.github.huang404yan.platypus.core.engine.ui

/**
 * 屏幕上只有图形、没有文字的东西，念给屏幕阅读器听的那句话。
 *
 * 起因（docs/73 的 H12）：顶栏那五个一级项、放大镜、文字开关、版本号小圆点，还有卡片上的
 * 锁与星，全是 Canvas 一笔一笔画的 —— ui 模块没有图标库依赖，这是刻意的。代价是屏幕阅读器
 * 读到的是一个什么都没有的空白节点：看得见的人靠形状认出「这是设置」，看不见的人拿到的是空。
 *
 * 为什么文案放 core 而不是各端各写：「删除」「正在搬」这类话说错了只是难听，而
 * 「这是搜索按钮」说错了或漏了，就等于这个按钮对屏幕阅读器用户不存在。桌面与安卓有同一批
 * 图形（两边的星、两边的锁、两边的进度），各写一份必然有一份漏改；而且端上没有 Compose UI
 * 测试框架，只有把文案抽成纯函数，才能被 core/src/test 逐条钉住。
 *
 * 这个文件只有话术，没有状态，也不碰 Compose —— 谁在什么时候挂到哪个节点上，由界面决定。
 *
 * 两条写文案的规矩：
 * 1) **念出来的就是界面上的字，不加前后缀噪音**。多一个「按钮」就多一次重查，而读屏用户
 *    听不出那是噪音还是信息。
 * 2) **能点就说点一下会怎样**。屏幕上悬停有提示，读屏没有悬停，那句话得进标签里。
 */
object AccessibleNames {

    /**
     * 顶部一级项。
     *
     * 文字藏起来（[io.github.huang404yan.platypus.core.engine.i18n.UiText] 那五个页名）之后，
     * 这一项在屏幕上只剩一个图形。念出来的就是页名本身，与界面上写的一样。
     */
    fun pageTab(name: String): String = name

    /** 顶栏的放大镜。快捷键写进去：不写出来没人知道有这个键，读屏用户更没法悬停发现。 */
    const val SEARCH: String = "搜索（Ctrl+F）"

    /** 顶栏的文字开关：三条横线那个。 */
    fun labelToggle(expanded: Boolean): String =
        if (expanded) "隐藏一级项文字，只留图标" else "显示一级项的文字"

    /** 卡片上的锁。锁着时点一下是解锁，所以两态说的话不一样。 */
    fun lockMark(locked: Boolean): String =
        if (locked) "已锁定，点一下解锁（解锁后才能删除或改设置）" else "未锁定，点一下锁上"

    /** 卡片上的星。 */
    fun pinMark(pinned: Boolean): String =
        if (pinned) "已收藏，点一下取消收藏" else "未收藏，点一下收藏并排到最前面"

    /** 左列二级项右侧那个「↻」。说清楚刷的是哪一项，列表里十几行长得一样。 */
    fun refreshSub(name: String): String = "刷新" + name

    /**
     * 顶栏那颗「N 个在跑」的胶囊。
     *
     * 界面上只写一个数字，不说数字指的是什么 —— 看得见的人靠旁边的三角（游戏）和它出现的位置
     * 就能推断，读屏听到「1」等于没听。所以这里必须把主语补上：游戏优先，没有游戏才说任务
     * （与胶囊取数的口径一致，见 App.kt 里那段注释）。一个都没有时返回空串，不画也不念。
     */
    fun runningPill(runningGames: Int, runningTasks: Int): String = when {
        runningGames > 0 -> runningGames.toString() + " 个游戏在运行，点一下查看"
        runningTasks > 0 -> runningTasks.toString() + " 个任务在进行，点一下查看"
        else -> ""
    }

    /** 顶栏左端的标志：点一下把名字收起来。 */
    fun brandToggle(open: Boolean): String =
        if (open) "收起名字，只留标志" else "显示启动器名称"

    /** 顶栏右端的版本号：点一下收成一个圆点。 */
    fun versionToggle(open: Boolean): String =
        if (open) "收起版本号" else "显示版本号"

    /** 顶栏那个身份胶囊（当前账号）。`detail` 是悬停里那句补充说明，没东西时会是空串。 */
    fun identityPill(text: String, detail: String): String {
        val base = if (detail.isBlank()) text else text + "，" + detail
        return base + "，点一下打开账号设置"
    }

    /**
     * 右下角那张完成提示。
     *
     * 这张卡会自己消失（HOLD_MILLIS 之后），屏幕阅读器不会主动念一张它没见过的卡 —— 所以
     * 卡片上要标 liveRegion，念的内容就是这句。没有正文时不补一个孤零零的句号。
     */
    fun noticeSpeech(title: String, body: String): String =
        if (body.isBlank()) title else title + "。" + body

    /** 只有圈在转、没有数字的进度提示。`label` 是旁边那句「正在读存档目录」之类。 */
    fun progress(label: String): String = label + "，进行中"
}
