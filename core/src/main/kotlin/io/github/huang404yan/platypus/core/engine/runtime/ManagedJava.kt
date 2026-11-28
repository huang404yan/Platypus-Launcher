package io.github.huang404yan.platypus.core.engine.runtime

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.PathCompare

/**
 * 托管运行时的落盘位置，以及「删这一份会不会伤到别人」的判定。
 *
 * 启动器自己下的 Java 在 `<启动器目录>/java/<组件名>/` 下（里面是 bin/、lib/、conf/），
 * 一整个目录就是一份运行时。**「启动器目录」不是游戏目录**：安装版是安装目录（exe 所在的那层），
 * 便携版是解压出来的那个文件夹。装在游戏目录里会有两个毛病：换一个游戏目录就找不到自己下过的
 * Java，卸载启动器时那份 150 MB 的运行时反而留在用户盘上。
 *
 * 为什么是 `java/` 而不是 `runtime/`：jpackage 打出来的 app-image 自带一个 `runtime/`
 * （启动器自己的 JRE，25.0.5，模块裁剪过、里面没有 java.exe）。要是把下载的运行时也塞进
 * 那个目录，用户的 150 MB 会和程序自己的 bin/、lib/、release 混成一层，覆盖升级与卸载时
 * 谁也说不清哪些能删。分成两个目录，一眼就能看出哪个是程序的、哪个是用户的。
 *
 * 删它必须同时满足两条：
 *
 * 1. 这份 Java 是启动器下的（[JavaRuntime.managed] 为真）；
 * 2. 它的可执行文件确实落在某个托管根的 `<组件名>/bin/` 里面。
 *
 * 第二条是硬保险，不是重复检查：[DesktopJavaRuntimeService.detect] 会把 JAVA_HOME、PATH、
 * 注册表、别的启动器的 runtime 全都扫进来，只信 managed 标记的话，一次标记错误就会去删
 * 用户 `C:\Program Files\Java\jdk-17\bin` 的上级目录。
 *
 * 托管根是**一组**而不是一个：老版本把运行时下在游戏目录的 runtime/ 下（[legacyRootOf]），
 * preview.20 起改到启动器目录（[rootOf]）；升级上来的用户两种都有，得都能认出来才删得掉。
 *
 * 这里全是纯路径运算、不碰磁盘内容，桌面端与安卓端都能用，也方便单测。
 */
object ManagedJava {

    /** 托管运行时的根：`<启动器目录>/java`。与 Mojang 运行时安装器用的是同一个位置。 */
    fun rootOf(launcherDir: FsPath): FsPath = launcherDir.child("java")

    /**
     * 老位置的托管根：`<游戏目录>/runtime`。
     *
     * preview.20 及以前把自动补的 Java 下在游戏目录里。升级上来的用户那份还在盘上，
     * 不认它就等于「刚下的 150 MB 突然删不掉了」。新版不再往这里写，只读。
     */
    fun legacyRootOf(gameRoot: FsPath): FsPath = gameRoot.child("runtime")

    /**
     * 从 java 可执行文件的路径推出它所属的那份运行时目录；推不出来返回 null。
     *
     * 认的形状只有一种：`<runtimeRoot>/<组件名>/bin/java(.exe)`。
     * 别的形状（系统 JDK、PCL 的 runtime、用户手动指定的 java.exe）一律返回 null ——
     * 拿不准的就不该删。
     */
    fun homeOf(javaPath: String, runtimeRoot: FsPath): FsPath? {
        val java = LocalFiles.parsePath(javaPath)
        val binDir = java.parent ?: return null
        if (!binDir.name.equals("bin", ignoreCase = true)) return null
        val home = binDir.parent ?: return null
        // 组件名不能为空、不能是「.」或「..」那种还能再往上跳一层的写法。
        if (home.name.isBlank() || home.name == "." || home.name == "..") return null
        // 比的是「解析过」的路径：链接、大小写、尾斜杠都不该让它判错，
        // 而拿不准的路径 resolve 会退回原样，于是两边都很宽松，不会把该删的误判成不该删。
        val parent = home.parent ?: return null
        if (!PathCompare.sameAs(parent, runtimeRoot, PathCompare.caseInsensitive)) return null
        return home
    }

    /**
     * 认作「托管」的所有根：启动器目录的 `java/`（新版）与游戏目录的 `runtime/`（老版本）。
     *
     * 为什么去重按**解析后**的路径比：老位置的运行时可能是通过链接指向新位置，两串文字不同、
     * 落盘上是同一份；按字面去重会把它算两次，界面上就会出现两条一模一样的运行时，
     * 删掉一条之后另一条还显示「可以删」。
     *
     * 为什么这一步在 core 里而不是让界面各写一遍：桌面界面的 Java 页与桌面端的
     * [io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService] 都要算这组根，
     * 两处各写一遍就得各自 import 平台层的路径解析（docs/71 说的「端上绕过接口直调平台层」）。
     * 它只依赖纯路径运算，放进这里既不让界面碰平台层，也不会两边算出不一样的结果。
     */
    fun rootsOf(launcherDir: FsPath?, gameRoot: FsPath?): List<FsPath> =
        listOfNotNull(
            launcherDir?.let { rootOf(it) },
            gameRoot?.let { legacyRootOf(it) },
        ).distinctBy { PathCompare.resolve(it).text.lowercase() }

    /** 在几个托管根里找这份 java 属于哪一份运行时；都不属于返回 null。 */
    fun homeIn(javaPath: String, runtimeRoots: List<FsPath>): FsPath? {
        for (root in runtimeRoots) {
            homeOf(javaPath, root)?.let { return it }
        }
        return null
    }

    /**
     * 这一份运行时能不能删：托管 + 路径认识 + 目录确实存在。
     *
     * 界面据此决定「删除」按钮画不画，别让用户点了才收到「没法删」。
     */
    fun removable(runtime: JavaRuntime, runtimeRoots: List<FsPath>): Boolean {
        if (!runtime.managed) return false
        if (runtimeRoots.isEmpty()) return false
        val home = homeIn(runtime.path, runtimeRoots) ?: return false
        return LocalFiles.isDirectory(home)
    }
}
