package io.github.huang404yan.platypus.core.engine.instance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 实例备注：归一化、长度上限、卡片上那一行的压平。
 *
 * 每一条都盯着一个真实的输入习惯：从记事本粘进来带 CRLF、写一大段超了上限、
 * 在卡片上只想看一句。这些规则一旦两端各写一份，同一条备注在桌面与安卓上会显示成两样。
 */
class InstanceNotesTest {

    private fun instance(note: String = "", registered: Boolean = true) = Instance(
        id = "1.20.1-fabric",
        name = "粘液科技",
        gameVersion = "1.20.1",
        directory = "/root/versions/1.20.1-fabric",
        registered = registered,
        note = note,
    )

    @Test
    fun `只有空白等于没写`() {
        assertEquals("", normalizeNote(""))
        assertEquals("", normalizeNote("   "))
        assertEquals("", normalizeNote("\n\n  "))
    }

    @Test
    fun `记事本粘进来的 CRLF 统一成 LF`() {
        assertEquals("第一行\n第二行", normalizeNote("第一行\r\n第二行"))
        // 老的 Mac 换行也认
        assertEquals("第一行\n第二行", normalizeNote("第一行\r第二行"))
    }

    @Test
    fun `首尾空白去掉 中间换行留着`() {
        assertEquals("第一行\n\n第二行", normalizeNote("  \n第一行\n\n第二行\n  "))
    }

    @Test
    fun `超过上限截断 不补省略号`() {
        val long = "字".repeat(MAX_NOTE_LENGTH + 50)
        val result = normalizeNote(long)
        assertEquals(MAX_NOTE_LENGTH, result.length)
        // 存进去的是原文的截断，省略号只在卡片预览里加：存库时加就再也去不掉了
        assertTrue(!result.endsWith("…"))
    }

    @Test
    fun `刚好等于上限不截断`() {
        val exact = "字".repeat(MAX_NOTE_LENGTH)
        assertEquals(exact, normalizeNote(exact))
    }

    @Test
    fun `写备注顺手登记`() {
        val scanned = instance(registered = false)
        val updated = withNote(scanned, "试枪械的")
        assertEquals("试枪械的", updated.note)
        assertTrue(updated.registered)
    }

    @Test
    fun `清备注不影响别的字段`() {
        val had = instance(note = "旧备注")
        val cleared = withNote(had, "")
        assertEquals("", cleared.note)
        assertEquals(had.id, cleared.id)
        assertEquals(had.directory, cleared.directory)
    }

    @Test
    fun `卡片预览把换行折成空格`() {
        assertEquals("第一行 第二行", notePreview("第一行\n第二行"))
        // 连续空白压成一个：不然折出来是一串空格
        assertEquals("第一行 第二行", notePreview("第一行\n\n  第二行"))
    }

    @Test
    fun `卡片预览超长补省略号`() {
        val long = "字".repeat(DEFAULT_NOTE_PREVIEW + 20)
        val result = notePreview(long)
        assertTrue(result.endsWith("…"))
        // 省略号不占那 40 个字的名额
        assertEquals(DEFAULT_NOTE_PREVIEW + 1, result.length)
    }

    @Test
    fun `卡片预览短的照原样 空的还是空`() {
        assertEquals("试枪械的", notePreview("试枪械的"))
        assertEquals("", notePreview(""))
    }
}
