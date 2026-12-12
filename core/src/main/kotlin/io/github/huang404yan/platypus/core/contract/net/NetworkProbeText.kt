package io.github.huang404yan.platypus.core.contract.net

/**
 * 本机网络诊断失败时说给用户听的话。
 *
 * 为什么单独一份、而不是直接用 `UiStrings`：解析域名在 platform 层（`InetAddress` 在
 * `java.net` 里，engine 不许自己碰），而 platform 不能反向 import engine（docs/67 §1.6
 * 边界铁律的反向同样成立，`UiStrings` 就在 engine/i18n 里）。所以这里只留一份纯数据契约，
 * 具体是中文还是英文由端上注入。
 *
 * 默认是中文，见 [io.github.huang404yan.platypus.core.platform.net.ZhCnNetworkProbeText]
 * 与 [io.github.huang404yan.platypus.core.platform.net.NetworkProbeTextProvider]。
 */
interface NetworkProbeText {

    /** 失败结果里的「在哪一步」，会显示给用户。 */
    val stageResolveHost: String

    /** 地址栏是空的，没什么可解析的。 */
    val hostEmpty: String

    val hostEmptyHint: String

    /** 域名解析不出来。[detail] 是系统原话，拿不到时用 [noAddress]。 */
    fun unknownHost(host: String, detail: String): String

    /** [unknownHost] 里那句兜底：系统没给出原因。 */
    val noAddress: String

    val unknownHostHint: String

    /** 解析过程本身出错（不是「解析不出来」）。[detail] 是系统原话或异常类名。 */
    fun resolveFailed(host: String, detail: String): String

    val resolveFailedHint: String
}
