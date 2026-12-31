package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.runtime.JavaDiagnosis
import io.github.huang404yan.platypus.core.engine.runtime.JavaRecommendation
import io.github.huang404yan.platypus.core.engine.runtime.JavaRecommender
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeOffer
import io.github.huang404yan.platypus.core.engine.runtime.JavaVerdict
import io.github.huang404yan.platypus.core.engine.runtime.ManagedJava
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

internal data class JavaTabData(
    val offers: List<JavaRuntimeOffer>,
    val detected: List<JavaRuntime>,
    val owned: List<Instance>,
)

internal suspend fun <T> javaTabAttempt(read: suspend () -> T): Result<T> =
    try {
        Result.success(read())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

internal suspend fun loadJavaTabData(
    catalog: suspend () -> List<JavaRuntimeOffer>,
    detect: suspend () -> List<JavaRuntime>,
    listOwned: suspend () -> List<Instance>,
): Outcome<JavaTabData> = withContext(Dispatchers.IO) {
    try {
        val offers = catalog()
        val local = detect()
        val owned = try {
            listOwned()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 实例读失败不该连带整页报错：没有实例列表就只是少一张卡。
            emptyList()
        }
        Outcome.Ok(JavaTabData(offers, local, owned))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.Failed(
            FailureReason(
                stage = "java-tab",
                message = e.message ?: e.javaClass.simpleName,
            ),
        )
    }
}

/**
 * 「设置 → Java」：让用户自己挑一份 Java 下回来。
 *
 * 以前只有启动页那个「自动补 Java N」按钮：它能救急，但用户看不见全貌 ——
 * 不知道这台机器上已经有几份 Java、不知道启动器把运行时下到了哪儿、也没法主动
 * 提前装好某个版本（比如知道要玩 1.20.1 的 Forge，先备一份 17）。
 * 这一页把官方清单摊平成一张表：8 / 16 / 17 / 21 / 25，已装的标出来，没装的给下载按钮。
 *
 * 两处刻意的取舍：
 * - **下载不探测本机**。用户点「下载」就是要一份启动器自己管理的运行时
 *   （在 <启动器目录>/java/ 下、删得掉、不会被系统 Java 更新牵连）。
 *   「本机有没有能用的」是「启动」页那个按钮该操心的事（见 [JavaRuntimeService.ensure]）。
 * - **不做高版本顶替**。表里每一项都是精确主版本，界面也不推荐「装个更高的凑合用」：
 *   1.16.5 的 Forge 在 Java 16+ 上会直接崩（[GameJavaRules] 里那条规则就是这么来的）。
 */
@Composable
internal fun JavaTab(
    backend: LauncherBackend?,
    gameRoot: String,
    refreshTick: Int = 0,
    launcherDir: FsPath? = backend?.launcherDir,
    /** 两档渲染差异（docs/94 R6）：完整档卡片分区、简洁档单层加分隔线。默认完整档：未传即保持旧渲染。 */
    uiMode: UiMode = UiMode.FULL,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()

    var offers by remember { mutableStateOf<List<JavaRuntimeOffer>>(emptyList()) }
    var detected by remember { mutableStateOf<List<JavaRuntime>>(emptyList()) }
    // 这一页要回答的不只是「有哪些 Java」，还有「我手上这几个版本各自够不够」。
    var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf("") }
    var detecting by remember { mutableStateOf(false) }

    var installing by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(0f) }
    var installingMajor by remember { mutableStateOf(0) }
    var notice by remember { mutableStateOf("") }
    var noticeIsError by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf("") }
    // 待确认删除的那一份；不问一句就从盘上抹掉 150 MB 太狠。
    var pendingDelete by remember { mutableStateOf<JavaRuntime?>(null) }

    // 认作「托管的」所有根：启动器目录的 java/（新版）与游戏目录的 runtime/（老版本）都算。
    // 拿不到启动器目录时只剩后一个 —— 老用户的那份仍删得掉，只是界面上不会出现新版那份。
    // 去重按解析后的路径 —— 老位置的运行时可能是链接指向新位置，两串文字不同、落盘上是同一份。
    // 这一步在 core 里（ManagedJava.rootsOf），界面不再自己碰平台层的路径解析。
    val runtimeRoots = remember(launcherDir, gameRoot) {
        ManagedJava.rootsOf(launcherDir, if (gameRoot.isBlank()) null else parsePath(gameRoot))
    }

    fun rootProblem(): String? {
        if (backend == null) return strings[UiText.JAVA_NO_BACKEND]
        if (launcherDir == null && gameRoot.isBlank()) {
            return strings[UiText.JAVA_NO_ROOT]
        }
        return null
    }

    suspend fun reload() {
        if (backend == null) {
            loading = false
            catalogError = strings[UiText.JAVA_NO_BACKEND]
            return
        }
        loading = true
        catalogError = ""
        try {
            val result = loadJavaTabData(
                catalog = { backend.javaRuntimes.catalog(strings) },
                detect = { backend.javaRuntimes.detect() },
                listOwned = { backend.instances.list() },
            )
            when (result) {
                is Outcome.Ok -> {
                    val data = result.value
                    offers = data.offers
                    detected = data.detected
                    instances = data.owned
                    if (data.offers.isEmpty()) {
                        catalogError = strings[UiText.JAVA_CATALOG_EMPTY]
                    }
                }
                is Outcome.Failed -> catalogError = strings.javaCatalogFailed(result.reason.message)
                Outcome.Cancelled -> return
            }
        } finally {
            loading = false
        }
    }

    fun download(offer: JavaRuntimeOffer) {
        if (backend == null || installing.isNotBlank()) return
        val rootIssue = rootProblem()
        if (rootIssue != null) {
            notice = rootIssue
            noticeIsError = true
            return
        }
        installing = offer.component
        installingMajor = offer.majorVersion
        progress = 0f
        noticeIsError = false
        notice = ""
        scope.launch {
            val result = backend.javaRuntimes.download(offer.majorVersion, offer.component, strings) { fraction ->
                progress = fraction
            }
            installing = ""
            when (result) {
                is Outcome.Ok -> {
                    notice = strings.javaDownloadDone(offer.majorVersion, result.value.path)
                    noticeIsError = false
                    reload()
                }
                is Outcome.Failed -> {
                    notice = describeFailure(result.reason.message, result.reason.hint)
                    noticeIsError = true
                }
                Outcome.Cancelled -> {
                    notice = strings.javaDownloadCancelled()
                    noticeIsError = false
                }
            }
        }
    }

    // 游戏目录变了要重读（清单里「已装」的判定靠它），侧边栏点「↻」也要重读。
    LaunchedEffect(backend, gameRoot, refreshTick) { reload() }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.MD)) {
        SettingCard(strings[UiText.JAVA_RUNTIME_CARD_TITLE], strings[UiText.JAVA_RUNTIME_CARD_DESC], uiMode = uiMode) {
            Text(
                strings[UiText.JAVA_RUNTIME_CARD_HINT],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (loading) {
                Text(strings[UiText.JAVA_READING_CATALOG], style = MaterialTheme.typography.bodySmall)
            }
            if (catalogError.isNotBlank()) {
                Text(
                    catalogError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (installing.isNotBlank()) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            // 旁边那行写着「正在下载 Java 17（42%）」，读屏念数字前得先说清是什么。
                            contentDescription = strings.javaProgressLabel(installingMajor)
                        },
                )
                Text(
                    strings.javaDownloadProgress(installingMajor, (progress * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (offers.isNotEmpty()) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp).padding(Space.XS)) {
                        items(offers, key = { it.component }) { offer ->
                            RuntimeRow(
                                strings = strings,
                                offer = offer,
                                busy = installing.isNotBlank(),
                                downloading = installing == offer.component,
                                // 2026-12-26 回执 BF-16：本机探测到同一主版本的 Java 时，下载按钮让位给
                                //「本机已有」提示，避免重复下载一份。
                                hasLocal = detected.any { it.majorVersion == offer.majorVersion },
                                onDownload = { download(offer) },
                            )
                        }
                    }
                }
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.JAVA_NEED_CARD_TITLE],
            strings[UiText.JAVA_NEED_CARD_DESC],
            uiMode = uiMode,
        ) {
            if (instances.isEmpty()) {
                Text(
                    strings[UiText.JAVA_NO_INSTANCES],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // 按主版本归并再算：几十个实例往往只需要两三种 Java，逐个算既慢又会把同一句话说很多遍。
                val grouped = instances
                    .groupBy { GameJavaRules.requiredMajor(it.gameVersion) }
                    .entries
                    .sortedBy { it.key }
                for (entry in grouped) {
                    val major = entry.key
                    val owned = entry.value
                    val rec = JavaRecommender.recommend(major, detected, offers)
                    JavaNeedRow(
                        strings = strings,
                        major = major,
                        instances = owned,
                        recommendation = rec,
                        busy = installing.isNotBlank(),
                        onDownload = { rec.offer?.let { download(it) } },
                    )
                }
            }
        }

        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(strings[UiText.JAVA_DETECTED_CARD_TITLE], strings[UiText.JAVA_DETECTED_CARD_DESC], uiMode = uiMode) {
            OutlinedButton(
                onClick = {
                    if (backend == null) return@OutlinedButton
                    scope.launch {
                        detecting = true
                        // 点了「重新探测」就得真去探，不能 30 秒内的缓存糊弄过去。
                        javaTabAttempt {
                            withContext(Dispatchers.IO) { backend.javaRuntimes.detect(useCache = false) }
                        }
                            .onSuccess { detected = it }
                            .onFailure {
                                notice = strings.javaRedetectFailed(it.message ?: it.javaClass.simpleName)
                                noticeIsError = true
                            }
                        detecting = false
                    }
                },
                enabled = backend != null && !detecting,
            ) {
                Text(
                    if (detecting) strings[UiText.JAVA_DETECTING] else strings[UiText.JAVA_REDETECT],
                )
            }
            if (detected.isEmpty()) {
                Text(
                    strings[UiText.JAVA_NONE_DETECTED],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                for (runtime in detected) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        Text(
                            "Java " + runtime.majorVersion,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            runtime.path + if (runtime.managed) strings.javaManagedMark() else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        // 只给「启动器自己下的、且确实落在托管目录里」的那几份画删除。
                        // 系统 JDK、PCL/HMCL 留下的 runtime 在探测结果里也有，但删它们不是我们该干的事。
                        if (ManagedJava.removable(runtime, runtimeRoots)) {
                            TextButton(
                                onClick = { pendingDelete = runtime },
                                enabled = deleting.isBlank(),
                            ) {
                                Text(
                                    if (deleting == runtime.path) {
                                        strings[UiText.JAVA_DELETING]
                                    } else {
                                        strings[UiText.JAVA_DELETE]
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 删除确认：说清楚删的是哪一份、删了会怎样。
        val doomed = pendingDelete
        if (doomed != null) {
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text(strings[UiText.JAVA_DELETE_TITLE]) },
                text = {
                    Text(
                        "Java " + doomed.majorVersion + "\n" + doomed.path +
                            strings.javaDeleteConfirmBody(),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingDelete = null
                            if (backend == null) return@TextButton
                            deleting = doomed.path
                            scope.launch {
                                val removed = javaTabAttempt {
                                    withContext(Dispatchers.IO) { backend.javaRuntimes.remove(doomed, strings) }
                                }
                                deleting = ""
                                removed.onSuccess { ok ->
                                    if (ok) {
                                        notice = strings.javaDeleted(doomed.majorVersion, doomed.path)
                                        noticeIsError = false
                                        reload()
                                    } else {
                                        // 具体原因在桌面实现里（lastRemoveError），界面拿不到类型，
                                        // 用一条通用说法兜底。
                                        notice = strings[UiText.JAVA_DELETE_FAILED]
                                        noticeIsError = true
                                    }
                                }.onFailure {
                                    notice = strings.javaDeleteFailed(
                                        doomed.majorVersion,
                                        it.message ?: it.javaClass.simpleName,
                                    )
                                    noticeIsError = true
                                }
                            }
                        },
                    ) { Text(strings[UiText.JAVA_DELETE]) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) {
                        Text(strings[UiText.JAVA_DELETE_CANCEL])
                    }
                },
            )
        }

        // 诊断卡放在「已经找到」之后：先看见有什么，再看这几份有没有毛病。
        // 判据全在 core 的 JavaDiagnosis 里，这里只负责把三档画成三种颜色。
        val diagnosis = remember(detected, instances, runtimeRoots) {
            JavaDiagnosis.inspect(
                runtimes = detected,
                requiredMajors = instances.map { GameJavaRules.requiredMajor(it.gameVersion) }.distinct(),
                runtimeRoots = runtimeRoots,
                hostArch = System.getProperty("os.arch").orEmpty(),
                strings = strings,
            )
        }
        if (uiMode == UiMode.SIMPLE) SimpleSectionDivider()
        SettingCard(
            strings[UiText.JAVA_DIAG_CARD_TITLE],
            strings[UiText.JAVA_DIAG_CARD_DESC],
            uiMode = uiMode,
        ) {
            Text(
                javaDiagnosisCounts(diagnosis, strings) + "　" + diagnosis.headline(strings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            for (finding in diagnosis.findings) {
                val color = when (finding.level) {
                    JavaDiagnosis.Level.PROBLEM -> MaterialTheme.colorScheme.error
                    JavaDiagnosis.Level.WARN -> MaterialTheme.colorScheme.tertiary
                    JavaDiagnosis.Level.OK -> MaterialTheme.colorScheme.primary
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.SM),
                ) {
                    Text(
                        when (finding.level) {
                            JavaDiagnosis.Level.PROBLEM -> strings[UiText.JAVA_LEVEL_PROBLEM]
                            JavaDiagnosis.Level.WARN -> strings[UiText.JAVA_LEVEL_WARN]
                            JavaDiagnosis.Level.OK -> strings[UiText.JAVA_LEVEL_OK]
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = color,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(finding.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            finding.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        NoticeFade(notice) { shown ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (noticeIsError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ),
            ) {
                Text(shown, Modifier.padding(Space.MD), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** 简洁档的分区界线：完整档靠卡片底色分界，不画线（与 SettingsPage 同款，跨文件不可见只好各复制一份）。 */
@Composable
private fun SimpleSectionDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    )
}

/** 表里的一行：Java 主版本 + 官方版本号 + 已装标记或下载按钮。 */
@Composable
private fun RuntimeRow(
    strings: UiStrings,
    offer: JavaRuntimeOffer,
    busy: Boolean,
    downloading: Boolean,
    hasLocal: Boolean,
    onDownload: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (downloading) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = Space.MD, vertical = Space.SM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Java " + offer.majorVersion,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                offer.versionName + " · " + offer.component,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // 跨模块的属性没有智能转换，先取到局部变量再判空。
            val installedAt = offer.installedPath
            if (offer.installed && !installedAt.isNullOrBlank()) {
                Text(
                    installedAt,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (downloading) {
            Text(strings[UiText.JAVA_DOWNLOADING], style = MaterialTheme.typography.labelSmall)
        } else if (offer.installed) {
            Text(
                strings[UiText.JAVA_INSTALLED],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        } else if (hasLocal) {
            Text(
                strings[UiText.JAVA_LOCAL_PREFERRED],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            Button(onClick = onDownload, enabled = !busy) { Text(strings[UiText.JAVA_DOWNLOAD]) }
        }
    }
}

/**
 * 「某个主版本要的 Java，本机够不够」一行。
 *
 * 为什么按主版本归并而不是逐实例列：几十个实例往往只要两三种 Java，
 * 逐条列会把同一个结论重复很多遍，真正的差异（哪个版本没 Java）反而被淹没。
 *
 * 右边那颗按钮只在「本机没有、而清单里正好有这项」时才出现 ——
 * 缺的版本官方没有时给一颗点了会失败的按钮，比不给更糟。
 */
@Composable
private fun JavaNeedRow(
    strings: UiStrings,
    major: Int,
    instances: List<Instance>,
    recommendation: JavaRecommendation,
    busy: Boolean,
    onDownload: () -> Unit,
) {
    val tint = when (recommendation.verdict) {
        JavaVerdict.READY -> MaterialTheme.colorScheme.primary
        JavaVerdict.CAN_DOWNLOAD -> MaterialTheme.colorScheme.onSurface
        JavaVerdict.NOT_AVAILABLE, JavaVerdict.UNKNOWN_NEED -> MaterialTheme.colorScheme.error
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.XS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Java " + major,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = tint,
            )
            // 名字最多点三个，剩下的折成「等 N 个」：这一行的结论跟具体是哪个版本无关。
            val names = instances.map { it.name.ifBlank { it.id } }
            Text(
                strings.javaNeedNames(names, names.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                JavaRecommender.describe(recommendation, strings),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (recommendation.verdict == JavaVerdict.READY) {
            Text(
                strings[UiText.JAVA_ENOUGH],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        } else if (recommendation.verdict == JavaVerdict.CAN_DOWNLOAD && recommendation.offer != null) {
            Button(onClick = onDownload, enabled = !busy) { Text(strings[UiText.JAVA_DOWNLOAD]) }
        }
    }
}
