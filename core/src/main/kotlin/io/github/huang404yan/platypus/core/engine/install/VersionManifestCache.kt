package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseVersionManifest
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 从缓存里读出来的清单，连同它是哪一刻存下来的。 */
data class CachedManifest(
    val manifest: VersionManifest,
    /** 缓存文件的修改时刻（毫秒）；读不出来时是 0。 */
    val savedAtMillis: Long,
)

/**
 * 版本清单的本地副本。
 *
 * 存的是接口原样的 JSON 文本，不是解析后的对象：解析规则以后要是改了（比如清单多一种字段、
 * 或者我们换了序列化库），手里有原文就能重新解析一遍，存成对象就只能等用户联网。
 *
 * 读取失败一律当作「没有缓存」，不抛异常：缓存是省事用的，坏了不该挡住正常安装。
 */
object VersionManifestCache {

    /** 缓存文件写坏时给用户看的一句话。 */
    const val STAGE_READ: String = "读版本清单缓存"

    /**
     * 读缓存；文件不存在、读不出、解析不了都返回 null。
     *
     * 这里不区分这几种情况，因为对调用方来说它们的结果一样：只能回去走网络。
     */
    fun read(file: FsPath): CachedManifest? {
        val text = when (val outcome = LocalFiles.readText(file)) {
            is Outcome.Ok -> outcome.value
            is Outcome.Failed, is Outcome.Cancelled -> return null
        }
        if (text.isBlank()) return null
        val manifest = runCatching { parseVersionManifest(text) }.getOrNull() ?: return null
        // 空清单和没有缓存一样没用，还容易让界面显示一个空列表，当成真的一共有零个版本。
        if (manifest.versions.isEmpty()) return null
        return CachedManifest(manifest, LocalFiles.lastModifiedOrZero(file))
    }

    /**
     * 退到缓存时给用户看的一句话。
     *
     * 只陈述两件可复核的事：网没通、用的是哪一批版本。不给建议——用户此刻要的是
     * 「能不能继续装」，而列表就在屏幕上，他看得见。
     */
    fun cachedManifestHint(savedAtMillis: Long): String =
        "联不上版本服务器，用的是本地缓存的版本列表（更新于 " + timeText(savedAtMillis) + "）。"

    /**
     * 存盘时刻转成人看得懂的写法；读不出时刻时只说是缓存的，不编一个时间。
     *
     * 按本机时区拆，与界面上其它几处「上次什么时候」的写法一致（精确到分钟，
     * 秒对用户没有意义）。
     */
    private fun timeText(millis: Long): String {
        if (millis <= 0L) return "上次联网时"
        return STAMP.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
    }

    private val STAMP: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)

    /** 把清单原文写进缓存。写失败不影响调用方继续用刚拿到的清单。 */
    fun write(file: FsPath, text: String): Outcome<Unit> {
        if (text.isBlank()) return Outcome.Ok(Unit)
        return LocalFiles.writeAtomically(file, text.toByteArray(Charsets.UTF_8))
    }
}
