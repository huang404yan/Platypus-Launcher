package io.github.huang404yan.platypus.core.contract.crypto

/**
 * 本地加密保存失败时说给用户听的话。
 *
 * 为什么单独一份、而不是直接用 `UiStrings`：加密要 `javax.crypto`、写盘要 `java.nio.file`，
 * 两者都只许在 platform 层出现（`checkEngineImports` 拦着），而 platform 不能反向 import
 * engine（docs/67 §1.6 边界铁律的反向同样成立）。所以这里只留一份纯数据契约，
 * 具体是中文还是英文由端上注入。
 *
 * 默认是中文，见 [io.github.huang404yan.platypus.core.platform.crypto.ZhCnCryptoText]
 * 与 [io.github.huang404yan.platypus.core.platform.crypto.CryptoTextProvider]。
 */
interface CryptoText {

    /** 失败结果里的「在哪一步」，会显示给用户。 */
    val stageReadKey: String

    /** 密钥文件写不下去时给的建议。 */
    val keyBrokenHint: String

    /** 某一格加密抛异常了。 */
    val sealFailed: String

    val sealFailedHint: String
}
