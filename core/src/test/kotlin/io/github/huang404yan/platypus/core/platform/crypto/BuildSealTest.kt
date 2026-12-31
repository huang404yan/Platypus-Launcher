package io.github.huang404yan.platypus.core.platform.crypto

import io.github.huang404yan.platypus.core.contract.Outcome
import java.security.SecureRandom
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BuildSealTest {

    private val random = SecureRandom()

    /** 模拟 Gradle 侧 sealClientId 的加密与拆钥，再验证运行时能原样解回。 */
    private fun sealLikeGradle(plain: String): Triple<String, List<String>, ByteArray> {
        val key = ByteArray(32).also { random.nextBytes(it) }
        val sealed = when (val done = LocalSecrets.seal(key, plain)) {
            is Outcome.Ok -> done.value
            else -> error("seal failed")
        }
        val b64 = Base64.getEncoder()
        val a = ByteArray(32).also { random.nextBytes(it) }
        val b = ByteArray(32).also { random.nextBytes(it) }
        val c = ByteArray(32) { (key[it].toInt() xor a[it].toInt() xor b[it].toInt()).toByte() }
        return Triple(sealed, listOf(b64.encodeToString(a), b64.encodeToString(b), b64.encodeToString(c)), key)
    }

    @Test
    fun roundtripReturnsPlain() {
        val plain = "0123456789abcdef1234"
        val (sealed, parts, _) = sealLikeGradle(plain)
        assertEquals(plain, BuildSeal.open(sealed, parts[0], parts[1], parts[2]))
    }

    @Test
    fun noInjectionReturnsEmpty() {
        assertEquals("", BuildSeal.open("", "", "", ""))
    }

    @Test
    fun brokenPartReturnsEmpty() {
        val (sealed, parts, _) = sealLikeGradle("0123456789abcdef1234")
        val broken = parts.toMutableList()
        broken[1] = Base64.getEncoder().encodeToString(ByteArray(32))
        assertEquals("", BuildSeal.open(sealed, broken[0], broken[1], broken[2]))
    }

    @Test
    fun garbageBase64ReturnsEmpty() {
        val (sealed, _, _) = sealLikeGradle("0123456789abcdef1234")
        assertEquals("", BuildSeal.open(sealed, "!!!not-base64!!!", "x", "y"))
    }

    @Test
    fun missingPartFailsClosed() {
        // 任取两段都拼不出完整密钥：用错组合必须解不开，宁可当没带。
        val (sealed, parts, _) = sealLikeGradle("0123456789abcdef1234")
        val results = listOf(
            BuildSeal.open(sealed, parts[0], parts[0], parts[2]),
            BuildSeal.open(sealed, parts[0], parts[1], parts[0]),
        )
        assertTrue(results.all { it.isEmpty() })
    }
}
