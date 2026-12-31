package io.github.huang404yan.platypus.core.platform.crypto

import java.util.Base64

/**
 * 构建期注入密文（BuildInfo 的 MS_CLIENT_SEALED）的解密器。
 *
 * 正式版把注入的应用 ID 用 AES-256-GCM 密进包里（Gradle 侧生成，算法与 [LocalSecrets]
 * 一致），解密密钥拆成三段随机掩码存进同一个包：单独任何一段都不是完整密钥，重组只在
 * 这里发生。防的是拿到包的人 grep、反编译常量池直接搜出明文；离线包的钥匙必须随身带，
 * 这一层防不住「有心人重组密钥」，所以不把它说成比实际更强。
 */
object BuildSeal {

    private const val KEY_BYTES = 32

    /**
     * 解出注入的明文；密文或掩码为空 = 这个包没注入，返回空串。
     * 任何一段坏了都当作没带（空串），不抛异常 —— 登录链路对空串有自己的提示。
     */
    fun open(sealed: String, keyA: String, keyB: String, keyC: String): String {
        if (sealed.isEmpty() || keyA.isEmpty() || keyB.isEmpty() || keyC.isEmpty()) return ""
        val a = decode(keyA) ?: return ""
        val b = decode(keyB) ?: return ""
        val c = decode(keyC) ?: return ""
        if (a.size != KEY_BYTES || b.size != KEY_BYTES || c.size != KEY_BYTES) return ""
        val key = ByteArray(KEY_BYTES) { (a[it].toInt() xor b[it].toInt() xor c[it].toInt()).toByte() }
        return LocalSecrets.open(key, sealed) ?: ""
    }

    private fun decode(text: String): ByteArray? =
        runCatching { Base64.getDecoder().decode(text) }.getOrNull()
}
