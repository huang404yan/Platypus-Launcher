package io.github.huang404yan.platypus.launcher.preview

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import java.io.File

/**
 * 系统文件选择器交回来的是一个 content:// URI，不是路径。
 *
 * 安卓上用户点「从本地文件安装」挑中一个 .jar / .zip 之后，拿到的 URI 没有可用的文件路径
 * （`/storage/emulated/0/...` 那种只在 OpenDocument 的某些情况下能猜出来，而且随便猜一个会
 * 在 Android 11 的 scoped storage 下直接打不开）。core 那一层只认真实路径，所以这里先把内容
 * 复制到应用自己的 cache 目录，再把它当普通文件交给 [io.github.huang404yan.platypus.core.engine.mods.LocalInstaller]。
 *
 * 为什么不用 `contentResolver.openFileDescriptor` 直接读：LocalInstaller 要判重名、要比 sha1
 * 还要做 `LocalFiles.copy`，这些都得有路径。多复制一遍的代价是磁盘上多占一份临时文件，
 * 装完立刻删掉。
 */
internal object UriFiles {

    /** 系统给这个 URI 显示的文件名；拿不到就按时间戳编一个（不能返回空串，后缀判断后面还要用）。 */
    fun displayNameOf(context: Context, uri: Uri): String {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use ""
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index < 0) "" else cursor.getString(index).orEmpty()
                }
        }.getOrNull().orEmpty().trim()
        if (name.isNotEmpty()) return name
        val tail = uri.lastPathSegment.orEmpty().substringAfterLast('/')
        return if (tail.isBlank()) "picked-" + System.currentTimeMillis() else tail
    }

    /**
     * 把 URI 的内容复制成 cache 目录下的一个普通文件。
     *
     * 复制失败返回 null，并给出原因 —— 调用方要把这句话显示出来，不能只说「导入失败」
     * （最常见的原因是用户挑的是云端文件，系统要联网才给流，网断了就断在中间）。
     */
    fun copyToCache(
        context: Context,
        uri: Uri,
        prefix: String,
        strings: UiStrings = UiStringsZhCn,
    ): Pair<File?, String> {
        val name = displayNameOf(context, uri)
        val stamp = System.currentTimeMillis()
        val suffix = name.substringAfterLast('.', "").let { if (it.isBlank()) "" else "." + it }
        val temp = File(context.cacheDir, prefix + "-" + stamp + suffix)
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return null to strings.androidUriNoStream
            input.use { source -> temp.outputStream().use { sink -> source.copyTo(sink) } }
            temp to ""
        } catch (e: Exception) {
            runCatching { temp.delete() }
            null to strings.androidUriCopyFailed(e.message ?: e.toString())
        }
    }

    /** 临时文件只为这一趟安装存在；删不掉不算错（cache 目录系统会自己清）。 */
    fun drop(temp: File?) {
        if (temp != null) runCatching { temp.delete() }
    }
}
