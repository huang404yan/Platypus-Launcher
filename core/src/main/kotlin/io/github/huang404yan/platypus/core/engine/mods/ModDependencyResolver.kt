package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * 依赖树里要装的一个模组。
 *
 * [depth] 是层数而不是顺序：0 是用户自己点的那个，1 是它的直接前置，2 是前置的前置。
 * 界面按它缩进，一眼能看出「哪些是我要的、哪些是被捎带装的」。
 */
data class PlannedMod(
    val projectId: String,
    val slug: String,
    val title: String,
    val file: ModVersionFile,
    /** 0 = 用户自己点的那个，1 = 它的直接前置，2 = 前置的前置…… */
    val depth: Int,
    /** 谁需要它。根模组为空表；同一份依赖被多个模组需要时会有多个名字。 */
    val requiredBy: List<String> = emptyList(),
)

/** 想装但没排进计划的依赖，以及为什么。界面要如实列出来，不能只说「装好了」。 */
data class SkippedDependency(
    val projectId: String,
    val title: String,
    val reason: String,
    val requiredBy: String = "",
)

/**
 * 作者标成「可选」的依赖：文件已经挑好，但**不排进安装计划**。
 *
 * 之所以单独一个类型而不是塞进 [DependencyPlan.mods]：可选依赖不装也能启动，
 * 一旦混进 mods，[install] 会照单全下、界面也会把它算进「前置都装齐了」。
 * 它存在的意义只是让卡片能写一句「作者建议一起装 X」。
 */
data class OptionalDependency(
    val projectId: String,
    val slug: String,
    val title: String,
    val file: ModVersionFile,
    /** 谁建议装它。同一个人重复建议只留第一条。 */
    val suggestedBy: String = "",
)

/**
 * 作者声明「不能和它一起用」的那一项。
 *
 * 这一类**既不装也不跳过**：作者说的是「装了就出事」，所以它既不该排进安装计划，
 * 也不该算「缺了什么」—— 它只是把「这一对放一起会打架」提前说出来。
 *
 * [present] 与 [planned] 分开，是因为三种情况的处理完全不同：已经装着的要劝人卸一个；
 * 这次也要装的应该在点「一次装齐」之前就拦住；两个都不是的只是一句预防性提醒。
 */
data class BlockingDependency(
    val projectId: String,
    val title: String,
    /** 谁声明了「不能和它共存」。双向声明时会有两个名字。 */
    val declaredBy: List<String> = emptyList(),
    /** 这个项目已经装在实例里了 —— 那就是真要出事。 */
    val present: Boolean = false,
    /** 这次的计划里也会把它装上 —— 点一下就会撞。 */
    val planned: Boolean = false,
)

/**
 * 作者把某个库直接打包进了自己 jar 的那一项。
 *
 * 它的用途只有一句提示：「这些已经跟着模组一起来了，不用再装」。所以它既不进安装计划，
 * 也不算「跳过」—— 用户没缺东西，只是可能不知道某个库已经在包里。
 */
data class EmbeddedDependency(
    val projectId: String,
    val title: String,
    /** 哪些模组把它打包了。 */
    val bundledBy: List<String> = emptyList(),
    /** 这个库已经被单独装在实例里了 —— 那反而可能撞（同名类两份）。 */
    val present: Boolean = false,
)

/** 一棵展开好的依赖树。按 [mods] 的顺序装即可（根在前，前置在后）。 */
data class DependencyPlan(
    val mods: List<PlannedMod>,
    val skipped: List<SkippedDependency> = emptyList(),
    val warnings: List<String> = emptyList(),
    /** 可选依赖：只提示，不装。见 [OptionalDependency]。 */
    val optional: List<OptionalDependency> = emptyList(),
    /** 作者声明不能共存的：只提示，绝不装、也不算缺。见 [BlockingDependency]。 */
    val blocking: List<BlockingDependency> = emptyList(),
    /** 已经打包进模组 jar 的库：只提示「不用另装」。见 [EmbeddedDependency]。 */
    val embedded: List<EmbeddedDependency> = emptyList(),
) {
    /** 除根之外真正被捎带装的个数。 */
    val dependencyCount: Int get() = mods.count { it.depth > 0 }

    /**
     * 这张卡片有没有值得摆出来的东西。
     *
     * 全空就别占一块屏幕 —— 四类里任意一类有话说就该显示，光看 mods 会漏掉
     * 「只有冲突声明、没有前置」这种最常见的模组。
     */
    val worthShowing: Boolean get() =
        mods.isNotEmpty() || skipped.isNotEmpty() || optional.isNotEmpty() ||
            blocking.isNotEmpty() || embedded.isNotEmpty() || warnings.isNotEmpty()
}

/** 一个根：用户点的那个模组，版本已经挑好了。 */
data class DependencyRoot(
    val projectId: String?,
    val slug: String,
    val title: String,
    val file: ModVersionFile,
)

/**
 * 求解依赖时需要的两次网络查询。
 *
 * 抽成接口是为了单测能塞假数据：真实现要联网，而递归、去重、深度上限这些逻辑
 * 恰恰是最容易写错、又最不需要真的连 Modrinth 才能验证的部分。
 *
 * 查不到（[Outcome.Failed]）由调用方按既有规则降级：项目名退回 id、版本查不到记进跳过区。
 * [Outcome.Cancelled] 不是查不到，必须转回 [CancellationException] 原样上抛。
 */
interface ModDependencySource {
    /** project_id 批量换 slug / 标题。 */
    suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>>

    /** 某个模组在当前游戏版本 + 加载器下的版本文件（新的在前）。 */
    suspend fun versionsOf(slug: String): Outcome<List<ModVersionFile>>

    /**
     * 缺前置时手里往往只有 modId，不一定等于 Modrinth 的 slug。
     * 默认原样返回；真实来源会用搜索把 modId 对上项目 slug，查不到也原样返回，让后续按既有规则降级。
     */
    suspend fun resolveSlug(modId: String): String = modId
}

/**
 * 生产用的 [ModDependencySource]：把游戏版本与加载器固定住，再转给 Modrinth。
 *
 * 版本与加载器固定在这一层，是因为依赖树里每一层都必须和根模组吃同一套条件 ——
 * 给 1.20.1 Fabric 的模组去装一个 1.21 的库，装完照样起不来。
 */
class ModrinthDependencySource(
    private val gameVersion: String?,
    private val loader: LoaderKind,
    private val source: ModSource = ModrinthSource(),
) : ModDependencySource {

    override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> =
        source.projects(ids)

    override suspend fun versionsOf(slug: String): Outcome<List<ModVersionFile>> =
        source.versionsOf(slug, gameVersion, loader)

    override suspend fun resolveSlug(modId: String): String {
        val id = modId.trim()
        if (id.isEmpty()) return id
        val found = when (val result = source.search(ModQuery(text = id, gameVersion = gameVersion?.takeIf { it.isNotBlank() }, loader = loader, limit = 5))) {
            is Outcome.Ok -> result.value
            is Outcome.Failed -> return id
            Outcome.Cancelled -> throw CancellationException()
        }
        if (found.isEmpty()) return id
        val exact = found.firstOrNull { it.slug.equals(id, ignoreCase = true) || it.projectId.equals(id, ignoreCase = true) }
        if (exact != null) return exact.slug.ifBlank { id }
        val wanted = id.lowercase().filter { it.isLetterOrDigit() }
        if (wanted.isEmpty()) return id
        val prefixed = found.filter {
            val slug = it.slug.lowercase().filter { ch -> ch.isLetterOrDigit() }
            slug.isNotEmpty() && (slug.startsWith(wanted) || wanted.startsWith(slug))
        }
        return prefixed.singleOrNull()?.slug?.takeIf { it.isNotBlank() } ?: id
    }
}

data class FailedMod(val mod: PlannedMod, val reason: String)

data class DependencyInstallOutcome(
    val plan: DependencyPlan,
    val installed: List<PlannedMod> = emptyList(),
    val failed: List<FailedMod> = emptyList(),
) {
    /** 一个都没失败。界面可以直接说「装齐了」。 */
    val complete: Boolean get() = failed.isEmpty()
}

/**
 * 模组依赖求解：从「用户想装的那一个」出发，把前置一层层展开，再一起装。
 *
 * 为什么之前不做（见 docs/67 的「装模组链路」）：Modrinth 的依赖只给 project_id，
 * 要再查一次才知道它是什么、该选哪个版本，而猜错版本装一堆不兼容的库比不装更糟。
 * 这里把那两次查询做成确定的流程，并且**每一步失败都如实记下来**：
 * 查不到、没适配版本、已装过，分别有不同说法，不会汇总成一句「装完了」。
 *
 * 三条硬边界，都是为了不把界面卡死：
 * 1. 按 slug 去重 —— 同一个库被十几个模组依赖是常态，不能重复下载。
 * 2. [MAX_DEPTH] 层封顶 —— 依赖成环时（A 要 B、B 要 A）必须有停下的地方。
 * 3. [MAX_MODS] 个封顶 —— 有些整合包式模组能牵出上百个前置。
 */
object ModDependencyResolver {

    /** 依赖树最多展开多少层。正常模组两三层就到底了。 */
    const val MAX_DEPTH = 8

    /** 一次最多装多少个模组（含根）。 */
    const val MAX_MODS = 64

    /** 一次最多列多少个可选依赖。它们不下载，但每个都要查一次版本，同样得封顶。 */
    const val MAX_OPTIONAL = 24

    /**
     * 项目名只是提示用的附属信息：查不到退回 id，取消要原样上抛。
     *
     * 生产实现（[ModrinthDependencySource]）在取消时直接抛 `CancellationException`，
     * 这里重建只兜底返回 [Outcome.Cancelled] 的实现；文案统一取本地化取消条目，
     * 不再用英文短串。
     */
    private suspend fun ModDependencySource.projectsOrEmpty(
        ids: List<String>,
        strings: UiStrings = UiStringsZhCn,
    ): Map<String, ModProject> =
        when (val found = projects(ids)) {
            is Outcome.Ok -> found.value
            is Outcome.Failed -> emptyMap()
            Outcome.Cancelled -> throw CancellationException(strings.modrinthRequestCancelled)
        }

    /**
     * 展开依赖树。只查询、不下载、不写盘，所以可以先给用户看计划再决定装不装。
     *
     * [installedProjectIds] 是实例里已经装了的 project_id：命中就跳过，避免同一份库
     * 在 mods/ 里躺两份（Forge 会因此报 duplicate mods 直接起不来）。
     */
    suspend fun solve(
        roots: List<DependencyRoot>,
        installedProjectIds: Set<String> = emptySet(),
        source: ModDependencySource,
        onStep: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
    ): DependencyPlan {
        val plan = mutableListOf<PlannedMod>()
        val skipped = mutableListOf<SkippedDependency>()
        val warnings = mutableListOf<String>()
        val indexBySlug = mutableMapOf<String, Int>()
        val queue = ArrayDeque<Request>()
        // 可选依赖单独排队：等必需树全部展开完再查，这样「它是不是已经在必需树里了」才判断得准
        val optionalQueue = ArrayDeque<Request>()

        for (root in roots) {
            val key = root.slug.lowercase()
            if (!indexBySlug.containsKey(key)) {
                indexBySlug[key] = plan.size
                plan += PlannedMod(
                    projectId = root.projectId.orEmpty(),
                    slug = root.slug,
                    title = root.title,
                    file = root.file,
                    depth = 0,
                )
            }
            for (depId in root.file.requiredDependencies) {
                queue += Request(depId, root.title, 1)
            }
            for (depId in root.file.optionalDependencies) {
                optionalQueue += Request(depId, root.title, 1)
            }
        }

        var rounds = 0
        while (queue.isNotEmpty()) {
            if (plan.size >= MAX_MODS) {
                warnings += strings.modsDepTooManyShown(MAX_MODS, plan.size)
                break
            }
            // 每轮处理一层：这样子变宽也不会因为成环无限循环
            if (++rounds > MAX_MODS * 4) {
                warnings += strings.modsDepCycle()
                break
            }
            val level = queue.toList()
            queue.clear()
            val ids = level.map { it.projectId }.distinct()
            onStep(strings.modsDepParsingRequired(ids.size))
            val projects = source.projectsOrEmpty(ids, strings)

            for (request in level) {
                if (plan.size >= MAX_MODS) {
                    warnings += strings.modsDepTooManyRest(MAX_MODS)
                    break
                }
                val project = projects[request.projectId]
                // 查不到项目时退回用 project_id 当 slug：Modrinth 的 /project/{id}/version 也认
                val slug = project?.slug?.takeIf { it.isNotBlank() } ?: request.projectId
                val title = project?.title?.takeIf { it.isNotBlank() } ?: slug
                val key = slug.lowercase()

                val existing = indexBySlug[key]
                if (existing != null) {
                    // 已经排进计划：只把「谁还需要它」补上，依赖不再重复展开
                    val planned = plan[existing]
                    if (request.requiredBy.isNotBlank() && request.requiredBy !in planned.requiredBy) {
                        plan[existing] = planned.copy(requiredBy = planned.requiredBy + request.requiredBy)
                    }
                    continue
                }
                if (request.projectId in installedProjectIds) {
                    skipped += SkippedDependency(
                        request.projectId, title, strings.modsDepAlreadyInstalled(), request.requiredBy,
                    )
                    continue
                }
                if (request.depth > MAX_DEPTH) {
                    warnings += strings.modsDepTooDeep(title, MAX_DEPTH)
                    continue
                }

                val versions: List<ModVersionFile> = when (val found = source.versionsOf(slug)) {
                    is Outcome.Ok -> found.value
                    is Outcome.Failed -> {
                        skipped += SkippedDependency(
                            request.projectId, title,
                            strings.modsDepVersionLookupFailed(found.reason.message.ifBlank { strings.modsDepNetworkError() }), request.requiredBy,
                        )
                        continue
                    }
                    Outcome.Cancelled -> throw CancellationException(strings.modrinthRequestCancelled)
                }
                val file = ModrinthMeta.pickBest(versions)
                if (file == null) {
                    skipped += SkippedDependency(
                        request.projectId, title, strings.modsDepNoMatchingFile(), request.requiredBy,
                    )
                    continue
                }

                indexBySlug[key] = plan.size
                plan += PlannedMod(
                    projectId = request.projectId,
                    slug = slug,
                    title = title,
                    file = file,
                    depth = request.depth,
                    requiredBy = listOf(request.requiredBy).filter { it.isNotBlank() },
                )
                for (depId in file.requiredDependencies) {
                    queue += Request(depId, title, request.depth + 1)
                }
                // 可选依赖不再往下展开：作者的「可选」通常只挂在自己的直接关系上，
                // 递归下去会把整张图都拖进来，那等于把「可选」当「必需」用。
                for (depId in file.optionalDependencies) {
                    optionalQueue += Request(depId, title, request.depth + 1)
                }
            }
        }

        val optional = resolveOptional(
            requests = optionalQueue.map { it.projectId to it.requiredBy },
            plannedSlugs = indexBySlug.keys,
            installedProjectIds = installedProjectIds,
            source = source,
            onStep = onStep,
            strings = strings,
        )
        val blocking = resolveBlocking(
            mods = plan,
            installedProjectIds = installedProjectIds,
            source = source,
            onStep = onStep,
            strings = strings,
        )
        val embedded = resolveEmbedded(
            mods = plan,
            installedProjectIds = installedProjectIds,
            source = source,
            onStep = onStep,
            strings = strings,
        )
        return DependencyPlan(
            mods = plan,
            skipped = skipped,
            warnings = warnings,
            optional = optional,
            blocking = blocking,
            embedded = embedded,
        )
    }

    /**
     * 把「作者声明不能共存」的 project_id 收集成提示项。
     *
     * 与可选依赖的三点不同：不为它挑文件（**不能**装）、不查它的版本（只查名字），
     * 也绝不因为它而放弃展开 —— 声明来自计划里每个模组，顺便查一次名字就够了。
     *
     * 查名字失败只让标题退回 project_id：这条提示的价值在于「有这么一对会打架」，
     * 名字好不好看是次要的。
     */
    private suspend fun resolveBlocking(
        mods: List<PlannedMod>,
        installedProjectIds: Set<String>,
        source: ModDependencySource,
        onStep: (String) -> Unit,
        strings: UiStrings,
    ): List<BlockingDependency> {
        val declaredBy = LinkedHashMap<String, MutableList<String>>()
        for (mod in mods) {
            for (otherId in mod.file.incompatibleDependencies) {
                val id = otherId.trim()
                // 自己声明和自己不兼容是作者填错了，不该占用户的眼球
                if (id.isBlank() || id == mod.projectId) continue
                val names = declaredBy.getOrPut(id) { mutableListOf() }
                if (mod.title.isNotBlank() && mod.title !in names) names += mod.title
            }
        }
        if (declaredBy.isEmpty()) return emptyList()
        val ids = declaredBy.keys.toList()
        onStep(strings.modsDepCheckingBlocking(ids.size))
        val projects = source.projectsOrEmpty(ids, strings)
        val plannedIds = mods.mapNotNull { it.projectId.takeIf { id -> id.isNotBlank() } }.toSet()
        val result = ids.map { id ->
            val project = projects[id]
            BlockingDependency(
                projectId = id,
                title = project?.title?.takeIf { it.isNotBlank() }
                    ?: project?.slug?.takeIf { it.isNotBlank() }
                    ?: id,
                declaredBy = declaredBy.getValue(id).toList(),
                present = id in installedProjectIds,
                planned = id in plannedIds,
            )
        }
        // 已经装着的排最前（真要出事），其次是这次也会装的，其余按名字排
        return result.sortedWith(
            compareByDescending<BlockingDependency> { it.present }
                .thenByDescending { it.planned }
                .thenBy { it.title.lowercase() },
        )
    }

    /**
     * 单独把一串「作者建议一起装」的 project_id 变成提示项。
     *
     * 给「这个模组没有必需前置、只标了可选依赖」那条路用：此时 [solve] 里没有根可展开，
     * 但用户仍然该看到「作者建议一起装 Sodium」。
     */
    suspend fun suggestOptional(
        rootTitle: String,
        projectIds: List<String>,
        source: ModDependencySource,
        installedProjectIds: Set<String> = emptySet(),
        plannedSlugs: Set<String> = emptySet(),
        onStep: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
    ): List<OptionalDependency> = resolveOptional(
        requests = projectIds.map { it to rootTitle },
        plannedSlugs = plannedSlugs,
        installedProjectIds = installedProjectIds,
        source = source,
        onStep = onStep,
        strings = strings,
    )

    /**
     * 只看一个模组自己的依赖声明，不往下展开。
     *
     * 「这个模组没有必需前置」那条路用它：装了 Sodium 这种自给自足的模组时，用户仍然该看到
     * 作者标的三件套 —— 建议一起装的、打包在 jar 里的、以及「别和那个一起用」。
     * 以前这条路过早 return，四类里只剩「没有前置」一句话。
     *
     * 返回的计划里 [DependencyPlan.mods] 恒为空：没有要装的东西，只有提示。
     */
    /**
     * 从一个「用户已经装好的模组」出发，把四类依赖一次查齐。
     *
     * 为什么要这一个入口：桌面和安卓都要在装完之后摆同一张卡片，两边各自拼一遍
     * 「有必需前置就走 solve、没有就走 inspectRoot」的话，迟早有一边忘了补 requiredBy
     * 或者漏掉某一类。规则放在核心层，端上只负责画。
     *
     * 四类全空是最常见的情况（Sodium 这类自给自足的模组），直接返回空计划，不跑网络。
     */
    suspend fun planFor(
        root: ModVersionFile,
        title: String,
        source: ModDependencySource,
        installedProjectIds: Set<String>,
        onStep: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
    ): DependencyPlan {
        val nothingToSay = root.requiredDependencies.isEmpty() &&
            root.optionalDependencies.isEmpty() &&
            root.incompatibleDependencies.isEmpty() &&
            root.embeddedDependencies.isEmpty()
        if (nothingToSay) return DependencyPlan(mods = emptyList())

        if (root.requiredDependencies.isEmpty()) {
            // 没有必需前置：只剩可选 / 不兼容 / 已内置三类提示，「一次装齐」不会出现
            return inspectRoot(root, title, source, installedProjectIds, onStep, strings)
        }
        val (roots, skippedRoots) = rootsOf(root.requiredDependencies, source, onStep, strings)
        val solved = solve(roots, installedProjectIds, source, onStep, strings)
        // rootsOf 只拿得到一串 project_id，不知道是哪个模组报出来的，这里补上名字，
        // 卡片上才不会只显示一串包名
        return solved.copy(
            mods = solved.mods.map { mod ->
                if (mod.depth == 0) mod.copy(requiredBy = listOf(title)) else mod
            },
            skipped = skippedRoots.map {
                if (it.requiredBy.isBlank()) it.copy(requiredBy = title) else it
            } + solved.skipped,
            optional = solved.optional.map {
                if (it.suggestedBy.isBlank()) it.copy(suggestedBy = title) else it
            },
            blocking = solved.blocking.map {
                if (it.declaredBy.isEmpty()) it.copy(declaredBy = listOf(title)) else it
            },
            embedded = solved.embedded.map {
                if (it.bundledBy.isEmpty()) it.copy(bundledBy = listOf(title)) else it
            },
        )
    }

    suspend fun inspectRoot(
        root: ModVersionFile,
        title: String,
        source: ModDependencySource,
        installedProjectIds: Set<String> = emptySet(),
        onStep: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
    ): DependencyPlan {
        val rootMod = PlannedMod(
            projectId = "",
            slug = root.projectSlug,
            title = title,
            file = root,
            depth = 0,
        )
        return DependencyPlan(
            mods = emptyList(),
            optional = suggestOptional(
                rootTitle = title,
                projectIds = root.optionalDependencies,
                source = source,
                installedProjectIds = installedProjectIds,
                onStep = { onStep(it) },
                strings = strings,
            ),
            blocking = resolveBlocking(listOf(rootMod), installedProjectIds, source, onStep, strings),
            embedded = resolveEmbedded(listOf(rootMod), installedProjectIds, source, onStep, strings),
        )
    }

    /**
     * 把可选依赖换成「挑好文件的提示项」。
     *
     * 三条不做的事，都是为了不让「可选」变成负担：不递归展开它的前置、查不到就静默略过
     * （可选依赖本来就可以不装，没必要占「跳过」的眼球）、已经装了的也不再提。
     */
    private suspend fun resolveOptional(
        requests: List<Pair<String, String>>,
        plannedSlugs: Set<String>,
        installedProjectIds: Set<String>,
        source: ModDependencySource,
        onStep: (String) -> Unit,
        strings: UiStrings,
    ): List<OptionalDependency> {
        if (requests.isEmpty()) return emptyList()
        // 同一个可选依赖可能被十几个模组建议，只查一次
        val picked = requests
            .filter { it.first.isNotBlank() }
            .distinctBy { it.first }
            .take(MAX_OPTIONAL)
        if (picked.isEmpty()) return emptyList()
        val ids = picked.map { it.first }.distinct()
        onStep(strings.modsDepParsingOptional(ids.size))
        val projects = source.projectsOrEmpty(ids, strings)
        val result = mutableListOf<OptionalDependency>()
        for ((projectId, suggestedBy) in picked) {
            if (projectId in installedProjectIds) continue
            val project = projects[projectId]
            val slug = project?.slug?.takeIf { it.isNotBlank() } ?: projectId
            // 必需树里已经有了：再列一遍等于让用户以为还缺东西
            if (slug.lowercase() in plannedSlugs) continue
            if (result.any { it.slug.equals(slug, ignoreCase = true) }) continue
            val versions: List<ModVersionFile> = when (val found = source.versionsOf(slug)) {
                is Outcome.Ok -> found.value
                is Outcome.Failed -> continue
                Outcome.Cancelled -> throw CancellationException(strings.modrinthRequestCancelled)
            }
            val file = ModrinthMeta.pickBest(versions) ?: continue
            result += OptionalDependency(
                projectId = projectId,
                slug = slug,
                title = project?.title?.takeIf { it.isNotBlank() } ?: slug,
                file = file,
                suggestedBy = suggestedBy,
            )
        }
        return result
    }

    /**
     * 收集「已经跟着模组一起来的库」。
     *
     * 只提示、不装、也不算缺。两种情形的说法不同：计划里没它 —— 告诉用户「不用另装」；
     * 实例里已经单独装了一份 —— 提醒「包里也有，可能重复」。后者才是真问题，
     * 所以排在前面。
     *
     * 已经在必需树里排上的不再列：那种情况用户已经要装它了，再写一句「它已经内置」
     * 只会让人以为冲突。
     */
    private suspend fun resolveEmbedded(
        mods: List<PlannedMod>,
        installedProjectIds: Set<String>,
        source: ModDependencySource,
        onStep: (String) -> Unit,
        strings: UiStrings,
    ): List<EmbeddedDependency> {
        val plannedIds = mods.mapNotNull { it.projectId.takeIf { id -> id.isNotBlank() } }.toSet()
        val plannedSlugs = mods.map { it.slug.lowercase() }.toSet()
        val bundledBy = LinkedHashMap<String, MutableList<String>>()
        for (mod in mods) {
            for (otherId in mod.file.embeddedDependencies) {
                val id = otherId.trim()
                if (id.isBlank() || id == mod.projectId) continue
                if (id in plannedIds) continue
                val names = bundledBy.getOrPut(id) { mutableListOf() }
                if (mod.title.isNotBlank() && mod.title !in names) names += mod.title
            }
        }
        if (bundledBy.isEmpty()) return emptyList()
        val ids = bundledBy.keys.toList()
        onStep(strings.modsDepCheckingEmbedded(ids.size))
        val projects = source.projectsOrEmpty(ids, strings)
        val result = ids.mapNotNull { id ->
            val project = projects[id]
            val slug = project?.slug?.takeIf { it.isNotBlank() }.orEmpty()
            if (slug.isNotBlank() && slug.lowercase() in plannedSlugs) return@mapNotNull null
            EmbeddedDependency(
                projectId = id,
                title = project?.title?.takeIf { it.isNotBlank() }
                    ?: slug.takeIf { it.isNotBlank() }
                    ?: id,
                bundledBy = bundledBy.getValue(id).toList(),
                present = id in installedProjectIds,
            )
        }
        return result.sortedWith(
            compareByDescending<EmbeddedDependency> { it.present }
                .thenBy { it.title.lowercase() },
        )
    }

    private data class Request(val projectId: String, val requiredBy: String, val depth: Int)

    /**
     * 把一串 project_id 变成可以直接喂给 [solve] 的根。
     *
     * 「装完发现还缺前置」那条路只拿得到 project_id（Modrinth 的依赖表就是这么给的），
     * 而展开依赖树需要每个根都已经挑好文件。这一步就把缺的查询补上：id → slug/标题 → 版本 → 最佳文件。
     *
     * 返回第二项是这一步就排不进来的：查版本失败、或者没有适配当前版本+加载器的文件。
     * 它们和树里被跳过的依赖合并后一起显示，用户才知道「为什么点了装齐还是没齐」。
     */
    suspend fun rootsOf(
        projectIds: List<String>,
        source: ModDependencySource,
        onStep: (String) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
    ): Pair<List<DependencyRoot>, List<SkippedDependency>> {
        val ids = projectIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return emptyList<DependencyRoot>() to emptyList()
        onStep(strings.modsDepQueryingMods(ids.size))
        val projects = source.projectsOrEmpty(ids, strings)
        val roots = mutableListOf<DependencyRoot>()
        val skipped = mutableListOf<SkippedDependency>()
        for (id in ids) {
            val project = projects[id]
            // 查不到项目时退回用 project_id 当 slug：Modrinth 的 /project/{id}/version 也认
            val slug = project?.slug?.takeIf { it.isNotBlank() } ?: id
            val title = project?.title?.takeIf { it.isNotBlank() } ?: slug
            val versions: List<ModVersionFile> = when (val found = source.versionsOf(slug)) {
                is Outcome.Ok -> found.value
                is Outcome.Failed -> {
                    skipped += SkippedDependency(id, title, strings.modsDepVersionLookupFailed(found.reason.message.ifBlank { strings.modsDepNetworkError() }))
                    continue
                }
                Outcome.Cancelled -> throw CancellationException(strings.modrinthRequestCancelled)
            }
            val file = ModrinthMeta.pickBest(versions)
            if (file == null) {
                skipped += SkippedDependency(id, title, strings.modsDepNoMatchingFile())
                continue
            }
            roots += DependencyRoot(
                projectId = project?.projectId?.takeIf { it.isNotBlank() } ?: id,
                slug = slug,
                title = title,
                file = file,
            )
        }
        return roots to skipped
    }

    /**
     * 按计划顺序下载安装。
     *
     * 单个失败不中断整棵树：一个前置的版本被作者撤了，不该让其余九个白装。
     * 全部结果都返回给界面，谁成功谁失败由界面如实显示。
     *
     * [installOne] 默认就是真的下载。做成参数是为了单测能验证「第 2 个失败时第 3 个还装」，
     * 而不用为了一个失败分支去搭桩服务器。
     */
    suspend fun install(
        gameDir: FsPath,
        plan: DependencyPlan,
        onStep: (String) -> Unit = {},
        onProgress: (ModInstallProgress) -> Unit = {},
        strings: UiStrings = UiStringsZhCn,
        preferences: DownloadPreferences = DownloadPreferences(),
        installOne: suspend (PlannedMod) -> Unit = { mod ->
            installOneFile(gameDir, mod.file, onProgress, strings, preferences)
        },
    ): DependencyInstallOutcome {
        val installed = mutableListOf<PlannedMod>()
        val failed = mutableListOf<FailedMod>()
        for ((index, mod) in plan.mods.withIndex()) {
            onStep(strings.modsDepInstalling(mod.title, index + 1, plan.mods.size))
            try {
                installOne(mod)
                installed += mod
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed += FailedMod(mod, e.message ?: e::class.simpleName ?: strings.modsDepUnknownReason())
            }
        }
        return DependencyInstallOutcome(plan = plan, installed = installed, failed = failed)
    }

    /** 默认的「装一个」：走契约安装器，失败原因翻回异常，好让外层逐个记账。 */
    private suspend fun installOneFile(
        gameDir: FsPath,
        file: ModVersionFile,
        onProgress: (ModInstallProgress) -> Unit,
        strings: UiStrings,
        preferences: DownloadPreferences = DownloadPreferences(),
    ) {
        when (val done = ModInstallFlow(preferences = preferences).installFile(GameDir(gameDir.text), file, onProgress)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> throw IOException(done.reason.message)
            Outcome.Cancelled -> throw CancellationException(strings.modsInstallCancelled(file.fileName))
        }
    }

    /**
     * 实例里已经装了哪些模组（按 Modrinth 的 project_id 算）。
     *
     * 为什么不用 jar 里的 modId：modId 与 Modrinth 的项目不是一回事（很多模组的 modId
     * 跟 slug 完全不同），拿它去比对依赖表的 project_id 必然对不上。sha1 反查才是 Modrinth
     * 自己给的主键。
     *
     * 网络失败返回空集合而不是抛：算不出「已装什么」只会导致多装一份，不该让整个安装失败。
     * 取消不是网络失败：算哈希或反查被取消时原样上抛，不能冒充「一个都没装」。
     */
    suspend fun installedProjectIds(modsDir: FsPath, strings: UiStrings = UiStringsZhCn): Set<String> = withContext(Dispatchers.IO) {
        val jars = LocalFiles.childrenOrEmpty(modsDir)
            .filter { LocalFiles.isFile(it) && it.name.endsWith(".jar", ignoreCase = true) }
        if (jars.isEmpty()) return@withContext emptySet()
        installedProjectIdsFor(
            jars = jars,
            hashAll = { ModUpdateChecker.hashAll(it, strings) },
            postJson = { url, body -> ModrinthHttp.postJson(url, body, strings) },
        )
    }

    /** 拆分出来只为了单测能稳定让哈希与反查分别取消，正常调用走 [installedProjectIds]。 */
    internal suspend fun installedProjectIdsFor(
        jars: List<FsPath>,
        hashAll: suspend (List<FsPath>) -> List<LocalModFile>,
        postJson: suspend (String, String) -> String,
    ): Set<String> {
        val locals = try {
            hashAll(jars)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        if (locals.isEmpty()) return emptySet()
        val ids = mutableSetOf<String>()
        for (batch in ModUpdateChecker.batches(locals)) {
            val body = try {
                postJson(
                    ModrinthMeta.versionFilesUrl(),
                    ModUpdateChecker.versionFilesBody(batch.map { it.sha1 }),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                continue
            }
            ModrinthMeta.parseVersionFiles(body).getOrNull()?.values?.forEach { ids += it.projectId }
        }
        return ids
    }
}
