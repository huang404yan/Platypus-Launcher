package io.github.huang404yan.platypus.core.engine.modpack

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.platform.http.JvmHttp

/**
 * 远程整合包平台上「一个可选版本」的统一形状。
 *
 * FTB 与 Technic 的版本清单长得完全不一样：前者是带 `targets` 数组的版本对象，后者是一串
 * build 字符串加单独的 minecraft / forge 字段。但界面要做的判断是同一件 —— 列出来、让人挑
 * 一个、按它去装。所以两个客户端各自解析完都折成这个类型，界面只认一种。
 *
 * 这里刻意不放下载地址与文件清单：那两样要等「确定要装」之后再单独拉一次，否则一个包里
 * 上百个文件的信息会跟着搜索结果一起在内存里堆着。
 */
data class ModpackRemoteVersion(
    /** 平台内部的版本 id（FTB 是数字，Technic 是 build 名字）。拉清单时要原样带回去。 */
    val id: String,
    /** 给人看的版本名，直接显示在列表里。 */
    val name: String,
    /** 对应的游戏版本，如 1.20.1；拿不到时是空串。 */
    val gameVersion: String,
    val loader: LoaderKind = LoaderKind.VANILLA,
    val loaderVersion: String? = null,
    /** 发布时间（毫秒）。0 表示平台没给。 */
    val released: Long = 0L,
    /** 平台自己标的「推荐版本」。 */
    val recommended: Boolean = false,
) {
    /** 一行描述，给版本下拉列表用；缺的部分自动省掉，不留空括号。 */
    val summary: String
        get() {
            val parts = mutableListOf<String>()
            if (gameVersion.isNotBlank()) parts += gameVersion
            val loaders = when (loader) {
                LoaderKind.VANILLA -> ""
                LoaderKind.FORGE -> "Forge"
                LoaderKind.NEOFORGE -> "NeoForge"
                LoaderKind.FABRIC -> "Fabric"
                LoaderKind.QUILT -> "Quilt"
                // Legacy Fabric 与 LiteLoader 都写全名：短名 "Fabric" 会被读成主线，
                // 而这两者的包与主线 Fabric 的包互相不通用。
                LoaderKind.LEGACY_FABRIC -> "Legacy Fabric"
                LoaderKind.LITELOADER -> "LiteLoader"
                LoaderKind.OPTIFINE -> "OptiFine"
                LoaderKind.OTHER -> ""
            }
            if (loaders.isNotEmpty()) {
                parts += if (loaderVersion.isNullOrBlank()) loaders else loaders + " " + loaderVersion
            }
            return parts.joinToString(" + ")
        }
}

/**
 * 两个远程整合包平台共用的取数动作。
 *
 * 为什么单独抽出来：FTB 与 Technic 都要「发一次 GET、非 2xx 说人话、连不上说人话、取消往上
 * 冒」，各写一遍必然有一处把取消折成失败（那样点「停止」会变成一条红色错误）。这里也顺手
 * 收住「空壳包没填镜像根」这一种情况 —— 那时 [Endpoints] 给出的地址是空串，拿它去连没有
 * 意义，直接说清楚要让用户填什么。
 *
 * 与 [ModpackBrowser] 的关系：那个是 Modrinth 的入口，形状一样但历史更早、调用方更多，
 * 暂不动它；新写的两个平台走这里。
 */
internal object ModpackFetch {

    private val http: Http = JvmHttp()

    /**
     * GET 一段 JSON 文本。
     *
     * @param stage 出错时报告「哪一步」失败；语言无关的短名，界面按 [FailureReason.stage] 自己出文字
     * @param url 完整地址；空串表示空壳包没配镜像根
     */
    suspend fun text(stage: String, url: String, strings: UiStrings): Outcome<String> {
        if (url.isBlank()) {
            return Outcome.Failed(
                FailureReason(stage = stage, message = Endpoints.SHELL_HINT, hint = null),
            )
        }
        val response = when (val outcome = http.execute(
            HttpRequest(
                url = url,
                method = HttpMethod.GET,
                headers = mapOf("Accept" to "application/json"),
            ),
        )) {
            is Outcome.Ok -> outcome.value
            is Outcome.Failed -> return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = outcome.reason.message,
                    cause = outcome.reason.cause,
                    hint = strings.modpackFetchHintNetwork,
                ),
            )
            // 取消不是失败：用户点了停止，界面该显示「已取消」而不是一条错误。
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        if (!response.ok) {
            return Outcome.Failed(
                FailureReason(
                    stage = stage,
                    message = strings.modpackFetchHttpStatus(response.status, url),
                    hint = strings.modpackFetchHintNetwork,
                ),
            )
        }
        return Outcome.Ok(response.text)
    }
}
