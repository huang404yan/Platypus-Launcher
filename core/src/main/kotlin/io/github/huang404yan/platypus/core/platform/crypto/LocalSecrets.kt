package io.github.huang404yan.platypus.core.platform.crypto

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.crypto.CryptoText
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 本地保存的私密字符串：一个文件一把钥匙，AES-256-GCM。
 *
 * **它防的是什么**：账号文件被人看见内容 —— 截图发群里、把文件发给别人、云盘网页预览。
 * 这些场景下密文就是一堆乱码。
 *
 * **它不防什么**：整个目录被同步走。密钥和密文在同一个目录里，拿走目录的人两样都有。
 * 真正要靠系统钥匙串（Windows DPAPI / macOS Keychain / 安卓 Keystore），可这个启动器
 * 同时跑 Windows、Linux、安卓，三端没有共同的钥匙串，所以这一版只能做到「同目录密钥 +
 * 尽量收紧文件权限」。把这句话写在这里，是为了下一个人不要以为它比实际更强。
 *
 * 为什么放在 platform：`javax.crypto` 与 `java.nio.file` 都是平台能力，engine 里用它们
 * 会被 checkEngineImports 拦下（见根 build.gradle.kts）。契约层更进不去 —— 那里不许
 * import 任何 `java.*`。
 */
object LocalSecrets {

    /** 密文的开头。读的时候靠它区分「这格是密文」还是「这格是老版本写的明文」。 */
    const val MARKER = "sealed:"

    private const val KEY_BYTES = 32
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val random = SecureRandom()

    /** 话术跟着界面语言走，由端上经 [CryptoTextProvider] 装。 */
    private val words: CryptoText
        get() = CryptoTextProvider.text

    /** 这一格是不是密文。老版本写的明文返 false。 */
    fun isSealed(value: String): Boolean = value.startsWith(MARKER)

    /**
     * 读出密钥；文件不存在或内容不合法返 null。
     *
     * 存在与否要分开：[readKey] 只读不改盘，[loadOrCreateKey] 才会生成。
     * 读账号列表时用前者 —— 只是看一眼列表，不该在盘上凭空多出一个密钥文件。
     */
    fun readKey(keyFile: FsPath): ByteArray? {
        if (!LocalFiles.isFile(keyFile)) return null
        val text = (LocalFiles.readText(keyFile) as? Outcome.Ok)?.value ?: return null
        val bytes = runCatching { Base64.getDecoder().decode(text.trim()) }.getOrNull() ?: return null
        return if (bytes.size == KEY_BYTES) bytes else null
    }

    /**
     * 读出密钥；没有就生成一份写下去。
     *
     * 生成失败返 [Outcome.Failed] —— **绝不退回写明文**，那等于加密白做。
     */
    fun loadOrCreateKey(keyFile: FsPath): Outcome<ByteArray> {
        readKey(keyFile)?.let { return Outcome.Ok(it) }
        val fresh = ByteArray(KEY_BYTES).also { random.nextBytes(it) }
        val text = Base64.getEncoder().encodeToString(fresh)
        LocalFiles.makeDirs(keyFile.parent ?: keyFile)
        return when (val done = LocalFiles.writeText(keyFile, text)) {
            is Outcome.Ok -> {
                tighten(keyFile)
                Outcome.Ok(fresh)
            }
            is Outcome.Failed -> Outcome.Failed(
                done.reason.copy(
                    stage = words.stageReadKey,
                    hint = done.reason.hint ?: words.keyBrokenHint,
                ),
            )
            Outcome.Cancelled -> Outcome.Cancelled
        }
    }

    /** 加密一格。已经加密过（带着 [MARKER]）就原样返回，避免同一份数据被套两层。 */
    fun seal(key: ByteArray, plain: String): Outcome<String> {
        if (plain.isEmpty() || isSealed(plain)) return Outcome.Ok(plain)
        return runCatching {
            val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            MARKER + Base64.getEncoder().encodeToString(iv + body)
        }.fold(
            onSuccess = { Outcome.Ok(it) },
            onFailure = {
                Outcome.Failed(
                    FailureReason(
                        stage = words.stageReadKey,
                        message = words.sealFailed,
                        cause = it,
                        hint = words.sealFailedHint,
                    ),
                )
            },
        )
    }

    /**
     * 解密一格。密钥不对、内容坏了、不是密文，一律返 null。
     *
     * 调用方针对 null 的处理是「保留原样」而不是「当成空的」—— 数据宁可留着解不开，
     * 也不能在一次无关的写入里被清掉。
     */
    fun open(key: ByteArray, sealed: String): String? {
        if (!isSealed(sealed)) return sealed
        return runCatching {
            val raw = Base64.getDecoder().decode(sealed.removePrefix(MARKER))
            if (raw.size <= IV_BYTES) return null
            val iv = raw.copyOfRange(0, IV_BYTES)
            val body = raw.copyOfRange(IV_BYTES, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        }.getOrNull()
    }

    /**
     * 尽量只让本人读这个密钥文件。
     *
     * Windows 没有 POSIX 权限位，会抛 [UnsupportedOperationException] —— 那里交回给 NTFS 的
     * 默认继承规则（用户目录下的文件本来就只有本人与管理员能读）。静默失败是有意的：
     * 收紧权限失败不该让「保存账号」跟着失败。
     */
    private fun tighten(keyFile: FsPath) {
        runCatching {
            Files.setPosixFilePermissions(
                java.io.File(keyFile.text).toPath(),
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
        }
    }
}
