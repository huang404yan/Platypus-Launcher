package io.github.huang404yan.platypus.core.engine.runtime

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles

/**
 * 「Java 环境诊断」：把探测到的运行时摊开，按能出问题的地方一条条判。
 *
 * 与「探测」是两件事：探测回答「有哪些 Java」，诊断回答「这几份能不能用、缺的是哪一版、
 * 位数对不对、路径是不是指到别人家的目录去了」。以前这一层只有探测，用户看到一串路径之后
 * 仍然得自己判断 —— 而启动失败十有八九就卡在这几件事上。
 *
 * 刻意做成纯函数：输入是探测结果、实例需要的版本、托管根与宿主架构，输出是一组 [Finding]。
 * 不启动进程、不读盘内容（文件在不在走 [inspect] 的 exists 回调，单测可以整个换掉），
 * 因此桌面与安卓可以共用同一套判据，也不会因为多跑几次就多花几秒。
 */
object JavaDiagnosis {

    /**
     * 一条判据的严重程度。
     *
     * 只有三档：问题（现在这样起不来）、提醒（能用但可能是坑）、正常（这里没问题）。
     * 不再细分，是因为界面只有三种颜色可用，多出来的档位最后都会被折成这三种。
     */
    enum class Level { OK, WARN, PROBLEM }

    /**
     * 一条判据。
     *
     * @param title 一句话说清是什么，界面上当标题用
     * @param detail 展开说：为什么算问题、下一步该做什么
     */
    data class Finding(val level: Level, val title: String, val detail: String)

    /**
     * 一次诊断的结论。
     *
     * findings 已按严重程度排好（问题在前、正常在后），界面按顺序画即可。
     */
    data class Report(val findings: List<Finding>) {

        val problems: List<Finding> get() = findings.filter { it.level == Level.PROBLEM }

        val warnings: List<Finding> get() = findings.filter { it.level == Level.WARN }

        /** 有没有「现在这样起不来」级别的问题。 */
        val healthy: Boolean get() = problems.isEmpty()

        /** 一行话结论，给卡片标题或诊断文本用。 */
        fun headline(strings: UiStrings = UiStringsZhCn): String =
            strings.javaDiagnosisHeadline(findings.size, problems.size, warnings.size)
    }

    /**
     * 判一遍。
     *
     * @param runtimes 探测到的运行时（原样传进来，不做去重 —— 重复本身就是要报的信号）
     * @param requiredMajors 已登记实例需要的主版本号，传去重后的结果即可
     * @param runtimeRoots 认作「启动器托管」的根（[ManagedJava.rootsOf] 的结果），空表示不知道启动器在哪
     * @param hostArch 宿主架构，桌面传 System.getProperty("os.arch")；空串表示不判位数
     * @param exists 判断一个路径指过去有没有 java 可执行文件；默认真查盘，单测可以换成内存实现
     */
    fun inspect(
        runtimes: List<JavaRuntime>,
        requiredMajors: List<Int> = emptyList(),
        runtimeRoots: List<FsPath> = emptyList(),
        hostArch: String = "",
        exists: (String) -> Boolean = { LocalFiles.isFile(LocalFiles.parsePath(it)) },
        strings: UiStrings = UiStringsZhCn,
    ): Report {
        val findings = mutableListOf<Finding>()

        if (runtimes.isEmpty()) {
            findings += Finding(
                Level.PROBLEM,
                strings.javaDiagEmptyTitle(),
                strings.javaDiagEmptyDetail(),
            )
        }

        val hostBits = if (hostArch.isBlank()) null else JavaProbeParser.bits(null, hostArch)

        for (runtime in runtimes) {
            // 路径指不到文件是最硬的一种坏：探测时它还在，用户之后把 JDK 卸了或挪了目录。
            if (!exists(runtime.path)) {
                findings += Finding(
                    Level.PROBLEM,
                    strings.javaDiagMissingPathTitle(runtime.majorVersion),
                    strings.javaDiagMissingPathDetail(runtime.path),
                )
                continue
            }

            // 标记说托管、路径却不在托管目录下：ManagedJava 的删除入口就是按这条判的，
            // 标记错了会让用户看到一颗点了也删不掉的按钮。
            if (runtime.managed && runtimeRoots.isNotEmpty() && ManagedJava.homeIn(runtime.path, runtimeRoots) == null) {
                findings += Finding(
                    Level.WARN,
                    strings.javaDiagManagedOutsideTitle(runtime.majorVersion),
                    strings.javaDiagManagedOutsideDetail(runtime.path),
                )
            }

            // 位数不匹配在 Windows 上表现为「一启动就退出、连日志都没有」，很难自己想到。
            val bits = runtime.bits
            if (bits != null && hostBits != null && bits != hostBits) {
                findings += Finding(
                    Level.WARN,
                    strings.javaDiagBitsTitle(runtime.majorVersion, bits, hostBits),
                    strings.javaDiagBitsDetail(runtime.path, hostBits),
                )
            }
        }

        // 每个需要的主版本各自判一次：缺哪一版要说出来，不能只说「缺 Java」。
        val owned = runtimes.map { it.majorVersion }.toSet()
        for (major in requiredMajors.distinct().sorted()) {
            if (major <= 0) continue
            if (major in owned) continue
            findings += Finding(
                Level.PROBLEM,
                strings.javaDiagMissingMajorTitle(major),
                strings.javaDiagMissingMajorDetail(major),
            )
        }

        // 同一主版本有好几份不算问题，但值得说一声：用户常常忘了自己装过两份。
        val duplicated = runtimes.groupBy { it.majorVersion }.filter { it.key > 0 && it.value.size > 1 }
        for ((major, group) in duplicated.toSortedMap()) {
            findings += Finding(
                Level.OK,
                strings.javaDiagDuplicateTitle(major, group.size),
                strings.javaDiagDuplicateDetail(),
            )
        }

        if (findings.isEmpty()) {
            findings += Finding(
                Level.OK,
                strings.javaDiagHealthyTitle(runtimes.size),
                strings.javaDiagHealthyDetail(),
            )
        }

        // Level 的 ordinal 越大越严重，倒序排就是「问题在前、正常在后」。
        return Report(findings.sortedByDescending { it.level.ordinal })
    }
}
