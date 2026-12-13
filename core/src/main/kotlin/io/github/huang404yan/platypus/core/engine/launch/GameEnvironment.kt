package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn

/**
 * 启动游戏之前要从「继承来的环境变量」里清掉的那几个键。
 *
 * 为什么非要清：这几年的「明明装了 Java 却起不来」有相当一部分不是 Java 的问题，而是
 * 用户机器上很久以前为别的程序设的环境变量被 java.exe 原样继承了 ——
 *
 * - `JAVA_TOOL_OPTIONS` / `_JAVA_OPTIONS` / `JDK_JAVA_OPTIONS`：JVM 自己会读，读到的参数
 *   会**加在**命令行参数后面，并且往 stderr 打一行 `Picked up ...`。它可能塞 `-Xmx256m`
 *   把内存压死、塞 `-javaagent:...` 指向一个早已删掉的 jar，或者塞一个旧版本才认识的参数
 *   让新 JVM 直接拒绝启动。这类失败在日志里表现为一句莫名其妙的 `Unrecognized option`，
 *   用户根本不会想到是系统环境变量。
 * - `JAVA_HOME`：我们是用绝对路径起 java.exe 的，游戏进程不需要它；但某些模组/安装器
 *   会读它去找 JDK，读到一个指向已卸载目录的旧值时报的错与真实原因无关。
 * - `CLASSPATH`：命令行已经给了 `-cp`，理论上会被覆盖，但清掉能少一类「谁覆盖了谁」的争论。
 * - `JAVA_OPTS` / `JVM_OPTS`：java.exe 不读，读它们的是各类 .bat/.sh 启动脚本。游戏这一路
 *   不经过脚本，清掉是为了和服务端启动保持同一份清单 —— 两处行为不一样才难查。
 *
 * **清掉不等于设成空串**：空串也是一个值，JVM 会当成「给了个空参数」。这里要的是
 * 从子进程的环境里**删掉这个名字**，所以走 [io.github.huang404yan.platypus.core.contract.process.ProcessRequest.clearedEnvironment]，
 * 而不是 [io.github.huang404yan.platypus.core.contract.process.ProcessRequest.environment]。
 */
object GameEnvironment {

    /**
     * 启动游戏前要删掉的环境变量名，按 `sorted()` 的字典序排好，方便比对两次日志。
     *
     * 顺序不是随手排的：`_` 的码位（0x5F）在所有大写字母之后，所以 `_JAVA_OPTIONS` 排最后。
     * 顺序稳定才能把两次启动日志直接 diff；改顺序要同步改测试。
     * 只放「能用一行日志说清为什么要清」的键。加新条目请同时补一条测试与一句理由。
     */
    val STRIPPED: List<String> = listOf(
        "CLASSPATH",
        "JAVA_HOME",
        "JAVA_OPTS",
        "JAVA_TOOL_OPTIONS",
        "JDK_JAVA_OPTIONS",
        "JVM_OPTS",
        "_JAVA_OPTIONS",
    )

    /**
     * 写进启动日志的那一句话。
     *
     * 为什么要说出来：用户如果正是靠 `JAVA_TOOL_OPTIONS` 给别的程序配了代理或内存，
     * 清掉会让那次启动的行为和他预期不同。日志里明说「我清了这几个」比闷着做强 ——
     * 事后排查时这句话能省掉一整轮「为什么你的启动器不带我的参数」。
     *
     * 传 [presentIn] 的结果进来而不是直接拼 [STRIPPED]：这台机器上没设过的键，
     * 念出来只是噪音，还说了一句不实的话（「清掉了」一个本来就没有的东西）。
     */
    fun noteFor(present: List<String>, strings: UiStrings = UiStringsZhCn): String =
        strings.gameEnvironmentStripped(present)

    /**
     * 这台机器上**确实存在**的那些待清键。
     *
     * 只用来决定要不要在日志里念一遍 [noteFor]：一个都没设的时候，打出来只是噪音。
     * 传进来的是父进程的环境快照（`System.getenv()`），不传是因为 core 业务代码不该
     * 自己去读进程环境 —— 那样就没法在测试里造「设了 JAVA_TOOL_OPTIONS」的场景。
     */
    fun presentIn(environment: Map<String, String>): List<String> =
        STRIPPED.filter { environment.containsKey(it) }
}
