package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.engine.mods.LocalKind
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 拖进来的文件按后缀筛。
 *
 * 拖拽没有文件类型过滤器 —— 用户能把任意文件拖到页面上，落点只能自己判断。
 * 这几条钉的是最容易出错的三种：两种后缀写法（带点 / 不带点）都要认、
 * 大小写不该分、没有后缀或者点打头点结尾的不能当成后缀认。
 */
class DndTest {

    private fun pick(names: List<String>, suffixes: List<String>): List<String> =
        matchingSuffixes(names.map { FsPath("D:/dl/" + it) }, suffixes).map { it.name }

    @Test
    fun acceptsSuffixesWithAndWithoutDot() {
        // core 里两种写法都有：LocalKind 带点，ModpackImporter 不带点。
        assertEquals(listOf("a.jar"), pick(listOf("a.jar"), LocalKind.MOD.suffixes))
        assertEquals(listOf("b.zip"), pick(listOf("b.zip"), listOf("zip")))
    }

    @Test
    fun suffixMatchIgnoresCase() {
        // Windows 上 .JAR 与 .jar 是同一个东西，拖进来不该被当成「不是模组」。
        assertEquals(listOf("X.JAR"), pick(listOf("X.JAR"), listOf(".jar")))
        assertEquals(listOf("Y.Zip"), pick(listOf("Y.Zip"), listOf("ZIP")))
    }

    @Test
    fun keepsOnlyMatchingOnesInOriginalOrder() {
        val got = pick(listOf("a.jar", "note.txt", "b.jar"), listOf(".jar"))
        assertEquals(listOf("a.jar", "b.jar"), got)
    }

    @Test
    fun rejectsDottedAndDotlessNames() {
        // "noext" 没后缀、".jar" 是隐藏文件名而不是扩展名、"a." 点打结尾 —— 三个都不算命中。
        assertEquals(emptyList<String>(), pick(listOf("noext", ".jar", "a."), listOf(".jar")))
    }

    @Test
    fun emptySuffixListAcceptsNothing() {
        // 调用方传空表就是「什么都不收」，不能退化成「什么都收」。
        assertEquals(emptyList<String>(), pick(listOf("a.jar"), emptyList()))
    }
}
