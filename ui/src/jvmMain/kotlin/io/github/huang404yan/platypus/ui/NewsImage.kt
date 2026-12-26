package io.github.huang404yan.platypus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.loadImageBitmap
import io.github.huang404yan.platypus.core.engine.news.NewsLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

internal suspend fun <T> loadNewsOrNull(read: suspend () -> T?): T? =
    try {
        withContext(Dispatchers.IO) { read() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

/**
 * 新闻配图：从远端取回来再解码，解完留在内存里。
 *
 * 为什么不能复用 [rememberIconBitmap]：那条路只吃 `File`，键是「路径 + 长度 + 修改时间」。
 * 新闻配图没有本地文件 —— 为了画一张三百像素高的横幅先落一个文件到用户的盘上，
 * 下次启动还要自己收拾，不值。所以这里另开一路，键就是地址本身。
 *
 * 为什么缓存放在进程里而不是 Composition 里：同一张图会在滚动、切页、重拉之后反复要，
 * 每次重下就是每次几百 KB。上限按「一屏列表 + 两屏预取」估，和图标那套一个口径。
 */
@Composable
internal fun rememberNewsImage(url: String): ImageBitmap? {
    val state = produceState<ImageBitmap?>(initialValue = null, url) {
        value = NewsImages.load(url)
    }
    return state.value
}

/** 新闻配图的缓存与解码。取图失败也记下来，免得每次重组都把同一个坏地址重试一遍。 */
internal object NewsImages {

    private val cache = ByteImageCache<ImageBitmap>()

    suspend fun load(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        if (cache.has(url)) return cache.peek(url)
        val decoded: ImageBitmap? = loadNewsOrNull {
            val bytes = NewsLoader.image(url)
            if (bytes == null) null else ByteArrayInputStream(bytes).use { loadImageBitmap(it) }
        }
        cache.put(url, decoded)
        return decoded
    }

    /** 当前缓存了多少条（含解失败的）。只给测试用。 */
    internal val size: Int get() = cache.size
}

/**
 * 一个按下标淘汰的图缓存，键是任意字符串。
 *
 * 与 [IconCache] 分开写而不是把它改成泛型键：那边是「文件系统里的图」，键带长度与修改时间，
 * 语义是「这个文件换了内容要重解」；这边是「远端地址」，同一个地址永远同一张图。
 * 合成一个之后两边都得迁就对方，而它们本来就只有淘汰策略一样。
 */
internal class ByteImageCache<T>(private val maxEntries: Int = 24) {

    private val entries = object : LinkedHashMap<String, T?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, T?>): Boolean =
            size > maxEntries
    }

    /** 这个地址是不是已经试过了（成功或失败都算）。 */
    fun has(key: String): Boolean = synchronized(entries) { entries.containsKey(key) }

    /** 取一条，失败也返回 null；与 [has] 配合才知道「没图」和「没试过」的区别。 */
    fun peek(key: String): T? = synchronized(entries) { entries[key] }

    fun put(key: String, value: T?) {
        synchronized(entries) { entries[key] = value }
    }

    val size: Int get() = synchronized(entries) { entries.size }
}
