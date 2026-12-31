package io.github.huang404yan.platypus.core.platform.crypto

/**
 * 密钥文件的第二层保护。第一层是 LocalSecrets 的 AES-256-GCM，这一层保护的是**那把 AES 密钥本身**：
 * Windows 上用 DPAPI（CurrentUser，只有本用户能解），Android 上用 Android Keystore（经端上安装）；
 * 其它平台没有共同的系统钥匙串，就是 null。
 *
 * 返回 null 一律表示「这层保护不可用或失败」，调用方按旧格式继续工作，不能因此丢密钥。
 */
interface KeyProtector {
    /** 保护一段明文（AES 主密钥字节）；失败返 null。 */
    fun protect(plain: ByteArray): ByteArray?

    /** 还原 [protect] 的产物；失败返 null。 */
    fun unprotect(blob: ByteArray): ByteArray?
}
