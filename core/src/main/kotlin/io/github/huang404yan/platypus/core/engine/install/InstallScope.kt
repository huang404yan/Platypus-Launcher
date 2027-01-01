package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.download.withTargetLock
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.InstanceLayouts
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

// 进程内所有安装共享的归属表与锁：跨任务协调必须全进程唯一，所以放在文件级而不是某次安装的对象里。
private val installScopeStateLock = Any()
private val installScopeIds = AtomicLong(0L)
private val installDirStates = HashMap<String, InstallDirState>()
private const val PART_SUFFIX = ".part"

private class InstallDirState {
    var creator: Long? = null
    var creatorFailed: Boolean = false
    var kept: Boolean = false
    val users: MutableSet<Long> = HashSet()
}

internal fun installDirKey(dir: FsPath): String {
    val text = dir.normalized().text
    return if (LocalFiles.caseInsensitive) text.lowercase() else text
}

/**
 * 一次安装的归属凭据，随协程上下文下传到下载器。
 *
 * 旧清理按「开跑前快照里没有」判断归属，并发时会把别的任务刚建的目录一起删掉。这里改成显式登记：
 * 只有本任务真正新建（或复制出来）的版本目录才记在 [token] 名下；清理只按登记删，且目录上还有别的
 * 活动任务时先留着，等最后一个使用者退出再决定（创建者失败且没人留下成品才删）。
 *
 * [claimOrUse] 必须在写目录**之前**调用：谁先登记谁负责创建，后来的只算使用者，不抢归属。
 */
internal class InstallScope : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<InstallScope>

    val token: Long = installScopeIds.incrementAndGet()
    private val myDirs = HashSet<String>()
    private val ownedParts = ConcurrentHashMap.newKeySet<String>()

    /** 目录已存在/已有登记就作为使用者加入；不存在且无登记则认领创建。原子地对照磁盘与归属表。 */
    fun claimOrUse(dir: FsPath) {
        val key = installDirKey(dir)
        synchronized(installScopeStateLock) {
            val state = installDirStates[key] ?: InstallDirState().also { created ->
                if (!LocalFiles.exists(dir)) created.creator = token
                installDirStates[key] = created
            }
            state.users.add(token)
            myDirs.add(key)
        }
    }

    /** 调用方已确定这个目录是自己复制/创建出来的（例如 allocate 选中的新目录），强制登记为创建者。 */
    fun claimCreated(dir: FsPath) {
        val key = installDirKey(dir)
        synchronized(installScopeStateLock) {
            val state = installDirStates.getOrPut(key) { InstallDirState() }
            if (state.creator == null && state.users.isEmpty()) state.creator = token
            state.users.add(token)
            myDirs.add(key)
        }
    }

    /** 这个版本目录是不是本次安装新建的（决定要不要复制、失败时能不能删）。 */
    fun owns(dir: FsPath): Boolean = synchronized(installScopeStateLock) {
        installDirStates[installDirKey(dir)]?.creator == token
    }

    /** 下载器新建了某个 `.part` 临时文件时登记；清理时只删这些自己新建的暂存。 */
    fun ownPart(part: FsPath) {
        ownedParts.add(installDirKey(part))
    }

    /**
     * 收尾：撤掉本任务在所有目录上的使用者身份。
     *
     * - 成功：只有 [keepDirs] 里登记成品/继承依赖的目录记 kept；其它仅作为复制来源或跳板
     *   的目录，如果创建者是失败任务，仍会按其归属清理。
     * - 失败/取消：本任务创建且无其他活动使用者的目录整棵删除；若还有别人在用，先记下「创建者已失败」，
     *   等最后一个使用者退出时再删（除非已有成功的实例落在这个目录上）。
     * - 本次新建的 `.part`：删除前先拿与下载器相同的目标锁，避免删到别人正在续写的暂存。
     */
    suspend fun finish(success: Boolean, keepDirs: Collection<FsPath> = emptyList()) {
        val keepKeys = if (success) keepDirs.map(::installDirKey).toSet() else emptySet()
        synchronized(installScopeStateLock) {
            for (key in myDirs) {
                val state = installDirStates[key] ?: continue
                state.users.remove(token)
                if (success && key in keepKeys) state.kept = true
                if (state.creator == token) {
                    if (success) {
                        state.creator = null
                    } else {
                        state.creator = null
                        state.creatorFailed = true
                    }
                }
                if (state.users.isEmpty()) {
                    val delete = state.creatorFailed && !state.kept
                    installDirStates.remove(key)
                    if (delete) deleteVersionDir(FsPath(key))
                }
            }
            myDirs.clear()
        }
        val parts = ownedParts.toList()
        ownedParts.clear()
        for (part in parts) {
            val target = FsPath(part.removeSuffix(PART_SUFFIX))
            withTargetLock(target) {
                if (LocalFiles.isFile(FsPath(part))) LocalFiles.delete(FsPath(part))
            }
        }
    }

    private fun deleteVersionDir(dir: FsPath) {
        // 只删 versions/ 的直接子目录：空版本号会把 versions/ 本身算进来，那会连所有实例一起删。
        val parent = dir.parent ?: return
        if (parent.name != InstanceLayouts.VERSIONS_DIR_NAME) return
        if (dir.name.isEmpty()) return
        InstallMark.clear(dir)
        LocalFiles.deleteTree(dir)
    }

}
