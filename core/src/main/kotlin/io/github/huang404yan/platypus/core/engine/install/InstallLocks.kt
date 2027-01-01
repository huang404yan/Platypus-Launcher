package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

// 阶段锁按目标路径建键；不同版本/不同加载器拿到的锁不同，下载阶段不被阻塞。
private val installPhaseLocks = java.util.concurrent.ConcurrentHashMap<String, Mutex>()

private suspend fun <T> withPhaseLock(key: String, block: suspend () -> T): T =
    installPhaseLocks.computeIfAbsent(key) { Mutex() }.withLock { block() }

/** 同一 (gameDir, 版本号) 的 plan 写同一个版本 json：按版本目录串行，不同版本照常并行。 */
internal suspend fun <T> withPlanLock(gameDir: FsPath, versionId: String, block: suspend () -> T): T =
    withPhaseLock("plan|" + installDirKey(gameDir) + "|" + versionId.trim(), block)

/**
 * 同一 (gameDir, 加载器类型, 原版版本) 的加载器安装串行。
 *
 * 不把具体加载器版本写进键：自动选最新版时调用前拿不到目标版本号，写进去会出现「自动 vs 指定」
 * 同一目标却拿到两把锁的情况。按加载器类型+原版版本串行后，同游戏版本的不同加载器版本会排队，
 * 但不同游戏版本的下载与加载器安装仍真并行。
 */
internal suspend fun <T> withLoaderLock(gameDir: FsPath, kind: String, vanillaVersion: String, block: suspend () -> T): T =
    withPhaseLock("loader|" + kind + "|" + installDirKey(gameDir) + "|" + vanillaVersion, block)
