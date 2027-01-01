package io.github.huang404yan.platypus.launcher.preview

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.auth.AccountBootstrap
import io.github.huang404yan.platypus.core.engine.auth.AccountSession
import io.github.huang404yan.platypus.core.engine.auth.Session
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.loadRegisteredInstances
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.pruneMissing
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsBundle
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.news.HttpTranslateService
import io.github.huang404yan.platypus.core.engine.news.NewsTranslateTargets
import io.github.huang404yan.platypus.core.engine.news.NewsTranslator
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsCatalog
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsInstaller
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchArgs
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibility
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssue
import io.github.huang404yan.platypus.core.engine.mods.ModCompatibilityIssueKind
import io.github.huang404yan.platypus.core.engine.mods.ModDependencyEnable
import io.github.huang404yan.platypus.core.engine.mods.ModQuickFix
import io.github.huang404yan.platypus.core.engine.mods.ModScanner
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchConfig
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchPreparation
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchPlanner
import io.github.huang404yan.platypus.core.engine.launch.megabytes
import io.github.huang404yan.platypus.core.engine.launch.labelOf
import io.github.huang404yan.platypus.core.engine.launch.noteOf
import io.github.huang404yan.platypus.core.engine.launch.AndroidRenderer
import io.github.huang404yan.platypus.core.engine.launch.GameLanguage
import io.github.huang404yan.platypus.core.engine.launch.GameOptions
import io.github.huang404yan.platypus.core.engine.launch.LaunchRequest
import io.github.huang404yan.platypus.core.engine.launch.LaunchPlanner
import io.github.huang404yan.platypus.core.engine.launch.NativesExtractor
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaCatalog
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaRuntimeService
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import io.github.huang404yan.platypus.core.engine.saves.SavesAutoBackup
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.launcher.preview.runtime.JvmBridge
import io.github.huang404yan.platypus.launcher.preview.runtime.JvmStartResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.settings.defaultSettingsFileOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/** 启动页状态提升到这里，所在 Layer 离开组合（切 Tab）后仍保留。 */
internal class LaunchPageState(val scope: CoroutineScope) {
    val root = mutableStateOf(AndroidServices.gameRoot().text)
    val instances = mutableStateOf<List<Instance>>(emptyList())
    val selected = mutableStateOf<Instance?>(null)
    val runtimes = mutableStateOf<List<JavaRuntime>>(emptyList())
    val javaExe = mutableStateOf("")
    val renderer = mutableStateOf(AndroidRenderer.DEFAULT)
    val username = mutableStateOf(LauncherSettings.DEFAULT_OFFLINE_USERNAME)
    val busy = mutableStateOf(false)
    val notice = mutableStateOf("")
    val prepValue = mutableStateOf<AndroidLaunchPreparation?>(null)
    val prepFingerprint = mutableStateOf<String?>(null)
    val exported = mutableStateOf("")
    val starting = mutableStateOf(false)
    val checkingStart = mutableStateOf(false)
    val pendingStart = mutableStateOf<AndroidLaunchPreparation?>(null)
    val pendingStartIssues = mutableStateOf<List<ModCompatibilityIssue>>(emptyList())
    val startNotice = mutableStateOf("")
    val sessionInfo = mutableStateOf<AccountSession?>(null)
    val activeUuid = mutableStateOf("")
    val accounts = mutableStateOf<List<StoredAccount>>(emptyList())
    val gameLanguage = mutableStateOf("")
    // 主页新闻卡片（H20）与新闻翻译（H15）的设置；读盘前先不显示，免得关掉显示的用户被先拉一次。
    val showNews = mutableStateOf(true)
    val newsCollapsed = mutableStateOf(false)
    val translateNews = mutableStateOf(false)
    val translateEndpoint = mutableStateOf("")
    val newsSettingsLoaded = mutableStateOf(false)
    val gfxCopiedAt = mutableStateOf(0L)
    private var newsTranslatorEndpoint: String? = null
    private var newsTranslatorInstance: NewsTranslator? = null
    var bootstrapped = false
    var lastAccountRevision = AccountRevision.value
    var lastGraphicsCopyKey: String? = null
    var lastSelectionDir: String? = null
    var selectionResolved = false

    fun clearPreparation() {
        prepValue.value = null
        prepFingerprint.value = null
        sessionInfo.value = null
        exported.value = ""
        pendingStart.value = null
        pendingStartIssues.value = emptyList()
    }

    /** 同一个端点复用同一个翻译器，让本地译文缓存在切页回来时还能命中。 */
    fun newsTranslatorFor(endpoint: String): NewsTranslator {
        val cached = newsTranslatorInstance
        if (cached != null && newsTranslatorEndpoint == endpoint) return cached
        val fresh = NewsTranslator(HttpTranslateService(endpoint = endpoint))
        newsTranslatorEndpoint = endpoint
        newsTranslatorInstance = fresh
        return fresh
    }
}

private fun launchInputFingerprint(
    root: String,
    selected: Instance?,
    javaExe: String,
    activeUuid: String,
    username: String,
    renderer: AndroidRenderer,
    abi: String?,
): String = listOf(
    root.trim(),
    selected?.directory.orEmpty(),
    selected?.name.orEmpty(),
    selected?.gameVersion.orEmpty(),
    selected?.loader?.name.orEmpty(),
    javaExe.trim(),
    activeUuid,
    username,
    renderer.toString(),
    abi.orEmpty(),
).joinToString("\u001f")

/**
 * 启动页（手机）。
 *
 * ## 它做到哪一步
 *
 * 手机上进游戏与电脑上完全是两件事：电脑是 `ProcessBuilder` 起一个 java 进程，
 * 手机要在**同一个进程里** `JVM_CreateJavaVM`，而且 OpenGL 得靠转译层翻译成 GLES。
 * 所以这一页不做「点一下进游戏」，它做到的是**进游戏之前的全部准备**：
 *
 * 1. 挑实例、挑 Java 运行时、挑图形后端；
 * 2. 六条自检（游戏目录 / Java 运行时 / 图形后端 / 渲染库 / 临时目录 / 原生库目录），
 *    哪条不过就说清是哪个路径上缺什么；
 * 3. 把应用内 JVM 要的那张参数表整个算出来并显示出来，可以导出成文件对照；
 * 4. 把版本 json 里的 natives 解压到实例自己的目录里；
 * 5. 自检全过之后，把这张参数表交给 JNI 层的 `JNI_CreateJavaVM` 真正起一个 JVM
 *    （`androidApp/src/main/cpp/jvm_bridge.c`，编成 libplatypus-jvm.so）。
 *
 * ## 最大的风险不在这一页
 *
 * Android 10 起，系统禁止应用从**可写目录** `dlopen` 原生库。而应用内 JVM 的
 * libjvm.so 按定义一定躺在 `/data/data/<包名>/files/java/...` 这种可写目录里 ——
 * 也就是说这台设备只要升到 Android 10 及以上，这一步很可能直接失败在
 * 「没能加载 libjvm.so」上。这是系统限制，不是参数拼错。
 *
 * 所以界面照样给「启动」按钮，但把这句话写在按钮旁边：**能起是运气，起不来不是 bug**。
 *
 * 图形那一层（GL4ES / Zink 转译）由这一页的「图形后端」卡片按需下载 ——
 * 那几份 `.so` 有四十来兆，随包分发等于让所有人替一个人付体积，所以选好后端点一下下到
 * 实例自己的 natives 目录里。下过就不再下；也留了「手动放入」的口子给上游没有预编译包的
 * 情况（LTW）。
 */
@Composable
internal fun LaunchPage() {
    val scope = rememberCoroutineScope()
    val state = remember { LaunchPageState(scope) }
    LaunchPage(state)
}

@Composable
internal fun LaunchPage(
    state: LaunchPageState,
    language: LauncherLanguage = LauncherLanguage.systemDefault(),
) {
    val context = LocalContext.current
    val strings = LocalUiStrings.current
    val scope = state.scope
    val abi = remember { AndroidJavaCatalog.supportedAbi(Build.SUPPORTED_ABIS?.toList().orEmpty()) }
    val javaRoot = remember { context.filesDir.toFsPath().child("java") }
    val nativeRoot = remember { File(context.filesDir, "natives").toFsPath() }
    val tmpDir = remember { context.cacheDir.toFsPath() }
    val service = remember(javaRoot, abi, strings) { AndroidJavaRuntimeService(javaRoot, abi, strings = strings, preferences = AndroidServices.downloadPreferences) }

    var root by state.root
    var instances by state.instances
    var selected by state.selected
    var runtimes by state.runtimes
    var javaExe by state.javaExe
    var renderer by state.renderer
    var username by state.username
    var busy by state.busy
    var notice by state.notice
    var exported by state.exported
    var starting by state.starting
    var checkingStart by state.checkingStart
    var pendingStart by state.pendingStart
    var pendingStartIssues by state.pendingStartIssues
    var startNotice by state.startNotice
    var fixingMissingDeps by remember { mutableStateOf(false) }
    var missingFixStatus by remember { mutableStateOf("") }
    var missingFixFailed by remember { mutableStateOf(false) }
    // 缺前置那条里「其实装着只是被停用了」的项（dependencyId → 启用哪个文件）。
    // 算它要扫 mods 目录，放 IO 线程；弹窗里按它决定那颗按钮是「启用它」还是「补装前置」。
    var missingEnableOptions by remember { mutableStateOf<Map<String, ModDependencyEnable>>(emptyMap()) }
    var sessionInfo by state.sessionInfo
    var activeUuid by state.activeUuid
    var accounts by state.accounts
    var gameLanguage by state.gameLanguage
    var showNews by state.showNews
    var newsCollapsed by state.newsCollapsed
    var translateNews by state.translateNews
    var translateEndpoint by state.translateEndpoint
    var newsSettingsLoaded by state.newsSettingsLoaded
    var gfxCopiedAt by state.gfxCopiedAt
    val graphicsState = GraphicsInstallRunner.state.collectAsState().value

    fun currentFingerprint(): String = launchInputFingerprint(root, selected, javaExe, activeUuid, username, renderer, abi)
    val fingerprint = currentFingerprint()
    val prep = state.prepValue.value.takeIf { state.prepFingerprint.value == fingerprint }

    /** 这个实例的 natives 目录：一个实例一份，免得两个版本互相盖掉。 */
    fun nativeDirOf(instance: Instance?): FsPath {
        val raw = instance?.directory.orEmpty().trim().trim('"')
        val name = raw.replace('\\', '/').trimEnd('/').substringAfterLast('/')
        return if (name.isBlank()) nativeRoot.child("default") else nativeRoot.child(name)
    }

    // 引导页把一套图形后端下在 natives/default（那时还没有实例）。已经有实例的人不该为
    // 此再下一次四十兆，所以第一次进到某个实例时把那份复制过来 —— 只复制，不删原件。
    val sharedNativeDir = remember(nativeRoot) { nativeRoot.child("default") }
    val gfxCopyKey = listOf(abi.orEmpty(), selected?.directory.orEmpty(), graphicsState.doneAt.toString(), renderer.toString()).joinToString("|")
    LaunchedEffect(gfxCopyKey) {
        if (state.lastGraphicsCopyKey == gfxCopyKey) return@LaunchedEffect
        state.lastGraphicsCopyKey = gfxCopyKey
        scope.launch {
            val bundle = AndroidGraphicsCatalog.bundleOf(renderer, abi.orEmpty()) ?: return@launch
            val target = nativeDirOf(selected)
            if (target.text == sharedNativeDir.text) return@launch
            if (runCancellableCatching { bundle.isInstalled(target) }.getOrDefault(false)) return@launch
            if (!runCancellableCatching { bundle.isInstalled(sharedNativeDir) }.getOrDefault(false)) return@launch
            val copied = withContext(Dispatchers.IO) {
                AndroidGraphicsInstaller.copyTo(target, sharedNativeDir, bundle)
            }
            if (copied > 0) {
                notice = strings.androidLaunchGfxCopied(copied, target.text)
                gfxCopiedAt = System.currentTimeMillis()
            }
        }
    }

    /** 启动页只读身份，不建身份：读的是账号文件里已有的名单和当前选中的那一个。 */
    fun loadIdentities() {
        scope.launch {
            val dir = File(root.trim().ifBlank { AndroidServices.gameRoot().text })
            val pair = withContext(Dispatchers.IO) {
                androidLaunchOrFailure({ " " to emptyList() }) {
                    val stored = AccountBootstrap.settings(dir.toFsPath())
                    (stored?.activeAccountUuid.orEmpty()) to AccountBootstrap.list(dir.toFsPath())
                }
            }
            activeUuid = pair.first
            accounts = pair.second
        }
    }

    /**
     * 换身份只写一个字段（activeAccountUuid），不碰账号文件本身。
     * 换完把上一次自检的产物清掉：那份 prep 里的令牌与 jvmArgs 属于上一个人，
     * 留着不清会让「自检通过」和屏幕上的身份对不上。
     */
    fun pickIdentity(key: String) {
        activeUuid = key
        state.clearPreparation()
        scope.launch {
            val dir = File(root.trim().ifBlank { AndroidServices.gameRoot().text })
            withContext(Dispatchers.IO) { androidLaunchOrFailure({ Unit }) { AccountBootstrap.markActive(dir.toFsPath(), key) } }
            // 写盘之后再喊：侧栏那粒「我现在是谁」和本页都订阅这个计数器，
            // 先喊会把它们读回旧值（markActive 还没落盘），界面上闪一下再变回来。
            AccountRevision.bump()
        }
    }

    fun scan() {
        val dir = parsePath(root)
        busy = true
        scope.launch {
            val list = withContext(Dispatchers.IO) {
                val registered = loadRegisteredInstances {
                    AndroidServices.instances(dir).list()
                }
                val scan = InstanceScanner.scan(dir, strings)
                // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
                val live = pruneMissing(registered, scan.versionNames, scan.root)
                mergeInstances(live.kept, scan.instances, scan.libraryVersions)
            }
            instances = list
            busy = false
            notice = if (list.isEmpty()) strings.androidLaunchNoInstancesScanned else ""
            selected = selected?.let { old -> list.firstOrNull { it.directory == old.directory } } ?: list.firstOrNull()
        }
    }

    fun reloadJava(prefer: Instance?) {
        scope.launch {
            val list = withContext(Dispatchers.IO) {
                androidLaunchOrFailure({ emptyList<JavaRuntime>() }) { service.installedRuntimes() }
            }
            runtimes = list
            // 只认完全相等的主版本：1.16.5 跑在 Java 17 上是直接崩，不是慢一点。
            val major = prefer?.let { GameJavaRules.requiredMajor(it.gameVersion) }
            val found = list.firstOrNull { it.majorVersion == major } ?: list.firstOrNull()
            javaExe = found?.let { File(File(it.path), "bin/java").absolutePath }.orEmpty()
        }
    }

    fun prepare() {
        val instance = selected ?: run { notice = strings.androidLaunchPickInstanceFirst; return }
        val deviceAbi = abi ?: run {
            notice = strings.androidLaunchNoJavaAbi(AndroidJavaCatalog.ABIS)
            return
        }
        val exe = javaExe.trim()
        if (exe.isBlank()) { notice = strings.androidLaunchNeedRuntime; return }
        val expectedFingerprint = currentFingerprint()
        val gameRoot = File(root.trim().ifBlank { AndroidServices.gameRoot().text }).toFsPath()
        val offlineName = username
        val rendererAtStart = renderer
        busy = true
        scope.launch {
            // 换身份可能要联网（微软是刷新令牌、外置服还要下一份 authlib-injector），失败要单独说清
            // 是这一步 —— 混进「自检本身出错了」里，用户会跑去查图形库。
            var stage = ""
            val resolved = withContext(Dispatchers.IO) {
                androidLaunchAttempt {
                    AccountBootstrap.resolve(
                        gameRoot = gameRoot,
                        offlineName = offlineName,
                        onStage = { text -> stage = text },
                        strings = strings,
                    )
                }
            }
            val session = resolved.getOrElse {
                busy = false
                state.clearPreparation()
                notice = strings.androidLaunchIdentityFailed(stage, describe(it, strings))
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    val runtime = JavaRuntime(
                        path = exe,
                        majorVersion = GameJavaRules.requiredMajor(instance.gameVersion),
                    )
                    val request = LaunchRequest(
                        instance = instance,
                        java = runtime,
                        session = session.session,
                        jvmArgs = session.jvmArgs,
                    )
                    AndroidLaunchPlanner.prepare(
                        request = request,
                        config = AndroidLaunchConfig(
                            abi = deviceAbi,
                            androidRelease = Build.VERSION.RELEASE.orEmpty(),
                            renderer = rendererAtStart,
                            tmpDir = tmpDir,
                            nativeDir = nativeDirOf(instance),
                        ),
                        strings = strings,
                    )
                }
            }
            busy = false
            if (currentFingerprint() != expectedFingerprint) {
                state.clearPreparation()
                return@launch
            }
            result.fold(
                onSuccess = {
                    state.prepFingerprint.value = expectedFingerprint
                    state.prepValue.value = it
                    sessionInfo = session
                    exported = ""
                    notice = it.summary(strings)
                },
                onFailure = {
                    state.clearPreparation()
                    notice = strings.androidLaunchSelfCheckError(describe(it, strings))
                },
            )
        }
    }

    fun extractNatives() {
        val plan = prep?.plan ?: run { notice = strings.androidLaunchSelfCheckFirst; return }
        val target = nativeDirOf(selected)
        busy = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    val result = NativesExtractor.extract(plan.nativeArchives, target, strings)
                    strings.androidLaunchExtracted(result.extracted, target.text, result.warnings)
                }.getOrElse { strings.androidLaunchExtractFailed(describe(it, strings)) }
            }
            busy = false
            notice = text
        }
    }

    fun exportArgs() {
        val current = prep ?: run { notice = strings.androidLaunchSelfCheckFirst; return }
        if (current.fullCommand.isEmpty()) { notice = strings.androidLaunchNothingToExport; return }
        busy = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    // 用的是自检那一刻的令牌。自检没换过身份（sessionInfo 为空）时打不了码，
                    // 那就如实写出来 —— 参数表本身得是真的（[LaunchPlanner.dumpCommandLine] 在
                    // 令牌为空时原样写，与这里的老做法一致）。
                    val session = sessionInfo?.session ?: Session("", "", "")
                    LaunchPlanner.dumpCommandLine(
                        gameDir = current.env.gameDir,
                        versionName = "android",
                        arguments = current.fullCommand,
                        session = session,
                    )?.text
                }.getOrElse { strings.androidLaunchWriteFailed(describe(it, strings)) } ?: strings.androidLaunchWriteFailedNoLogDir
            }
            busy = false
            exported = text
            notice = if (text.startsWith(strings.androidLaunchWriteFailedPrefix)) text else strings.androidLaunchArgsExportedTo(text)
        }
    }

    /**
     * 游戏正常退出后跑一轮自动备份，返回一句要拼到提示里的话。
     *
     * 策略从 settings.json 现读而不是缓存：用户可能刚在「存档」页把间隔改过，
     * 读一次只有几毫秒，省这点时间换来「改了不生效」的困惑不划算。
     * 备份失败不抛 —— 游戏已经跑完了，不该因为备份把成功的那一局说成失败。
     */
    suspend fun autoBackup(preparation: AndroidLaunchPreparation): String {
        return androidLaunchOrFailure({ strings.autoBackupFailed(it.message ?: it.javaClass.simpleName) }) {
            val gameRoot = parsePath(root.trim().ifBlank { AndroidServices.gameRoot().text })
            val stored = AndroidServices.settings(gameRoot).load()
            val policy: AutoBackupPolicy = LauncherSettings.policyOf(stored)
            if (!policy.enabled) {
                ""
            } else {
                val result = SavesAutoBackup.run(
                    gameDir = preparation.env.gameDir,
                    gameRoot = gameRoot,
                    policy = policy,
                    strings = strings,
                )
                when {
                    // 有失败就不算成，哪怕别的世界备成了：用户得知道有一个没进备份。
                    result.failed.isNotEmpty() -> strings.autoBackupFailed(result.summary(strings) + strings.savesAutoSummaryEnd)
                    result.hasWork -> strings.autoBackupDone(result.summary(strings) + strings.savesAutoSummaryEnd)
                    else -> ""
                }
            }
        }
    }

    /**
     * 真正启动：[JvmBridge.start] 会一直在调用线程上跑到游戏退出，所以必须扔进后台线程。
     *
     * 失败时把原因留在界面上 —— 这里几乎每一种失败（没有 JNI 层、加载不了 libjvm.so、
     * JVM 造不出来、主类找不到）都是用户自己改不了的系统或环境问题，
     * 一句「启动失败」等于什么都没说。
     */
    fun executeStart(current: AndroidLaunchPreparation) {
        if (starting) return
        if (!current.ready || state.prepValue.value !== current || state.prepFingerprint.value != currentFingerprint()) {
            startNotice = strings.androidLaunchSelfCheckFirst
            return
        }
        starting = true
        startNotice = ""
        scope.launch {
            // 语言要在 JVM 起之前写进 options.txt —— 游戏一启动就读它，慢一步这一局不算数。
            // 设置里「跟随系统」存的是空串，resolve 会把它映射成这台手机的语言 —— 这里不能再
            // 用 isBlank 挡一道：那样「跟随系统」就成了什么都不干，用户以为没生效。
            // 写失败不拦启动：语言没切成顶多是界面还是旧语言，比不让人进游戏强。
            val langNote = withContext(Dispatchers.IO) {
                val file = GameOptions.fileOf(current.env.gameDir)
                when (val written = GameOptions.ensureLang(current.env.gameDir, gameLanguage)) {
                    is GameOptions.LangWrite.Already -> strings.androidLaunchLangAlready(written.lang)
                    is GameOptions.LangWrite.Written -> strings.androidLaunchLangWritten(written.lang)
                    is GameOptions.LangWrite.Failed ->
                        strings.androidLaunchLangFailed(written.lang, file.text)
                }
            }
            val outcome = withContext(Dispatchers.IO) {
                runCancellableCatching { JvmBridge.start(current, strings) }
                    .getOrElse { JvmStartResult.Failed(strings.androidLaunchStartThrew(describe(it, strings))) }
            }
            // 正常退出才自动备份：进程非零退出、或者 JVM 没起来时，存档可能正处在
            // 写盘的中间状态，这时候打包容易把一个半截的世界钉成「最后一份好备份」。
            val backupNote = if (outcome is JvmStartResult.Ok) {
                withContext(Dispatchers.IO) { autoBackup(current) }
            } else {
                ""
            }
            starting = false
            startNotice = buildString {
                append(langNote)
                append(backupNote)
                append(
                    when (outcome) {
                        is JvmStartResult.Ok -> strings.androidLaunchGameExited
                        is JvmStartResult.Failed -> outcome.message
                    },
                )
            }
        }
    }

    fun startGame() {
        val current = prep ?: run { startNotice = strings.androidLaunchSelfCheckFirst; return }
        if (!current.ready) { startNotice = strings.androidLaunchSelfCheckNotPassed; return }
        if (starting || checkingStart) return
        checkingStart = true
        pendingStart = null
        pendingStartIssues = emptyList()
        scope.launch {
            try {
                val checked = withContext(Dispatchers.IO) {
                    runCancellableCatching { ModCompatibility.check(ModScanner.modsDir(current.env.gameDir)) }
                }
                val report = checked.getOrNull()
                val stillCurrent = state.prepValue.value === current && state.prepFingerprint.value == currentFingerprint()
                if (report == null) {
                    val error = checked.exceptionOrNull()
                    startNotice = strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty())
                } else if (!stillCurrent) {
                    startNotice = strings.androidLaunchSelfCheckFirst
                } else if (report.issues.isEmpty()) {
                    executeStart(current)
                } else {
                    pendingStart = current
                    pendingStartIssues = report.issues
                    missingFixStatus = ""
                    missingFixFailed = false
                }
            } finally {
                checkingStart = false
            }
        }
    }

    /** 启动前兼容性弹窗里的「补装前置」：复用依赖树求解与安装，装完重查；全清就接着启动。 */
    suspend fun installMissingDependencies(dependencyIds: List<String>) {
        val target = pendingStart ?: return
        if (fixingMissingDeps) return
        val ids = dependencyIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return
        fixingMissingDeps = true
        missingFixFailed = false
        missingFixStatus = strings[UiText.MODS_DEP_RESOLVING]
        try {
            val modsDir = ModScanner.modsDir(target.env.gameDir)
            val owner = selected
            val loader = (owner?.loader ?: LoaderKind.FABRIC)
                .takeIf { it != LoaderKind.VANILLA && it != LoaderKind.OTHER } ?: LoaderKind.FABRIC
            val result = withContext(Dispatchers.IO) {
                ModQuickFix.installMissing(
                    gameDir = target.env.gameDir,
                    dependencyIds = ids,
                    gameVersion = owner?.gameVersion?.trim()?.ifBlank { null },
                    loader = loader,
                    strings = strings,
                    preferences = AndroidServices.downloadPreferences,
                    onStep = { step -> missingFixStatus = step },
                )
            }
            when (result) {
                is Outcome.Ok -> {
                    val fix = result.value
                    val summary = ModQuickFix.describeFix(fix, strings)
                    missingFixFailed = fix.failed.isNotEmpty()
                    val checked = withContext(Dispatchers.IO) {
                        runCancellableCatching { ModCompatibility.check(modsDir) }
                    }
                    val report = checked.getOrNull()
                    if (report == null) {
                        val error = checked.exceptionOrNull()
                        missingFixFailed = true
                        missingFixStatus = listOf(summary, strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty()))
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        return
                    }
                    pendingStartIssues = report.issues
                    missingFixStatus = summary
                    if (report.issues.isEmpty()) {
                        pendingStart = null
                        pendingStartIssues = emptyList()
                        missingFixStatus = ""
                        missingFixFailed = false
                        startNotice = summary
                        if (!starting && !checkingStart && state.prepValue.value === target &&
                            state.prepFingerprint.value == currentFingerprint()
                        ) {
                            executeStart(target)
                        }
                    }
                }
                is Outcome.Failed -> {
                    missingFixFailed = true
                    missingFixStatus = strings.modsDepsInstallFailed(result.reason.message)
                }
                Outcome.Cancelled -> {
                    missingFixStatus = strings[UiText.MOD_INSTALL_CANCELLED]
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            missingFixFailed = true
            missingFixStatus = strings.modsDepsInstallFailed(e.message ?: e.toString())
        } finally {
            fixingMissingDeps = false
        }
    }

    /**
     * 启动前兼容性弹窗里的「启用它」：前置其实装在 mods 里只是被停用了，
     * 改回 .jar 再重查兼容性；全部解决就接着启动，还剩问题就留在弹窗里如实显示。
     */
    suspend fun enableDisabledDependency(fileName: String) {
        val target = pendingStart ?: return
        if (fixingMissingDeps) return
        if (fileName.isBlank()) return
        fixingMissingDeps = true
        missingFixFailed = false
        try {
            val modsDir = ModScanner.modsDir(target.env.gameDir)
            val result = withContext(Dispatchers.IO) {
                ModQuickFix.enableDisabled(modsDir, fileName, strings)
            }
            when (result) {
                is Outcome.Ok -> {
                    val checked = withContext(Dispatchers.IO) {
                        runCancellableCatching { ModCompatibility.check(modsDir) }
                    }
                    val report = checked.getOrNull()
                    if (report == null) {
                        val error = checked.exceptionOrNull()
                        missingFixFailed = true
                        missingFixStatus = strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty())
                        return
                    }
                    pendingStartIssues = report.issues
                    missingFixStatus = ""
                    if (report.issues.isEmpty()) {
                        pendingStart = null
                        pendingStartIssues = emptyList()
                        missingFixFailed = false
                        if (!starting && !checkingStart && state.prepValue.value === target &&
                            state.prepFingerprint.value == currentFingerprint()
                        ) {
                            executeStart(target)
                        }
                    }
                }
                is Outcome.Failed -> {
                    missingFixFailed = true
                    missingFixStatus = result.reason.message
                }
                Outcome.Cancelled -> {
                    missingFixStatus = strings[UiText.MOD_INSTALL_CANCELLED]
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            missingFixFailed = true
            missingFixStatus = e.message ?: e.toString()
        } finally {
            fixingMissingDeps = false
        }
    }

    /**
     * 启动前兼容性弹窗里的「升级前置」：版本不符时把已装的旧版本换成满足范围的新版本。
     * 走更新事务（装新包、旧包停用、失败回滚），装完重查兼容性：全清就接着启动。
     */
    suspend fun upgradeMismatchedDependency(dependencyId: String, requiredRange: String) {
        val target = pendingStart ?: return
        if (fixingMissingDeps) return
        val id = dependencyId.trim()
        if (id.isEmpty()) return
        fixingMissingDeps = true
        missingFixFailed = false
        missingFixStatus = strings[UiText.MODS_DEP_RESOLVING]
        try {
            val modsDir = ModScanner.modsDir(target.env.gameDir)
            val owner = selected
            val loader = (owner?.loader ?: LoaderKind.FABRIC)
                .takeIf { it != LoaderKind.VANILLA && it != LoaderKind.OTHER } ?: LoaderKind.FABRIC
            val historyFile = root.trim().takeIf { it.isNotEmpty() }
                ?.let { AndroidServices.configFiles(parsePath(it)).modUpdates }
            val result = withContext(Dispatchers.IO) {
                ModQuickFix.upgradeDependency(
                    gameDir = target.env.gameDir,
                    dependencyId = id,
                    requiredRange = requiredRange,
                    gameVersion = owner?.gameVersion?.trim()?.ifBlank { null },
                    loader = loader,
                    instanceDir = owner?.directory.orEmpty(),
                    historyFile = historyFile,
                    strings = strings,
                    preferences = AndroidServices.downloadPreferences,
                    onStep = { step -> missingFixStatus = step },
                )
            }
            when (result) {
                is Outcome.Ok -> {
                    val record = result.value
                    val summary = strings.modUpdated(
                        record.toVersion,
                        record.toFile,
                        record.oldDisabledFile?.let { strings.modOldDisabled(it) }.orEmpty(),
                    )
                    val checked = withContext(Dispatchers.IO) {
                        runCancellableCatching { ModCompatibility.check(modsDir) }
                    }
                    val report = checked.getOrNull()
                    if (report == null) {
                        val error = checked.exceptionOrNull()
                        missingFixFailed = true
                        missingFixStatus = listOf(summary, strings.modLaunchCheckFailed(error?.message ?: error?.toString().orEmpty()))
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        return
                    }
                    pendingStartIssues = report.issues
                    missingFixStatus = summary
                    if (report.issues.isEmpty()) {
                        pendingStart = null
                        pendingStartIssues = emptyList()
                        missingFixStatus = ""
                        missingFixFailed = false
                        startNotice = summary
                        if (!starting && !checkingStart && state.prepValue.value === target &&
                            state.prepFingerprint.value == currentFingerprint()
                        ) {
                            executeStart(target)
                        }
                    }
                }
                is Outcome.Failed -> {
                    missingFixFailed = true
                    missingFixStatus = result.reason.message
                }
                Outcome.Cancelled -> {
                    missingFixStatus = strings[UiText.MOD_INSTALL_CANCELLED]
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            missingFixFailed = true
            missingFixStatus = e.message ?: e.toString()
        } finally {
            fixingMissingDeps = false
        }
    }

    // 选文件那个回调是 remember 的，捕获的是首次组合的变量值，得用最新的这份。
    val latestSelected by rememberUpdatedState(selected)
    val latestRenderer by rememberUpdatedState(renderer)
    val pickLibrary = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val instance = latestSelected
        val target = nativeDirOf(instance).child(latestRenderer.libraryName)
        busy = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCancellableCatching {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: return@runCancellableCatching strings.androidLaunchNoInputStream
                    val copied = input.use { source -> AndroidGraphicsInstaller.saveLibrary(target, source) }
                    if (copied is Outcome.Failed) {
                        return@runCancellableCatching strings.androidLaunchWriteIntoFailed(copied.reason.message)
                    }
                    val bytes = (copied as? Outcome.Ok)?.value ?: 0L
                    strings.androidLaunchLibraryCopied(target.text, bytes)
                }.getOrElse { strings.androidLaunchCopyFailed(describe(it, strings)) }
            }
            busy = false
            notice = text
        }
    }

    LaunchedEffect(Unit) {
        // 每次回到启动页都重读新闻设置：设置页改完返回时卡片要立刻按新开关显示或不拉取。
        val newsStore = AndroidServices.settings(parsePath(root))
        val newsStored = androidLaunchAttempt { newsStore.load() }.getOrNull()
        newsStored?.let {
            showNews = it.showNews
            newsCollapsed = it.newsCollapsed
            translateNews = it.translateNews
            translateEndpoint = it.translateEndpoint
        }
        newsSettingsLoaded = true
        if (state.bootstrapped) return@LaunchedEffect
        state.bootstrapped = true
        username = newsStored?.offlineUsername ?: LauncherSettings.DEFAULT_OFFLINE_USERNAME
        gameLanguage = newsStored?.gameLanguage.orEmpty()
        loadIdentities()
        scan()
        reloadJava(null)
    }

    fun persistNewsCollapsed(collapsed: Boolean) {
        newsCollapsed = collapsed
        val store = AndroidServices.settings(parsePath(root))
        scope.launch {
            withContext(Dispatchers.IO) {
                androidLaunchAttempt { store.edit { it.copy(newsCollapsed = collapsed) } }
            }
        }
    }

    // 账号页那边登录/切换/移除之后会 bump 一次，这里跟着把名单重读一遍。
    LaunchedEffect(AccountRevision.value) {
        val revision = AccountRevision.value
        if (state.lastAccountRevision == revision) return@LaunchedEffect
        state.lastAccountRevision = revision
        if (revision > 0) loadIdentities()
    }

    LaunchedEffect(selected?.directory) {
        val directory = selected?.directory
        if (state.selectionResolved && state.lastSelectionDir == directory) return@LaunchedEffect
        state.selectionResolved = true
        state.lastSelectionDir = directory
        if (selected != null) reloadJava(selected)
    }

    // 自检结果只能对应生成它时的那组输入；任何输入变动都让旧结果失效。
    LaunchedEffect(fingerprint) {
        if (state.prepFingerprint.value != null && state.prepFingerprint.value != fingerprint) {
            state.clearPreparation()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Space.MD),
        ) {
        AndroidPageTitle(
            title = strings[UiText.PAGE_LAUNCH],
            description = strings.androidLaunchHeaderNote,
            strings = strings,
        )

        if (newsSettingsLoaded && showNews) {
            AndroidNewsCard(
                collapsed = newsCollapsed,
                onCollapsedChange = { persistNewsCollapsed(it) },
                translateEnabled = translateNews,
                translateTargetLanguage = if (translateNews) NewsTranslateTargets.of(language) else null,
                translator = if (translateNews) state.newsTranslatorFor(translateEndpoint) else null,
            )
        }

        LaunchCard(strings.androidModsGameDirLabel) {
            OutlinedTextField(
                value = root,
                onValueChange = { root = it },
                label = { Text(strings.androidModsGameDirLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                OutlinedButton(onClick = { scan() }, enabled = !busy) { Text(strings[UiText.MOD_RESCAN]) }
                Text(
                    if (instances.isEmpty()) strings.androidLaunchNoInstancesYet else strings.androidLaunchFoundInstances(instances.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.MD),
                )
            }
        }

        LaunchCard(strings[UiText.ANDROID_TAB_INSTANCE]) {
            if (instances.isEmpty()) {
                LaunchHint(strings.androidLaunchNoSelectableInstance)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.XS),
                ) {
                    items(instances, key = { it.directory }) { instance ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .touchTargetClickable { selected = instance }
                                .padding(vertical = Space.SM),
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            Text(
                                if (selected?.directory == instance.directory) "●" else "○",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected?.directory == instance.directory) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    instance.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    strings.androidLaunchInstanceLine(
                                        instance.loader.name,
                                        instance.gameVersion,
                                        GameJavaRules.requiredMajor(instance.gameVersion),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        LaunchCard(strings[UiText.LAUNCH_JAVA_TITLE]) {
            if (runtimes.isEmpty()) {
                LaunchHint(strings.androidLaunchNoRuntimeInstalled)
            } else {
                runtimes.forEach { runtime ->
                    val path = File(File(runtime.path), "bin/java").absolutePath
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .touchTargetClickable { javaExe = path }
                            .padding(vertical = Space.SM),
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        Text(
                            if (javaExe == path) "●" else "○",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (javaExe == path) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Column {
                            Text("Java " + runtime.majorVersion, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                runtime.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        LaunchCard(strings.androidLaunchGfxTitle) {
            val gfxAbi = abi.orEmpty()
            val gfxDir = nativeDirOf(selected)
            val gfxBundle = remember(renderer, gfxAbi) { AndroidGraphicsCatalog.bundleOf(renderer, gfxAbi) }
            // 装完那一刻盘上的东西变了，但 Composition 不知道 —— 用 doneAt 当钥匙重扫一次。
            val gfxReady = remember(gfxBundle, gfxDir.text, graphicsState.doneAt, gfxCopiedAt) {
                runCatching { gfxBundle?.isInstalled(gfxDir) ?: false }.getOrDefault(false)
            }
            val gfxOptions = remember(gfxAbi) { AndroidGraphicsCatalog.renderersOn(gfxAbi) }
            if (gfxAbi.isBlank()) {
                LaunchHint(
                    strings.androidLaunchNoGfxAbi(Build.SUPPORTED_ABIS.toList(), AndroidGraphicsCatalog.ABIS.toList()),
                )
            } else {
                gfxOptions.forEach { option ->
                    val optionBundle = AndroidGraphicsCatalog.bundleOf(option, gfxAbi)
                    val optionReady = optionBundle != null &&
                        runCatching { optionBundle.isInstalled(gfxDir) }.getOrDefault(false)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .touchTargetClickable { renderer = option }
                            .padding(vertical = Space.SM),
                        horizontalArrangement = Arrangement.spacedBy(Space.SM),
                    ) {
                        Text(
                            if (renderer == option) "●" else "○",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (renderer == option) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Column {
                            Text(option.labelOf(strings), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (optionBundle == null) {
                                    strings.androidLaunchGfxUpstreamMissing
                                } else {
                                    option.noteOf(strings) + " · " + (
                                        if (optionReady) {
                                            strings.androidLaunchGfxReady
                                        } else {
                                            strings.androidLaunchGfxNeedDownload(megabytes(optionBundle.totalBytes, strings))
                                        }
                                        )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text(
                    strings.androidLaunchGfxTargetDir(gfxDir.text),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                )

                val show = graphicsState.progress
                if (show != null) {
                    LinearProgressIndicator(
                        progress = { show.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = AccessibleNames.progress(strings.androidLaunchGfxInstallingAccessible, strings) },
                    )
                }
                if (graphicsState.message.isNotBlank()) {
                    Text(
                        graphicsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (graphicsState.failed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                    if (graphicsState.busy) {
                        OutlinedButton(onClick = { GraphicsInstallRunner.cancel() }) { Text(strings.androidLaunchGfxCancel) }
                    } else if (gfxBundle != null && !gfxReady) {
                        Button(onClick = { GraphicsInstallRunner.start(gfxDir, gfxBundle, strings) }) {
                            Text(strings.androidLaunchGfxDownload(megabytes(gfxBundle.totalBytes, strings)))
                        }
                    }
                    OutlinedButton(onClick = { pickLibrary.launch(arrayOf("*/*")) }, enabled = !busy) {
                        Text(strings.androidLaunchGfxManual(renderer.libraryName))
                    }
                }
                if (gfxBundle != null && gfxReady && !graphicsState.busy) {
                    OutlinedButton(
                        onClick = {
                            val removed = AndroidGraphicsInstaller.remove(gfxDir, gfxBundle)
                            notice = strings.androidLaunchGfxRemoved(removed, gfxDir.text)
                        },
                        enabled = !busy,
                    ) { Text(strings.androidLaunchGfxRemove) }
                }
                OutlinedButton(onClick = { extractNatives() }, enabled = !busy && prep?.plan != null) {
                    Text(strings.androidLaunchExtractNatives)
                }
                LaunchHint(strings.androidLaunchGfxNote)
            }
        }
        LaunchCard(strings.androidLaunchIdentityTitle) {
            // 身份在启动页选，不放账号页：启动页回答的是「今天用谁、玩哪个版本」，
            // 换身份之后唯一要做的事就是重做自检 —— 两件事在同一屏，少跳一次就少一次用错号。
            // 账号页仍然负责「添一个新身份」（登录、外置服、填应用 ID）。
            val offlineActive = activeUuid.isBlank()
            IdentityRow(
                title = strings.androidLaunchOfflineTitle,
                detail = strings.androidLaunchOfflineDetail,
                selected = offlineActive,
                enabled = !busy,
                onClick = { pickIdentity("") },
            )
            accounts.forEach { account ->
                IdentityRow(
                    title = account.name,
                    detail = if (account.isYggdrasil) strings[UiText.LAUNCH_ID_AUTH_TITLE] else strings.androidLaunchMsTitle,
                    selected = AccountBootstrap.matches(account, activeUuid),
                    enabled = !busy,
                    onClick = { pickIdentity(AccountBootstrap.settingValueOf(account)) },
                )
            }
            if (offlineActive) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(strings[UiText.LAUNCH_OFFLINE_NAME]) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (accounts.isEmpty()) {
                LaunchHint(strings.androidLaunchNoAccounts)
            }
            val who = sessionInfo
            Text(
                if (who == null) {
                    strings.androidLaunchNoSelfCheckIdentity
                } else {
                    strings.androidLaunchUsingIdentity(who.label)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (who != null && !who.isOffline) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            LaunchHint(strings.androidLaunchIdentityChangedNote)
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Space.SM),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Button(onClick = { prepare() }, enabled = !busy && selected != null) {
                Text(if (busy) strings.androidLaunchSelfCheckRunning else strings.androidLaunchSelfCheckButton)
            }
            OutlinedButton(onClick = { exportArgs() }, enabled = !busy && prep?.fullCommand?.isNotEmpty() == true) {
                Text(strings.androidLaunchExportArgs)
            }
        }

        if (startNotice.isNotBlank()) {
            LaunchHint(startNotice, error = startNotice != strings.androidLaunchGameExited)
        }

        if (notice.isNotBlank()) {
            val isError = notice.startsWith(strings.androidLaunchSelfCheckError("")) ||
                notice.startsWith(strings.androidLaunchCopyFailed("")) ||
                notice.startsWith(strings.androidLaunchExtractFailed("")) ||
                notice.startsWith(strings.androidLaunchWriteFailedPrefix);
            LaunchHint(notice, error = isError);
        }

        val current = prep
        if (current != null) {
            LaunchCard(if (current.ready) strings.androidLaunchSelfCheckOk else strings.androidLaunchSelfCheckFailedTitle) {
                Text(
                    current.summary(strings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (current.ready) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
                current.checks.forEach { check ->
                    Column {
                        Text(
                            (if (check.ok) "· " else "× ") + check.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (check.ok) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                        if (!check.ok) {
                            Text(
                                check.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                if (current.notes.isNotEmpty()) {
                    current.notes.forEach { note ->
                        Text(
                            note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (current.fullCommand.isNotEmpty()) {
                LaunchCard(strings.androidLaunchArgsTitle(current.fullCommand.size)) {
                    SelectionContainer {
                        Text(
                            current.fullCommand.joinToString(System.lineSeparator()),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    if (exported.isNotBlank() && !exported.startsWith(strings.androidLaunchWriteFailedPrefix)) {
                        Text(
                            strings.androidLaunchArgsWrittenTo(exported),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        LaunchHint(
            strings.androidLaunchNativeNote,
        )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.SM),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.SM),
            ) {
                Text(
                    if (JvmBridge.available) strings.androidLaunchJniReady else strings.androidLaunchJniMissing(JvmBridge.loadFailure),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (JvmBridge.available) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { startGame() },
                    enabled = !busy && !starting && !checkingStart && prep?.ready == true,
                ) {
                    Text(if (starting) strings.androidLaunchGameRunning else strings[UiText.PAGE_LAUNCH])
                }
            }
        }
    }

    // 弹窗里每条缺前置先问一遍禁用清单：前置只是被停用时按钮换成「启用它」。
    // 扫 mods 目录是 IO，放协程里算；问题列表一变（装完/启用完）就重算，按钮跟着换。
    LaunchedEffect(pendingStartIssues) {
        val target = pendingStart
        missingEnableOptions = if (target == null || pendingStartIssues.isEmpty()) {
            emptyMap()
        } else {
            withContext(Dispatchers.IO) {
                val modsDir = ModScanner.modsDir(target.env.gameDir)
                pendingStartIssues.mapNotNull { issue ->
                    ModQuickFix.enableOptionFor(modsDir, issue)?.let { issue.dependencyId.lowercase() to it }
                }.toMap()
            }
        }
    }

    val candidateStart = pendingStart
    if (candidateStart != null && pendingStartIssues.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {
                if (fixingMissingDeps) return@AlertDialog
                pendingStart = null
                pendingStartIssues = emptyList()
                missingFixStatus = ""
                missingFixFailed = false
            },
            title = { Text(strings.modLaunchCompatibilityTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
                    Text(strings.modLaunchCompatibilityBody)
                    pendingStartIssues.forEach { issue ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Space.SM),
                        ) {
                            Text(
                                androidLaunchCompatibilityIssueText(strings, issue),
                                modifier = Modifier.weight(1f),
                            )
                            if (issue.kind == ModCompatibilityIssueKind.MISSING_DEPENDENCY ||
                                issue.kind == ModCompatibilityIssueKind.VERSION_MISMATCH
                            ) {
                                val enable = if (issue.kind == ModCompatibilityIssueKind.MISSING_DEPENDENCY) {
                                    missingEnableOptions[issue.dependencyId.lowercase()]
                                } else {
                                    null
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            when {
                                                enable != null -> enableDisabledDependency(enable.fileName)
                                                issue.kind == ModCompatibilityIssueKind.VERSION_MISMATCH ->
                                                    upgradeMismatchedDependency(issue.dependencyId, issue.requiredRange)
                                                else -> installMissingDependencies(listOf(issue.dependencyId))
                                            }
                                        }
                                    },
                                    enabled = !fixingMissingDeps,
                                ) {
                                    Text(
                                        strings[
                                            when {
                                                enable != null -> UiText.MOD_LAUNCH_ENABLE_MISSING
                                                issue.kind == ModCompatibilityIssueKind.VERSION_MISMATCH ->
                                                    UiText.MOD_LAUNCH_UPGRADE_MISSING
                                                else -> UiText.MOD_LAUNCH_INSTALL_MISSING
                                            }
                                        ],
                                    )
                                }
                            }
                        }
                    }
                    if (missingFixStatus.isNotBlank()) {
                        Text(
                            missingFixStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (missingFixFailed) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !fixingMissingDeps, onClick = {
                    pendingStart = null
                    pendingStartIssues = emptyList()
                    missingFixStatus = ""
                    missingFixFailed = false
                    if (!starting && !checkingStart && prep?.ready == true && state.prepValue.value === candidateStart && state.prepFingerprint.value == currentFingerprint()) {
                        executeStart(candidateStart)
                    }
                }) { Text(strings.modLaunchAnyway) }
            },
            dismissButton = {
                TextButton(enabled = !fixingMissingDeps, onClick = {
                    pendingStart = null
                    pendingStartIssues = emptyList()
                    missingFixStatus = ""
                    missingFixFailed = false
                }) { Text(strings[UiText.INSTANCE_CANCEL]) }
            },
        )
    }
}

private fun androidLaunchCompatibilityIssueText(strings: UiStrings, issue: ModCompatibilityIssue): String =
    when (issue.kind) {
        ModCompatibilityIssueKind.MISSING_DEPENDENCY ->
            strings.modCompatibilityMissing(issue.requiredByTitle, issue.dependencyId)
        ModCompatibilityIssueKind.VERSION_MISMATCH ->
            strings.modCompatibilityVersionMismatch(
                issue.requiredByTitle,
                issue.dependencyId,
                issue.requiredRange,
                issue.installedVersion.orEmpty(),
            )
    }

/** 一行可选的身份：左边标题 + 一句说明，右边一个圆点表示选没选中。 */
@Composable
private fun IdentityRow(
    title: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .touchTargetClickable(enabled = enabled, onClick = onClick)
            .padding(vertical = Space.SM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // 用文字而不是 RadioButton：这一行本身可点，RadioButton 会再画一个圆
        // 外加它自己的点击区域，两种选中态容易打架。
        val strings = LocalUiStrings.current
        Text(
            text = if (selected) strings.androidLaunchSelected else strings.androidLaunchSelect,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LaunchCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun LaunchHint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
