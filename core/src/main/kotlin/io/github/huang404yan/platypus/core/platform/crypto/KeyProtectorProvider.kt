package io.github.huang404yan.platypus.core.platform.crypto

/**
 * 当前进程用的密钥第二层保护。默认按平台自动装：Windows + 运行时带 jna → DPAPI，
 * 其它情况 null（密钥文件保持裸 base64 旧格式）。
 *
 * 测试用 [override] 注入假实现；设了 override 就不再碰平台默认值。
 */
object KeyProtectorProvider {

    @Volatile
    internal var override: KeyProtector? = null

    /**
     * 端上安装平台密钥保护器（Android 上用 Android Keystore）；传 null 撤销。
     * 必须在第一次读写账号密钥之前调用。
     */
    fun install(protector: KeyProtector?) {
        override = protector
    }

    // 惰性解析一次：Class.forName 探测 jna、加载 crypt32 都是有代价的一次性动作。
    private val resolved: KeyProtector? by lazy { resolveDefault() }

    internal val current: KeyProtector?
        get() = override ?: resolved

    private fun resolveDefault(): KeyProtector? {
        val os = System.getProperty("os.name", "").lowercase()
        if (!os.contains("windows")) return null
        // jna 不在 classpath（core 单测、安卓端）时构造会抛，runCatching 兜住归为「没有这层」。
        return runCatching { DpapiProtector() }.getOrNull()
    }
}
