package io.github.huang404yan.platypus.core.contract.mod

/**
 * 搜索/浏览里的一条模组。
 *
 * 从 `core/mods/ModrinthMeta.kt` 搬过来，字段与语义一个没改：这是**跨层**要传的值，
 * 界面、依赖求解、安装器都要读它，所以它属于契约，不属于某一个来源的实现。
 * 原位置留了 typealias，老调用点一行都不用动。
 */
data class ModProject(
    val slug: String,
    val title: String,
    val description: String = "",
    val author: String? = null,
    val downloads: Long = 0L,
    val projectId: String = "",
    /**
     * 项目图标的地址。
     *
     * 列表里光有几行字很难一眼认出是哪个模组 —— 官网那种方图标列表之所以好扫，
     * 靠的就是这张图。空串表示项目没上传图标（Modrinth 允许），界面上画占位。
     */
    val iconUrl: String = "",
) {
    /** 界面上「250,402,653 次下载」这种。 */
    val downloadsLabel: String get() = formatCount(downloads)
}

/**
 * 某个模组针对一个游戏版本的一个具体文件。
 *
 * 三个依赖表分开存是刻意的，不要合并成一个 `dependencies`：
 * 必装的要自动展开，可选的只提示，不兼容的要提前拦 —— 混在一起就得在每个调用点
 * 重新按类型过滤一遍，而那正是「加一处忘一处」的起点。
 */
data class ModVersionFile(
    val projectSlug: String,
    val versionNumber: String,
    val fileName: String,
    val url: String,
    val sha1: String? = null,
    val size: Long = -1L,
    val releaseType: String = "release",
    /** 依赖的其它 project_id —— 只用于提示「还要装前置」，不自动装。 */
    val requiredDependencies: List<String> = emptyList(),
    /**
     * 作者声明「不能和这些一起用」的 project_id。
     *
     * Modrinth 的 dependency_type 有四类：required / optional / incompatible / embedded。
     * incompatible 一直被丢掉，于是「两个渲染优化写同一个类、装完直接崩」这种最常见的
     * 冲突只能靠用户进游戏撞。现在留一份，装之前与装之后都能拿来对。
     */
    val incompatibleDependencies: List<String> = emptyList(),
    /**
     * 作者标成「可选」的 project_id。
     *
     * 和 [requiredDependencies] 分开放，不合并：可选依赖不装也能启动，所以既不自动装，
     * 也不该混进「前置都装齐了」的判断里 —— 混进去会让一次装齐多下一堆用不到的库。
     * 它只用于在依赖树卡片里单独写一句「作者建议一起装 X」。
     */
    val optionalDependencies: List<String> = emptyList(),
    /**
     * 作者标成「内置」的 project_id —— 这个模组的 jar 里已经打包了那些库。
     *
     * 以前这一类被直接丢掉，后果是用户看到某个库「缺了」就手动补装一份，结果两份同名的
     * 类在 classpath 上打架。第四类有了位置，卡片才能写清「这些不用另装」。
     */
    val embeddedDependencies: List<String> = emptyList(),
)

/**
 * 下载量写成「2.5 亿」这种。
 *
 * 放在契约里而不是某个来源对象上：它是 [ModProject] 派生属性要用的纯函数，
 * 而契约不许 import 实现（原来这行是 `ModrinthMeta.formatCount`，等于契约依赖了 engine）。
 */
internal fun formatCount(value: Long): String = when {
    value >= 100_000_000L -> trimZero(value / 10_000_000L / 10.0) + " 亿"
    value >= 10_000L -> trimZero(value / 1_000L / 10.0) + " 万"
    else -> value.toString()
}

private fun trimZero(value: Double): String {
    val rounded = (value * 10).toLong() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}
