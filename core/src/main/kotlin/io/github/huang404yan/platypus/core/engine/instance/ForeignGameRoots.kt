package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 别的启动器把游戏装在了哪儿。
 *
 * 用户从 HMCL、Prism 换过来时，手里已经有一堆版本、存档和模组，但那些东西在
 * 鸭嘴兽的实例页上一开始是看不见的 —— 让人自己去文件管理器里翻出
 * `C:\Users\我\AppData\Roaming\.minecraft` 再手打一遍，是这一步最大的门槛。
 *
 * 这里只做两件事：**列出各系统上那几个固定的公开位置**，然后**看哪些真存在、真像游戏目录**。
 * 不解析任何别家启动器的私有文件（那个是它们各自的格式，跟着它们改版会一直坏），
 * 只认「目录里有没有 versions/、libraries/、assets/」这条所有启动器共有的形状。
 *
 * Prism 与 MultiMC 的布局不一样：它们的 `instances/` 下面每条实例一个目录，
 * 游戏文件在实例目录里（新版叫 `minecraft/`，老版叫 `.minecraft/`）。所以这两类
 * 根目录要再往下展开一层，标了 [Root.instancesRoot]。
 */
object ForeignGameRoots {

    /** 一个候选目录是从谁那儿来的，只用来在列表里写清楚，不参与任何判断。 */
    enum class Source {
        VANILLA,
        PRISM,
        MULTIMC,
        SELECTED,
        ;

        /**
         * 列表里写清楚这一处是谁的。
         *
         * Prism 与 MultiMC 是产品名，两种语言写法一样，不占键位；
         * 只有官方那一行要翻。
         */
        fun labelOf(strings: UiStrings = UiStringsZhCn): String = when (this) {
            VANILLA -> strings[UiText.IMPORT_FROM_SOURCE_VANILLA]
            PRISM -> "Prism Launcher"
            MULTIMC -> "MultiMC"
            SELECTED -> strings[UiText.IMPORT_FROM_SOURCE_SELECTED]
        }
    }

    /**
     * 一个待查的位置。
     *
     * [instancesRoot] 为真时，[path] 本身不是游戏目录，它下面每条实例才各是一个。
     */
    data class Root(val path: FsPath, val source: Source, val instancesRoot: Boolean = false)

    /** 真找到了的一处游戏目录。 */
    data class Found(val path: FsPath, val source: Source)

    /**
     * 各系统的候选位置，纯字符串拼，**不碰盘**。
     *
     * [env]、[home]、[onWindows]、[onMac] 都可注入：单测要在不改本机环境的前提下
     * 把三个平台各验一遍（同 [PortableMode.isEnabled] 的写法）。
     */
    fun roots(
        env: Map<String, String> = System.getenv(),
        home: String = System.getProperty("user.home").orEmpty(),
        onWindows: Boolean = isWindows(),
        onMac: Boolean = isMac(),
    ): List<Root> {
        val out = mutableListOf<Root>()
        if (onWindows) {
            // 官方启动器、HMCL 的默认位置都是这一个，所以标签不写死是谁。
            val appData = env["APPDATA"].orEmpty().trim()
            if (appData.isNotEmpty()) {
                // 这里是「目标平台上」的路径形状，不是本机路径：本机是 Linux 时也不该给
                // `C:\\...` 补盘符，所以 onWindows 钉死 true，不跟随真实系统。
                val roaming = parsePath(appData, onWindows = true)
                out += Root(roaming.child(".minecraft"), Source.VANILLA)
                out += Root(roaming.child("PrismLauncher").child("instances"), Source.PRISM, true)
                out += Root(roaming.child("MultiMC").child("instances"), Source.MULTIMC, true)
            }
            return out
        }

        val base = home.trim()
        if (base.isEmpty()) return emptyList()
        val homePath = parsePath(base, onWindows = false)
        if (onMac) {
            val support = homePath.child("Library").child("Application Support")
            out += Root(support.child("minecraft"), Source.VANILLA)
            out += Root(support.child("PrismLauncher").child("instances"), Source.PRISM, true)
            out += Root(support.child("MultiMC").child("instances"), Source.MULTIMC, true)
            return out
        }

        out += Root(homePath.child(".minecraft"), Source.VANILLA)
        out += Root(homePath.child(".local").child("share").child("PrismLauncher").child("instances"), Source.PRISM, true)
        out += Root(homePath.child(".local").child("share").child("multimc").child("instances"), Source.MULTIMC, true)
        // Flatpak 装的那份落在 ~/.var/app 下，路径是发行方固定声明过的。
        out += Root(
            homePath.child(".var").child("app").child("org.prismlauncher.PrismLauncher")
                .child("data").child("PrismLauncher").child("instances"),
            Source.PRISM,
            true,
        )
        return out
    }

    /**
     * 在候选位置里找出真的能用的游戏目录，同一处只出现一次。
     *
     * 返回空是正常结果（这台机器上就是没有别的启动器），界面该说的是「没找到，
     * 手动指一个」，而不是报错。
     */
    fun discover(
        env: Map<String, String> = System.getenv(),
        home: String = System.getProperty("user.home").orEmpty(),
        onWindows: Boolean = isWindows(),
        onMac: Boolean = isMac(),
    ): List<Found> {
        // 有序去重：同一个目录可能既是 `.minecraft` 又是某条实例，只留先出现的那条。
        val out = LinkedHashMap<String, Found>()
        for (root in roots(env, home, onWindows, onMac)) {
            if (!root.instancesRoot) {
                keep(out, root.path, root.source)
                continue
            }
            for (dir in LocalFiles.childrenOrEmpty(root.path)) {
                if (!LocalFiles.isDirectory(dir)) continue
                // 新版 Prism 是 instances/<名>/minecraft，老 MultiMC 是 instances/<名>/.minecraft，
                // 也存在直接把游戏文件摊在实例目录里的。三个都看一眼，认第一个。
                val game = listOf(dir, dir.child("minecraft"), dir.child(".minecraft"))
                    .firstOrNull { InstanceScanner.isGameDirectory(it) } ?: continue
                keep(out, game, root.source)
            }
        }
        return out.values.toList()
    }

    /** 只检查用户选中的目录、常见游戏子目录及它的 instances 一层，不扫描无关目录树。 */
    fun discoverAt(directory: FsPath): List<Found> {
        val out = LinkedHashMap<String, Found>()
        keep(out, directory, Source.SELECTED)
        for (name in listOf(".minecraft", "minecraft")) {
            keep(out, directory.child(name), Source.SELECTED)
        }
        val instances = directory.child("instances")
        val container = when {
            LocalFiles.isDirectory(instances) -> instances
            directory.name.equals("instances", ignoreCase = true) -> directory
            else -> null
        }
        if (container != null) {
            for (dir in LocalFiles.childrenOrEmpty(container)) {
                if (!LocalFiles.isDirectory(dir)) continue
                val game = listOf(dir, dir.child("minecraft"), dir.child(".minecraft"))
                    .firstOrNull { InstanceScanner.isGameDirectory(it) } ?: continue
                keep(out, game, Source.SELECTED)
            }
        }
        return out.values.toList()
    }

    private fun keep(out: MutableMap<String, Found>, path: FsPath, source: Source) {
        val key = path.normalized().text
        if (out.containsKey(key)) return
        if (!InstanceScanner.isGameDirectory(path)) return
        out[key] = Found(path, source)
    }

    private fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("win")

    private fun isMac(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("mac")
}
