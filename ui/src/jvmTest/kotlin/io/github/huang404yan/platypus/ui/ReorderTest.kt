package io.github.huang404yan.platypus.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReorderTest {

    private fun rows(vararg pairs: Pair<String, Float>) = pairs.map { DragRow(it.first, it.second) }

    @Test
    fun picksNearestRow() {
        val list = rows("a" to 100f, "b" to 200f, "c" to 300f)
        assertEquals("a", dropTargetKey(90f, list))
        assertEquals("b", dropTargetKey(210f, list))
        assertEquals("c", dropTargetKey(400f, list))
    }

    @Test
    fun tiesGoToFirstSeen() {
        val list = rows("a" to 100f, "b" to 200f)
        assertEquals("a", dropTargetKey(150f, list))
    }

    @Test
    fun emptyListHasNoTarget() {
        assertNull(dropTargetKey(0f, emptyList()))
    }

    @Test
    fun centerAddsHalfHeight() {
        assertEquals(150f, draggedCenterY(rowTop = 100, rowSize = 100, dragOffset = 0f))
        assertEquals(190f, draggedCenterY(rowTop = 100, rowSize = 100, dragOffset = 40f))
    }
}