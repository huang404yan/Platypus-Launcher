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
 * 三端没有共同的钥匙串，这一版做到的是「同目录密钥 + 尽量收紧文件权限」，另外在
 * Windows 上给密钥文件再套一层 DPAPI（CurrentUser，见 KeyProtector）—— 只在这层
 * 可用时启用，密钥文件里存的是 DPAPI 密文。把这句话写在这里，是为了下一个人不要
 * 以为它比实际更强。
 *
 * 为什么放在 platform：`javax.crypto` 与 `java.nio.file` 都是平台能力，engine 里用它们
 * 会被 checkEngineImports 拦下（见根 build.gradle.kts）。契约层更进不去 —— 那里不许
 * import 任何 `java.*`。
 */
object LocalSecrets {

    /** 密文的开头。读的时候靠它区分「这格是密文」还是「这格是老版本写的明文」。 */
    const val MARKER = "sealed:"

    /** 密钥文件的新格式开头：后面是 DPAPI 密文的 Base64。没有这个前缀就是老格式。 */
    const val DPAPI_MARKER = "dpapi:v1:"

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
     *
     * 读到老格式（裸 Base64）且 DPAPI 可用时，顺手把文件迁成新格式（读-回写一次）；
     * 迁移失败不动文件 —— 旧格式继续照常工作。
     */
    fun readKey(keyFile: FsPath): ByteArray? {
        if (!LocalFiles.isFile(keyFile)) return null
        val text = (LocalFiles.readText(keyFile) as? Outcome.Ok)?.value ?: return null
        val trimmed = text.trim()
        if (trimmed.startsWith(DPAPI_MARKER)) {
            // 新格式：解开失败（换机器、文件损坏）不给密钥 —— 与「读不出密钥」同一待遇。
            val blob = runCatching { Base64.getDecoder().decode(trimmed.removePrefix(DPAPI_MARKER)) }.getOrNull() ?: return null
            val key = KeyProtectorProvider.current?.unprotect(blob) ?: return null
            return if (key.size == KEY_BYTES) key else null
        }
        val bytes = runCatching { Base64.getDecoder().decode(trimmed) }.getOrNull() ?: return null
        if (bytes.size != KEY_BYTES) return null
        migrateKey(keyFile, bytes)
        return bytes
    }

    /**
     * 老格式密钥文件升级成 DPAPI 格式：protect 后回写一次。
     * DPAPI 不可用或写盘失败都静默放弃 —— 旧文件继续可用，下次读到再试。
     */
    private fun migrateKey(keyFile: FsPath, key: ByteArray) {
        val blob = KeyProtectorProvider.current?.protect(key) ?: return
        val text = DPAPI_MARKER + Base64.getEncoder().encodeToString(blob)
        when (LocalFiles.writeText(keyFile, text)) {
            is Outcome.Ok -> tighten(keyFile)
            else -> {}
        }
    }

    /**
     * 读出密钥；没有就生成一份写下去。
     *
     * 生成失败返 [Outcome.Failed] —— **绝不退回写明文**，那等于加密白做。
     */
    fun loadOrCreateKey(keyFile: FsPath): Outcome<ByteArray> {
        readKey(keyFile)?.let { return Outcome.Ok(it) }
        val fresh = ByteArray(KEY_BYTES).also { random.nextBytes(it) }
        val text = sealKey(fresh)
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

    /**
     * 新密钥的落盘格式：DPAPI 可用就存密文（新格式），否则维持裸 Base64 旧格式 ——
     * 与老版本完全一致，生成失败不阻断「保存账号」。
     */
    private fun sealKey(key: ByteArray): String =
        KeyProtectorProvider.current?.protect(key)
            ?.let { DPAPI_MARKER + Base64.getEncoder().encodeToString(it) }
            ?: Base64.getEncoder().encodeToString(key)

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
