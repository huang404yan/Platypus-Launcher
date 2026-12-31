package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.PathStat
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.install.ServerInstaller
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 一个服务端目录里「开服之前要先看清的那几件事」。
 *
 * 为什么单独一个文件：这三件事（目录在不在、开服脚本是哪个、EULA 同意了没有）以前写在
 * 界面的 `ServerRuntime` 里，而它同时还要被「装完服务端之后顺手验一遍」那条路用。
 * 两处各问一遍盘，问题不在于重复，而在于**两处对「什么叫已同意」的理解会走偏** ——
 * 界面认 `eula=true`，安装器认 `EULA = TRUE`，用户手改一行就出现「装的时候说好了，
 * 点启动又说没同意」。
 *
 * 这里的函数都只读：不改 eula.txt、不写脚本、不占端口。
 */
object ServerFiles {

    /**
     * 开服脚本的文件名，按优先级排。
     *
     * Windows 上 `.bat` 在前：用户从网上下的整合服包常常同时带 `start.bat` 和 `start.sh`
     * （作者两种系统都给了），在 Windows 上点 `.sh` 只会弹一个「用什么打开」。
     * 非 Windows 反过来。两头都把对方的脚本留在候选里，是因为有人会从 Windows 机器上
     * 拷一个只有 `.bat` 的目录过来 —— 那时宁可让用户看到「这个脚本起不来」，
     * 也别让界面说「这里没有开服脚本」。
     */
    fun scriptNames(windows: Boolean = isWindows()): List<String> =
        if (windows) {
            listOf("start.bat", "run.bat", "start.sh", "run.sh")
        } else {
            listOf("start.sh", "run.sh", "start.bat", "run.bat")
        }

    /** 目录里那个能开服的脚本；一个都没有就是 null。 */
    fun scriptOf(dir: FsPath, windows: Boolean = isWindows()): FsPath? =
        scriptNames(windows).map { dir.child(it) }.firstOrNull { LocalFiles.isFile(it) }

    /**
     * 开服脚本的文件摘要（在不在、多大、上次改于何时）。
     *
     * 给「外来目录首次开服确认」那一步用：只报属性**不读内容**——内容既没必要读，
     * 还会把脚本里的字带进界面，多一条提示注入的路。stat 不到（脚本刚好被删）返回
     * null，调用方按「没有开服脚本」的既有路径处理。
     */
    fun scriptStat(dir: FsPath, windows: Boolean = isWindows()): PathStat? =
        scriptOf(dir, windows)?.let { (LocalFiles.stat(it) as? Outcome.Ok)?.value }

    /**
     * 目录里已有的可识别服务端内容，按说服力排（界面取前两条点名给用户看）。
     *
     * 给「重装覆盖确认」用：目录里已有 server.jar、开服脚本、libraries、eula.txt
     * 任何一样，再装就是往一套现成的服务端上覆盖写文件 —— 以前这里不问，换个版本
     * 重装就把上一次下载的 server.jar 直接换掉了（2027-01-01 走查反馈）。只读不改盘。
     */
    fun existingServerEvidence(dir: FsPath): List<String> = buildList {
        if (LocalFiles.isFile(dir.child(ServerInstaller.JAR_NAME))) add(ServerInstaller.JAR_NAME)
        if (LocalFiles.isDirectory(dir.child("libraries"))) add("libraries")
        scriptOf(dir)?.let { add(it.name) }
        if (LocalFiles.isFile(dir.child(EULA_FILE_NAME))) add(EULA_FILE_NAME)
    }

    /** 这个目录是否已有可识别的服务端内容（见 [existingServerEvidence]）。 */
    fun hasServerContent(dir: FsPath): Boolean = existingServerEvidence(dir).isNotEmpty()

    /** 这个目录在不在。服务端目录不存在时界面上那句话与「没装服务端」是两回事。 */
    fun isDirectory(dir: FsPath): Boolean = LocalFiles.isDirectory(dir)

    /**
     * 这个目录里的 `eula.txt` 是不是已经同意了。
     *
     * 判定交给 [ServerInstaller.eulaAgreed]，与安装器写文件时用的是同一套规则 ——
     * 这正是本文件存在的理由（见类注释）。文件不存在、读不出来、没有那一行，都是没同意。
     */
    fun eulaAgreed(dir: FsPath): Boolean {
        val file = dir.child(EULA_FILE_NAME)
        if (!LocalFiles.isFile(file)) return false
        val text = (LocalFiles.readText(file) as? Outcome.Ok)?.value.orEmpty()
        return ServerInstaller.eulaAgreed(text)
    }

    /** 同意书的文件名。Mojang 自己定的这个名字，不跟着界面语言变。 */
    const val EULA_FILE_NAME = "eula.txt"

    /** 同意书的链接：给用户看的那一份，不是给程序解析的那一份。 */
    const val EULA_URL = "https://aka.ms/MinecraftEULA"

    private fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("win")
}
