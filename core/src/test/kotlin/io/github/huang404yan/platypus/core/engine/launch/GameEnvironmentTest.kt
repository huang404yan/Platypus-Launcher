package io.github.huang404yan.platypus.core.engine.launch

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 启动前清环境变量这一格。盯三件事：清单里有哪几个、清单只认名字不认大小写之外的花样、
 * 「本机到底设了哪些」要能按传入的环境快照算出来（而不是去读真进程环境 —— 那样测不了）。
 */
class GameEnvironmentTest {

    @Test
    fun `清单覆盖 JVM 自己会读的那几个变量`() {
        // 这几个是 JVM 主动读的：读到的参数会追加在命令行后面，用户完全看不见。
        assertTrue(GameEnvironment.STRIPPED.contains("JAVA_TOOL_OPTIONS"))
        assertTrue(GameEnvironment.STRIPPED.contains("_JAVA_OPTIONS"))
        assertTrue(GameEnvironment.STRIPPED.contains("JDK_JAVA_OPTIONS"))
        // 这几个是启动脚本读的：游戏这一路不经过脚本，清掉是为了与服务端那份清单一致。
        assertTrue(GameEnvironment.STRIPPED.contains("JAVA_OPTS"))
        assertTrue(GameEnvironment.STRIPPED.contains("JVM_OPTS"))
        // 这两个是「用绝对路径起 java 就不再需要」的，留着只会让模组读到旧值。
        assertTrue(GameEnvironment.STRIPPED.contains("JAVA_HOME"))
        assertTrue(GameEnvironment.STRIPPED.contains("CLASSPATH"))
    }

    @Test
    fun `清单按字母序且不重复`() {
        // 排序不是为了好看：这份清单会原样念进日志，顺序稳定才能拿两次日志直接 diff。
        // 按 sorted() 的字典序：下划线码位在大写字母之后，所以「_JAVA_OPTIONS」排最后。
        assertEquals(GameEnvironment.STRIPPED.sorted(), GameEnvironment.STRIPPED)
        assertEquals(GameEnvironment.STRIPPED.distinct().size, GameEnvironment.STRIPPED.size)
    }

    @Test
    fun `只报本机确实设了的那些`() {
        val present = GameEnvironment.presentIn(
            mapOf("JAVA_TOOL_OPTIONS" to "-Xmx256m", "PATH" to "/usr/bin"),
        )
        assertEquals(listOf("JAVA_TOOL_OPTIONS"), present)
    }

    @Test
    fun `一个都没设的时候是空表，不该念日志`() {
        assertTrue(GameEnvironment.presentIn(mapOf("PATH" to "/usr/bin")).isEmpty())
        assertTrue(GameEnvironment.presentIn(emptyMap()).isEmpty())
    }

    @Test
    fun `设了空串也算设了`() {
        // 空串不是「没设」：它照样是一个存在的变量，照样会进子进程的环境。
        assertEquals(listOf("CLASSPATH"), GameEnvironment.presentIn(mapOf("CLASSPATH" to "")))
    }

    @Test
    fun `日志文案只念确实设了的名字`() {
        val note = GameEnvironment.noteFor(listOf("JAVA_TOOL_OPTIONS", "JAVA_HOME"))
        assertTrue(note.contains("JAVA_TOOL_OPTIONS"), "实际：" + note)
        assertTrue(note.contains("JAVA_HOME"), "实际：" + note)
        assertTrue(!note.contains("CLASSPATH"), "没设过的不该出现在日志里，实际：" + note)
    }
}
