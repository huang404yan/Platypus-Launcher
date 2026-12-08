package io.github.huang404yan.platypus.core.engine.auth

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings

/**
 * 一个身份该怎么写成一句话。
 *
 * 为什么要收到 core：同一个「我现在用的是谁」要在四处显示 —— 桌面顶栏、桌面账号页、
 * 安卓侧栏、安卓账号页。四处各写一遍的话，迟早出现「顶栏说正版、账号页说外置」，
 * 或者其中一处把外置登录也写成「正版账号」（桌面账号页以前就是这样：正版那支只写
 * 「当前：正版账号」，不说名字，同时有两个微软账号时根本分不出是哪个）。
 *
 * 只处理「写给人看的字」，不读盘、不判断该用谁 —— 谁是当前的由
 * [AccountBootstrap.active] 决定，这里只负责把结果写准。
 *
 * 措辞全走键表：这些字要跟着界面语言变，而 core 的 engine 层不许引用 ui 包
 * （checkLayerBoundaries 卡的正是这条），所以每个入口都带一个 [UiStrings] 默认参，
 * 页面把自己的那份传进来。不传则按简中，安卓端与测试走这条。
 */
object IdentityLabel {

    /** 种类那两个字：离线 / 正版 / 外置。 */
    fun kind(account: StoredAccount?, strings: UiStrings = UiStringsZhCn): String = when {
        account == null -> strings[UiText.IDENTITY_KIND_OFFLINE]
        account.isYggdrasil -> strings[UiText.IDENTITY_KIND_YGGDRASIL]
        else -> strings[UiText.IDENTITY_KIND_MICROSOFT]
    }

    /**
     * 这一局挂在哪个名字下。
     *
     * 离线时用设置里的离线用户名；空的话退回默认名 —— 与启动时真正用的那个
     * （[AccountBootstrap.resolve] 里同一套兜底）保持一致，否则顶栏说「离线」，
     * 进游戏却是 Dev。
     */
    fun name(
        account: StoredAccount?,
        offlineName: String,
        strings: UiStrings = UiStringsZhCn,
    ): String {
        if (account != null) return account.name.trim().ifBlank { strings[UiText.IDENTITY_NAME_MISSING] }
        return offlineName.trim().ifBlank { LauncherSettings.DEFAULT_OFFLINE_USERNAME }
    }

    /**
     * 窄地方（顶栏、侧栏）用的短标签：「正版 · Steve」。
     *
     * 种类必须写出来。只写名字的话，同一个名字既可能是正版号也可能是离线名，
     * 而这两者进服务器结果完全相反（正版服只认前者）。
     */
    fun short(
        account: StoredAccount?,
        offlineName: String,
        strings: UiStrings = UiStringsZhCn,
    ): String = strings.identityShort(kind(account, strings), name(account, offlineName, strings))

    /**
     * 账号页那句「当前：…」的右半边，说全种类与名字。
     *
     * 不带「当前：」前缀：那句话的语序由调用方决定，core 只管这一截怎么说。
     */
    fun current(
        account: StoredAccount?,
        offlineName: String,
        strings: UiStrings = UiStringsZhCn,
    ): String = when {
        account == null -> strings.identityCurrentOffline(name(account, offlineName, strings))
        account.isYggdrasil ->
            strings.identityCurrentExternal(name(account, offlineName, strings), hostOf(account.serverUrl))
        else -> strings.identityCurrentMicrosoft(name(account, offlineName, strings))
    }

    /**
     * 悬停/长按时的补充说明：短标签里放不下的部分（外置登录挂在哪个服、正版号的 UUID 末几位）。
     *
     * 空串表示没有可补的，调用方不要画一个空提示。
     */
    fun detail(
        account: StoredAccount?,
        offlineName: String,
        strings: UiStrings = UiStringsZhCn,
    ): String = when {
        account == null -> strings[UiText.IDENTITY_DETAIL_OFFLINE]
        account.isYggdrasil -> strings.identityDetailExternal(hostOf(account.serverUrl))
        else -> {
            val tail = account.uuid.trim()
            if (tail.isEmpty()) "" else strings.identityDetailMicrosoft(tail)
        }
    }

    /**
     * 从认证服务器地址里取出主机名。
     *
     * 不引 java.net.URI：core 的 engine 层不许碰网络类（checkEngineImports 卡的就是这条），
     * 而这里要的只是「显示给人看的那一截」，字符串切一下就够。
     */
    private fun hostOf(serverUrl: String): String {
        val trimmed = serverUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val noScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
            else -> trimmed
        }
        return noScheme.substringBefore('/').ifBlank { "" }
    }
}
