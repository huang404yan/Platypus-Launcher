package io.github.huang404yan.platypus.core.engine.guide

/**
 * 列表空着的时候，该说点什么、下一步点哪里。
 *
 * 以前两处空状态都只有一句灰字（「还没有扫描。填入目录后点「扫描」。」），
 * 用户看完还得自己想「那我该点哪儿」。这里把「为什么是空的」与「下一步做什么」
 * 收成同一张卡：一句标题、一句原因、最多三条步骤、一个能直接点的动作。
 *
 * 文案放 core 的理由与 [io.github.huang404yan.platypus.core.engine.server.ServerAdvice] 一样：
 * 安卓端将来接这两页时，说的是同一句话，不靠两边各抄一遍。
 */
object EmptyGuide {

    /** 这张卡出现在哪一页。同一个原因在两页上的说法不一样（比如筛空：一处叫搜索、一处叫过滤框）。 */
    enum class Where { INSTANCE, DOWNLOAD }

    /** 空的原因。界面靠它决定「哪一颗按钮亮着」，不用去猜文案。 */
    enum class Reason {
        NOT_SCANNED,
        NOT_A_GAME_DIR,
        NO_VERSIONS,
        FILTERED_OUT,
        LOADING,
        LOAD_FAILED,
        NO_ENTRIES,
    }

    /**
     * 卡片上那颗按钮该干什么。NONE 表示这件事没有可点的动作，只有说明。
     *
     * 刻意只有一颗：一张卡给两颗同等份量的按钮，用户反而要判断「哪个才是主路」。
     * 其余出路写进 [Card.steps] 的文字里。
     */
    enum class Action { NONE, SCAN, PICK_DIR, CREATE, CLEAR_FILTER, RETRY }

    data class Card(
        val where: Where,
        val reason: Reason,
        val title: String,
        val detail: String,
        val steps: List<String>,
        val action: Action,
        val actionLabel: String,
    ) {
        /** 有没有可点的动作。没有时界面只画说明，不留一颗点不动的按钮。 */
        val hasAction: Boolean get() = action != Action.NONE
    }

    /**
     * 实例页（版本选择）空着的时候该说哪张卡；不该说就返回 null。
     *
     * [total] 是全部实例数（不受搜索词影响），[shown] 是筛完剩下的。
     * 两页都只在「筛完是空的」时候调用它，所以这里不再判断 shown。
     */
    fun forInstance(
        scanned: Boolean,
        isGameDirectory: Boolean,
        total: Int,
        shown: Int,
        query: String,
    ): Card? = when {
        query.isNotBlank() && total > 0 && shown == 0 -> Card(
            where = Where.INSTANCE,
            reason = Reason.FILTERED_OUT,
            title = "没有名字里带「" + query.trim() + "」的版本",
            detail = "目录里有 " + total + " 个版本，只是都被搜索词筛掉了。",
            steps = listOf(
                "清空搜索框，看全部 " + total + " 个",
                "或者只打版本号的一部分，比如 1.20",
            ),
            action = Action.CLEAR_FILTER,
            actionLabel = "清空搜索",
        )

        !scanned -> Card(
            where = Where.INSTANCE,
            reason = Reason.NOT_SCANNED,
            title = "还没扫过这个目录",
            detail = "启动器不知道这个目录里有哪些版本。扫一遍就知道——扫描只读，不动盘上任何文件。",
            steps = listOf(
                "确认上面填的是 .minecraft（或它的上一级游戏目录）",
                "点「扫描」，下面就会列出所有能识别的版本",
            ),
            action = Action.SCAN,
            actionLabel = "扫描这个目录",
        )

        !isGameDirectory -> Card(
            where = Where.INSTANCE,
            reason = Reason.NOT_A_GAME_DIR,
            title = "这个目录不像游戏目录",
            detail = "扫到了一些东西，但 versions/ 下没有能认出来的版本。选错目录是最常见的原因。",
            steps = listOf(
                "点「换一个目录…」重新挑，一般选到 .minecraft 这一层",
                "已经在别的启动器里装过？点「从别的启动器导入…」，让它自己去找",
            ),
            action = Action.PICK_DIR,
            actionLabel = "换一个目录…",
        )

        total == 0 -> Card(
            where = Where.INSTANCE,
            reason = Reason.NO_VERSIONS,
            title = "这个目录里还没有版本",
            detail = "versions/ 下每个版本都要有同名 .json，缺了那个文件就不算一个版本。",
            steps = listOf(
                "点「新建实例」，挑一个版本下下来，Java 缺了会自动补",
                "文件其实在盘上？多半是版本 json 丢了，重新装一遍同一版本即可",
            ),
            action = Action.CREATE,
            actionLabel = "新建实例",
        )

        else -> null
    }

    /**
     * 下载页版本清单空着的时候该说哪张卡；不该说就返回 null。
     *
     * [hasManifest] 是清单有没有拉到过。没拉到过、也没在报错，那就是还在路上，
     * 这时说「这一档没有版本」是错的 —— 那一帧里清单根本还没到手。
     */
    fun forDownload(
        hasManifest: Boolean,
        loading: Boolean,
        failed: Boolean,
        total: Int,
        shown: Int,
        filter: String,
    ): Card? = when {
        filter.isNotBlank() && total > 0 && shown == 0 -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.FILTERED_OUT,
            title = "没有名字里带「" + filter.trim() + "」的版本",
            detail = "清单里有 " + total + " 个版本，只是都被过滤框筛掉了。",
            steps = listOf(
                "清空过滤框，看全部 " + total + " 个",
                "或者直接在版本号里手填，照样能装",
            ),
            action = Action.CLEAR_FILTER,
            actionLabel = "清空过滤框",
        )

        total > 0 -> null

        !hasManifest && !failed -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.LOADING,
            title = "正在拉版本清单",
            detail = "第一次打开要下几 MB 的清单，通常一两秒。清单到手后这里会换成版本列表。",
            steps = emptyList(),
            action = Action.NONE,
            actionLabel = "",
        )

        failed -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.LOAD_FAILED,
            title = "版本清单没拉下来",
            detail = "官方源不通时会自动退到 BMCLAPI 兜底，两个都不通才会空着。",
            steps = listOf(
                "点「重新拉」再试一次",
                "手填版本号也能装（比如 1.20.1），会走 BMCLAPI 的版本接口",
            ),
            action = Action.RETRY,
            actionLabel = "重新拉版本清单",
        )

        loading -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.LOADING,
            title = "正在拉版本清单",
            detail = "清单到手后这里会换成版本列表。",
            steps = emptyList(),
            action = Action.NONE,
            actionLabel = "",
        )

        else -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.NO_ENTRIES,
            title = "这一档没有版本",
            detail = "现在只列正式版。快照和远古版要勾上才会出现在这里。",
            steps = listOf(
                "换一个档位看看",
                "或者直接在版本号里手填",
            ),
            action = Action.NONE,
            actionLabel = "",
        )
    }
}
