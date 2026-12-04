package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.engine.auth.Session
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.engine.version.OsFamily
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [LaunchPlanner] 的测试：只验算「拼出来的东西对不对」，不起进程、不联网。
 *
 * 这一层值得单测，是因为启动失败有一半原因出在准备阶段（版本 json 读错位置、
 * classpath 少了 client jar、直连降级没说一声），而这些全都能用一张命令行验完。
 */
class LaunchPlannerTest {

    private val root: FsPath = Files.createTempDirectory("platypus-plan-test").toFile().toFsPath()

    private fun session() = Session(
        username = "Steve",
        uuid = "0123456789abcdef0123456789abcdef",
        accessToken = "token-abc",
    )

    /** 造 <root>/versions/<id>/<id>.json 与 <id>.jar。 */
    private fun versionDir(id: String, json: String, withJar: Boolean = true): FsPath {
        val dir = root.child("versions").child(id)
        LocalFiles.makeDirs(dir)
        LocalFiles.writeText(dir.child(id + ".json"), json.trimIndent())
        if (withJar) LocalFiles.writeText(dir.child(id + ".jar"), "jar")
        return dir
    }

    private fun instance(
        dir: FsPath,
        memoryMb: Int = 2048,
        extraJvmArgs: List<String> = emptyList(),
        extraGameArgs: List<String> = emptyList(),
    ) = Instance(
        id = "1",
        name = "测试实例",
        gameVersion = "1.20.1",
        directory = dir.text,
        memoryMb = memoryMb,
        extraJvmArgs = extraJvmArgs,
        extraGameArgs = extraGameArgs,
    )

    private fun request(instance: Instance, quickPlay: String = "", gameArgs: List<String> = emptyList()) = LaunchRequest(
        instance = instance,
        java = io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime(path = "/jdk/bin/java", majorVersion = 17),
        session = session(),
        quickPlayServer = quickPlay,
        gameArgs = gameArgs,
    )

    /** json 里的占位符先写成 @D@，用时再换成真正的美元符 —— 直接写会在 Kotlin 里被当模板求值。 */
    private val vanillaJson = """
        {
          "id": "1.20.1",
          "mainClass": "net.minecraft.client.main.Main",
          "assets": "5",
          "assetIndex": { "id": "5" },
          "libraries": [],
          "arguments": {
            "jvm": ["-Djava.library.path=@D@{natives_directory}", "-cp", "@D@{classpath}"],
            "game": [
              "--username", "@D@{auth_player_name}",
              "--version", "@D@{version_name}",
              "--gameDir", "@D@{game_directory}"
            ]
          }
        }
    """.replace("@D@", "$")

    @Test
    fun `拼出的命令行有主类、内存与用户名`() {
        val dir = versionDir("1.20.1", vanillaJson)
        val plan = LaunchPlanner.plan(request(instance(dir, memoryMb = 4096)), os = OsFamily.WINDOWS, arch = "amd64")
        assertEquals("net.minecraft.client.main.Main", plan.command.mainClass)
        assertTrue(plan.command.jvmArgs.contains("-Xmx4096M"), plan.command.jvmArgs.toString())
        assertTrue(plan.command.gameArgs.contains("Steve"), plan.command.gameArgs.toString())
        assertTrue(plan.command.gameArgs.contains("1.20.1"), plan.command.gameArgs.toString())
    }

    @Test
    fun `classpath 末位是客户端 jar`() {
        val dir = versionDir("1.20.1", vanillaJson)
        val plan = LaunchPlanner.plan(request(instance(dir)), os = OsFamily.WINDOWS, arch = "amd64")
        assertEquals(dir.name, plan.layout.versionDir.name)
        assertNotNull(plan.clientJar)
        assertEquals(dir.child("1.20.1.jar").text, plan.clientJar!!.text)
        assertTrue(plan.context.classpath.any { it.name == "1.20.1.jar" }, plan.context.classpath.toString())
    }

    @Test
    fun `版本文件不存在时直接说清是哪个路径`() {
        val dir = root.child("versions").child("1.20.1")
        LocalFiles.makeDirs(dir)
        val error = runCatching { LaunchPlanner.plan(request(instance(dir))) }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error!!.message!!.contains("版本文件不存在"), error.message!!)
        assertTrue(error.message!!.contains("1.20.1.json"), error.message!!)
    }

    @Test
    fun `继承父版本时主类与库都合并进来`() {
        versionDir(
            "1.20.1",
            """
            {
              "id": "1.20.1",
              "mainClass": "net.minecraft.client.main.Main",
              "assets": "5",
              "libraries": [],
              "arguments": { "game": ["--username", "@D@{auth_player_name}"] }
            }
            """.replace("@D@", "$"),
        )
        val childDir = versionDir(
            "1.20.1-forge",
            """
            {
              "id": "1.20.1-forge",
              "inheritsFrom": "1.20.1",
              "libraries": [],
              "arguments": { "jvm": ["-Dforge.launch.marker=1"] }
            }
            """,
            withJar = false,
        )
        val plan = LaunchPlanner.plan(request(instance(childDir)), os = OsFamily.WINDOWS, arch = "amd64")
        assertEquals("net.minecraft.client.main.Main", plan.command.mainClass)
        assertTrue(plan.command.jvmArgs.contains("-Dforge.launch.marker=1"), plan.command.jvmArgs.toString())
        // 子版本自己没有 jar，应当退回父版本目录里那个
        assertEquals("1.20.1.jar", plan.clientJar!!.name)
        assertTrue(plan.notes.any { it.contains("父版本") }, plan.notes.toString())
    }

    @Test
    fun `关掉隔离时游戏目录是根目录`() {
        val dir = versionDir("1.20.1", vanillaJson)
        val isolated = LaunchPlanner.plan(request(instance(dir)), os = OsFamily.WINDOWS, arch = "amd64")
        val shared = LaunchPlanner.plan(
            request(instance(dir).copy(isolated = false)),
            os = OsFamily.WINDOWS,
            arch = "amd64",
        )
        assertEquals(dir.text, isolated.context.gameDir.text)
        assertEquals(root.text, shared.context.gameDir.text)
        assertEquals(InstanceLayouts.of(instance(dir)).gameRoot.text, shared.context.gameDir.text)
    }

    @Test
    fun `实例额外 JVM 参数排在 json 参数之后`() {
        val dir = versionDir("1.20.1", vanillaJson)
        val plan = LaunchPlanner.plan(
            request(instance(dir, extraJvmArgs = listOf("-Dmy.flag=1"))),
            os = OsFamily.WINDOWS,
            arch = "amd64",
        )
        val jsonLast = plan.command.jvmArgs.indexOfLast { it == "-cp" || it.startsWith("-Djava.library.path") }
        val mine = plan.command.jvmArgs.indexOf("-Dmy.flag=1")
        assertTrue(mine > jsonLast, plan.command.jvmArgs.toString())
    }

    @Test
    fun `实例里的游戏参数进游戏参数位，不进 JVM`() {
        val dir = versionDir("1.20.1", vanillaJson)
        val plan = LaunchPlanner.plan(
            request(instance(dir, extraGameArgs = listOf("--width", "1280"))),
            os = OsFamily.WINDOWS,
            arch = "amd64",
        )
        val game = plan.command.gameArgs
        assertTrue(game.contains("--width"), game.toString())
        // 值要跟着键一起过去，且顺序不能反 —— "--width 1280" 拆成两行存的就是这两个元素
        assertTrue(game.indexOf("--width") < game.indexOf("1280"), game.toString())
        // 塞进 java 那边不是「不生效」而是「无法识别的选项」直接起不来，所以一条都不许漏过去
        assertTrue(!plan.command.jvmArgs.contains("--width"), plan.command.jvmArgs.toString())
    }

    @Test
    fun `本次启动临时带的游戏参数排在实例设置之后`() {
        // 后者是这一次启动临时加的（快捷服务器、界面上点的那一下），该盖过长期设置
        val dir = versionDir("1.20.1", vanillaJson)
        val plan = LaunchPlanner.plan(
            request(instance(dir, extraGameArgs = listOf("--width", "1280")), gameArgs = listOf("--height", "720")),
            os = OsFamily.WINDOWS,
            arch = "amd64",
        )
        val game = plan.command.gameArgs
        assertTrue(game.indexOf("1280") < game.indexOf("--height"), game.toString())
        assertTrue(game.indexOf("--height") < game.indexOf("720"), game.toString())
    }

    @Test
    fun `直连降级会留一句话`() {
        val dir = versionDir("1.16.5", vanillaJson.replace("1.20.1", "1.16.5"))
        val plan = LaunchPlanner.plan(
            request(instance(dir), quickPlay = "127.0.0.1:25565"),
            os = OsFamily.WINDOWS,
            arch = "amd64",
        )
        assertTrue(plan.notes.any { it.contains("--server/--port") }, plan.notes.toString())
        assertTrue(plan.command.gameArgs.contains("127.0.0.1"), plan.command.gameArgs.toString())
    }

    @Test
    fun `目标平台可以按调用方指定`() {
        val dir = versionDir("1.20.1", vanillaJson)
        val windows = LaunchPlanner.plan(request(instance(dir)), os = OsFamily.WINDOWS, arch = "amd64")
        val android = LaunchPlanner.plan(request(instance(dir)), os = OsFamily.LINUX, arch = "aarch64")
        assertEquals(";", windows.context.classpathSeparator)
        assertEquals(":", android.context.classpathSeparator)
        assertEquals(android.context.classpath, windows.context.classpath)
    }

    @Test
    fun `没有 quickPlay 的老版本不打开 feature`() {
        val dir = versionDir("1.16.5", vanillaJson.replace("1.20.1", "1.16.5"))
        val plan = LaunchPlanner.plan(request(instance(dir), quickPlay = "127.0.0.1:25565"), os = OsFamily.WINDOWS, arch = "amd64")
        assertTrue(plan.context.features.isEmpty(), plan.context.features.toString())
    }

    @Test
    fun `写命令行时把令牌抹掉`() {
        val dir = versionDir("1.20.1", vanillaJson)
        val plan = LaunchPlanner.plan(request(instance(dir)), os = OsFamily.WINDOWS, arch = "amd64")
        val file = LaunchPlanner.dumpCommandLine(
            plan.layout.gameDir,
            plan.layout.versionDir.name,
            listOf("/jdk/bin/java", "--accessToken", "token-abc"),
            session(),
        )
        assertNotNull(file)
        try {
            val text = (LocalFiles.readText(file!!) as Outcome.Ok).value
            assertTrue(text.contains("***"), text)
            assertTrue(!text.contains("token-abc"), text)
        } finally {
            LocalFiles.delete(file)
        }
    }

    @Test
    fun `历史遗留的实例目录解析不出来时不留半成品`() {
        val missing = root.child("not-a-version-dir")
        LocalFiles.makeDirs(missing)
        assertNull(runCatching { LaunchPlanner.plan(request(instance(missing))) }.getOrNull())
    }
    // ---- 进游戏直接开某个存档（1.20+ 的 --quickPlaySingleplayer）----

    /** 带 `--quickPlaySingleplayer` 的 1.20 版本文件，规则形态照官方多人那条写。 */
    private val worldQuickPlayJson = """
        {
          "id": "1.20.1",
          "mainClass": "net.minecraft.client.main.Main",
          "assets": "5",
          "libraries": [],
          "arguments": {
            "game": [
              { "rules": [{ "action": "allow", "features": { "is_quick_play_singleplayer": true } }],
                "value": ["--quickPlaySingleplayer", "@D@{quickPlaySingleplayer}"] },
              "--username", "@D@{auth_player_name}"
            ]
          }
        }
    """.replace("@D@", "$")

    private fun worldRequest(instance: Instance, world: String, quickPlay: String = "") = LaunchRequest(
        instance = instance,
        java = io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime(path = "/jdk/bin/java", majorVersion = 17),
        session = session(),
        quickPlayServer = quickPlay,
        quickPlayWorld = world,
    )

    @Test
    fun `选中存档时命令行带上 --quickPlaySingleplayer 与目录名`() {
        val dir = versionDir("1.20.1", worldQuickPlayJson)
        val plan = LaunchPlanner.plan(worldRequest(instance(dir), "我的世界 1.20"), os = OsFamily.WINDOWS, arch = "amd64")
        val game = plan.command.gameArgs
        val at = game.indexOf("--quickPlaySingleplayer")
        assertTrue(at >= 0, game.toString())
        // 值必须紧跟在键后面：拆开的话游戏会把目录名当成另一个开关
        assertEquals("我的世界 1.20", game[at + 1], game.toString())
        assertEquals("我的世界 1.20", plan.quickPlayWorld)
        assertTrue(plan.context.features.containsKey("is_quick_play_singleplayer"), plan.context.features.toString())
    }

    @Test
    fun `没选存档时一条 quickPlaySingleplayer 都不出现`() {
        val dir = versionDir("1.20.1", worldQuickPlayJson)
        val plan = LaunchPlanner.plan(request(instance(dir)), os = OsFamily.WINDOWS, arch = "amd64")
        assertFalse(plan.command.gameArgs.contains("--quickPlaySingleplayer"), plan.command.gameArgs.toString())
        assertTrue(plan.context.features.isEmpty(), plan.context.features.toString())
        assertEquals("", plan.quickPlayWorld)
    }

    @Test
    fun `老版本选存档会说明这次没生效`() {
        val dir = versionDir("1.16.5", vanillaJson.replace("1.20.1", "1.16.5"))
        val plan = LaunchPlanner.plan(worldRequest(instance(dir), "world"), os = OsFamily.WINDOWS, arch = "amd64")
        // 参数没进命令行，就不能让界面以为进去了
        assertFalse(plan.command.gameArgs.contains("--quickPlaySingleplayer"), plan.command.gameArgs.toString())
        assertTrue(plan.notes.any { it.contains("--quickPlaySingleplayer") }, plan.notes.toString())
        // 但「用户选了哪个」要如实回填，界面才能把那一行标成已选
        assertEquals("world", plan.quickPlayWorld)
    }

    @Test
    fun `存档与服务器同时选时只进存档并说一声`() {
        val dir = versionDir("1.20.1", worldQuickPlayJson)
        val plan = LaunchPlanner.plan(
            worldRequest(instance(dir), "world", quickPlay = "1.2.3.4:25565"),
            os = OsFamily.WINDOWS,
            arch = "amd64",
        )
        val game = plan.command.gameArgs
        assertTrue(game.contains("--quickPlaySingleplayer"), game.toString())
        // 两个都给的话游戏行为说不准，这里明确只留存档那条
        assertFalse(game.contains("--quickPlayMultiplayer"), game.toString())
        assertFalse(game.contains("--server"), game.toString())
        assertTrue(plan.notes.any { it.contains("只进存档") }, plan.notes.toString())
    }
}
