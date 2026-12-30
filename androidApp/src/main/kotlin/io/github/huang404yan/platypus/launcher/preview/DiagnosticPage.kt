package io.github.huang404yan.platypus.launcher.preview

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Build
import android.os.Environment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.engine.auth.OfflineProfile
import io.github.huang404yan.platypus.core.engine.instance.GameDirs
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchArgs
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchConfig
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchPlanner
import io.github.huang404yan.platypus.core.engine.launch.AndroidRenderer
import io.github.huang404yan.platypus.core.engine.launch.LaunchRequest
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaCatalog
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaRuntimeService
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.launcher.preview.runtime.JvmBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.task.labelOf
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/**
 * 诊断页：把「我这边到底能不能跑」变成用户自己能看见、能复制的文字。
 *
 * 起因是验证方式变了——不再连 USB 跑 adb logcat，而是用户自己装 APK 测，
 * 出问题时唯一能回传的就是界面上的文字。所以这里有两个硬要求：
 *
 *  1. 每条检测都记**原始异常类名 + message**，不许只写「失败」；
 *  2. 整页能一键复制成纯文本，用户直接粘进聊天窗口。
 *
 * 这一页只读：唯一的写操作是外部存储根下 .platypus-diag 里的一次性探针文件，写完立刻删掉。
 */

internal data class DiagnosticRow(val label: String, val value: String, val ok: Boolean? = null)

internal data class DiagnosticSection(val title: String, val rows: List<DiagnosticRow>)

internal fun taskFailureSection(failures: List<TaskFailure>, strings: UiStrings = UiStringsZhCn): DiagnosticSection {
    if (failures.isEmpty()) {
        return DiagnosticSection(
            strings.androidDiagSectionTaskFailures,
            listOf(DiagnosticRow(strings.androidDiagSectionTaskFailures, strings.androidDiagTaskFailuresNone)),
        )
    }
    val rows = failures.asReversed().map { failure ->
        DiagnosticRow(
            label = strings.androidDiagTaskFailureLabel(
                time = formatTaskFailureTime(failure.atMillis),
                kind = failure.kind.labelOf(strings),
                title = failure.title,
                stage = failure.stage,
            ),
            value = listOfNotNull(
                failure.message.takeIf { it.isNotBlank() },
                failure.cause?.takeIf { it.isNotBlank() },
                failure.hint?.takeIf { it.isNotBlank() },
            ).joinToString(" · "),
        )
    }
    return DiagnosticSection(strings.androidDiagSectionTaskFailures, rows)
}

internal fun withFreshTaskFailures(
    sections: List<DiagnosticSection>,
    failures: List<TaskFailure>,
    strings: UiStrings = UiStringsZhCn,
): List<DiagnosticSection> {
    val fresh = taskFailureSection(failures, strings)
    if (sections.any { it.title == strings.androidDiagSectionTaskFailures }) {
        return sections.map { if (it.title == strings.androidDiagSectionTaskFailures) fresh else it }
    }
    return sections + fresh
}

private fun formatTaskFailureTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(epochMillis))
}

@Composable
internal fun DiagnosticPage() {
    val strings = LocalUiStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failures by AndroidTasks.runner.recentFailures.collectAsState()

    var sections by remember { mutableStateOf<List<DiagnosticSection>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        if (running) return
        running = true
        notice = null
        scope.launch {
            sections = Diagnostics.collect(context, strings)
            running = false
        }
    }

    LaunchedEffect(Unit) { refresh() }
    // 页面停留期间后台任务失败时，段落跟着内存摘要最新值刷新，不用再手动点「重新检测」。
    LaunchedEffect(failures) {
        if (sections.isNotEmpty()) sections = withFreshTaskFailures(sections, failures, strings)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        Text(strings[UiText.ANDROID_SUB_DIAG], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            strings.androidDiagIntro,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { refresh() }, enabled = !running) {
                Text(if (running) strings.androidDiagRunning else strings.androidDiagRedetect)
            }
            OutlinedButton(
                onClick = {
                    val fresh = withFreshTaskFailures(sections, AndroidTasks.runner.recentFailures.value, strings)
                    sections = fresh
                    notice = copyToClipboard(context, Diagnostics.toText(fresh, strings), strings)
                },
                enabled = sections.isNotEmpty(),
            ) {
                Text(strings[UiText.DIAG_COPY])
            }
        }

        notice?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        if (running) {
            LinearProgressIndicator(
                Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = AccessibleNames.progress(strings.androidDiagProgress, strings) },
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            sections.forEach { section ->
                item { SectionHeader(section.title) }
                items(section.rows) { row -> RowView(row) }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = Space.SM),
    )
}

@Composable
private fun RowView(row: DiagnosticRow) {
    val color = when (row.ok) {
        true -> MaterialTheme.colorScheme.primary
        false -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.onSurface
    }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Space.MD, vertical = Space.SM)) {
            if (maxWidth < 300.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(
                        row.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(row.value, style = MaterialTheme.typography.bodySmall, color = color)
                }
            } else {
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        row.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(150.dp),
                    )
                    Text(row.value, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 复制一段文字，并回一句能直接显示的话。
 *
 * 复制这个动作本身已经收进 [copyText]（实现是 [AndroidSystemShell]），这里只剩「成功时说什么」。
 * 失败时不再假装成功：以前剪贴板被别的程序占着也照样回一句「已复制 N 个字符」，
 * 用户粘出来是空的，还以为是自己点错了。
 */
internal fun copyToClipboard(
    context: Context,
    text: String,
    strings: UiStrings = UiStringsZhCn,
): String = shellNotice(
    copyText(context, text, strings),
    strings.androidCopiedChars(text.length),
    strings,
)

internal fun describe(t: Throwable, strings: UiStrings = UiStringsZhCn): String {
    val message = t.message
    return t::class.java.name + ": " + (if (message.isNullOrBlank()) strings.androidDiagEmptyMessage else message)
}

private fun describeCurrentThread(): String =
    Thread.currentThread().name + " / prio " + Thread.currentThread().priority

internal object Diagnostics {

    private const val MANIFEST_PROBE = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

    // 随便一个不存在的资源对象：能拿到 404 就说明 DNS、TLS、HTTP 都通了。
    private const val RESOURCES_PROBE =
        "https://resources.download.minecraft.net/00/0000000000000000000000000000000000000000"

    suspend fun collect(context: Context, strings: UiStrings = UiStringsZhCn): List<DiagnosticSection> = withContext(Dispatchers.IO) {
        val sections = mutableListOf<DiagnosticSection>()
        sections += application(context, strings)
        sections += system(context, strings)
        sections += storage(context, strings)
        sections += memory(context, strings)
        sections += network(strings)
        sections += graphics(strings)
        sections += launchPreparation(context, strings)
        sections += taskFailureSection(AndroidTasks.runner.recentFailures.value, strings)
        sections += gameDirectories(strings)
        sections.toList()
    }

    fun toText(sections: List<DiagnosticSection>, strings: UiStrings = UiStringsZhCn): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val builder = StringBuilder()
        builder.append(strings.androidDiagExportHeadline(Brand.isPreview)).append('\n')
        builder.append(strings.androidDiagExportTime).append(stamp).append('\n')
        builder.append(strings.androidDiagExportThread).append(describeCurrentThread()).append('\n')
        builder.append('\n')
        sections.forEach { section ->
            builder.append('[').append(section.title).append(']').append('\n')
            section.rows.forEach { row ->
                builder.append(row.label).append(" = ").append(row.value).append('\n')
            }
            builder.append('\n')
        }
        return builder.toString()
    }

    private fun application(context: Context, strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()
        val packageName = context.packageName
        rows += DiagnosticRow("applicationId", packageName)
        val info = runCatching { context.packageManager.getPackageInfo(packageName, 0) }.getOrNull()
        if (info == null) {
            rows += DiagnosticRow(strings.androidDiagLabelPackageInfo, strings.androidDiagPackageInfoNull, false)
        } else {
            rows += DiagnosticRow("versionName", info.versionName ?: strings.androidDiagEmpty)
            @Suppress("DEPRECATION")
            val versionCode = info.versionCode
            rows += DiagnosticRow("versionCode", versionCode.toString())
        }
        rows += DiagnosticRow(strings.androidDiagLabelBrand, strings.androidDiagBrandName(Brand.isPreview))
        rows += DiagnosticRow("Brand.version", Brand.version)
        rows += DiagnosticRow(strings.androidDiagLabelChannel, if (Brand.isPreview) strings.androidDiagChannelPreview else strings.androidDiagChannelStable)
        rows += DiagnosticRow(strings.androidDiagLabelDataDir, runCatching { context.filesDir.absolutePath }.getOrElse { describe(it, strings) })
        return DiagnosticSection(strings.androidDiagSectionApp, rows)
    }

    private fun system(context: Context, strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()
        rows += DiagnosticRow(strings.androidDiagLabelVendorModel, Build.MANUFACTURER + " " + Build.MODEL)
        rows += DiagnosticRow(strings.androidDiagLabelDevice, Build.DEVICE + " / " + Build.PRODUCT)
        rows += DiagnosticRow(strings.androidDiagLabelAndroidVersion, strings.androidDiagAndroidVersionValue(Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
        rows += DiagnosticRow(strings.androidDiagLabelBuild, Build.DISPLAY)
        rows += DiagnosticRow(strings.androidDiagLabelKernel, runCatching { System.getProperty("os.version") ?: strings.androidDiagEmpty }.getOrElse { describe(it, strings) })
        rows += DiagnosticRow(strings.androidDiagLabelAbis, Build.SUPPORTED_ABIS.joinToString(", "))
        rows += DiagnosticRow(strings.androidDiagLabelPrimaryAbi, Build.SUPPORTED_ABIS.firstOrNull() ?: strings.androidDiagEmpty)
        rows += DiagnosticRow(strings.androidDiagLabelCpuCores, Runtime.getRuntime().availableProcessors().toString())
        rows += DiagnosticRow(strings.androidDiagLabelLocale, Locale.getDefault().toString())
        val metrics = context.resources.displayMetrics
        rows += DiagnosticRow(strings.androidDiagLabelScreen, metrics.widthPixels.toString() + " x " + metrics.heightPixels + " px / " + metrics.densityDpi + " dpi")
        return DiagnosticSection(strings.androidDiagSectionSystem, rows)
    }

    private fun storage(context: Context, strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()

        val managerGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            hasFileAccess(context)
        }
        rows += DiagnosticRow(strings.androidDiagLabelAllFiles, if (managerGranted) strings.androidDiagGranted else strings.androidDiagNotGranted, managerGranted)
        rows += DiagnosticRow("hasFileAccess()", hasFileAccess(context).toString(), hasFileAccess(context))

        val base = File(AndroidServices.storageRoot().text)
        rows += DiagnosticRow(strings.androidDiagLabelStorageRoot, base.absolutePath)
        rows += DiagnosticRow(strings.androidDiagLabelRootExists, if (base.isDirectory) strings.androidDiagYes else strings.androidDiagNo, base.isDirectory)
        rows += DiagnosticRow(strings.androidDiagLabelRootReadable, if (base.canRead()) strings.androidDiagYes else strings.androidDiagNo, base.canRead())
        rows += DiagnosticRow(strings.androidDiagLabelRootWritable, if (base.canWrite()) strings.androidDiagYes else strings.androidDiagNo, base.canWrite())

        val listing = runCatching { base.list() }.getOrNull()
        if (listing == null) {
            rows += DiagnosticRow(strings.androidDiagLabelTopCount, strings.androidDiagListNull, false)
        } else {
            rows += DiagnosticRow(strings.androidDiagLabelTopCount, listing.size.toString(), true)
            rows += DiagnosticRow(strings.androidDiagLabelTopTen, listing.take(10).joinToString(strings.androidDiagListSeparator).ifBlank { strings.androidDiagEmpty })
        }

        rows += DiagnosticRow(
            strings.androidDiagLabelFreeSpace,
            runCatching { strings.androidDiagFreeOfTotal(fmtBytes(base.usableSpace), fmtBytes(base.totalSpace)) }
                .getOrElse { describe(it, strings) },
        )

        // 写入探针：真正验证 MANAGE_EXTERNAL_STORAGE 是否生效，而不是只看开关。
        val probeDir = File(base, ".platypus-diag")
        try {
            probeDir.mkdirs()
            val probeFile = File(probeDir, "probe.txt")
            probeFile.writeText("ok")
            val readBack = probeFile.readText()
            if (readBack == "ok") {
                rows += DiagnosticRow(strings.androidDiagLabelWriteProbe, strings.androidDiagWriteProbeOk, true)
            } else {
                rows += DiagnosticRow(strings.androidDiagLabelWriteProbe, strings.androidDiagWriteProbeMismatch(readBack), false)
            }
        } catch (t: Throwable) {
            rows += DiagnosticRow(strings.androidDiagLabelWriteProbe, describe(t, strings), false)
        } finally {
            runCatching { File(probeDir, "probe.txt").delete() }
            runCatching { probeDir.delete() }
        }
        return DiagnosticSection(strings.androidDiagSectionStorage, rows)
    }

    private fun memory(context: Context, strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()
        try {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)
            rows += DiagnosticRow(strings.androidDiagLabelTotalMem, fmtBytes(info.totalMem))
            rows += DiagnosticRow(strings.androidDiagLabelAvailMem, fmtBytes(info.availMem))
            rows += DiagnosticRow(strings.androidDiagLabelLowMem, if (info.lowMemory) strings.androidDiagLowMemYes else strings.androidDiagNo, !info.lowMemory)
            rows += DiagnosticRow(strings.androidDiagLabelLowMemThreshold, fmtBytes(info.threshold))
        } catch (t: Throwable) {
            rows += DiagnosticRow(strings.androidDiagLabelSystemMem, describe(t, strings), false)
        }

        val runtime = Runtime.getRuntime()
        rows += DiagnosticRow(strings.androidDiagLabelHeapMax, fmtBytes(runtime.maxMemory()))
        rows += DiagnosticRow(strings.androidDiagLabelHeapAllocated, fmtBytes(runtime.totalMemory()))
        rows += DiagnosticRow(strings.androidDiagLabelHeapFree, fmtBytes(runtime.freeMemory()))
        val bigHeap = runtime.maxMemory() >= 1024L * 1024 * 1024
        rows += DiagnosticRow(strings.androidDiagLabelBigHeap, if (bigHeap) strings.androidDiagYes else strings.androidDiagNo, bigHeap)
        return DiagnosticSection(strings.androidDiagSectionMemory, rows)
    }

    private fun network(strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()
        rows += httpProbe(strings.androidDiagLabelManifest, MANIFEST_PROBE, strings.androidDiagExpect200, strings)
        rows += httpProbe(strings.androidDiagLabelResources, RESOURCES_PROBE, strings.androidDiagExpectResource, strings)
        return DiagnosticSection(strings.androidDiagSectionNetwork, rows)
    }

    private fun httpProbe(label: String, url: String, expectation: String, strings: UiStrings): DiagnosticRow {
        val started = System.nanoTime()
        return try {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "PlatypusLauncher/0.1 (diagnostics)")
            }
            val code = connection.responseCode
            var bytes = 0L
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            if (stream != null) {
                stream.use {
                    val buffer = ByteArray(8192)
                    var rounds = 0
                    while (rounds < 64) {
                        val read = it.read(buffer)
                        if (read <= 0) break
                        bytes += read
                        rounds++
                    }
                }
            }
            connection.disconnect()
            val elapsed = (System.nanoTime() - started) / 1_000_000
            DiagnosticRow(
                label,
                url + "\n" + strings.androidDiagHttpLine(code, elapsed, bytes, expectation),
                code in 200..299 || code in 400..499,
            )
        } catch (t: Throwable) {
            val elapsed = (System.nanoTime() - started) / 1_000_000
            DiagnosticRow(label, url + "\n" + describe(t, strings) + strings.androidDiagGiveUp(elapsed), false)
        }
    }

    private fun graphics(strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()
        var display: EGLDisplay? = null
        var surface: EGLSurface? = null
        var glContext: EGLContext? = null
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) {
                rows += DiagnosticRow("eglGetDisplay", strings.androidDiagEglNoDisplay, false)
                return DiagnosticSection(strings.androidDiagSectionGraphics, rows)
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                rows += DiagnosticRow(
                    "eglInitialize",
                    strings.androidDiagEglError(Integer.toHexString(EGL14.eglGetError())),
                    false,
                )
                return DiagnosticSection(strings.androidDiagSectionGraphics, rows)
            }
            rows += DiagnosticRow(strings.androidDiagLabelEglVersion, version[0].toString() + "." + version[1])

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            val chosen = EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, count, 0)
            val config = configs[0]
            if (!chosen || count[0] == 0 || config == null) {
                rows += DiagnosticRow("eglChooseConfig", strings.androidDiagEglNoConfig, false)
                return DiagnosticSection(strings.androidDiagSectionGraphics, rows)
            }

            surface = EGL14.eglCreatePbufferSurface(
                display,
                config,
                intArrayOf(EGL14.EGL_WIDTH, 16, EGL14.EGL_HEIGHT, 16, EGL14.EGL_NONE),
                0,
            )
            if (surface == null || surface == EGL14.EGL_NO_SURFACE) {
                rows += DiagnosticRow("eglCreatePbufferSurface", strings.androidDiagEglError(Integer.toHexString(EGL14.eglGetError())), false)
                return DiagnosticSection(strings.androidDiagSectionGraphics, rows)
            }

            glContext = createContext(display, config, 3) ?: createContext(display, config, 2)
            if (glContext == null || glContext == EGL14.EGL_NO_CONTEXT) {
                rows += DiagnosticRow("eglCreateContext", strings.androidDiagEglNoContext(Integer.toHexString(EGL14.eglGetError())), false)
                return DiagnosticSection(strings.androidDiagSectionGraphics, rows)
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, glContext)) {
                rows += DiagnosticRow("eglMakeCurrent", strings.androidDiagEglError(Integer.toHexString(EGL14.eglGetError())), false)
                return DiagnosticSection(strings.androidDiagSectionGraphics, rows)
            }

            rows += DiagnosticRow("GL_RENDERER", nullSafe(strings, GLES20.glGetString(GLES20.GL_RENDERER)))
            rows += DiagnosticRow("GL_VENDOR", nullSafe(strings, GLES20.glGetString(GLES20.GL_VENDOR)))
            rows += DiagnosticRow("GL_VERSION", nullSafe(strings, GLES20.glGetString(GLES20.GL_VERSION)))
            rows += DiagnosticRow("GL_SHADING_LANGUAGE_VERSION", nullSafe(strings, GLES20.glGetString(GLES20.GL_SHADING_LANGUAGE_VERSION)))

            val extensions = GLES20.glGetString(GLES20.GL_EXTENSIONS).orEmpty()
            val interesting = listOf(
                "GL_OES_EGL_image",
                "GL_EXT_texture_filter_anisotropic",
                "GL_OES_vertex_array_object",
                "GL_EXT_buffer_storage",
                "GL_EXT_color_buffer_float",
                "GL_KHR_debug",
                "GL_EXT_disjoint_timer_query",
            )
            val present = interesting.filter { extensions.contains(it) }
            rows += DiagnosticRow(strings.androidDiagLabelKeyExtensions, if (present.isEmpty()) strings.androidDiagNoExtension else present.joinToString(", "))
            rows += DiagnosticRow(strings.androidDiagLabelExtensionCount, extensions.split(' ').count { it.isNotBlank() }.toString())
        } catch (t: Throwable) {
            rows += DiagnosticRow(strings.androidDiagLabelGraphicsError, describe(t, strings), false)
        } finally {
            runCatching {
                if (display != null && display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (surface != null && surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    if (glContext != null && glContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, glContext)
                    EGL14.eglTerminate(display)
                }
            }
        }
        return DiagnosticSection(strings.androidDiagSectionGraphics, rows)
    }

    private fun createContext(display: EGLDisplay, config: EGLConfig, clientVersion: Int): EGLContext? {
        val attribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, clientVersion, EGL14.EGL_NONE)
        return EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, attribs, 0)
    }

    private fun nullSafe(strings: UiStrings, value: String?): String = if (value.isNullOrBlank()) strings.androidDiagNull else value

    /**
     * 安卓启动准备占哪几条。
     *
     * 诊断页的价值在于「出问题时能回传的文字」：用户点启动失败时，最常缺的恰好是
     * 「他到底按哪套运行时、哪个后端、哪个 ABI 算的参数」这些没法靠一句「闪退了」说清的东西。
     * 所以这里把当前目录里第一个实例整套跑一遍 [AndroidLaunchPlanner.prepare]，
     * 自检结果逐条报出来，并把最终参数表的**条数**报出来（不贴全表：太长，页面也放不下）。
     *
     * 没有实例、没有 Java、没有 ABI 都当成一条说明，不算崩溃 —— 提示页不能自己先崩。
     */
    private fun launchPreparation(context: Context, strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()
        val abi = AndroidJavaCatalog.supportedAbi(Build.SUPPORTED_ABIS?.toList().orEmpty())
        rows += DiagnosticRow(strings.androidDiagLabelMainAbi, abi ?: strings.androidDiagUnknownAbi(AndroidJavaCatalog.ABIS.joinToString(strings.androidDiagListSeparator)), abi != null)
        rows += DiagnosticRow(strings.androidDiagLabelSystemVersion, Build.VERSION.RELEASE.orEmpty() + " / SDK " + Build.VERSION.SDK_INT)
        // JNI 层是编在 APK 里的（libplatypus-jvm.so）。它加载失败时启动按钮点了也是白点，
        // 而失败原因（架构不匹配 / 打包漏了）只有这一行能看出来。
        rows += DiagnosticRow(
            strings.androidDiagLabelJni,
            if (JvmBridge.available) strings.androidDiagJniLoaded else strings.androidDiagJniFailed(JvmBridge.loadFailure),
            JvmBridge.available,
        )
        if (Build.VERSION.SDK_INT >= 29) {
            rows += DiagnosticRow(
                strings.androidDiagLabelWritableNative,
                strings.androidDiagWritableNativeNote,
                null,
            )
        }

        val javaRoot = context.filesDir.toFsPath().child("java")
        val runtimes = runCatching { AndroidJavaRuntimeService(javaRoot, abi, strings = strings, preferences = AndroidServices.downloadPreferences).installedRuntimes() }
            .getOrElse { emptyList() }
        rows += DiagnosticRow(
            strings.androidDiagLabelRuntimes,
            if (runtimes.isEmpty()) strings.androidDiagNoRuntime else runtimes.joinToString(strings.androidDiagListSeparator) { "Java " + it.majorVersion },
            runtimes.isNotEmpty(),
        )

        val root = runCatching { parsePath(AndroidServices.gameRoot().text) }.getOrNull()
        val instances = runCatching { InstanceScanner.scan(root!!, strings).instances }.getOrElse { emptyList() }
        rows += DiagnosticRow(
            strings.androidDiagLabelUsableInstances,
            if (instances.isEmpty()) strings.androidDiagNoInstance(root?.text ?: strings.androidDiagRootUnreadable) else instances.joinToString(strings.androidDiagListSeparator) { it.name },
            instances.isNotEmpty(),
        )

        val instance = instances.firstOrNull()
        val runtime = runtimes.firstOrNull()
        if (instance == null || runtime == null || abi == null) {
            rows += DiagnosticRow(strings.androidDiagLabelLaunchPrep, strings.androidDiagLaunchMissing, null)
            return DiagnosticSection(strings.androidDiagSectionLaunch, rows)
        }

        val renderer = AndroidRenderer.supportedOn(abi).firstOrNull() ?: AndroidRenderer.DEFAULT
        val nativeDir = File(context.filesDir, "natives").toFsPath().child(
            instance.directory.trim().trim('"').replace('\\', '/').trimEnd('/').substringAfterLast('/').ifBlank { "default" },
        )
        val attempt = runCatching {
            AndroidLaunchPlanner.prepare(
                request = LaunchRequest(
                    instance = instance,
                    java = JavaRuntime(
                        path = File(File(runtime.path), "bin/java").absolutePath,
                        majorVersion = GameJavaRules.requiredMajor(instance.gameVersion),
                    ),
                    session = OfflineProfile.session("Dev"),
                ),
                config = AndroidLaunchConfig(
                    abi = abi,
                    androidRelease = Build.VERSION.RELEASE.orEmpty(),
                    renderer = renderer,
                    tmpDir = context.cacheDir.toFsPath(),
                    nativeDir = nativeDir,
                ),
                strings = strings,
            )
        }
        attempt.fold(
            onSuccess = { prep ->
                rows += DiagnosticRow(strings.androidDiagLabelSelfCheckTarget, instance.name + " · " + instance.gameVersion + " · " + renderer.id)
                prep.checks.forEach { check ->
                    rows += DiagnosticRow(check.label, if (check.ok) strings.androidDiagPassed else check.detail, check.ok)
                }
                rows += DiagnosticRow(strings.androidDiagLabelArgCount, prep.fullCommand.size.toString(), prep.ready)
                rows += DiagnosticRow(strings.androidDiagLabelVerdict, prep.summary(strings), prep.ready)
            },
            onFailure = { rows += DiagnosticRow(strings.androidDiagLabelSelfCheckError, describe(it, strings), false) },
        )
        return DiagnosticSection(strings.androidDiagSectionLaunch, rows)
    }

    private fun gameDirectories(strings: UiStrings): DiagnosticSection {
        val rows = mutableListOf<DiagnosticRow>()
        // 候选清单在 core 的 GameDirs 里，与「默认游戏目录」用的是同一份：
        // 诊断页看到的顺序就是选目录时的顺序，两边对不上会让人以为规则变了。
        val root = AndroidServices.storageRoot()
        GameDirs.androidCandidates(root).forEach { probe ->
            rows += DiagnosticRow(
                probe.path.text.removePrefix(root.text),
                probe.summary(strings),
                probe.exists,
            )
        }
        rows += DiagnosticRow(strings.androidDiagLabelDefaultGameRoot, AndroidServices.gameRoot().text)
        return DiagnosticSection(strings.androidDiagSectionGameDirs, rows)
    }
}

internal fun fmtBytes(bytes: Long): String {
    if (bytes < 1024) return bytes.toString() + " B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024
    var index = 0
    while (value >= 1024 && index < units.size - 1) {
        value /= 1024
        index++
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}
