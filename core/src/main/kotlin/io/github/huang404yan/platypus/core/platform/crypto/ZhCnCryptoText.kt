package io.github.huang404yan.platypus.core.platform.crypto

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText

/** 中文那一份。也是 [CryptoTextProvider] 在端上装之前用的默认值。 */
object ZhCnCryptoText : CryptoText {

    override val stageReadKey: String = "读取密钥"

    override val keyBrokenHint: String =
        "把同目录的 .key 文件删掉再登录一次就能重建；已有的账号需要重新登录一遍。"

    override val sealFailed: String = "这一格加密失败，没敢往下写。"

    override val sealFailedHint: String = "重试一次；一直这样就到「账号」页把这一条移除再登。"
}
