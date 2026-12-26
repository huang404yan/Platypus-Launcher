package io.github.huang404yan.platypus.core.platform.crypto

import io.github.huang404yan.platypus.core.contract.crypto.CryptoText

/** 英文那一份。由 engine 的 LocalizedPlatformTexts 统一装入。 */
object EnUsCryptoText : CryptoText {

    override val stageReadKey: String = "Read the key"

    override val keyBrokenHint: String =
        "Delete the .key file next to it and sign in again to rebuild it; existing accounts have to sign in once more."

    override val sealFailed: String = "Encrypting this entry failed, so it was not written."

    override val sealFailedHint: String =
        "Try again; if it keeps failing, remove this entry on the Accounts page and sign in again."
}
