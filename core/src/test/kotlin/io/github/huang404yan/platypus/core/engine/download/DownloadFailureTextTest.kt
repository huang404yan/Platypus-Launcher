package io.github.huang404yan.platypus.core.engine.download

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 下载失败文案的规矩。
 *
 * 这一层之所以值得单独测：以前两端界面各写一句「还有 N 个文件没下来（网络或镜像的问题）」，
 * 文件名、原因、真实的失败性质全丢了。这里的断言就是把那三件事钉住。
 */
class DownloadFailureTextTest {

    private fun failure(target: String, reason: String, kind: DownloadFailureKind) =
        DownloadFailure(
            item = DownloadItem(url = "https://example.invalid/a", target = target),
            reason = reason,
            kind = kind,
        )

    @Test
    fun headlineSaysHowManyAndWhy() {
        val text = DownloadFailureText.headline(
            listOf(
                failure("mods/a.jar", "sha1 校验失败", DownloadFailureKind.CONTENT),
                failure("mods/b.jar", "大小不符", DownloadFailureKind.CONTENT),
            ),
        )
        assertTrue(text.contains("2"), "要说清有几个文件：$text")
        assertTrue(text.contains("重新下载"), "内容坏了就必须说重下才有用：$text")
        assertFalse(text.contains("网络"), "内容坏了不该说成网络问题：$text")
    }

    @Test
    fun networkFailuresAreCalledNetwork() {
        val text = DownloadFailureText.kindSentence(
            listOf(failure("mods/a.jar", "连接被重置", DownloadFailureKind.NETWORK)),
        )
        assertTrue(text.contains("网络"), text)
    }

    @Test
    fun diskFailuresPointAtDisk() {
        val text = DownloadFailureText.kindSentence(
            listOf(failure("mods/a.jar", "写不进", DownloadFailureKind.DISK)),
        )
        assertTrue(text.contains("磁盘"), text)
    }

    @Test
    fun mixedKindsDoNotPickOneCause() {
        val text = DownloadFailureText.kindSentence(
            listOf(
                failure("mods/a.jar", "HTTP 404", DownloadFailureKind.SERVER),
                failure("mods/b.jar", "sha1 校验失败", DownloadFailureKind.CONTENT),
            ),
        )
        // 混合时不替用户挑原因：既不能说「都是网络」，也不能说「都得重下」
        assertFalse(text.contains("网络"), text)
        assertFalse(text.contains("重新下载"), text)
    }

    @Test
    fun linesCarryFileNameAndReason() {
        val lines = DownloadFailureText.lines(
            listOf(failure("mods/deep/nested/Cobblemon.jar", "sha1 校验失败：期望 aa，实际 bb", DownloadFailureKind.CONTENT)),
        )
        assertEquals(1, lines.size)
        assertEquals("Cobblemon.jar：sha1 校验失败：期望 aa，实际 bb", lines.first())
    }

    @Test
    fun linesAreCappedAndMoreCountsTheRest() {
        val many = (1..8).map { failure("mods/m$it.jar", "下载中断", DownloadFailureKind.NETWORK) }
        assertEquals(DownloadFailureText.MAX_LISTED, DownloadFailureText.lines(many).size)
        assertTrue(DownloadFailureText.more(many).contains("3"), "8 个里列 5 个，剩 3 个：${DownloadFailureText.more(many)}")
    }

    @Test
    fun noTruncationMeansNoTail() {
        val few = (1..3).map { failure("mods/m$it.jar", "下载中断", DownloadFailureKind.NETWORK) }
        assertEquals("", DownloadFailureText.more(few))
    }

    @Test
    fun emptyBatchSaysNothing() {
        assertEquals("", DownloadFailureText.headline(emptyList()))
        assertEquals("", DownloadFailureText.kindSentence(emptyList()))
        assertTrue(DownloadFailureText.lines(emptyList()).isEmpty())
    }

    @Test
    fun unknownKindDoesNotInventACause() {
        // 旧路径（没标性质）只能照着 reason 说，不许替用户补一个原因
        val text = DownloadFailureText.kindSentence(
            listOf(failure("mods/a.jar", "下载失败", DownloadFailureKind.UNKNOWN)),
        )
        assertFalse(text.contains("网络"), text)
        assertFalse(text.contains("磁盘"), text)
    }
}
