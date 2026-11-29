package io.github.huang404yan.platypus.launcher.preview

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.auth.AccountBootstrap
import io.github.huang404yan.platypus.core.engine.auth.AccountSession
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceScanner
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.mergeInstances
import io.github.huang404yan.platypus.core.engine.instance.pruneMissing
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsBundle
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsCatalog
import io.github.huang404yan.platypus.core.engine.launch.AndroidGraphicsInstaller
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchArgs
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchConfig
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchPreparation
import io.github.huang404yan.platypus.core.engine.launch.AndroidLaunchPlanner
import io.github.huang404yan.platypus.core.engine.launch.megabytes
import io.github.huang404yan.platypus.core.engine.launch.AndroidRenderer
import io.github.huang404yan.platypus.core.engine.launch.GameLanguage
import io.github.huang404yan.platypus.core.engine.launch.GameOptions
import io.github.huang404yan.platypus.core.engine.launch.LaunchRequest
import io.github.huang404yan.platypus.core.engine.launch.NativesExtractor
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaCatalog
import io.github.huang404yan.platypus.core.engine.runtime.AndroidJavaRuntimeService
import io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.saves.AutoBackupPolicy
import io.github.huang404yan.platypus.core.engine.saves.SavesAutoBackup
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.settings.JsonSettingsRepository
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import io.github.huang404yan.platypus.launcher.preview.runtime.JvmBridge
import io.github.huang404yan.platypus.launcher.preview.runtime.JvmStartResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parsePath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.engine.settings.defaultSettingsFileOf
import io.github.huang404yan.platypus.core.contract.fs.parent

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val abi = remember { AndroidJavaCatalog.supportedAbi(Build.SUPPORTED_ABIS?.toList().orEmpty()) }
    val javaRoot = remember { context.filesDir.toFsPath().child("java") }
    val nativeRoot = remember { File(context.filesDir, "natives").toFsPath() }
    val tmpDir = remember { context.cacheDir.toFsPath() }
    val service = remember(javaRoot, abi) { AndroidJavaRuntimeService(javaRoot, abi) }

    var root by remember { mutableStateOf(defaultGameRoot()) }
    var instances by remember { mutableStateOf<List<Instance>>(emptyList()) }
    var selected by remember { mutableStateOf<Instance?>(null) }
    var runtimes by remember { mutableStateOf<List<JavaRuntime>>(emptyList()) }
    var javaExe by remember { mutableStateOf("") }
    var renderer by remember { mutableStateOf(AndroidRenderer.DEFAULT) }
    var username by remember { mutableStateOf(LauncherSettings.DEFAULT_OFFLINE_USERNAME) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var prep by remember { mutableStateOf<AndroidLaunchPreparation?>(null) }
    var exported by remember { mutableStateOf("") }
    var starting by remember { mutableStateOf(false) }
    var startNotice by remember { mutableStateOf("") }
    // 最近一次自检换出来的登录身份。界面上要如实显示这一局用的是谁 —— 用着离线号却以为
    // 自己登录着，是进服务器被踢之后才发现的，那时候已经说不清了。
    var sessionInfo by remember { mutableStateOf<AccountSession?>(null) }
    // 身份在启动页就能换：activeUuid 存的是账号的 key（没有横线的小写 UUID），
    // 空串表示离线。换完必须重新自检 —— 令牌与 jvmArgs 都是自检那一刻的产物。
    var activeUuid by remember { mutableStateOf("") }
    var accounts by remember { mutableStateOf<List<StoredAccount>>(emptyList()) }
    // 设置里选的语言，空串 = 跟随系统。真正落盘在 startGame 起 JVM 之前，
    // 因为那是唯一一次会读 options.txt 的时机（与桌面端同一个 GameOptions）。
    var gameLanguage by remember { mutableStateOf("") }
    // 图形后端下载进度来自进程级单例：切走再回来还能看到下到哪儿了。
    val graphicsState = GraphicsInstallRunner.state.collectAsState().value

    /** 这个实例的 natives 目录：一个实例一份，免得两个版本互相盖掉。 */
    fun nativeDirOf(instance: Instance?): FsPath {
        val raw = instance?.directory.orEmpty().trim().trim('"')
        val name = raw.replace('\\', '/').trimEnd('/').substringAfterLast('/')
        return if (name.isBlank()) nativeRoot.child("default") else nativeRoot.child(name)
    }

    // 引导页把一套图形后端下在 natives/default（那时还没有实例）。已经有实例的人不该为
    // 此再下一次四十兆，所以第一次进到某个实例时把那份复制过来 —— 只复制，不删原件。
    val sharedNativeDir = remember(nativeRoot) { nativeRoot.child("default") }
    var gfxCopiedAt by remember { mutableStateOf(0L) }
    LaunchedEffect(abi, selected?.directory, graphicsState.doneAt) {
        val bundle = AndroidGraphicsCatalog.bundleOf(renderer, abi.orEmpty()) ?: return@LaunchedEffect
        val target = nativeDirOf(selected)
        if (target.text == sharedNativeDir.text) return@LaunchedEffect
        if (runCatching { bundle.isInstalled(target) }.getOrDefault(false)) return@LaunchedEffect
        if (!runCatching { bundle.isInstalled(sharedNativeDir) }.getOrDefault(false)) return@LaunchedEffect
        val copied = withContext(Dispatchers.IO) {
            runCatching {
                LocalFiles.makeDirs(target)
                var count = 0
                for (file in bundle.files) {
                    val source = sharedNativeDir.child(file.name)
                    if (!LocalFiles.isFile(source)) continue
                    LocalFiles.copy(source, target.child(file.name))
                    count++
                }
                count
            }.getOrDefault(0)
        }
        if (copied > 0) {
            notice = "从 natives/default 复制了 " + copied + " 个图形后端文件到 " + target.text
            gfxCopiedAt = System.currentTimeMillis()
        }
    }

    /** 启动页只读身份，不建身份：读的是账号文件里已有的名单和当前选中的那一个。 */
    fun loadIdentities() {
        scope.launch {
            val dir = File(root.trim().ifBlank { defaultGameRoot() })
            val pair = withContext(Dispatchers.IO) {
                runCatching {
                    val stored = AccountBootstrap.settings(dir.toFsPath())
                    (stored?.activeAccountUuid.orEmpty()) to AccountBootstrap.list(dir.toFsPath())
                }.getOrDefault(" " to emptyList())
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
        sessionInfo = null
        prep = null
        exported = " "
        scope.launch {
            val dir = File(root.trim().ifBlank { defaultGameRoot() })
            withContext(Dispatchers.IO) { runCatching { AccountBootstrap.markActive(dir.toFsPath(), key) } }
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
                val registered = runCatching {
                    JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(dir)).list()
                }.getOrNull().orEmpty()
                val scan = InstanceScanner.scan(dir)
                // 登记的实例可能早就在资源管理器里被删了，只摘展示、不写盘（理由见 pruneMissing）。
                val live = pruneMissing(registered, scan.versionNames, scan.root)
                mergeInstances(live.kept, scan.instances, scan.libraryVersions)
            }
            instances = list
            busy = false
            notice = if (list.isEmpty()) "这个目录里没找到实例。先去「下载」页装一个版本。" else ""
            selected = selected?.let { old -> list.firstOrNull { it.directory == old.directory } } ?: list.firstOrNull()
        }
    }

    fun reloadJava(prefer: Instance?) {
        scope.launch {
            val list = withContext(Dispatchers.IO) {
                runCatching { service.installedRuntimes() }.getOrDefault(emptyList())
            }
            runtimes = list
            // 只认完全相等的主版本：1.16.5 跑在 Java 17 上是直接崩，不是慢一点。
            val major = prefer?.let { GameJavaRules.requiredMajor(it.gameVersion) }
            val found = list.firstOrNull { it.majorVersion == major } ?: list.firstOrNull()
            javaExe = found?.let { File(File(it.path), "bin/java").absolutePath }.orEmpty()
        }
    }

    fun prepare() {
        val instance = selected ?: run { notice = "先选一个实例。"; return }
        val deviceAbi = abi ?: run { notice = "这台机器的架构没有对应的 Java 包（支持的是 " + AndroidJavaCatalog.ABIS.joinToString("、") + "）。"; return }
        val exe = javaExe.trim()
        if (exe.isBlank()) { notice = "先到「Java」页装一个运行时，再回来做自检。"; return }
        busy = true
        scope.launch {
            // 换身份可能要联网（微软是刷新令牌、外置服还要下一份 authlib-injector），失败要单独说清
            // 是这一步 —— 混进「自检本身出错了」里，用户会跑去查图形库。
            var stage = ""
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    AccountBootstrap.resolve(
                        gameRoot = File(root.trim().ifBlank { defaultGameRoot() }).toFsPath(),
                        offlineName = username,
                        onStage = { text -> stage = text },
                    )
                }
            }
            val session = resolved.getOrElse {
                busy = false
                prep = null
                notice = (if (stage.isBlank()) "" else "（" + stage + "）") + "换登录身份失败：" + describe(it)
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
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
                            renderer = renderer,
                            tmpDir = tmpDir,
                            nativeDir = nativeDirOf(instance),
                        ),
                    )
                }
            }
            busy = false
            result.fold(
                onSuccess = { prep = it; sessionInfo = session; exported = ""; notice = it.summary },
                onFailure = { prep = null; notice = "自检本身出错了：" + describe(it) },
            )
        }
    }

    fun extractNatives() {
        val plan = prep?.plan ?: run { notice = "先做一次自检。"; return }
        val target = nativeDirOf(selected)
        busy = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val result = NativesExtractor.extract(plan.nativeArchives, target)
                    val builder = StringBuilder()
                    builder.append("解压了 ").append(result.extracted).append(" 个文件到 ").append(target.text)
                    if (result.warnings.isNotEmpty()) {
                        builder.append('；').append(result.warnings.joinToString("；"))
                    }
                    builder.toString()
                }.getOrElse { "解压失败：" + describe(it) }
            }
            busy = false
            notice = text
        }
    }

    fun exportArgs() {
        val current = prep ?: run { notice = "先做一次自检。"; return }
        if (current.fullCommand.isEmpty()) { notice = "自检还没过，没有参数表可导出。"; return }
        busy = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val logs = current.env.gameDir.child("logs")
                    LocalFiles.makeDirs(logs)
                    val file = logs.child("platypus-launch-android.txt")
                    // 用的是自检那一刻的令牌。自检没换过身份（sessionInfo 为空）时打不了码，
                    // 那就如实写出来 —— 参数表本身得是真的。
                    val token = sessionInfo?.session?.accessToken.orEmpty()
                    val body = current.fullCommand.joinToString(System.lineSeparator()) { arg ->
                        if (token.isNotBlank() && arg.contains(token)) arg.replace(token, "***") else arg
                    }
                    LocalFiles.writeText(file, body + System.lineSeparator())
                    file.text
                }.getOrElse { "写文件失败：" + describe(it) }
            }
            busy = false
            exported = text
            notice = if (text.startsWith("写文件失败")) text else "参数表已写到 " + text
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
        return runCatching {
            val gameRoot = parsePath(root.trim().ifBlank { defaultGameRoot() })
            val stored = JsonSettingsRepository(JsonSettingsRepository.defaultFile(gameRoot)).load()
            val policy: AutoBackupPolicy = LauncherSettings.policyOf(stored)
            if (!policy.enabled) {
                ""
            } else {
                val result = SavesAutoBackup.run(
                    gameDir = preparation.env.gameDir,
                    gameRoot = gameRoot,
                    policy = policy,
                )
                when {
                    // 有失败就不算成，哪怕别的世界备成了：用户得知道有一个没进备份。
                    result.failed.isNotEmpty() -> "自动备份没做成：" + result.summary() + "。"
                    result.hasWork -> "已自动备份存档：" + result.summary() + "。"
                    else -> ""
                }
            }
        }.getOrElse { "自动备份没做成：" + (it.message ?: it.javaClass.simpleName) }
    }

    /**
     * 真正启动：[JvmBridge.start] 会一直在调用线程上跑到游戏退出，所以必须扔进后台线程。
     *
     * 失败时把原因留在界面上 —— 这里几乎每一种失败（没有 JNI 层、加载不了 libjvm.so、
     * JVM 造不出来、主类找不到）都是用户自己改不了的系统或环境问题，
     * 一句「启动失败」等于什么都没说。
     */
    fun startGame() {
        val current = prep ?: run { startNotice = "先做一次自检。"; return }
        if (!current.ready) { startNotice = "自检还没过，先把上面标红的几条处理掉。"; return }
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
                    is GameOptions.LangWrite.Already -> "游戏语言已经是 " + written.lang + "。"
                    is GameOptions.LangWrite.Written -> "游戏语言写成 " + written.lang + "。"
                    is GameOptions.LangWrite.Failed ->
                        "没能把游戏语言写成 " + written.lang + "（" + file.text + " 可能没有写权限）。"
                }
            }
            val outcome = withContext(Dispatchers.IO) {
                runCatching { JvmBridge.start(current) }
                    .getOrElse { JvmStartResult.Failed("启动时抛了异常：" + describe(it)) }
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
                        is JvmStartResult.Ok -> "游戏进程结束了。"
                        is JvmStartResult.Failed -> outcome.message
                    },
                )
            }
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
                runCatching {
                    LocalFiles.makeDirs(target.parent ?: nativeRoot)
                    val input = context.contentResolver.openInputStream(uri)
                        ?: return@runCatching "读不到这个文件（系统没给出输入流）。"
                    input.use { source ->
                        LocalFiles.openOutput(target)?.use { sink -> source.copyTo(sink) }
                            ?: return@runCatching "写不进去：" + target.text
                    }
                    "已放入 " + target.text + "（" + LocalFiles.sizeOrZero(target) + " 字节）"
                }.getOrElse { "复制失败：" + describe(it) }
            }
            busy = false
            notice = text
        }
    }

    LaunchedEffect(Unit) {
        val store = JsonSettingsRepository(defaultSettingsFileOf(root))
        val stored = runCatching { store.load() }.getOrNull()
        username = stored?.offlineUsername ?: LauncherSettings.DEFAULT_OFFLINE_USERNAME
        gameLanguage = stored?.gameLanguage.orEmpty()
        loadIdentities()
        scan()
        reloadJava(null)
    }

    // 账号页那边登录/切换/移除之后会 bump 一次，这里跟着把名单重读一遍。
    // 不加这一条，用户在账号页授权成功、切回启动页看到的还是进来时那份空名单
    // （侧栏切 Tab 不会重建页面，页面在 Tab 之间是常驻的）。
    LaunchedEffect(AccountRevision.value) {
        if (AccountRevision.value > 0) loadIdentities()
    }

    LaunchedEffect(selected?.directory) {
        prep = null
        exported = ""
        if (selected != null) reloadJava(selected)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("启动", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "手机上要在应用内起 JVM 再把 OpenGL 转译成 GLES。这一页做到：挑运行时、六条自检、" +
                "拼出完整的启动参数表，自检全过之后可以试着启动。" +
                "但 Android 10 起系统禁止从可写目录加载原生库，这一步大概率起不来 —— 起不来不是参数问题。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
        )

        LaunchCard("游戏目录") {
            OutlinedTextField(
                value = root,
                onValueChange = { root = it },
                label = { Text("游戏目录") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { scan() }, enabled = !busy) { Text("重新扫描") }
                Text(
                    if (instances.isEmpty()) "还没扫到实例" else "认出 " + instances.size + " 个实例",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }

        LaunchCard("实例") {
            if (instances.isEmpty()) {
                LaunchHint("没有可选实例。先去「下载」页装一个版本，或者把上面那个目录改对。")
            } else {
                instances.forEach { instance ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = instance }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        Column {
                            Text(instance.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                instance.loader.name + " · " + instance.gameVersion + " · 需要 Java " +
                                    GameJavaRules.requiredMajor(instance.gameVersion),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        LaunchCard("Java 运行时") {
            if (runtimes.isEmpty()) {
                LaunchHint("还没有装好的运行时。去「Java」页装一个（版本要对上实例需要的那一档）。")
            } else {
                runtimes.forEach { runtime ->
                    val path = File(File(runtime.path), "bin/java").absolutePath
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { javaExe = path }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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

        LaunchCard("图形后端") {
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
                    "这台机器的架构（" + Build.SUPPORTED_ABIS.joinToString("、") +
                        "）没有对应的图形后端预编译库。现在只有 " + AndroidGraphicsCatalog.ABIS.joinToString("、") + " 四套。",
                )
            } else {
                gfxOptions.forEach { option ->
                    val optionBundle = AndroidGraphicsCatalog.bundleOf(option, gfxAbi)
                    val optionReady = optionBundle != null &&
                        runCatching { optionBundle.isInstalled(gfxDir) }.getOrDefault(false)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { renderer = option }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            Text(option.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (optionBundle == null) {
                                    "上游没有这个后端的预编译库，暂时选不了"
                                } else {
                                    option.note + " · " + (
                                        if (optionReady) "已就绪" else "要下载 " + megabytes(optionBundle.totalBytes)
                                        )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text(
                    "放这里：" + gfxDir.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                )

                val show = graphicsState.progress
                if (show != null) {
                    LinearProgressIndicator(progress = { show.fraction }, modifier = Modifier.fillMaxWidth())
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (graphicsState.busy) {
                        OutlinedButton(onClick = { GraphicsInstallRunner.cancel() }) { Text("取消下载") }
                    } else if (gfxBundle != null && !gfxReady) {
                        Button(onClick = { GraphicsInstallRunner.start(gfxDir, gfxBundle) }) {
                            Text("下载图形后端（约 " + megabytes(gfxBundle.totalBytes) + "）")
                        }
                    }
                    OutlinedButton(onClick = { pickLibrary.launch(arrayOf("*/*")) }, enabled = !busy) {
                        Text("手动放入 " + renderer.libraryName)
                    }
                }
                if (gfxBundle != null && gfxReady && !graphicsState.busy) {
                    OutlinedButton(
                        onClick = {
                            val removed = AndroidGraphicsInstaller.remove(gfxDir, gfxBundle)
                            notice = "删掉了 " + removed + " 个文件（" + gfxDir.text + "）"
                        },
                        enabled = !busy,
                    ) { Text("删掉这套后端") }
                }
                OutlinedButton(onClick = { extractNatives() }, enabled = !busy && prep?.plan != null) {
                    Text("解压原版 natives")
                }
                LaunchHint(
                    "这套 .so 有四十来兆，随包分发等于让所有人替一个人付体积，所以按需下载：" +
                        "选一个后端、点下载，装到上面那个目录里。下过一次就不再下。",
                )
            }
        }
        LaunchCard("登录身份") {
            // 身份在启动页选，不放账号页：启动页回答的是「今天用谁、玩哪个版本」，
            // 换身份之后唯一要做的事就是重做自检 —— 两件事在同一屏，少跳一次就少一次用错号。
            // 账号页仍然负责「添一个新身份」（登录、外置服、填应用 ID）。
            val offlineActive = activeUuid.isBlank()
            IdentityRow(
                title = "离线",
                detail = "不用联网，用户名可以随时改",
                selected = offlineActive,
                enabled = !busy,
                onClick = { pickIdentity("") },
            )
            accounts.forEach { account ->
                IdentityRow(
                    title = account.name,
                    detail = if (account.isYggdrasil) "外置登录" else "微软账号",
                    selected = AccountBootstrap.matches(account, activeUuid),
                    enabled = !busy,
                    onClick = { pickIdentity(AccountBootstrap.settingValueOf(account)) },
                )
            }
            if (offlineActive) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("离线用户名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (accounts.isEmpty()) {
                LaunchHint("还没有登录过任何账号。去「设置 → 账号」加一个，回来这里就能选。")
            }
            val who = sessionInfo
            Text(
                if (who == null) {
                    "还没做自检，下面那句是上次自检时用的身份。"
                } else {
                    "这一局用的是 " + who.label
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (who != null && !who.isOffline) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            LaunchHint("换身份之后要重新做一次自检，令牌是自检那一刻换的，不是启动那一刻。")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { prepare() }, enabled = !busy && selected != null) {
                Text(if (busy) "正在检查…" else "做启动自检")
            }
            OutlinedButton(onClick = { exportArgs() }, enabled = !busy && prep?.fullCommand?.isNotEmpty() == true) {
                Text("导出参数表")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { startGame() },
                enabled = !busy && !starting && prep?.ready == true,
            ) {
                Text(if (starting) "游戏运行中…" else "启动")
            }
            Text(
                if (JvmBridge.available) "JNI 层已就位" else "这个包没带 JNI 层：" + JvmBridge.loadFailure,
                style = MaterialTheme.typography.labelSmall,
                color = if (JvmBridge.available) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        if (startNotice.isNotBlank()) {
            LaunchHint(startNotice, error = startNotice != "游戏进程结束了。")
        }

        if (notice.isNotBlank()) {
            val isError = notice.startsWith("自检本身出错") || notice.startsWith("复制失败") ||
                notice.startsWith("解压失败") || notice.startsWith("写文件失败");
            LaunchHint(notice, error = isError);
        }

        val current = prep
        if (current != null) {
            LaunchCard(if (current.ready) "自检通过" else "自检没过") {
                Text(
                    current.summary,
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
                LaunchCard("启动参数（" + current.fullCommand.size + " 条）") {
                    SelectionContainer {
                        Text(
                            current.fullCommand.joinToString(System.lineSeparator()),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    if (exported.isNotBlank() && !exported.startsWith("写文件失败")) {
                        Text(
                            "已经写到：" + exported,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        LaunchHint(
            "「启动」走的是 native 层（libplatypus-jvm.so）：dlopen 运行时的 libjvm.so、" +
                "dlsym 拿到 JNI_CreateJavaVM、带着上面那张参数表造一个 JVM、再调游戏主类。" +
                "这条路被 Android 10 的「不许从可写目录加载原生库」挡着，起不来是常态；" +
                "图形转译（GL4ES / Zink）也还没接到这一层，即使 JVM 起来了窗口也挂不上去。",
        )
    }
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
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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
        Text(
            text = if (selected) "已选" else "选这个",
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
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
