package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InstanceLayoutTest {

    private fun instance(dir: String, id: String = "1.20.1"): Instance = Instance(
        id = id,
        name = id,
        gameVersion = "1.20.1",
        directory = dir,
    )

    @Test
    fun `版本目录就是实例目录`() {
        val layout = InstanceLayouts.of(File("/mc/versions/1.20.1").toFsPath())
        assertEquals(File("/mc/versions/1.20.1").toFsPath().text, layout.versionDir.text)
        assertEquals(File("/mc/versions/1.20.1").toFsPath().text, layout.gameDir.text)
    }

    @Test
    fun `游戏根目录是版本目录的上两级`() {
        val layout = InstanceLayouts.of(File("/mc/versions/1.20.1").toFsPath())
        assertEquals(File("/mc").toFsPath().text, layout.gameRoot.text)
    }

    @Test
    fun `共享目录在游戏根目录下`() {
        val layout = InstanceLayouts.of(File("/mc/versions/1.20.1").toFsPath())
        assertEquals(File("/mc/libraries").toFsPath().text, layout.librariesDir.text)
        assertEquals(File("/mc/assets").toFsPath().text, layout.assetsDir.text)
    }

    @Test
    fun `原生库目录按实例分开`() {
        val a = InstanceLayouts.of(File("/mc/versions/1.20.1").toFsPath())
        val b = InstanceLayouts.of(File("/mc/versions/1.21.1").toFsPath())
        assertEquals(File("/mc/versions/1.20.1/natives/1.20.1").toFsPath().text, a.nativesDir.text)
        assertEquals(File("/mc/versions/1.21.1/natives/1.21.1").toFsPath().text, b.nativesDir.text)
        assertTrue(a.nativesDir.text != b.nativesDir.text, "两个实例的原生库目录必须不同")
    }

    @Test
    fun `父目录不叫 versions 时不上溯`() {
        // 有人手填了 <gameRoot>/instances/xx 这种目录：没有 versions 这一层，不能瞎猜根目录。
        val layout = InstanceLayouts.of(File("/mc/instances/xx").toFsPath())
        assertEquals(File("/mc/instances/xx").toFsPath().text, layout.gameRoot.text)
        assertEquals(File("/mc/instances/xx/libraries").toFsPath().text, layout.librariesDir.text)
    }

    @Test
    fun `顶层目录没有父目录时不崩`() {
        // Windows 下 File("/").toFsPath().parentFile 是 null：这时原样返回，不往上跳，也不抛异常。
        val root = File("/").toFsPath()
        assertEquals(root, InstanceLayouts.gameRootOf(root))
    }

    @Test
    fun `versions 大小写不敏感`() {
        val layout = InstanceLayouts.of(File("/mc/Versions/1.20.1").toFsPath())
        assertEquals(File("/mc").toFsPath().text, layout.gameRoot.text)
    }

    @Test
    fun `从实例取布局等价于从目录取`() {
        val dir = File("/mc/versions/1.20.1").toFsPath()
        assertEquals(
            InstanceLayouts.of(dir),
            InstanceLayouts.of(instance(dir.text)),
        )
    }

    @Test
    fun `目录字符串带引号也能认`() {
        // 用户从资源管理器复制路径时常带一对双引号。
        val layout = InstanceLayouts.of(instance("\"/mc/versions/1.20.1\""))
        assertEquals(File("/mc/versions/1.20.1").toFsPath().text, layout.versionDir.text)
    }

    @Test
    fun `关掉版本隔离后游戏目录指回游戏根目录`() {
        val layout = InstanceLayouts.of(File("/mc/versions/1.20.1").toFsPath(), isolated = false)
        assertEquals(File("/mc/versions/1.20.1").toFsPath().text, layout.versionDir.text)
        assertEquals(File("/mc").toFsPath().text, layout.gameDir.text)
        // 版本 json 还在版本目录里，不能跟着挪
        assertEquals(File("/mc").toFsPath().text, layout.gameRoot.text)
    }

    @Test
    fun `默认仍然是隔离的`() {
        // 不传 isolated 时行为必须与改造前一模一样，否则所有老实例的存档会在没人注意时换地方
        val layout = InstanceLayouts.of(File("/mc/versions/1.20.1").toFsPath())
        assertEquals(layout.versionDir, layout.gameDir)
    }

    @Test
    fun `从实例取布局会带上它的隔离开关`() {
        val shared = instance("/mc/versions/1.20.1").copy(isolated = false)
        assertEquals(File("/mc").toFsPath().text, InstanceLayouts.of(shared).gameDir.text)
        val own = instance("/mc/versions/1.20.1")
        assertEquals(File("/mc/versions/1.20.1").toFsPath().text, InstanceLayouts.of(own).gameDir.text)
    }

    @Test
    fun `跟随默认的实例读进程级那一个`() {
        val follower = instance("/mc/versions/1.20.1").copy(isolated = true, isolatedFollowsDefault = true)
        try {
            InstanceLayouts.defaultIsolated = false
            assertEquals(File("/mc").toFsPath().text, InstanceLayouts.of(follower).gameDir.text)
            assertFalse(InstanceLayouts.effectiveIsolated(follower))
            InstanceLayouts.defaultIsolated = true
            assertEquals(File("/mc/versions/1.20.1").toFsPath().text, InstanceLayouts.of(follower).gameDir.text)
        } finally {
            // 进程级单例，别的用例还要用它，改完必须摆回去
            InstanceLayouts.defaultIsolated = true
        }
    }

    @Test
    fun `不跟随的实例不看默认值`() {
        val own = instance("/mc/versions/1.20.1").copy(isolated = false, isolatedFollowsDefault = false)
        try {
            InstanceLayouts.defaultIsolated = true
            assertFalse(InstanceLayouts.effectiveIsolated(own), "自己存的是关，就不能被默认值掰回去")
            assertEquals(File("/mc").toFsPath().text, InstanceLayouts.of(own).gameDir.text)
        } finally {
            InstanceLayouts.defaultIsolated = true
        }
    }

    @Test
    fun `非标准目录不给隔离开关`() {
        // 父目录不叫 versions 时游戏根目录退回实例目录，开不开都是同一个地方
        assertTrue(!InstanceLayouts.supportsIsolation(File("/mc/instances/xx").toFsPath()))
        assertTrue(InstanceLayouts.supportsIsolation(File("/mc/versions/1.20.1").toFsPath()))
        // 顶层目录没有父目录，不能崩
        assertTrue(!InstanceLayouts.supportsIsolation(File("/").toFsPath()))
    }

    @Test
    fun `按实例分开的目录清单包含存档模组配置`() {
        val names = InstanceLayouts.perInstanceDirs(File("/mc/versions/1.20.1").toFsPath()).map { it.name }
        assertTrue(names.contains("mods"))
        assertTrue(names.contains("saves"))
        assertTrue(names.contains("config"))
    }
}
