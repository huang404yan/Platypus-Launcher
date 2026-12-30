package io.github.huang404yan.platypus.desktop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DuplicateImportSmokePathTest {

    @Test
    fun blankArgumentUsesTimestampedDefaultDirectories() {
        val first = resolveSmokeGameDir("", "20261230-210000")
        val second = resolveSmokeGameDir("   ", "20261230-210001")
        assertEquals(File("test-artifacts/_dup-import-smoke-20261230-210000").absoluteFile, first)
        assertEquals(File("test-artifacts/_dup-import-smoke-20261230-210001").absoluteFile, second)
        assertNotEquals(first, second)
        assertTrue(first.absolutePath.endsWith("_dup-import-smoke-20261230-210000"))
    }

    @Test
    fun explicitArgumentIsPreserved() {
        val explicit = File("test-artifacts/_dup-import-smoke-explicit")
        assertEquals(explicit.absoluteFile, resolveSmokeGameDir(explicit.path, "20261230-210000"))
    }
}
