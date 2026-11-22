package io.github.huang404yan.platypus.core.contract.mod

import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.contract.Outcome

/**
 * 一次搜索的条件。
 *
 * 做成一个对象而不是六个参数：现在 `ModInstaller.search` 收四个、`ModrinthMeta.searchUrl`
 * 收六个，界面里每加一个筛选条件就要顺着三层改签名。有了这个类，加条件是改这里 +
 * 改一个构造点。
 *
 * @param text 关键词。空白串表示不带关键词（浏览某个加载器的全部模组）。
 * @param gameVersion 只要适配这个游戏版本的；null = 不限版本。
 * @param loader [LoaderKind.VANILLA] 表示不加加载器条件 —— 原版没有加载器。
 * @param limit 一次最多取几条。默认 20：界面是滚动列表，够翻一阵子又不拖慢首屏。
 * @param offset 从第几条开始。翻页用，不传就是第一页。
 */
data class ModQuery(
    val text: String,
    val gameVersion: String? = null,
    val loader: LoaderKind = LoaderKind.VANILLA,
    val limit: Int = 20,
    val offset: Int = 0,
)

/**
 * 模组从哪来。
 *
 * 现在唯一的实现是 Modrinth。抽成接口不是为了将来接 CurseForge，而是为了让**依赖求解**
 * 能拿到一份假的来源做单测 —— 递归、去重、深度上限这些最容易写错的部分，恰恰不需要
 * 真的联网才能验证。`ModDependencySource` 已经是这个形状了，这里把它提到契约层。
 *
 * 三条实现约束：
 * 1. 失败返回 [Outcome.Failed]，**不要抛异常**。抛了的话调用方必须知道每种异常名字，
 *    而那正是现在 13 个自定义异常各自为政的原因。
 * 2. 取消要让它以 `CancellationException` 冒出去，不要包成 [Outcome.Cancelled] ——
 *    协程的取消信号必须一路向上，包住就等于把「停止」变成「返回一个值」。
 * 3. 不在这里做缓存。缓存是调用方的事，来源只负责如实回答。
 */
interface ModSource {

    /** 按条件搜模组。搜不到是空表，不是失败；网络/解析出问题才是 [Outcome.Failed]。 */
    suspend fun search(query: ModQuery): Outcome<List<ModProject>>

    /** 某个模组在给定版本 + 加载器下的所有文件（新的在前）。 */
    suspend fun versionsOf(
        slug: String,
        gameVersion: String?,
        loader: LoaderKind,
    ): Outcome<List<ModVersionFile>>

    /**
     * 按 project_id 批量换 slug / 标题 / 图标。
     *
     * 依赖表里只有 project_id，要显示成人能认的名字就得来这里换一次。
     * 查不到的 id 不出现在返回的表里 —— 项目被作者删了是常事，不该因此让整次调用失败。
     */
    suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>>
}
