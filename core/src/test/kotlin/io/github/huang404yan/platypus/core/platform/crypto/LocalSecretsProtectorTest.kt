package io.github.huang404yan.platypus.core.platform.crypto

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.util.Base64
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 密钥文件格式判定与迁移分支。DPAPI 依赖 Windows 真实系统库，纯单测一律用注入的
 * 假 protector，不碰真 DPAPI（CI 没有，也不该有）。
 */
class LocalSecretsProtectorTest {

    private lateinit var tmpDir: File

    /** 假 DPAPI：字节异或一把固定掩码，protect/unprotect 对得上。 */
    private class FakeProtector : KeyProtector {
        override fun protect(plain: ByteArray): ByteArray = ByteArray(plain.size) { i -> (plain[i].toInt() xor 0x5A).toByte() }
        override fun unprotect(blob: ByteArray): ByteArray = ByteArray(blob.size) { i -> (blob[i].toInt() xor 0x5A).toByte() }
    }

    /** 坏掉的 DPAPI：永远不可用，protect/unprotect 都返 null。 */
    private class DeadProtector : KeyProtector {
        override fun protect(plain: ByteArray): ByteArray? = null
        override fun unprotect(blob: ByteArray): ByteArray? = null
    }

    @BeforeTest
    fun setUp() {
        tmpDir = createTempDirectory("platypus-secrets-").toFile()
    }

    @AfterTest
    fun tearDown() {
        KeyProtectorProvider.override = null
        tmpDir.deleteRecursively()
    }

    private fun keyFile(name: String): File {
        val f = File(tmpDir, name)
        LocalFiles.makeDirs(tmpDir.toFsPath())
        return f
    }

    private fun writeRaw(file: File, text: String) {
        LocalFiles.makeDirs(file.parentFile.toFsPath())
        LocalFiles.writeText(file.toFsPath(), text)
    }

    private fun fakeSealed(key: ByteArray): String =
        LocalSecrets.DPAPI_MARKER + Base64.getEncoder().encodeToString(FakeProtector().protect(key))

    private fun sampleKey(): ByteArray = ByteArray(32) { it.toByte() }

    @Test
    fun `新格式密钥文件读出原密钥`() {
        KeyProtectorProvider.override = FakeProtector()
        val key = sampleKey()
        val file = keyFile("k1.key")
        writeRaw(file, fakeSealed(key))

        assertEquals(key.toList(), LocalSecrets.readKey(file.toFsPath())!!.toList())
    }

    @Test
    fun `旧格式读到时迁移成 DPAPI 格式且密钥不变`() {
        KeyProtectorProvider.override = FakeProtector()
        val key = sampleKey()
        val file = keyFile("k2.key")
        val oldText = Base64.getEncoder().encodeToString(key)
        writeRaw(file, oldText)

        // 第一次读：拿到密钥的同时文件已迁成新格式。
        assertEquals(key.toList(), LocalSecrets.readKey(file.toFsPath())!!.toList())
        val migrated = file.readText().trim()
        assertTrue(migrated.startsWith(LocalSecrets.DPAPI_MARKER), "应迁移成 dpapi 格式：" + migrated.take(20))

        // 第二次读走新格式分支，密钥一致。
        assertEquals(key.toList(), LocalSecrets.readKey(file.toFsPath())!!.toList())
    }

    @Test
    fun `保护层不可用时旧格式保持不动`() {
        KeyProtectorProvider.override = DeadProtector()
        val key = sampleKey()
        val file = keyFile("k3.key")
        val oldText = Base64.getEncoder().encodeToString(key)
        writeRaw(file, oldText)

        assertEquals(key.toList(), LocalSecrets.readKey(file.toFsPath())!!.toList())
        assertEquals(oldText, file.readText().trim(), "迁移不了就不该动文件")
    }

    @Test
    fun `新格式坏行返回 null`() {
        KeyProtectorProvider.override = FakeProtector()
        val file = keyFile("k4.key")
        writeRaw(file, LocalSecrets.DPAPI_MARKER + "这不是base64!")

        assertNull(LocalSecrets.readKey(file.toFsPath()))
    }

    @Test
    fun `保护层解不开的新格式返回 null`() {
        // 写入时用 Fake，读取时换成 Dead：模拟换机器后 DPAPI 解不回来。
        val key = sampleKey()
        val file = keyFile("k5.key")
        writeRaw(file, fakeSealed(key))
        KeyProtectorProvider.override = DeadProtector()

        assertNull(LocalSecrets.readKey(file.toFsPath()))
    }

    @Test
    fun `生成密钥时保护层可用就落新格式`() {
        KeyProtectorProvider.override = FakeProtector()
        val file = keyFile("k6.key")

        val outcome = LocalSecrets.loadOrCreateKey(file.toFsPath())
        val key = (outcome as Outcome.Ok).value
        assertEquals(32, key.size)
        assertTrue(file.readText().trim().startsWith(LocalSecrets.DPAPI_MARKER))
        assertEquals(key.toList(), LocalSecrets.readKey(file.toFsPath())!!.toList())
    }

    @Test
    fun `生成密钥时保护层不可用落旧格式`() {
        KeyProtectorProvider.override = DeadProtector()
        val file = keyFile("k7.key")

        val outcome = LocalSecrets.loadOrCreateKey(file.toFsPath())
        val key = (outcome as Outcome.Ok).value
        assertEquals(Base64.getEncoder().encodeToString(key), file.readText().trim())
    }
}