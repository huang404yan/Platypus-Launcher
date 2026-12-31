package io.github.huang404yan.platypus.core.engine.loader

/** 各家 loader 清单共用的预发布标记；版本号形如 0.24.0 与 0.20.0-beta.9。 */
private val PreReleaseMarks = listOf("-beta", "-alpha", "-rc", "-pre", "-snapshot")

/**
 * 版本号是不是正式版：不含预发布标记就算。Fabric / Legacy Fabric 的清单只给
 * 当前推荐版标 stable（2026-12-31 实测 Fabric 255 条里仅 1 条），历史正式版
 * 全是 false，拿它筛「只看稳定版」等于只剩最新版 —— 稳定与否按版本号判。
 */
fun isStableLoaderRelease(version: String): Boolean {
    val lower = version.trim().lowercase()
    if (lower.isEmpty()) return false
    return PreReleaseMarks.none { lower.contains(it) }
}
