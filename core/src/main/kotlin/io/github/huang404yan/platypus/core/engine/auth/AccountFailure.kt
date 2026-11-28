package io.github.huang404yan.platypus.core.engine.auth

/**
 * 一次换会话失败，到底属于哪一类。
 *
 * 分这个类的唯一目的，是让界面能说清「所以现在该做什么」。在此之前所有失败
 * 都拼同一句「去重新登录，或者改用离线模式」—— 对「没网」「封禁」「没买过」
 * 这三类都是错的建议：前一类重登也没用，后两类重登一百次也一样。
 *
 * 文案一律只写一步到位的动作，不解释协议细节（协议细节在 [MicrosoftAuth] 的 describe* 里）。
 */
enum class AccountProblem(val label: String) {
    /** 请求没发出去或没回来：断网、代理、DNS。重登解决不了。 */
    NETWORK("网络不通"),

    /** refresh_token 被作废（改过密码、在别处点过退出、换了应用 ID）。重登能修好。 */
    CREDENTIAL_EXPIRED("登录凭据已失效"),

    /** 设备码超时或输错：不是凭据作废，是这一次没走完。 */
    LOGIN_TIMEOUT("这次登录超时了"),

    /** 不是账号的问题，是应用 ID：填错，或那个 Azure 应用没开公共客户端流。 */
    CLIENT_CONFIG("应用 ID 配置不对"),

    /** 这个微软账号名下没有 Minecraft。重登解决不了。 */
    NOT_OWNED("账号名下没有 Minecraft"),

    /** 微软或 Minecraft 封了这个账号。重登解决不了。 */
    BANNED("账号被封禁"),

    /** 微软账号还没建 Xbox 档案，XSTS 那一步会挡下来。 */
    NO_XBOX("没注册过 Xbox"),

    /** 地区不支持 Xbox Live。 */
    REGION("所在地区不支持 Xbox Live"),

    /** 未成年账号要家长同意。 */
    MINOR("未成年账号需要家长同意"),

    /** 被限流。等一会儿就好，重登反而更糟。 */
    TOO_FREQUENT("请求太频繁"),

    /** 没归到上面任何一类。 */
    UNKNOWN("没认出原因"),
}

/**
 * 把一次失败归到 [AccountProblem]，并给出「所以现在该做什么」。
 *
 * 归类优先看异常自己带的标记（[MicrosoftAuthException.problem]）：抛出那一刻最清楚
 * 失败在哪一步，比事后猜字符串可靠。只有标记是 UNKNOWN 时才退回按 cause 链找一次
 * 网络异常 —— 真被包了几层的 IOException 一定是没连上。
 */
object AccountFailure {

    /** 分类。收 Throwable 而不是 message，因为网络类错误只有异常类型能说准。 */
    fun classify(error: Throwable): AccountProblem = when (error) {
        is MicrosoftAuthException ->
            if (error.problem != AccountProblem.UNKNOWN) error.problem else fromCause(error.cause)
        else -> fromCause(error)
    }

    /**
     * OAuth 那一步的错误码 → 分类。
     *
     * `invalid_grant` 是最要紧的一条：启动时刷新失败几乎全是它（改过密码、别处点过退出、
     * 换过应用 ID），而它原来只会被拼成一句 `HTTP 400：{...}` 的原文 JSON 甩给用户。
     */
    fun fromOAuthCode(code: String): AccountProblem = when (code) {
        "expired_token", "bad_verification_code" -> AccountProblem.LOGIN_TIMEOUT
        "invalid_grant" -> AccountProblem.CREDENTIAL_EXPIRED
        "unauthorized_client", "invalid_client" -> AccountProblem.CLIENT_CONFIG
        "slow_down" -> AccountProblem.TOO_FREQUENT
        else -> AccountProblem.UNKNOWN
    }

    /** XSTS 的 XErr → 分类。四个码以外的都算没认出。 */
    fun fromXsts(xerr: Long): AccountProblem = when (xerr) {
        2148916227L -> AccountProblem.BANNED
        2148916233L -> AccountProblem.NO_XBOX
        2148916235L -> AccountProblem.REGION
        2148916238L -> AccountProblem.MINOR
        else -> AccountProblem.UNKNOWN
    }

    /** Minecraft 登录那一步的 HTTP 状态 → 分类。封禁优先于状态码。 */
    fun fromMcStatus(status: Int, body: String): AccountProblem = when {
        body.contains("ACCOUNT_SUSPENDED", ignoreCase = true) -> AccountProblem.BANNED
        status == 429 -> AccountProblem.TOO_FREQUENT
        else -> AccountProblem.UNKNOWN
    }

    private fun fromCause(cause: Throwable?): AccountProblem {
        var current = cause
        // 异常常常被包了两三层（HttpFailure -> IOException），沿 cause 链找一次。
        var depth = 0
        while (current != null && depth < 5) {
            if (current is java.io.IOException || current is java.net.ConnectException) {
                return AccountProblem.NETWORK
            }
            current = current.cause
            depth++
        }
        return AccountProblem.UNKNOWN
    }

    /**
     * 「所以现在该做什么」。每一类只给一条能立刻做的动作。
     *
     * 口径分三种：等一等就好（网络、限流）、重登能修（凭据、应用 ID、这次超时）、
     * 重登也没用（没买过、封禁、地区、未成年、没建 Xbox 档案）。把这三类混成
     * 一句话，等于让用户在三件互相矛盾的事里瞎试。
     */
    fun advise(problem: AccountProblem): String = when (problem) {
        AccountProblem.NETWORK ->
            "先确认这台机器能打开网页；挂了代理的话关掉或换成全局，再点一次启动。这一类不用重新登录。"
        AccountProblem.CREDENTIAL_EXPIRED ->
            "这个账号的登录凭据失效了（改过密码，或在别处点过退出）。去「设置 → 账号」" +
                "点那一行的「重新登录」，走一遍设备码就好，不用删账号。"
        AccountProblem.LOGIN_TIMEOUT ->
            "重新点一次登录，这回在浏览器里把短码输完 —— 短码只有十几分钟寿命。"
        AccountProblem.CLIENT_CONFIG ->
            "问题不在账号，在应用 ID：设置里填的那个要么填错了，要么没在 Azure 里开" +
                "「允许公共客户端流」。去「设置 → 账号」重新检查，那页第一步写着申请步骤。"
        AccountProblem.NOT_OWNED ->
            "这个微软账号名下没有 Minecraft。要么没买过（Xbox Game Pass 到期也算），" +
                "要么游戏买在了另一个微软账号上 —— 重新登录解决不了，得换账号。"
        AccountProblem.BANNED ->
            "这个账号被微软或 Minecraft 封了，重新登录也一样。换账号，或者去申诉。"
        AccountProblem.NO_XBOX ->
            "这个微软账号还没建 Xbox 档案。先去 xbox.com 用同一个账号登录一次把档案建起来，" +
                "再回来点启动。"
        AccountProblem.REGION ->
            "你所在的国家或地区不支持 Xbox Live，这个账号登录不了 Minecraft，换账号也一样。"
        AccountProblem.MINOR ->
            "未成年账号需要家长同意。用家长账号去 account.microsoft.com/family 把它加进家庭组。"
        AccountProblem.TOO_FREQUENT ->
            "请求太频繁了。等一分钟再点启动，别连着点 —— 反复重试只会更慢。"
        AccountProblem.UNKNOWN ->
            "去「设置 → 账号」重新登录一次；还不行就在那一页改用离线模式，先把游戏开起来。"
    }
}
