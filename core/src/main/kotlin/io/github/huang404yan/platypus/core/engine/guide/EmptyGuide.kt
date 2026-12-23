package io.github.huang404yan.platypus.core.engine.guide

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText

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
    enum class Action { NONE, SCAN, PICK_DIR, CREATE, CLEAR_FILTER, RETRY, DOWNLOAD }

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
        strings: UiStrings = UiStringsZhCn,
        ownedEmptyRoot: Boolean = false,
    ): Card? = when {
        query.isNotBlank() && total > 0 && shown == 0 -> Card(
            where = Where.INSTANCE,
            reason = Reason.FILTERED_OUT,
            title = strings.guideFilteredTitle(query),
            detail = strings.guideFilteredDetailInstance(total),
            steps = listOf(
                strings.guideFilteredStepInstance(total),
                strings[UiText.GUIDE_STEP_TYPE_PARTIAL],
            ),
            action = Action.CLEAR_FILTER,
            actionLabel = strings[UiText.GUIDE_ACTION_CLEAR_SEARCH],
        )

        !scanned -> Card(
            where = Where.INSTANCE,
            reason = Reason.NOT_SCANNED,
            title = strings[UiText.GUIDE_TITLE_NOT_SCANNED],
            detail = strings[UiText.GUIDE_DETAIL_NOT_SCANNED],
            steps = listOf(
                strings[UiText.GUIDE_STEP_CONFIRM_MINECRAFT],
                strings[UiText.GUIDE_STEP_CLICK_SCAN],
            ),
            action = Action.SCAN,
            actionLabel = strings[UiText.GUIDE_ACTION_SCAN],
        )

        ownedEmptyRoot && total == 0 -> Card(
            where = Where.INSTANCE,
            reason = Reason.NO_VERSIONS,
            title = strings[UiText.GUIDE_TITLE_LAUNCHER_FOLDER],
            detail = strings[UiText.GUIDE_DETAIL_LAUNCHER_FOLDER],
            steps = emptyList(),
            action = Action.DOWNLOAD,
            actionLabel = strings[UiText.GUIDE_ACTION_DOWNLOAD],
        )

        !isGameDirectory -> Card(
            where = Where.INSTANCE,
            reason = Reason.NOT_A_GAME_DIR,
            title = strings[UiText.GUIDE_TITLE_NOT_GAME_DIR],
            detail = strings[UiText.GUIDE_DETAIL_NOT_GAME_DIR],
            steps = listOf(
                strings[UiText.GUIDE_STEP_PICK_AGAIN],
                strings[UiText.GUIDE_STEP_IMPORT_FROM_OTHER],
            ),
            action = Action.PICK_DIR,
            actionLabel = strings[UiText.GUIDE_ACTION_PICK_DIR],
        )

        total == 0 -> Card(
            where = Where.INSTANCE,
            reason = Reason.NO_VERSIONS,
            title = strings[UiText.GUIDE_TITLE_NO_VERSIONS],
            detail = strings[UiText.GUIDE_DETAIL_NO_VERSIONS],
            steps = listOf(
                strings[UiText.GUIDE_STEP_CREATE_INSTANCE],
                strings[UiText.GUIDE_STEP_REINSTALL],
            ),
            action = Action.CREATE,
            actionLabel = strings[UiText.GUIDE_ACTION_CREATE],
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
        strings: UiStrings = UiStringsZhCn,
    ): Card? = when {
        filter.isNotBlank() && total > 0 && shown == 0 -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.FILTERED_OUT,
            title = strings.guideFilteredTitle(filter),
            detail = strings.guideFilteredDetailDownload(total),
            steps = listOf(
                strings.guideFilteredStepDownload(total),
                strings[UiText.GUIDE_STEP_TYPE_DIRECTLY],
            ),
            action = Action.CLEAR_FILTER,
            actionLabel = strings[UiText.GUIDE_ACTION_CLEAR_FILTER],
        )

        total > 0 -> null

        !hasManifest && !failed -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.LOADING,
            title = strings[UiText.GUIDE_TITLE_LOADING],
            detail = strings[UiText.GUIDE_DETAIL_LOADING_FIRST],
            steps = emptyList(),
            action = Action.NONE,
            actionLabel = "",
        )

        failed -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.LOAD_FAILED,
            title = strings[UiText.GUIDE_TITLE_LOAD_FAILED],
            detail = strings[UiText.GUIDE_DETAIL_LOAD_FAILED],
            steps = listOf(
                strings[UiText.GUIDE_STEP_RETRY],
                strings[UiText.GUIDE_STEP_TYPE_VERSION],
            ),
            action = Action.RETRY,
            actionLabel = strings[UiText.GUIDE_ACTION_RETRY],
        )

        loading -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.LOADING,
            title = strings[UiText.GUIDE_TITLE_LOADING],
            detail = strings[UiText.GUIDE_DETAIL_LOADING],
            steps = emptyList(),
            action = Action.NONE,
            actionLabel = "",
        )

        else -> Card(
            where = Where.DOWNLOAD,
            reason = Reason.NO_ENTRIES,
            title = strings[UiText.GUIDE_TITLE_NO_ENTRIES],
            detail = strings[UiText.GUIDE_DETAIL_NO_ENTRIES],
            steps = listOf(
                strings[UiText.GUIDE_STEP_SWITCH_CHANNEL],
                strings[UiText.GUIDE_STEP_TYPE_VERSION_SHORT],
            ),
            action = Action.NONE,
            actionLabel = "",
        )
    }
}
