package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.engine.loader.LoaderNote

/**
 * 加载器装上去之前，先看它认不认这个游戏版本。
 *
 * 各加载器的 meta 服务对「不支持的游戏版本」不返回一句人话，而是返回 400 + 空数组
 * 或者 404（2026-12-05 逐个实测）。现有的 [VanillaInstaller.fetchText] 只认真 2xx，
 * 非 2xx 一律当作拉取失败，于是用户看到的会是「拉取失败（已尝试 1 个地址）」，
 * 而真正的原因是这个加载器压根没有这个游戏版本 —— 他会去换下载源、换网络，白折腾。
 *
 * 所以这里把已知的支持范围写成一张表，在下载游戏文件之前就拦下来，
 * 让报错说的是「这个版本用不了 Fabric，请改选 Legacy Fabric」，而不是网络问题。
 *
 * **表里的边界是实测的，不是猜的**（2026-12-05，直连各 meta 端点）：
 *
 * | 加载器 | 端点 | 边界 | 依据 |
 * |---|---|---|---|
 * | Fabric | meta.fabricmc.net/v2/versions/game | 最老 1.14 | 1.13.2 返回 400 空数组，1.14 返回 200 共 255 条 |
 * | Legacy Fabric | meta.legacyfabric.net/v2/versions/game | 最新 1.13.2 | 1.13.2 返回 200 共 76 条，1.20.1 返回 400 空数组 |
 * | Quilt | meta.quiltmc.org/v3/versions/game | 最老 1.14.4 | 1.13.2 返回 404，1.14.4 返回 200 共 310 条 |
 * | NeoForge | maven-metadata 归并 | 最老 1.20.2 | 全部 1883 个版本归并出的 23 个 MC 版本里最小的是 1.20.2 |
 *
 * Forge 不判：它覆盖的范围极广且版本号带原版号前缀（`1.20.1-47.2.0`），
 * 而且 [ForgeInstaller] 自己已经会说「没有为这个版本发布」，再加一层只会多一条误报。
 *
 * **认不出版本就放过。** 空字符串、快照号（`24w14a`）、预发布号（`1.20.5-pre1`）
 * 都返回 null 不拦 —— 拦错比漏拦更糟：漏拦只是回到老样子（上游报错），
 * 拦错会把本来能装的情况挡在门外，用户没有任何绕过办法。
 */
object LoaderPreflight {

    /** Fabric 主线在官方 meta 上最老的游戏版本。 */
    const val FABRIC_MIN_GAME: String = "1.14"

    /** Legacy Fabric 在官方 meta 上最新的游戏版本；1.14 起归 Fabric 主线。 */
    const val LEGACY_FABRIC_MAX_GAME: String = "1.13.2"

    /** Quilt 在官方 meta 上最老的游戏版本。 */
    const val QUILT_MIN_GAME: String = "1.14.4"

    /** NeoForge 最老的游戏版本；它是 Forge 在 1.20.2 分家后的新线。 */
    const val NEOFORGE_MIN_GAME: String = "1.20.2"

    /**
     * 按界面上的加载器选择判断；能装返回 null，装不了返回要说的话。
     *
     * 直接吃 [LoaderChoice] 而不是 [LoaderKind]，是因为调用方手上正好是它，
     * 而且它能把「原版」这个选项显式表达出来（[LoaderChoice.Vanilla] 恒返回 null）。
     */
    fun of(choice: LoaderChoice, gameVersion: String): LoaderNote? = when (choice) {
        LoaderChoice.Vanilla -> null
        is LoaderChoice.Fabric -> check(LoaderKind.FABRIC, gameVersion)
        is LoaderChoice.Forge -> null
        is LoaderChoice.NeoForge -> check(LoaderKind.NEOFORGE, gameVersion)
        is LoaderChoice.Quilt -> check(LoaderKind.QUILT, gameVersion)
        is LoaderChoice.LegacyFabric -> check(LoaderKind.LEGACY_FABRIC, gameVersion)
    }

    /** 按加载器种类判断；能装返回 null。没在表里的加载器（原版、LiteLoader 等）恒返回 null。 */
    fun check(kind: LoaderKind, gameVersion: String): LoaderNote? {
        if (gameVersion.isBlank()) return null
        return when (kind) {
            LoaderKind.FABRIC -> {
                val cmp = compareMcVersion(gameVersion, FABRIC_MIN_GAME) ?: return null
                if (cmp >= 0) null else LoaderNote(
                    title = "这个游戏版本用不了 Fabric",
                    reason = "Fabric 的版本清单最老只到 " + FABRIC_MIN_GAME + "，这里是 " +
                        gameVersion + "。官方源对这种请求直接回一个空清单，不是网络问题。",
                    advice = FABRIC_MIN_GAME + " 之前的版本请改选 Legacy Fabric —— " +
                        "它是从 Fabric 分出去、专门给老版本用的那条线。",
                )
            }
            LoaderKind.LEGACY_FABRIC -> {
                val cmp = compareMcVersion(gameVersion, LEGACY_FABRIC_MAX_GAME) ?: return null
                if (cmp <= 0) null else LoaderNote(
                    title = "这个游戏版本用不了 Legacy Fabric",
                    reason = "Legacy Fabric 只服务 " + LEGACY_FABRIC_MAX_GAME +
                        " 及更老的版本，" + FABRIC_MIN_GAME + " 起归 Fabric 主线维护，" +
                        "它那边没有这个版本的清单。",
                    advice = "请改选 Fabric；老版本才需要 Legacy Fabric。",
                )
            }
            LoaderKind.QUILT -> {
                val cmp = compareMcVersion(gameVersion, QUILT_MIN_GAME) ?: return null
                if (cmp >= 0) null else LoaderNote(
                    title = "这个游戏版本用不了 Quilt",
                    reason = "Quilt 的版本清单最老只到 " + QUILT_MIN_GAME + "，这里是 " +
                        gameVersion + "。它的元数据服务对没有的版本回 404。",
                    advice = "换个加载器：1.14 到 1.14.3 之间用 Fabric，再老用 Legacy Fabric。",
                )
            }
            LoaderKind.NEOFORGE -> {
                val cmp = compareMcVersion(gameVersion, NEOFORGE_MIN_GAME) ?: return null
                if (cmp >= 0) null else LoaderNote(
                    title = "这个游戏版本用不了 NeoForge",
                    reason = "NeoForge 是 Forge 在 " + NEOFORGE_MIN_GAME + " 分家之后的新线，" +
                        "没有这个版本之前的任何发布，这里是 " + gameVersion + "。",
                    advice = "1.20.1 及更老请改选 Forge。",
                )
            }
            LoaderKind.VANILLA, LoaderKind.FORGE, LoaderKind.LITELOADER,
            LoaderKind.OPTIFINE, LoaderKind.OTHER -> null
        }
    }

    /**
     * 比两个 Minecraft 版本号，只认 `1.x` 与 `1.x.y` 两种写法。
     *
     * 返回负数表示 a 更老，0 相同，正数 a 更新；任一边认不出来返回 null。
     * 认不出就返回 null 而不是 0：0 表示「一样」，会把「不知道」当成「一样」用，
     * 调用方那边就成了误拦。
     *
     * 不处理快照号与预发布号：它们的排序规则和正式版不是一回事，硬套只会错。
     */
    fun compareMcVersion(a: String, b: String): Int? {
        val left = segments(a) ?: return null
        val right = segments(b) ?: return null
        val size = maxOf(left.size, right.size)
        for (i in 0 until size) {
            val x = left.getOrElse(i) { 0 }
            val y = right.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    /** `1.20.1` → [1, 20, 1]；`1.14` → [1, 14]；别的写法返回 null。 */
    private fun segments(text: String): List<Int>? {
        val trimmed = text.trim()
        if (!trimmed.startsWith("1.")) return null
        val parts = trimmed.split(".")
        if (parts.size != 2 && parts.size != 3) return null
        val numbers = parts.map { it.toIntOrNull() ?: return null }
        // 只认 1.x 与 1.x.y：第一段必须是 1，第二段是正式版的季度号。
        if (numbers[0] != 1) return null
        return numbers
    }
}
