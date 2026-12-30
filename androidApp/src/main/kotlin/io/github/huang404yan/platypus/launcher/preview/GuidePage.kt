package io.github.huang404yan.platypus.launcher.preview

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsBundle
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsCatalog
import io.github.huang404yan.platypus.core.engine.launch.AndroidRenderer
import io.github.huang404yan.platypus.core.engine.launch.megabytes
import io.github.huang404yan.platypus.core.engine.launch.labelOf
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaCatalog
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaPackage
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaRuntimeService
import io.github.huang404yan.platypus.core.engine.setup.AndroidSetup
import io.github.huang404yan.platypus.core.engine.setup.SetupItem
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.update.UpdateChecker
import io.github.huang404yan.platypus.core.contract.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.engine.settings.defaultSettingsFileOf
import io.github.huang404yan.platypus.core.contract.fs.child
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/**
 * 第一次打开时的那一页引导。
 *
 * 手机与电脑的差别全在「第一次要自己准备什么」：电脑上装完启动器就能建实例，手机上
 * 得先有 JRE（应用私有目录）、再有一套图形转译库（AGP 不打包的 `.so`），否则实例建出来
 * 也点不动。这两件事原本藏在「设置 → Java」与「启动 → 图形后端」里，第一次用的人不会
 * 自己去找，于是第一局必然卡住。
 *
 * 三件事各自独立、可以单独完成，也可以整个跳过 —— 跳过的代价只是主界面里那项还会再
 * 提醒一次，不是把人锁在这一页。判断「还差几件」的逻辑在 [AndroidSetup] 里，这一页
 * 只负责把盘上的实际情况读出来交给它。
 *
 * 图形后端装到 `filesDir/natives/default`：那是「还没有实例时」启动页会用的同一个目录，
 * 所以这里装一次，之后建的第一个实例直接就有；已经有实例的用户，启动页会把它复制过去。
 */
@Composable
internal fun FirstRunGuideScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    val abi = remember { AndroidJavaCatalog.supportedAbi(Build.SUPPORTED_ABIS?.toList().orEmpty()) }
    val javaRoot = remember { context.filesDir.toFsPath().child("java") }
    val nativeRoot = remember { File(context.filesDir, "natives") }
    // 与 LaunchPage.nativeDirOf(null) 同一个路径：没有实例时两份代码认的是同一个目录。
    val sharedNativeDir = remember(nativeRoot) { nativeRoot.toFsPath().child("default") }

    val javaState = JavaInstallRunner.state.collectAsState().value
    val gfxState = GraphicsInstallRunner.state.collectAsState().value

    var renderer by remember { mutableStateOf(AndroidRenderer.DEFAULT) }
    var javaReady by remember { mutableStateOf(false) }
    var gfxReady by remember { mutableStateOf(false) }
    var updateChecked by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf("") }
    var checkingUpdate by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }

    /** 按盘上的实际情况列一遍可下的 JRE（装好了的也会列出来，只是 marked 成 installed）。 */
    fun offersNow(): List<AndroidJavaPackage> = if (abi == null) {
        emptyList()
    } else {
        AndroidJavaCatalog.packages(abi) { major ->
            val home = javaRoot.child("jre" + major + "-" + abi)
            if (AndroidJavaRuntimeService.canLaunch(home)) home.text else null
        }
    }

    var javaOffers by remember { mutableStateOf(offersNow()) }
    // 第一局该下哪一版：1.20.1 这类现代版本要 17，1.16 及更早要 8。引导页不下 8（它只在
    // 老版本上用得到），先给 17，装完这一版就能建出现代实例。
    val suggestedJava = javaOffers.firstOrNull { it.majorVersion == 17 } ?: javaOffers.firstOrNull()
    val gfxBundle = remember(renderer, abi) {
        if (abi == null) null else AndroidGraphicsCatalog.bundleOf(renderer, abi)
    }

    /** 重新按盘上的实际情况算一遍「哪几件好了」。装完一版、下完一套都会走到这里。 */
    fun rescan() {
        javaOffers = runCatching { offersNow() }.getOrDefault(emptyList())
        javaReady = javaOffers.any { it.installed }
        gfxReady = runCatching { gfxBundle?.isInstalled(sharedNativeDir) ?: false }.getOrDefault(false)
    }

    fun checkUpdate() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { UpdateChecker.check(strings = strings) }
            checkingUpdate = false
            updateChecked = true
            updateMessage = when (result) {
                is Outcome.Ok -> {
                    val r = result.value
                    if (r.hasUpdate) {
                        strings.androidGuideUpdateAvailable(r.latest?.version ?: "")
                    } else {
                        strings.androidGuideUpToDate(Brand.version)
                    }
                }
                is Outcome.Failed -> strings.androidGuideCheckFailed(result.reason.message)
                // 切走页面不算失败，什么都不写
                Outcome.Cancelled -> ""
            }
        }
    }

    LaunchedEffect(Unit) {
        rescan()
        checkUpdate()
    }
    // 装完一版 Java 或一套图形库之后重扫一次：doneAt 是单例里记的完成时刻。
    LaunchedEffect(javaState.doneAt) { rescan() }
    LaunchedEffect(gfxState.doneAt) { rescan() }
    // 换后端就是换一整套文件，就绪状态要跟着重算，否则选 Zink 会显示 GL4ES 的结果。
    LaunchedEffect(gfxBundle) { rescan() }

    /** 走完这一页：把时间戳写进设置，写失败也照走 —— 不能因为存不下设置就把人锁在外面。 */
    fun finish() {
        if (finishing) return
        finishing = true
        scope.launch {
            withContext(Dispatchers.IO) {
                runCancellableCatching {
                    val repo = AndroidServices.settings()
                    val settings = repo.load()
                    if (AndroidSetup.needed(settings)) {
                        repo.save(settings.copy(androidGuideAt = AndroidSetup.doneAt(System.currentTimeMillis())))
                    }
                }
            }
            finishing = false
            onDone()
        }
    }

    val progress = AndroidSetup.progress(
        listOfNotNull(
            SetupItem.JAVA.takeIf { javaReady },
            SetupItem.GRAPHICS.takeIf { gfxReady },
            SetupItem.UPDATE.takeIf { updateChecked },
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.XL, vertical = Space.LG),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(
            strings.androidGuideTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            progress.headline(strings),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (abi == null) {
            GuideCard {
                Text(
                    strings.androidGuideUnsupportedAbi(Build.SUPPORTED_ABIS.toList()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        // 一、Java 运行时
        GuideStep(
            index = 1,
            title = SetupItem.JAVA.labelOf(strings),
            ready = javaReady,
        ) {
            Text(
                strings.androidGuideJavaIntro,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (javaReady) {
                Text(
                    strings.androidGuideJavaReady,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (suggestedJava == null) {
                Text(
                    strings.androidGuideNoJavaPackage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { JavaInstallRunner.start(javaRoot, suggestedJava) },
                        enabled = !javaState.busy,
                    ) {
                        Text(
                            if (javaState.busy) {
                                strings.androidGuideDownloading
                            } else {
                                strings.androidGuideDownload(suggestedJava.label, megabytes(suggestedJava.totalBytes, strings))
                            },
                        )
                    }
                    if (javaState.busy) {
                        TextButton(onClick = { JavaInstallRunner.cancel() }) { Text(strings[UiText.GROUP_CANCEL]) }
                    }
                }
            }
            javaState.progress?.let { p ->
                LinearProgressIndicator(
                    progress = { p.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = AccessibleNames.progress(strings.androidGuideJavaInstallingAccessible, strings) },
                )
            }
            if (javaState.message.isNotBlank()) {
                Text(
                    javaState.message,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (javaState.failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        // 二、图形后端
        GuideStep(
            index = 2,
            title = SetupItem.GRAPHICS.labelOf(strings),
            ready = gfxReady,
        ) {
            Text(
                strings.androidGuideGfxIntro,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val options = remember(abi) { if (abi == null) emptyList() else AndroidGraphicsCatalog.renderersOn(abi) }
            if (abi != null) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    for (option in options) {
                        val optionBundle = AndroidGraphicsCatalog.bundleOf(option, abi)
                        OutlinedButton(
                            onClick = { renderer = option },
                            enabled = !gfxState.busy,
                        ) {
                            Text(
                                rendererPrefix(option == renderer) + option.labelOf(strings) +
                                    if (optionBundle == null) {
                                        strings.androidGuideGfxUpstreamMissing
                                    } else {
                                        strings.androidGuideGfxSize(megabytes(optionBundle.totalBytes, strings))
                                    },
                            )
                        }
                    }
                }
            }
            if (gfxBundle != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { GraphicsInstallRunner.start(sharedNativeDir, gfxBundle, strings) },
                        enabled = !gfxState.busy && !gfxReady,
                    ) {
                        Text(
                            when {
                                gfxState.busy -> strings.androidGuideDownloading
                                gfxReady -> strings.androidGuideGfxReady
                                else -> strings.androidGuideDownload(
                                    renderer.labelOf(strings),
                                    megabytes(gfxBundle.totalBytes, strings),
                                )
                            },
                        )
                    }
                    if (gfxState.busy) {
                        TextButton(onClick = { GraphicsInstallRunner.cancel() }) { Text(strings[UiText.GROUP_CANCEL]) }
                    }
                }
            }
            gfxState.progress?.let { p ->
                LinearProgressIndicator(
                    progress = { p.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = AccessibleNames.progress(strings.androidGuideGfxInstallingAccessible, strings) },
                )
            }
            if (gfxState.message.isNotBlank()) {
                Text(
                    gfxState.message,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (gfxState.failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Text(
                strings.androidGuideGfxInstalledAt(sharedNativeDir.text),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 三、检查更新
        GuideStep(
            index = 3,
            title = SetupItem.UPDATE.labelOf(strings),
            ready = updateChecked,
        ) {
            Text(
                strings.androidGuideUpdateIntro,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (updateMessage.isNotBlank()) {
                Text(updateMessage, style = MaterialTheme.typography.bodySmall)
            }
            if (checkingUpdate) {
                Text(
                    strings.androidGuideChecking,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                OutlinedButton(onClick = { checkUpdate() }) { Text(strings[UiText.UPDATE_CHECK_AGAIN]) }
            }
        }

        Button(
            onClick = { finish() },
            enabled = !finishing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(progress.primaryLabel(strings))
        }
        Text(
            strings.androidGuideSkipNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 一张「第 N 件」的卡：左边序号，右边内容；就绪时标题后面挂个勾。 */
@Composable
private fun GuideStep(
    index: Int,
    title: String,
    ready: Boolean,
    content: @Composable () -> Unit,
) {
    val strings = LocalUiStrings.current
    GuideCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (ready) "✓" else index.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (ready) {
                Text(
                    strings.androidGuideReady,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        content()
    }
}

@Composable
private fun GuideCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            content()
        }
    }
}

/** 选中项前面的圆点；不选时留等宽的空格，免得按钮文字左右跳。 */
private fun rendererPrefix(selected: Boolean): String = if (selected) "● " else "○ "
