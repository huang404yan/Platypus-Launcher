package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.version.parseVersionManifest
import java.io.IOException
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class VanillaInstallerMetadataTest {

    private val officialUrl = "https://piston-meta.mojang.com/v1/packages/2d138e76/1.20.1.json"
    private val bmclVersionUrl = "https://bmclapi2.bangbang93.com/version/1.20.1/json"

    private fun manifestFor(id: String, url: String) = parseVersionManifest(
        "{\"versions\":[{\"id\":\"$id\",\"type\":\"release\",\"url\":\"$url\"}]}",
    )

    @Test
    fun `没带清单时先拉清单拿官方地址 官方与镜像都在候选里`() = runBlocking {
        var loads = 0
        val urls = VanillaInstaller.versionJsonUrlsFor("1.20.1", null) {
            loads++
            manifestFor("1.20.1", officialUrl)
        }
        assertEquals(1, loads)
        assertEquals(officialUrl, urls.first())
        assertTrue(bmclVersionUrl in urls, "候选里要有 BMCLAPI 单版本接口：$urls")
        assertEquals(urls.distinct(), urls)
    }

    @Test
    fun `调用方已带清单且有条目时不再拉清单`() = runBlocking {
        val manifest = manifestFor("1.20.1", officialUrl)
        val urls = VanillaInstaller.versionJsonUrlsFor("1.20.1", manifest) {
            throw AssertionError("不该再拉清单")
        }
        assertEquals(officialUrl, urls.first())
        assertTrue(bmclVersionUrl in urls)
    }

    @Test
    fun `清单里没有这个版本时也会去拉清单`() = runBlocking {
        var loads = 0
        val manifest = manifestFor("1.21.1", "https://piston-meta.mojang.com/v1/packages/eafaa949/1.21.1.json")
        val urls = VanillaInstaller.versionJsonUrlsFor("1.20.1", manifest) {
            loads++
            manifestFor("1.20.1", officialUrl)
        }
        assertEquals(1, loads)
        assertEquals(officialUrl, urls.first())
        assertTrue(bmclVersionUrl in urls)
    }

    @Test
    fun `清单拉不到时仍退回 BMCLAPI 单版本接口`() = runBlocking {
        val urls = VanillaInstaller.versionJsonUrlsFor("1.20.1", null) {
            throw IOException("manifest down")
        }
        assertEquals(listOf(bmclVersionUrl), urls)
    }

    @Test
    fun `拉清单时取消必须原样抛出`() = runBlocking {
        assertFailsWith<CancellationException> {
            VanillaInstaller.versionJsonUrlsFor("1.20.1", null) { throw CancellationException("stop") }
        }
        Unit
    }

    @Test
    fun `版本json来源带出清单条目的sha1与官方地址`() = runBlocking {
        val manifest = parseVersionManifest(
            "{\"versions\":[{\"id\":\"1.20.1\",\"type\":\"release\",\"url\":\"$officialUrl\",\"sha1\":\"abc123\"}]}",
        )
        val source = VanillaInstaller.versionJsonSourceFor("1.20.1", manifest) {
            throw AssertionError("不该再拉清单")
        }
        assertEquals("abc123", source.expectedSha1)
        assertEquals(officialUrl, source.officialUrl)
    }

    @Test
    fun `官方直连的版本json与清单sha1对不上时报错`() {
        val jsonText = "{\"id\":\"1.20.1\"}"
        val realSha1 = MessageDigest.getInstance("SHA-1").digest(jsonText.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        // 官方地址命中且哈希吻合：放行。
        VanillaInstaller.verifyVersionJsonSha1("1.20.1", realSha1, officialUrl, officialUrl, jsonText, UiStringsZhCn)
        // 官方地址命中但哈希对不上：报错，报错里带版本号。
        val e = assertFailsWith<IOException> {
            VanillaInstaller.verifyVersionJsonSha1("1.20.1", "deadbeef", officialUrl, officialUrl, jsonText, UiStringsZhCn)
        }
        assertTrue("1.20.1" in e.message.orEmpty(), "报错要带版本号：" + e.message)
    }

    @Test
    fun `镜像与BMCL兜底命中时不校验sha1`() {
        val jsonText = "{\"id\":\"1.20.1\"}"
        // 命中的不是官方地址（镜像或 BMCLAPI 兜底会改写 json 内容）：不校验。
        VanillaInstaller.verifyVersionJsonSha1("1.20.1", "deadbeef", officialUrl, bmclVersionUrl, jsonText, UiStringsZhCn)
        // 清单条目没给 sha1：维持现状不拦。
        VanillaInstaller.verifyVersionJsonSha1("1.20.1", null, officialUrl, officialUrl, jsonText, UiStringsZhCn)
        Unit
    }
}
