package io.github.huang404yan.platypus.core.engine.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerAdviceTest {

    private fun kinds(vararg lines: String) =
        ServerAdvice.inspect(lines.toList()).map { it.kind }

    @Test
    fun emptyLogGivesNothing() {
        assertTrue(ServerAdvice.inspect(emptyList()).isEmpty())
    }

    @Test
    fun cleanLogGivesNothing() {
        // 起得好好的服不该冒横幅。
        assertTrue(
            kinds(
                "[12:00:00] [Server thread/INFO]: Starting minecraft server version 1.20.1",
                "[12:00:03] [Server thread/INFO]: Done (3.412s)! For help, type \"help\"",
            ).isEmpty(),
        )
    }

    @Test
    fun eulaIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.EULA),
            kinds("[12:00:00] [main/ERROR]: You need to agree to the EULA in order to run the server."),
        )
    }

    @Test
    fun portInUseIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.PORT_IN_USE),
            kinds("[12:00:00] [Server thread/ERROR]: **** FAILED TO BIND TO PORT!"),
        )
    }

    @Test
    fun javaVersionIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.JAVA_VERSION),
            kinds("java.lang.UnsupportedClassVersionError: net/minecraft/server/Main has been compiled"),
        )
    }

    @Test
    fun missingDependencyIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.MISSING_DEPENDENCY),
            kinds("[12:00:00] [main/ERROR]: Incompatible mods found!"),
        )
    }

    @Test
    fun clientOnlyModIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.CLIENT_MOD_ON_SERVER),
            kinds("[12:00:00] [main/ERROR]: xaero-minimap is a client-side only mod"),
        )
    }

    @Test
    fun brokenModFileNeedsTheModsWordToo() {
        // 只有 ZipException 不算：资源包坏了也是这个异常，那不是服务端起不来的原因。
        assertTrue(kinds("java.util.zip.ZipException: zip END header not found").isEmpty())
        assertEquals(
            listOf(ServerAdvice.Kind.BROKEN_MOD_FILE),
            kinds(
                "java.util.zip.ZipException: zip END header not found",
                "Failed to load mods/example.jar",
            ),
        )
    }

    @Test
    fun loaderLibrariesIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.LOADER_LIBRARIES),
            kinds("java.lang.NoClassDefFoundError: cpw/mods/modlauncher/Launcher"),
        )
    }

    @Test
    fun mainClassIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.MAIN_CLASS),
            kinds("Error: Could not find or load main class net.minecraft.server.Main"),
        )
    }

    @Test
    fun worldVersionIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.WORLD_VERSION),
            kinds("[12:00:00] [Server thread/ERROR]: Unsupported world version: 3955"),
        )
    }

    @Test
    fun worldCorruptIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.WORLD_CORRUPT),
            kinds("[12:00:00] [Server thread/ERROR]: Exception loading level"),
        )
    }

    @Test
    fun brokenPropertiesIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.PROPERTIES),
            kinds("java.lang.IllegalArgumentException: Malformed \\uxxxx encoding."),
        )
    }

    @Test
    fun outOfMemoryIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.OUT_OF_MEMORY),
            kinds("java.lang.OutOfMemoryError: Java heap space"),
        )
    }

    @Test
    fun diskFullIsRecognized() {
        assertEquals(
            listOf(ServerAdvice.Kind.DISK),
            kinds("java.io.IOException: No space left on device"),
        )
    }

    @Test
    fun thirteenKindsAreAllReachable() {
        // 每类都得有一条能认出它的规则，否则横幅上永远少一类却没人发现。
        assertEquals(13, ServerAdvice.Kind.entries.size)
    }

    @Test
    fun everyAdviceCarriesADetailAndAnAction() {
        val advices = ServerAdvice.inspect(
            listOf(
                "You need to agree to the EULA",
                "Incompatible mods found",
                "java.lang.OutOfMemoryError: Java heap space",
            ),
        )
        assertEquals(3, advices.size)
        advices.forEach {
            assertTrue(it.detail.isNotBlank(), it.kind.name)
            assertTrue(it.action.isNotBlank(), it.kind.name)
            assertEquals(it.kind.labelOf(), it.title())
        }
    }

    @Test
    fun moreThanOneCauseIsReportedTogether() {
        // 真实场景：缺前置之后紧跟着主类找不到，两条都得说。
        val found = kinds(
            "[main/ERROR]: Incompatible mods found!",
            "java.lang.NoClassDefFoundError: net/minecraft/client/Minecraft",
            "Error: Could not find or load main class net.minecraft.server.Main",
        )
        assertEquals(listOf(ServerAdvice.Kind.MISSING_DEPENDENCY, ServerAdvice.Kind.MAIN_CLASS), found)
    }

    @Test
    fun eachKindAppearsAtMostOnce() {
        val found = kinds(
            "java.lang.OutOfMemoryError: Java heap space",
            "java.lang.OutOfMemoryError: Java heap space",
            "java.lang.OutOfMemoryError: Java heap space",
        )
        assertEquals(listOf(ServerAdvice.Kind.OUT_OF_MEMORY), found)
    }

    @Test
    fun oldLinesOutsideTheTailAreIgnored() {
        // 上一次启动失败过，这次正常起来了：旧报错不该继续挂在屏幕上。
        val lines = buildList {
            add("java.lang.OutOfMemoryError: Java heap space")
            repeat(ServerAdvice.TAIL_LINES) { add("[12:00:00] [Server thread/INFO]: tick " + it) }
        }
        assertTrue(ServerAdvice.inspect(lines).isEmpty())
    }

    @Test
    fun causesComeOutInPriorityOrderNotInLogOrder() {
        // 日志里 OutOfMemory 出现在前面、EULA 在后面，结果要按规则表顺序给。
        val found = kinds(
            "java.lang.OutOfMemoryError: Java heap space",
            "You need to agree to the EULA in order to run the server.",
        )
        assertEquals(listOf(ServerAdvice.Kind.EULA, ServerAdvice.Kind.OUT_OF_MEMORY), found)
    }

    @Test
    fun matchingIgnoresCase() {
        assertEquals(
            listOf(ServerAdvice.Kind.PORT_IN_USE),
            kinds("failed to bind to port"),
        )
    }

    @Test
    fun unknownFailureGivesNoAdviceInsteadOfAStockSentence() {
        assertFalse(kinds("[12:00:00] [Server thread/ERROR]: something nobody has seen").isNotEmpty())
    }
}
