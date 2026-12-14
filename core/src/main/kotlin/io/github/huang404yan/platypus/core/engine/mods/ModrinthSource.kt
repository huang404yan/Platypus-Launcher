package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModProject
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.search.SearchKeywords
import io.github.huang404yan.platypus.core.engine.search.SearchTerm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * [ModSource] 的 Modrinth 实现：拼地址 → 发请求 → 解析 → 翻成 [Outcome]。
 *
 * 这一层只做「翻译」：把底层「抛 IOException」的习惯翻成契约里的三种终态，
 * 其余一概不改 —— 解析仍是 [ModrinthMeta] 的纯函数，请求仍是 [ModrinthHttp.fetchText]。
 * 这样做的用意是让调用方（界面、依赖求解、安装器）只认 [ModSource] 一个类型，
 * 换来源（CurseForge、镜像站、测试用的假数据）时不用碰它们。
 *
 * 为什么把请求函数做成构造参数：依赖求解的单测要能在不联网的情况下走完
 * 「搜不到 → 给一句能读的原因」这条路径。默认值就是真的发请求，所以线上行为不变。
 */
class ModrinthSource(
    private val strings: UiStrings = UiStringsZhCn,
    private val fetchText: suspend (String) -> String = { url -> ModrinthHttp.fetchText(url, strings) },
) : ModSource {

    override suspend fun search(query: ModQuery): Outcome<List<ModProject>> {
        val text = query.text.trim()
        // 空关键词不发请求：Modrinth 那边会把空 query 当成「全部」，翻十几万条没有意义。
        if (text.isEmpty()) return Outcome.Ok(emptyList())
        // 中文在这里换掉，而不是等界面提示：Modrinth 收到中文只会安静地返回空列表，
        // 用户看到的是「转圈之后没搜到」。换成英文再发，中文查询才是一步到位。
        // 返回 null 说明词库里没有这个叫法 —— 那种查询发出去必定为空，干脆不发。
        val word = SearchKeywords.searchWord(text, SearchTerm.Kind.MOD)
            ?: return Outcome.Ok(emptyList())
        val url = ModrinthMeta.searchUrl(
            query = word,
            gameVersion = query.gameVersion,
            loader = query.loader,
            limit = query.limit,
            offset = query.offset,
        )
        return call(STAGE_SEARCH, url) { body ->
            val parsed = ModrinthMeta.parseSearch(body)
            parsed.getOrNull() ?: throw ParseFailure(strings.modrinthSourceSearchParseFailed(parsed.reasonOrNull() ?: strings.modrinthSourceBadResponse))
        }
    }

    override suspend fun versionsOf(
        slug: String,
        gameVersion: String?,
        loader: LoaderKind,
    ): Outcome<List<ModVersionFile>> {
        val clean = slug.trim()
        if (clean.isEmpty()) {
            return Outcome.Failed(FailureReason(stage = STAGE_VERSIONS, message = strings.modrinthSourceNoSlug))
        }
        val url = ModrinthMeta.versionsUrl(clean, gameVersion, loader)
        return call(STAGE_VERSIONS, url) { body ->
            val parsed = ModrinthMeta.parseVersions(body, clean)
            parsed.getOrNull() ?: throw ParseFailure(strings.modrinthSourceVersionsParseFailed(parsed.reasonOrNull() ?: strings.modrinthSourceBadResponse))
        }
    }

    /**
     * 用 project_id 批量换成项目。查不到的 id 直接不出现在结果里，**不算失败** ——
     * 缺依赖清单里常有「作者删了项目」的情况，那不该让整张清单红掉。
     */
    override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> {
        val clean = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) return Outcome.Ok(emptyMap())
        val url = ModrinthMeta.projectsUrl(clean)
        return call(STAGE_PROJECTS, url) { body ->
            val parsed = ModrinthMeta.parseProjects(body)
            parsed.getOrNull() ?: throw ParseFailure(strings.modrinthSourceProjectsParseFailed(parsed.reasonOrNull() ?: strings.modrinthSourceBadResponse))
        }
    }

    /**
     * 所有请求走同一条路：发出去、解析、把各类异常收成 [Outcome.Failed]。
     *
     * 三条规矩都在这一处，改起来只改一处：
     * 1. 地址空 = 空壳包没填镜像（见 [Endpoints.SHELL_HINT]）。这不是网络错误，提示要能指路。
     * 2. 取消必须原样抛出去。它是用户的选择，包成 [Outcome.Cancelled] 会让上层以为「做完了」。
     * 3. 其余异常一律变 [Outcome.Failed]，带阶段名与下一步建议，调用方不必再管异常。
     */
    private suspend fun <T> call(
        stage: String,
        url: String,
        parse: (String) -> T,
    ): Outcome<T> {
        if (url.isBlank()) {
            return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.modrinthSourceNoEndpoint,
                    hint = Endpoints.SHELL_HINT,
                ),
            )
        }
        return try {
            // JvmHttp 自己切到 IO 上，这里不用再包一层 withContext。
            val body = fetchText(url)
            Outcome.Ok(parse(body))
        } catch (e: CancellationException) {
            throw e
        } catch (e: ParseFailure) {
            Outcome.Failed(FailureReason(stage = stage, message = e.message ?: strings.modrinthSourceBadResponse, cause = e))
        } catch (e: IOException) {
            Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = e.message?.takeIf { it.isNotBlank() } ?: strings.modrinthSourceNoNetwork,
                    cause = e,
                    hint = strings.modrinthSourceNetworkHint,
                ),
            )
        } catch (e: Exception) {
            Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = e.message?.takeIf { it.isNotBlank() } ?: (e::class.simpleName ?: strings.installerUnknownError),
                    cause = e,
                ),
            )
        }
    }

    /** 解析失败专用：它带着「给人看的原因」，和 IO 失败分开走，免得把解析错误说成网络问题。 */
    private class ParseFailure(message: String) : Exception(message)

    private companion object {
        const val STAGE_SEARCH = "search"
        const val STAGE_VERSIONS = "versions"
        const val STAGE_PROJECTS = "projects"
    }
}
