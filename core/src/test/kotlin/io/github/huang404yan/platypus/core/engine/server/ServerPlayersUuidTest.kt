package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.runBlocking
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** lookup 认 UUID 的分支（2026-12-31 拍板）：UUID 直用、名字照旧走查询。 */
class ServerPlayersUuidTest {

    private fun lookup(input: String): PlayerLookup = runBlocking {
        ServerPlayers.lookupWith(input, UiTexts.of(LauncherLanguage.ZH_CN), JvmHttp())
    }

    @Test
    fun `带横线的UUID直接采用不查询`() {
        val got = lookup("069A79F4-44E9-4726-A67F-EE9F0FCEFBB2")
        assertEquals(PlayerLookupKind.UUID_INPUT, got.kind)
        assertEquals("", got.name)
        assertEquals("069a79f4-44e9-4726-a67f-ee9f0fcefbb2", got.uuid)
    }

    @Test
    fun `32位无横线UUID补齐横线`() {
        val got = lookup("069a79f444e94726a67fee9f0fcefbb2")
        assertEquals(PlayerLookupKind.UUID_INPUT, got.kind)
        assertEquals("069a79f4-44e9-4726-a67f-ee9f0fcefbb2", got.uuid)
    }

    @Test
    fun `33位不是UUID落到名字长度校验`() {
        val e = assertFailsWith<IllegalArgumentException> {
            lookup("123456789012345678901234567890123")
        }
        assertTrue(e.message!!.contains("16"))
    }

    @Test
    fun `空输入仍然报空`() {
        assertFailsWith<IllegalArgumentException> { lookup(" ") }
    }
}
