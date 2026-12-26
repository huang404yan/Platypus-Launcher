package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.loader.ForgeMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ForgeInstallerVersionsTest {

    private val promotionsJson =
        """{"promos":{"1.20.1-recommended":"47.2.0","1.20.1-latest":"47.3.0"}}"""

    private fun metadataXml() = """
        <metadata>
          <versioning>
            <versions>
              <version>1.20.1-47.1.0</version>
              <version>1.20.1-47.2.0</version>
              <version>1.20.1-47.3.0</version>
              <version>1.19.4-45.0.0</version>
            </versions>
          </versioning>
        </metadata>
    """.trimIndent()

    @Test
    fun `两路都成功时保留推荐与最新标记并按来源取数`() = runBlocking {
        val calls = mutableListOf<Pair<List<String>, DownloadSource>>()
        val prefs = DownloadPreferences(source = DownloadSource.AUTO)
        val versions = ForgeInstaller.listVersionsWith("1.20.1", UiStringsZhCn, preferences = prefs) { urls, _, source ->
            calls += urls to source
            if (urls == listOf(ForgeMeta.PROMOTIONS_URL)) promotionsJson else metadataXml()
        }
        assertEquals(2, calls.size)
        assertEquals(listOf(ForgeMeta.PROMOTIONS_URL), calls[0].first)
        assertEquals(DownloadSource.AUTO, calls[0].second)
        assertEquals(ForgeMeta.mavenMetadataUrls(), calls[1].first)
        assertEquals(DownloadSource.AUTO, calls[1].second)
        assertEquals(listOf("47.2.0", "47.3.0", "47.1.0"), versions.map { it.version })
        assertTrue(versions[0].recommended)
        assertTrue(versions[1].latest)
        assertFalse(versions[2].recommended || versions[2].latest)
    }

    @Test
    fun `推荐清单查询取消时原样抛出且不再拉版本清单`() = runBlocking {
        var calls = 0
        val thrown = assertFailsWith<CancellationException> {
            ForgeInstaller.listVersionsWith("1.20.1") { _, _, _ ->
                calls += 1
                throw CancellationException("推荐清单被取消")
            }
        }
        assertEquals("推荐清单被取消", thrown.message)
        assertEquals(1, calls)
    }

    @Test
    fun `版本清单查询取消时原样抛出而不是退回推荐列表`() = runBlocking {
        var calls = 0
        val thrown = assertFailsWith<CancellationException> {
            ForgeInstaller.listVersionsWith("1.20.1") { _, _, _ ->
                calls += 1
                if (calls == 1) promotionsJson else throw CancellationException("版本清单被取消")
            }
        }
        assertEquals("版本清单被取消", thrown.message)
        assertEquals(2, calls)
    }

    @Test
    fun `推荐清单普通失败仍用版本清单且不丢版本`() = runBlocking {
        var calls = 0
        val versions = ForgeInstaller.listVersionsWith("1.20.1") { _, _, _ ->
            calls += 1
            if (calls == 1) throw IOException("推荐接口挂了") else metadataXml()
        }
        assertEquals(2, calls)
        assertEquals(listOf("47.1.0", "47.2.0", "47.3.0"), versions.map { it.version })
        assertTrue(versions.none { it.recommended || it.latest })
    }

    @Test
    fun `版本清单普通失败仍退回推荐与最新两条`() = runBlocking {
        var calls = 0
        val versions = ForgeInstaller.listVersionsWith("1.20.1") { _, _, _ ->
            calls += 1
            if (calls == 1) promotionsJson else throw IOException("maven 挂了")
        }
        assertEquals(2, calls)
        assertEquals(listOf("47.2.0", "47.3.0"), versions.map { it.version })
        assertTrue(versions[0].recommended)
        assertTrue(versions[1].latest)
    }
}

