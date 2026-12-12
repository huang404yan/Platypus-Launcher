package io.github.huang404yan.platypus.core.contract.http

/**
 * 访问网络失败时说给用户听的话。
 *
 * 为什么单独一份、而不是直接用 `UiStrings`：`platform/` 层不能 import `engine/`
 * （docs/67 §1.6 边界铁律，`UiStrings` 就在 `engine/i18n` 里）。所以这里只留一份纯数据契约，
 * 具体是中文还是英文由端上注入。
 *
 * 默认是中文，见 [io.github.huang404yan.platypus.core.platform.http.ZhCnHttpText]
 * 与 [io.github.huang404yan.platypus.core.platform.http.HttpTextProvider]。
 */
interface HttpText {

    /** 失败结果里的「在哪一步」，会显示给用户。 */
    val stageRequest: String

    /** 地址是空串时的一句话。调用点会自己带上下一步该做什么（填镜像地址）。 */
    val emptyUrl: String

    /** 读到的字节数超过上限。 */
    fun contentTooLarge(limit: Long, url: String): String

    /** 建连接就失败了。[detail] 是系统原话或异常类名。 */
    fun connectFailed(url: String, detail: String): String

    /** 地址看着不像 http/https，多半是协议头写错了。 */
    fun notHttp(url: String): String

    /** 拿不到系统原话时的兜底。 */
    val requestFailed: String

    /** 失败理由里的建议那一行，带上地址好让人知道是哪一条。 */
    fun retryHint(url: String): String
}
