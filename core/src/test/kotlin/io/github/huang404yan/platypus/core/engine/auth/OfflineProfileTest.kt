package io.github.huang404yan.platypus.core.engine.auth

import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class OfflineProfileTest {
    private val custom = "12345678-90ab-cdef-1234-567890abcdef"
    private val compact = "1234567890abcdef1234567890abcdef"

    @Test
    fun `留空沿用用户名派生且自定义值覆盖UUID`() {
        val normal = OfflineProfile.session("Steve", customUuid = "   ")
        assertEquals(OfflineProfile.uuidFor("Steve"), normal.uuid)
        assertEquals("Steve", normal.username)
        assertEquals("legacy", normal.userType)
        assertEquals("0", normal.accessToken)
        val selected = OfflineProfile.session("Steve", customUuid = custom.uppercase())
        assertEquals(compact, selected.uuid)
        assertEquals(normal.accessToken, selected.accessToken)
        assertNotEquals(normal.uuid, selected.uuid)
        assertEquals(compact, OfflineProfile.session("Other", customUuid = "  $compact  ").uuid)
    }

    @Test
    fun `UUID规范化只接受32位十六进制或标准带横线形式`() {
        assertEquals(compact, OfflineProfile.normalizeUuid(compact))
        assertEquals(compact, OfflineProfile.normalizeUuid(custom))
        assertEquals(compact, OfflineProfile.normalizeUuid(" ${custom.uppercase()} "))
        for (bad in listOf("", "abc", compact.dropLast(1), compact + "0", "g" + compact.drop(1), "$custom-", "1234567890abcdef1234567890abcdeg")) {
            assertNull(OfflineProfile.normalizeUuid(bad), bad)
        }
    }

    @Test
    fun `非法自定义UUID不会静默回退成用户名派生值`() {
        assertFailsWith<IllegalArgumentException> { OfflineProfile.session("Steve", customUuid = "not-a-uuid") }
    }

    @Test
    fun `设置规范化保留非法手改值供界面报错且有效值统一小写`() {
        assertEquals(compact, LauncherSettings.normalize(LauncherSettings(offlineUuid = custom.uppercase())).offlineUuid)
        assertEquals("not-a-uuid", LauncherSettings.normalize(LauncherSettings(offlineUuid = " not-a-uuid ")).offlineUuid)
    }
}
