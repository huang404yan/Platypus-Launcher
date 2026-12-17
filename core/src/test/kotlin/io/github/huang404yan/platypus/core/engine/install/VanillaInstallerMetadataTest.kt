package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.engine.version.parseVersionManifest
import java.io.IOException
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
}
