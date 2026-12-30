package io.github.huang404yan.platypus.core.engine.task

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TaskFailureCodecTest {

    @Test
    fun roundTripKeepsAllFields() {
        val before = listOf(
            TaskFailure(
                kind = TaskKind.JAVA,
                title = "Java 21",
                stage = "下载",
                message = "连不上",
                cause = "java.io.IOException: 断了",
                hint = "重试",
                atMillis = 1_700_000_000_000L,
            ),
            TaskFailure(TaskKind.GRAPHICS, "渲染器", "安装", "缺文件", atMillis = 2L),
        )
        val after = TaskFailureCodec.decode(TaskFailureCodec.encode(before))
        assertEquals(before, after)
    }

    @Test
    fun malformedOrBlankBecomesEmpty() {
        assertTrue(TaskFailureCodec.decode("").isEmpty())
        assertTrue(TaskFailureCodec.decode("{not json").isEmpty())
        assertTrue(TaskFailureCodec.decode("{\"message\":\"x\"}").isEmpty())
    }

    @Test
    fun unknownKindFallsBackToOtherAndMissingOptionalsBecomeNull() {
        val decoded = TaskFailureCodec.decode(
            "[{\"kind\":\"FUTURE_KIND\",\"title\":\"T\",\"stage\":\"S\",\"message\":\"M\"}]",
        )
        val only = decoded.single()
        assertEquals(TaskKind.OTHER, only.kind)
        assertEquals("T", only.title)
        assertEquals("M", only.message)
        assertNull(only.cause)
        assertNull(only.hint)
        assertEquals(0L, only.atMillis)
    }

    @Test
    fun mixedArrayKeepsValidEntriesAndSkipsNonObjectOrMissingMessage() {
        val decoded = TaskFailureCodec.decode(
            "[null, 123, {\"title\":\"缺消息\"}, " +
                "{\"kind\":\"ONE_CLICK\",\"title\":\"T\",\"stage\":\"S\",\"message\":\"M\",\"atMillis\":\"77\"}, " +
                "{\"message\":\"only\"}]",
        )
        assertEquals(2, decoded.size)
        assertEquals(TaskKind.ONE_CLICK, decoded[0].kind)
        assertEquals("M", decoded[0].message)
        assertEquals(77L, decoded[0].atMillis)
        assertEquals("only", decoded[1].message)
        assertEquals("", decoded[1].title)
        assertEquals("", decoded[1].stage)
    }
}
