package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.auth.AccountBootstrap
import io.github.huang404yan.platypus.core.engine.auth.ClientIds
import io.github.huang404yan.platypus.core.engine.auth.DeviceCodeGrant
import io.github.huang404yan.platypus.core.engine.auth.IdentityLabel
import io.github.huang404yan.platypus.core.engine.auth.MicrosoftAccountAuth
import io.github.huang404yan.platypus.core.engine.auth.MicrosoftAuth
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilClient
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.parent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/**
 * 账号页：微软正版登录。
 *
 * 流程照 PCL 与各家启动器都在用的设备码（device code）：点登录 → 这里给出一个短码 →
 * 用户拿手机或浏览器去 microsoft.com/link 输码 → 这里轮询到结果。好处是不用起本地
 * 回调端口（防火墙、端口占用、浏览器关联都不碰），代价是用户要多抄一次码。
 *
 * 登录成功只留下 refresh_token（存进 <游戏目录>/platypus/accounts.json）。启动游戏时
 * 拿它现换一份会话 —— MC 令牌两小时就过期，缓存没有意义。
 *
 * [onUseAccount] 负责把选中的账号写进设置；[onUseOffline] 清掉这个选择。
 *
 * 应用 ID 从哪儿来，由 [ClientIds] 决定：**正式版由构建方注入**，包里带着，下载的人
 * 什么都不用做；**孵化版不带**，于是这个页面负责让用户「照着四步申请、粘进来、
 * 当场能用」—— 那种包的包里没有 ID，凭空要求用户「去申请一个」只会让人莫名其妙，
 * 所以这里读一次 [ClientIds.builtin]，有就整张卡换掉。
 */
@Composable
internal fun AccountTab(
    backend: LauncherBackend?,
    activeUuid: String,
    clientId: String,
    /**
     * 设置里的离线用户名。
     *
     * 只用来把「当前：离线模式」那句写准 —— 离线身份的名字就是它，不写出来的话
     * 用户得回「启动」页才知道自己这一局叫什么。
     */
    offlineName: String = LauncherSettings.DEFAULT_OFFLINE_USERNAME,
    onUseAccount: (String) -> Unit,
    onUseOffline: () -> Unit,
    onSaveClientId: (String) -> Unit,
) {
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    val repository = backend?.accounts
    val auth = backend?.auth as? MicrosoftAccountAuth
    val external = backend?.yggdrasil

    var accounts by remember { mutableStateOf<List<StoredAccount>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var grant by remember { mutableStateOf<DeviceCodeGrant?>(null) }
    var remaining by remember { mutableStateOf(0) }
    var loggingIn by remember { mutableStateOf(false) }
    var loginJob by remember { mutableStateOf<Job?>(null) }
    var notice by remember { mutableStateOf("") }
    var noticeIsError by remember { mutableStateOf(false) }
    // 输入的 ID 与已保存的分开：没点「保存」不该影响下一次登录用哪个。
    var idText by remember(clientId) { mutableStateOf(clientId) }
    var idProblem by remember(clientId, strings) { mutableStateOf(MicrosoftAuth.clientIdProblem(clientId, strings)) }
    // 保存成功的提示必须留在按钮旁边：页面底部的 notice 在两张卡片之后，
    // 用户点完「保存 ID」视线还停在输入框上，看不到那儿（2026-11-14 实点截图发现）。
    // 这里**不能**写成 remember(clientId)：保存成功正是 clientId 变化的那一刻，
    // key 一变 remember 就把它重置成 false，提示永远显示不出来（实点验证时踩到）。
    var idSaved by remember { mutableStateOf(false) }
    var openingPortal by remember { mutableStateOf("") }
    // 外置登录（Yggdrasil）那张卡的状态。与微软那几个分开：两套流程的输入项、
    // 失败原因、进度文案都不一样，混在一组变量里只会互相干扰。
    var serverText by remember { mutableStateOf("") }
    var externalUser by remember { mutableStateOf("") }
    var externalPassword by remember { mutableStateOf("") }
    var externalBusy by remember { mutableStateOf(false) }
    var externalStep by remember { mutableStateOf("") }
    var serverProblem by remember { mutableStateOf<String?>(null) }
    // Client ID 在界面上默认遮成圆点。它不是密钥（公共客户端没有 client_secret），但它是
    // 「哪个应用在替我调微软接口」的指纹，截图、录屏、共享屏幕时没必要露出来。
    // 做法照 PCL 自用版：默认遮住、按住才看明文、这个框不允许复制（粘贴照常）。
    var revealId by remember { mutableStateOf(false) }
    var copyBlocked by remember { mutableStateOf(false) }
    /** 哪一行账户的「移除」点过一下、正在等第二下（存的是 account.key）。 */
    var armedRemoveKey by remember { mutableStateOf<String?>(null) }
    // 「这个框里的东西不许外带」从写剪贴板那一层掐掉：委托给系统 ClipboardManager，
    // 只覆盖 setText —— 粘贴照旧可用（走 getText）。用委托而不是实现整个接口，
    // 是因为这个接口在不同 Compose 版本上成员会增减（getClip / setClip 是后来的）。
    val systemClipboard = LocalClipboardManager.current
    val guardedClipboard = remember(systemClipboard) {
        object : ClipboardManager by systemClipboard {
            override fun setText(annotatedString: AnnotatedString) {
                copyBlocked = true
            }
        }
    }
    // 按住显示用 pointerInput 的 onPress，而不是「点一下切换」的开关：切换开关总有人忘了关，
    // 遮罩就长期失效。切走窗口时顺手把按住状态收掉，免得切回来还露着明文。
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) {
        if (!windowFocused) {
            revealId = false
            copyBlocked = false
        }
    }

    LaunchedEffect(repository) {
        loading = true
        accounts = withContext(Dispatchers.IO) {
            repository?.let { runCatching { it.list() }.getOrNull() }.orEmpty()
        }
        loading = false
    }

    fun reload() {
        scope.launch {
            accounts = withContext(Dispatchers.IO) {
                repository?.let { runCatching { it.list() }.getOrNull() }.orEmpty()
            }
        }
    }

    /**
     * 真正的登录流程。
     *
     * [relogin] 为真时跳过「ID 是否已保存」那两道前置检查：重新登录用的是设置里
     * 已经存下来的 ID，输入框此刻写着什么与它无关。拿输入框去拦，用户会看到
     * 「这个 ID 还没保存」—— 而他这次根本不需要填 ID。
     */
    fun runLogin(relogin: Boolean) {
        if (auth == null) {
            noticeIsError = true
            notice = strings[UiText.ACCOUNT_NO_BACKEND_LOGIN]
            return
        }
        notice = ""
        noticeIsError = false
        grant = null
        remaining = 0
        loggingIn = true
        loginJob = scope.launch {
            try {
                when (
                    val done = auth.login(
                        strings = strings,
                        onCode = { code -> grant = code },
                        onTick = { seconds -> remaining = seconds },
                    )
                ) {
                    is Outcome.Ok -> {
                        val stored = done.value
                        accounts = withContext(Dispatchers.IO) {
                            repository?.let { runCatching { it.list() }.getOrNull() }.orEmpty()
                        }
                        // 刚登录的账号默认就是接下来要用的那个 —— 用户点「登录」的意图就是这个。
                        onUseAccount(stored.uuid)
                        notice = strings.accountLoginDone(relogin, stored.name)
                        noticeIsError = false
                    }
                    is Outcome.Failed -> {
                        noticeIsError = true
                        notice = strings.accountLoginFailed(relogin, describe(done.reason))
                    }
                    Outcome.Cancelled -> {
                        notice = strings[UiText.ACCOUNT_LOGIN_CANCELLED]
                        noticeIsError = false
                    }
                }
            } catch (e: CancellationException) {
                notice = strings[UiText.ACCOUNT_LOGIN_CANCELLED]
                noticeIsError = false
                throw e
            } catch (e: Exception) {
                noticeIsError = true
                notice = strings.accountLoginFailed(relogin, e.message ?: e.javaClass.simpleName)
            } finally {
                grant = null
                remaining = 0
                loggingIn = false
                loginJob = null
            }
        }
    }

    /** 外置登录：填地址 + 账号密码，成功后直接切换成这个账号。 */
    fun runExternalLogin() {
        val service = external
        if (service == null) {
            noticeIsError = true
            notice = strings[UiText.ACCOUNT_NO_BACKEND_EXTERNAL]
            return
        }
        val problem = YggdrasilClient.apiRootProblem(serverText, strings)
        if (problem != null) {
            serverProblem = problem
            noticeIsError = true
            notice = problem
            return
        }
        if (externalUser.isBlank() || externalPassword.isBlank()) {
            noticeIsError = true
            notice = strings[UiText.ACCOUNT_EXTERNAL_NEED_FIELDS]
            return
        }
        notice = ""
        noticeIsError = false
        externalBusy = true
        externalStep = strings[UiText.ACCOUNT_EXTERNAL_STEP_START]
        loginJob = scope.launch {
            try {
                when (
                    val done = service.login(
                        serverUrl = serverText,
                        username = externalUser.trim(),
                        password = externalPassword,
                        strings = strings,
                        onProgress = { step -> externalStep = step },
                    )
                ) {
                    is Outcome.Ok -> {
                        val stored = done.value
                        accounts = withContext(Dispatchers.IO) {
                            repository?.let { runCatching { it.list() }.getOrNull() }.orEmpty()
                        }
                        // 密码用完就清掉，不在内存里留着。
                        externalPassword = ""
                        onUseAccount(stored.uuid)
                        noticeIsError = false
                        notice = strings.accountExternalLoginDone(stored.name)
                    }
                    is Outcome.Failed -> {
                        noticeIsError = true
                        notice = strings.accountExternalLoginFailed(describe(done.reason))
                    }
                    Outcome.Cancelled -> {
                        notice = strings[UiText.ACCOUNT_EXTERNAL_CANCELLED]
                        noticeIsError = false
                    }
                }
            } catch (e: CancellationException) {
                notice = strings[UiText.ACCOUNT_EXTERNAL_CANCELLED]
                noticeIsError = false
                throw e
            } catch (e: Exception) {
                noticeIsError = true
                notice = strings.accountExternalLoginFailed(e.message ?: e.javaClass.simpleName)
            } finally {
                externalBusy = false
                externalStep = ""
                loginJob = null
            }
        }
    }

    fun startLogin() {
        if (auth == null) {
            noticeIsError = true
            notice = strings[UiText.ACCOUNT_NO_BACKEND_LOGIN]
            return
        }
        // 包自带 ID 时上面那张「填 ID」的卡根本不显示，也就没有输入框可校验，直接登录。
        if (ClientIds.builtin().isNotEmpty()) {
            runLogin(relogin = false)
            return
        }
        // 本地先挡一道：空 ID 发出去只会换回一个 AADSTS700016，用户看不懂那串东西。
        val problem = MicrosoftAuth.clientIdProblem(idText, strings)
        if (problem != null) {
            noticeIsError = true
            notice = problem
            return
        }
        // 输入框里改了却没点「保存 ID」时，登录读到的是设置里那个旧值。
        // 不拦这一下，用户会以为新 ID 已经生效，然后在微软那边看到用的是旧应用。
        if (MicrosoftAuth.normalizeClientId(idText) != clientId) {
            noticeIsError = true
            notice = strings[UiText.ACCOUNT_ID_UNSAVED]
            return
        }
        runLogin(relogin = false)
    }

    fun forget(account: StoredAccount) {
        scope.launch {
            val done = repository?.let { repo ->
                withContext(Dispatchers.IO) {
                    // 按 key 删而不是按 uuid：外置服上的账号和微软账号可能是同一个 UUID，
                    // 按 uuid 删会把另一条也顺手删掉。
                    repo.removeKey(account.key)
                }
            }
            if (done is Outcome.Failed) {
                noticeIsError = true
                notice = strings.accountRemoveFailed(describe(done.reason))
                return@launch
            }
            if (AccountBootstrap.matches(account, activeUuid)) onUseOffline()
            noticeIsError = false
            notice = strings.accountRemoved(account.name)
            reload()
        }
    }

    // 包里自带应用 ID 时（正式版），「填 ID」这一整套界面**整块不显示**（2026-11-16 用户要求）：
    // 这一版是发给所有人用的，让每个下载者去 Azure 申请一个应用 ID 属于把发行方的事推给用户，
    // 而且填错、换 ID 都会让已经存下来的 refresh_token 作废（微软把令牌绑在应用上）。
    // 所以只在孵化版（包里没 ID）时才放出这一步，标题也从「第一步 / 第二步」改成不带序号的说法。
    // 判据走 ClientIds.builtin() 而不是看 [clientId] 参数：参数是用户自己填在设置里的值，
    // 内置 ID 在的时候它通常是空的，拿它判会把孵化版的逻辑套到正式版头上。
    val packagedId = ClientIds.builtin()
    if (packagedId.isEmpty()) SettingCard(
        title = strings[UiText.ACCOUNT_ID_STEP_TITLE],
        hint = strings[UiText.ACCOUNT_ID_STEP_HINT],
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                strings[UiText.ACCOUNT_ID_STEPS_TITLE],
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            // 步骤写成一段一段的，而不是一个长段落：用户是在另一个窗口里照着做。
            Text(
                strings[UiText.ACCOUNT_ID_STEPS],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                OutlinedButton(onClick = { openingPortal = shellNotice(openUrl(backend?.systemShell, PORTAL_URL, strings), strings[UiText.ACCOUNT_PORTAL_OPENED], strings) }) {
                    Text(strings[UiText.ACCOUNT_OPEN_PORTAL])
                }
            }
            if (openingPortal.isNotBlank()) {
                Text(
                    openingPortal,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 复制出口在 ClipboardManager 这一层关掉，而不是只拦 Ctrl+C：
            // 右键菜单的「复制」、菜单栏 Edit → Copy 都不走 key event；而且实点验证时
            // 发现 key event 已经被我们消费了（提示条弹出来了）剪贴板照样被写进明文 ——
            // 说明 Compose Desktop 的复制不全走键盘分发。粘贴不受影响，读取原样转发。
            CompositionLocalProvider(LocalClipboardManager provides guardedClipboard) {
                OutlinedTextField(
                    value = idText,
                    onValueChange = {
                        idText = it
                        idProblem = MicrosoftAuth.clientIdProblem(it, strings)
                        idSaved = false
                        copyBlocked = false
                    },
                    label = { Text(strings[UiText.ACCOUNT_CLIENT_ID_LABEL]) },
                    placeholder = { Text("00000000-0000-0000-0000-000000000000") },
                    singleLine = true,
                    // 没按住「按住显示」时整串换成圆点，数量与真实长度一致（PasswordVisualTransformation
                    // 自己按长度铺圆点，不用手写遮罩层）。
                    visualTransformation = if (revealId) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation('●')
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        // 键盘这一层仍然拦：提示能立刻出现，比等裁剪板那层更跟手。
                        .onPreviewKeyEvent { event ->
                            val copying = event.type == KeyEventType.KeyDown &&
                                event.isCtrlPressed &&
                                event.key == Key.C
                            if (copying) {
                                copyBlocked = true
                                true
                            } else {
                                false
                            }
                        },
                    supportingText = {
                        Text(
                            idProblem ?: strings[UiText.ACCOUNT_CLIENT_ID_HINT],
                            style = MaterialTheme.typography.bodySmall,
                            color = if (idProblem != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    },
                )
            }
            if (copyBlocked) {
                Text(
                    strings[UiText.ACCOUNT_COPY_BLOCKED],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                // 按下去看明文，松手立刻恢复圆点 —— 与 PCL 自用版同一个手势。
                // 注意这里必须在 Initial 阶段监听：Main 阶段的事件会先被 Button 自己的
                // clickable 消费掉，detectTapGestures 里 awaitFirstDown 默认要未消费的按下，
                // 于是 onPress 永远不触发（实点验证时踩到，按钮按了没反应）。
                OutlinedButton(
                    onClick = {},
                    modifier = Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial,
                                )
                                revealId = true
                                try {
                                    var pressed = true
                                    while (pressed) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        pressed = event.changes.any { it.pressed }
                                    }
                                } finally {
                                    revealId = false
                                }
                            }
                        }
                    },
                ) { Text(strings[UiText.ACCOUNT_REVEAL]) }
                Button(
                    onClick = {
                        onSaveClientId(MicrosoftAuth.normalizeClientId(idText))
                        idSaved = true
                        noticeIsError = false
                        notice = ""
                    },
                    enabled = idProblem == null && MicrosoftAuth.normalizeClientId(idText) != clientId,
                ) { Text(strings[UiText.ACCOUNT_SAVE_ID]) }
                if (idText != clientId) {
                    OutlinedButton(onClick = { idText = clientId }) { Text(strings[UiText.ACCOUNT_REVERT]) }
                }
                if (idSaved) {
                    Text(
                        strings[UiText.ACCOUNT_ID_SAVED],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
        }
    }

    SettingCard(
        title = if (packagedId.isNotEmpty()) {
            strings[UiText.ACCOUNT_LOGIN_TITLE_PACKAGED]
        } else {
            strings[UiText.ACCOUNT_LOGIN_TITLE]
        },
        hint = strings[UiText.ACCOUNT_LOGIN_HINT],
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.MD)) {
            if (loggingIn) {
                val code = grant
                if (code == null) {
                    Text(strings[UiText.ACCOUNT_REQUESTING_CODE], style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(
                        Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = AccessibleNames.progress(strings[UiText.ACCOUNT_REQUESTING_CODE_PLAIN], strings) },
                    )
                } else {
                    Text(strings[UiText.ACCOUNT_ENTER_CODE], style = MaterialTheme.typography.labelLarge)
                    Text(
                        code.userCode,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        code.verificationUri.ifBlank { "https://www.microsoft.com/link" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        strings.accountCodeRemaining(remaining),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { loginJob?.cancel() }) { Text(strings[UiText.ACCOUNT_CANCEL_LOGIN]) }
            } else {
                Button(onClick = { startLogin() }) { Text(strings[UiText.ACCOUNT_SIGN_IN]) }
            }

            if (loading) {
                Text(strings[UiText.ACCOUNT_READING_ACCOUNTS], style = MaterialTheme.typography.bodySmall)
            } else if (accounts.isEmpty()) {
                Text(
                    strings[UiText.ACCOUNT_NO_ACCOUNTS],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                accounts.forEach { account ->
                    AccountRow(
                        account = account,
                        active = AccountBootstrap.matches(account, activeUuid),
                        busy = loggingIn,
                        onUse = { onUseAccount(account.uuid) },
                        onRelogin = { runLogin(relogin = true) },
                        armedRemoveKey = armedRemoveKey,
                        onArmedRemoveChange = { armedRemoveKey = it },
                        onForget = { forget(account) },
                    )
                }
            }
        }
    }

    if (external != null) {
        SettingCard(
            title = strings[UiText.ACCOUNT_EXTERNAL_TITLE],
            hint = strings[UiText.ACCOUNT_EXTERNAL_HINT],
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.SM)) {
                OutlinedTextField(
                    value = serverText,
                    onValueChange = {
                        serverText = it
                        serverProblem = YggdrasilClient.apiRootProblem(it, strings)
                    },
                    label = { Text(strings[UiText.ACCOUNT_SERVER_URL_LABEL]) },
                    placeholder = { Text("https://littleskin.cn/api/yggdrasil") },
                    singleLine = true,
                    isError = serverProblem != null,
                    supportingText = {
                        Text(
                            serverProblem ?: strings[UiText.ACCOUNT_SERVER_URL_HINT],
                            style = MaterialTheme.typography.bodySmall,
                            color = if (serverProblem != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                    OutlinedTextField(
                        value = externalUser,
                        onValueChange = { externalUser = it },
                        label = { Text(strings[UiText.ACCOUNT_USER_LABEL]) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = externalPassword,
                        onValueChange = { externalPassword = it },
                        label = { Text(strings[UiText.ACCOUNT_PASSWORD_LABEL]) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation('●'),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
                    Button(
                        onClick = { runExternalLogin() },
                        enabled = !externalBusy && !loggingIn,
                    ) {
                        Text(
                            if (externalBusy) {
                                strings[UiText.ACCOUNT_SIGNING_IN]
                            } else {
                                strings[UiText.ACCOUNT_SIGN_IN_SERVER]
                            },
                        )
                    }
                    if (externalBusy) {
                        Text(
                            externalStep.ifBlank { strings[UiText.ACCOUNT_SIGNING_IN] },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // 说清「这条链路上我们还多做了什么事」：下载 authlib-injector。
                // 不写的话用户看到进度条卡在「正在准备」会以为卡死了。
                Text(
                    strings.accountAuthlibNote(external.jarFile().parent?.text.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    SettingCard(
        title = strings[UiText.ACCOUNT_OFFLINE_TITLE],
        hint = strings[UiText.ACCOUNT_OFFLINE_HINT],
    ) {
        // 当前选中的是哪种账号，这里要说准：外置登录也是「有账号」，
        // 笼统写成「正版账号」会让用户在启动页找不到自己为什么进不去正版服。
        // 说法统一由 core 的 IdentityLabel 给（顶栏那粒与安卓侧栏用的是同一句）。
        val current = accounts.firstOrNull { AccountBootstrap.matches(it, activeUuid) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.MD)) {
            Text(
                strings.accountCurrentLine(
                    if (activeUuid.isNotBlank() && current == null) {
                        // 设置里记的那个账号已不在名单里（在别处被移除，或账号文件被换过）。
                        // 这时启动会按离线走，说「离线模式」是对的，但要补一句为什么 ——
                        // 否则用户会以为自己刚才选的正版号丢了。
                        strings[UiText.ACCOUNT_OFFLINE_STALE]
                    } else {
                        IdentityLabel.current(current, offlineName, strings)
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.weight(1f))
            if (activeUuid.isNotBlank()) {
                OutlinedButton(onClick = { onUseOffline() }) { Text(strings[UiText.ACCOUNT_USE_OFFLINE]) }
            }
        }
    }

    NoticeFade(notice) { shown ->
        Text(
            shown,
            style = MaterialTheme.typography.bodySmall,
            color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun AccountRow(
    account: StoredAccount,
    active: Boolean,
    busy: Boolean,
    onUse: () -> Unit,
    onRelogin: () -> Unit,
    /** 正在等第二下确认的那一行（整页一份），见 ConfirmArm。 */
    armedRemoveKey: String?,
    onArmedRemoveChange: (String?) -> Unit,
    onForget: () -> Unit,
) {
    val strings = LocalUiStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(Space.XS)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
            Text(
                account.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (active) {
                Text(
                    strings[UiText.ACCOUNT_ACTIVE_BADGE],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.weight(1f))
            if (!active) {
                TextButton(onClick = onUse, enabled = !busy) { Text(strings[UiText.ACCOUNT_USE_THIS]) }
            }
            // 令牌失效（改过密码、微软风控要求重登）时原来只有「移除」一条路：
            // 用户在启动页看到「正版账号验证失败」，却不知道该点哪个。重新登录走同一套
            // 设备码流程，成功后按 uuid 覆盖同一行，不会多出一个重复账号。
            //
            // 外置账号不给这个按钮：它的「重新登录」是重填那个服的账号密码，
            // 走微软的设备码流程只会得到一个跟这行无关的微软账号（实测口径见 docs/51）。
            if (!account.isYggdrasil) {
                TextButton(onClick = onRelogin, enabled = !busy) { Text(strings[UiText.ACCOUNT_RELOGIN]) }
            }
            // 移除只删本地令牌，账号本身没事；但点错了要重新走一遍设备码登录，
            // 而且列表里那一行当场就没了，容易让人以为账号被注销。二次确认（ConfirmArm）。
            ArmedTextRemoveButton(
                targetKey = account.key,
                armedKey = armedRemoveKey,
                onArmedChange = onArmedRemoveChange,
                plainLabel = strings[UiText.ACCOUNT_REMOVE],
                enabled = !busy,
                onClick = onForget,
            )
        }
        // 外置账号最要紧的信息不是 UUID，而是「这是哪个服的账号」——
        // 几个服可能都有叫 Steve 的人。
        Text(
            if (account.isYggdrasil) {
                strings.accountServerLine(account.serverUrl.ifBlank { strings[UiText.ACCOUNT_ADDRESS_MISSING] })
            } else {
                strings.accountMicrosoftLine(account.uuid)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // 「持有游戏」只有微软账号才有这个概念：外置登录走自己那套认证，从不查微软的
        // entitlements，给它写「已验证持有」是假信息。微软账号里 ownsGame=false 基本只出现在
        // 手工改过或异常写入的记录上（能正常存进来的账号都过了所有权校验），所以按「缺记录」
        // 陈述事实，不写成催用户去验证 —— 界面上本来也没有这个按钮。
        val ownership = when {
            account.isYggdrasil -> ""
            account.ownsGame -> strings[UiText.ACCOUNT_OWNS_GAME]
            else -> strings[UiText.ACCOUNT_NOT_OWNS_GAME]
        }
        Text(
            strings.accountLastLoginLine(formatLoginTime(account.lastLoginAt, strings), ownership),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 微软应用注册的入口地址，界面上的「打开 Azure 门户」按这个走。 */
private const val PORTAL_URL = "https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade"

/**
 * 用系统默认浏览器打开一个网址，返回一句可以直接显示的提示。
 *
 * 桌面端可能没有关联浏览器（极简系统、Server 版），也可能被安全软件拦；
 * 失败时把网址原样贴出来让用户自己复制，比一句「打开失败」有用。
 */

/** 把失败原因拼成一句话：先说卡在哪一步，再给一句该怎么办。 */
private fun describe(reason: FailureReason): String {
    val message = reason.message.trim()
    val hint = reason.hint?.trim().orEmpty()
    return if (hint.isNotEmpty()) message + " " + hint else message
}

/** 把毫秒时间戳写成「2026-11-14 18:02」；0 表示没记录过。 */
private fun formatLoginTime(millis: Long, strings: UiStrings = UiStringsZhCn): String {
    if (millis <= 0L) return strings[UiText.ACCOUNT_NO_RECORD]
    val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    return format.format(Date(millis))
}
