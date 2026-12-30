package io.github.huang404yan.platypus.launcher.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.auth.AccountBootstrap
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.engine.auth.ClientIds
import io.github.huang404yan.platypus.core.engine.auth.DeviceCodeGrant
import io.github.huang404yan.platypus.core.engine.auth.IdentityLabel
import io.github.huang404yan.platypus.core.engine.auth.MicrosoftAccountAuth
import io.github.huang404yan.platypus.core.engine.auth.MicrosoftAuth
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilAccountAuth
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilClient
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.settings.LauncherSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.platform.fs.toFile
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.huang404yan.platypus.core.engine.ui.AccessibleNames

/**
 * 账号页（手机）。
 *
 * ## 为什么手机上也必须有这一页
 *
 * 少了它，手机上唯一能用的身份就是离线号：进正版服会被踢，进外置服直接被当成陌生玩家。
 * 而登录本身与桌面端没有任何平台差别 —— 设备码流程就是「网站上输一串短码」，手机恰好更顺手
 * （点一下就能跳到浏览器）。所以这一页不是把桌面端抄一遍，而是把那套
 * `MicrosoftAccountAuth` / `YggdrasilAccountAuth` 直接拿来用，换一套适合手指点的排版。
 *
 * ## 与桌面端的三个差别
 *
 * 1. 没有可以弹的独立窗口，短码就写在卡片里，配一个「打开浏览器」；
 * 2. 跳转走系统外壳（`AndroidSystemShell.openUrl` → `Intent.ACTION_VIEW`），桌面端是 `Desktop.browse`；
 * 3. 应用 ID 的输入框只在安装包确实没带 ID 时才出现 —— 带了的包（正式版）不该让用户
 *    看见一个「填 ID」的框，那会让人以为还得自己申请。
 *
 * 账号与设置都存在游戏目录下的 `platypus/` 里，与桌面端同一个文件。
 */
@Composable
internal fun AccountPage() {
    val context = LocalContext.current
    val strings = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    var root by remember { mutableStateOf(AndroidServices.gameRoot().text) }
    var accounts by remember { mutableStateOf<List<StoredAccount>>(emptyList()) }
    var activeUuid by remember { mutableStateOf("") }
    var clientId by remember { mutableStateOf("") }
    /** 离线身份用的名字。只为了把「当前：离线模式（xxx）」写准，不参与登录。 */
    var offlineName by remember { mutableStateOf(LauncherSettings.DEFAULT_OFFLINE_USERNAME) }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf("") }
    var noticeIsError by remember { mutableStateOf(false) }
    var grant by remember { mutableStateOf<DeviceCodeGrant?>(null) }
    var remaining by remember { mutableStateOf(0) }
    var loggingIn by remember { mutableStateOf(false) }
    var loginJob by remember { mutableStateOf<Job?>(null) }
    var idText by remember { mutableStateOf("") }
    var idProblem by remember { mutableStateOf<String?>(null) }
    var serverText by remember { mutableStateOf("") }
    var externalUser by remember { mutableStateOf("") }
    var externalPassword by remember { mutableStateOf("") }
    var externalBusy by remember { mutableStateOf(false) }
    var externalStep by remember { mutableStateOf("") }
    /** 哪一行账户的「移除」点过一下、正在等第二下（存的是 account.key）。 */
    var armedRemoveKey by remember { mutableStateOf<String?>(null) }

    val gameRoot = File(root.trim().ifBlank { AndroidServices.gameRoot().text })
    val repository = remember(gameRoot.absolutePath) { AccountBootstrap.repository(gameRoot.toFsPath()) }

    suspend fun reload() {
        val stored = AccountBootstrap.settings(gameRoot.toFsPath())
        accounts = AccountBootstrap.list(gameRoot.toFsPath())
        activeUuid = stored?.activeAccountUuid.orEmpty()
        clientId = stored?.microsoftClientId.orEmpty()
        offlineName = stored?.offlineUsername.orEmpty().trim()
            .ifBlank { LauncherSettings.DEFAULT_OFFLINE_USERNAME }
    }

    fun refresh() {
        scope.launch { withContext(Dispatchers.IO) { reload() } }
    }

    /** 切换当前账号；空串 = 改用离线。 */
    fun useAccount(uuid: String) {
        scope.launch {
            val failure = withContext(Dispatchers.IO) {
                runCancellableCatching { AccountBootstrap.markActive(gameRoot.toFsPath(), uuid) }.exceptionOrNull()
            }
            if (failure != null) {
                noticeIsError = true
                notice = strings.androidAccountSwitchFailed(describe(failure, strings))
                return@launch
            }
            activeUuid = uuid
            // 启动页那边记着「这一局用谁」，名单与当前账号一变就得让它重读一次。
            AccountRevision.bump()
            noticeIsError = false
            notice = if (uuid.isBlank()) strings.androidAccountSwitchedOffline else strings.androidAccountSwitchedTo
        }
    }

    fun saveClientId(raw: String) {
        scope.launch {
            val cleaned = raw.trim().trim('"').trim()
            val failure = withContext(Dispatchers.IO) {
                runCancellableCatching { AccountBootstrap.saveClientId(gameRoot.toFsPath(), cleaned) }.exceptionOrNull()
            }
            if (failure != null) {
                noticeIsError = true
                notice = strings.androidAccountClientIdSaveFailed(describe(failure, strings))
                return@launch
            }
            clientId = cleaned
            noticeIsError = false
            notice = strings.androidAccountClientIdSaved
        }
    }

    fun runLogin(relogin: Boolean) {
        notice = ""
        noticeIsError = false
        grant = null
        remaining = 0
        loggingIn = true
        loginJob = scope.launch {
            try {
                val service = MicrosoftAccountAuth(
                    repository = repository,
                    clientIdProvider = { ClientIds.resolve(clientId) },
                )
                when (
                    val done = service.login(
                        strings = strings,
                        onCode = { code -> grant = code },
                        onTick = { seconds -> remaining = seconds },
                    )
                ) {
                    is Outcome.Ok -> {
                        val stored = done.value
                        withContext(Dispatchers.IO) { reload() }
                        // 刚登录的账号默认就是接下来要用的那个 —— 用户点「登录」的意图就是这个。
                        // 名单变化由 useAccount 里的 bump 通知出去，这里不用再补一次。
                        useAccount(stored.uuid)
                        notice = strings.accountLoginDone(relogin, stored.name)
                        noticeIsError = false
                    }
                    is Outcome.Failed -> {
                        noticeIsError = true
                        notice = strings.accountLoginFailed(relogin, failureText(done.reason))
                    }
                    Outcome.Cancelled -> {
                        noticeIsError = false
                        notice = strings[UiText.ACCOUNT_LOGIN_CANCELLED]
                    }
                }
            } catch (e: CancellationException) {
                noticeIsError = false
                notice = strings[UiText.ACCOUNT_LOGIN_CANCELLED]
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

    fun startLogin() {
        // 包自带 ID 时那张「填 ID」的卡根本不显示，也就没有输入框可校验，直接登录。
        if (ClientIds.builtin().isNotEmpty()) {
            runLogin(relogin = false)
            return
        }
        val problem = MicrosoftAuth.clientIdProblem(idText, strings)
        if (problem != null) {
            noticeIsError = true
            notice = problem
            return
        }
        // 输入框改了却没点保存时，登录读到的是盘上那个旧值。不拦这一下，用户会以为新 ID 生效了。
        if (MicrosoftAuth.normalizeClientId(idText) != clientId) {
            noticeIsError = true
            notice = strings[UiText.ACCOUNT_ID_UNSAVED]
            return
        }
        runLogin(relogin = false)
    }

    fun runExternalLogin() {
        val problem = YggdrasilClient.apiRootProblem(serverText, strings)
        if (problem != null) {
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
                val service = YggdrasilAccountAuth(gameRoot = gameRoot.toFsPath(), repository = repository)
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
                        withContext(Dispatchers.IO) { reload() }
                        // 密码用完就清掉，不在内存里留着。
                        externalPassword = ""
                        useAccount(stored.uuid)
                        noticeIsError = false
                        notice = strings.accountExternalLoginDone(stored.name)
                    }
                    is Outcome.Failed -> {
                        noticeIsError = true
                        notice = strings.accountExternalLoginFailed(failureText(done.reason))
                    }
                    Outcome.Cancelled -> {
                        noticeIsError = false
                        notice = strings[UiText.ACCOUNT_EXTERNAL_CANCELLED]
                    }
                }
            } catch (e: CancellationException) {
                noticeIsError = false
                notice = strings[UiText.ACCOUNT_EXTERNAL_CANCELLED]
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

    fun forget(account: StoredAccount) {
        scope.launch {
            val done = withContext(Dispatchers.IO) {
                // 按 key 删而不是按 uuid：外置服上的账号与微软账号可能是同一个 UUID，
                // 按 uuid 删会把另一条也顺手删掉。
                repository.removeKey(account.key)
            }
            if (done is Outcome.Failed) {
                noticeIsError = true
                notice = strings.accountRemoveFailed(failureText(done.reason))
                return@launch
            }
            if (AccountBootstrap.matches(account, activeUuid)) useAccount("")
            withContext(Dispatchers.IO) { reload() }
            AccountRevision.bump()
            noticeIsError = false
            notice = strings.accountRemoved(account.name)
        }
    }

    LaunchedEffect(gameRoot.absolutePath) {
        loading = true
        val target = withContext(Dispatchers.IO) {
            // 游戏目录默认取设置里那个；设置里没有才用设备上的默认位置。
            val stored = AccountBootstrap.settings(gameRoot.toFsPath())
            stored?.defaultGameRoot.orEmpty().takeIf { it.isNotBlank() }
        }
        if (root.trim().isBlank() && target != null) {
            root = target
        } else {
            withContext(Dispatchers.IO) { reload() }
        }
        loading = false
    }

    val packagedId = ClientIds.builtin()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Space.MD),
    ) {
        Text(
            strings[UiText.ANDROID_SUB_ACCOUNT],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            strings.androidAccountHeaderNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // 当前身份摆在最上面：这一页最主要的用途就是「换人」，
        // 而换之前得先能确认现在是谁。文案与桌面端、侧栏同源（core 的 IdentityLabel），
        // 不然三处各写一句，迟早有一处把外置登录也叫成「正版账号」。
        AccountCard(
            title = strings.androidAccountCurrentTitle,
            hint = strings.androidAccountCurrentHint,
        ) {
            val current = accounts.firstOrNull { AccountBootstrap.matches(it, activeUuid) }
            Text(
                text = if (activeUuid.isNotBlank() && current == null) {
                    // 记着某个账号但它已经不在名单里（比如在桌面端移除了）：启动会按离线走，
                    // 所以要补一句为什么，否则用户以为刚才选的正版号丢了。
                    strings[UiText.ACCOUNT_OFFLINE_STALE]
                } else {
                    IdentityLabel.current(current, offlineName)
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            val detail = IdentityLabel.detail(current, offlineName)
            if (detail.isNotBlank()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AccountCard(
            title = strings.androidModsGameDirLabel,
            hint = strings.androidAccountGameRootHint,
        ) {
            OutlinedTextField(
                value = root,
                onValueChange = { root = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.androidAccountPathLabel) },
            )
            TextButton(onClick = { refresh() }) { Text(strings.androidAccountReload) }
        }

        if (packagedId.isNotEmpty()) {
            AccountCard(
                title = strings.androidAccountClientIdTitle,
                hint = strings.androidAccountPackagedIdHint,
            ) {
                Text(
                    strings.androidAccountPackagedIdNote(packagedId.take(8)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else {
            AccountCard(
                title = strings[UiText.ACCOUNT_ID_STEP_TITLE],
                hint = strings.androidAccountIdStepHint,
            ) {
                Text(
                    strings.androidAccountIdSteps,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = {
                    val done = openUrl(context, PORTAL_URL, strings)
                    // 原来这里自己拼一句「这台设备上没有能打开的浏览器」，现在用契约给的那句：
                    // 那不只是同一件事的另一个说法，它还带上「把地址复制到浏览器里」这个下一步。
                    noticeIsError = done is Outcome.Failed
                    notice = shellNotice(done, strings[UiText.ACCOUNT_PORTAL_OPENED], strings)
                }) { Text(strings[UiText.ACCOUNT_OPEN_PORTAL]) }
                OutlinedTextField(
                    value = idText,
                    onValueChange = {
                        idText = it
                        idProblem = MicrosoftAuth.clientIdProblem(it, strings)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.androidAccountClientIdLabel) },
                    isError = idProblem != null,
                )
                if (idProblem != null) {
                    Text(
                        idProblem.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                    Button(
                        onClick = {
                            saveClientId(idText)
                            idProblem = null
                        },
                        enabled = idProblem == null && MicrosoftAuth.normalizeClientId(idText) != clientId,
                    ) { Text(strings[UiText.ACCOUNT_SAVE_ID]) }
                    OutlinedButton(
                        onClick = {
                            idText = clientId
                            idProblem = null
                        },
                    ) { Text(strings.androidAccountRevertSaved) }
                }
                if (clientId.isNotBlank()) {
                    Text(
                        strings.androidAccountSavedIdLine(clientId.take(8)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        AccountCard(
            title = strings.androidAccountLoginTitle,
            hint = strings.androidAccountLoginHint,
        ) {
            if (loggingIn) {
                val code = grant
                if (code == null) {
                    Text(strings[UiText.ACCOUNT_REQUESTING_CODE], style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(Space.SM))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = AccessibleNames.progress(strings[UiText.ACCOUNT_REQUESTING_CODE_PLAIN], strings) },
                    )
                } else {
                    Text(strings.androidAccountEnterCode, style = MaterialTheme.typography.bodyMedium)
                    SelectionContainer {
                        Text(
                            code.userCode,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Text(code.verificationUri, style = MaterialTheme.typography.bodyMedium)
                    if (remaining > 0) {
                        Text(
                            strings.androidAccountCodeRemaining(remaining),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
                        OutlinedButton(onClick = {
                            // 失败时才有话说：成功就是浏览器起来了，屏幕上已经能看见，不必再印一句。
                            shellFailure(openUrl(context, code.verificationUri, strings), strings)?.let {
                                noticeIsError = false
                                notice = it
                            }
                        }) { Text(strings[UiText.SHELL_ACTION_OPEN_URL]) }
                        TextButton(onClick = {
                            loginJob?.cancel()
                            loginJob = null
                        }) { Text(strings[UiText.ACCOUNT_CANCEL_LOGIN]) }
                    }
                }
            } else {
                Button(onClick = { startLogin() }) { Text(strings[UiText.ACCOUNT_SIGN_IN]) }
            }
        }

        AccountCard(
            title = strings.androidAccountListTitle,
            hint = strings.androidAccountListHint,
        ) {
            if (loading) {
                Text(strings.androidAccountReading, style = MaterialTheme.typography.bodySmall)
            } else if (accounts.isEmpty()) {
                Text(
                    strings.androidAccountNoAccounts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                accounts.forEach { account ->
                    AccountRow(
                        account = account,
                        active = AccountBootstrap.matches(account, activeUuid),
                        busy = loggingIn || externalBusy,
                        onUse = { useAccount(account.uuid) },
                        onRelogin = { runLogin(relogin = true) },
                        armedRemoveKey = armedRemoveKey,
                        onArmedRemoveChange = { armedRemoveKey = it },
                        onForget = { forget(account) },
                    )
                }
                if (activeUuid.isNotBlank()) {
                    TextButton(
                        onClick = { useAccount("") },
                        enabled = !loggingIn && !externalBusy,
                    ) { Text(strings[UiText.ACCOUNT_USE_OFFLINE]) }
                }
            }
        }

        AccountCard(
            title = strings[UiText.ACCOUNT_EXTERNAL_TITLE],
            hint = strings.androidAccountExternalHint,
        ) {
            OutlinedTextField(
                value = serverText,
                onValueChange = { serverText = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.androidAccountServerLabel) },
                placeholder = { Text("https://littleskin.cn/api/yggdrasil") },
            )
            OutlinedTextField(
                value = externalUser,
                onValueChange = { externalUser = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.androidAccountUserLabel) },
            )
            OutlinedTextField(
                value = externalPassword,
                onValueChange = { externalPassword = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings[UiText.ACCOUNT_PASSWORD_LABEL]) },
                visualTransformation = PasswordVisualTransformation(),
            )
            Button(onClick = { runExternalLogin() }, enabled = !externalBusy) {
                Text(if (externalBusy) strings[UiText.ACCOUNT_SIGNING_IN] else strings[UiText.ACCOUNT_SIGN_IN_SERVER])
            }
            if (externalStep.isNotBlank()) {
                Text(
                    externalStep,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (notice.isNotBlank()) {
            Text(
                notice,
                style = MaterialTheme.typography.bodySmall,
                color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(
                Modifier.fillMaxWidth().padding(Space.MD),
                verticalArrangement = Arrangement.spacedBy(Space.XS),
            ) {
                Text(strings.androidAccountFileTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                SelectionContainer {
                    Text(
                        repository.path,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountCard(title: String, hint: String, content: @Composable () -> Unit) {
    Card {
        Column(
            Modifier.fillMaxWidth().padding(Space.MD),
            verticalArrangement = Arrangement.spacedBy(Space.SM),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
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
        Row(horizontalArrangement = Arrangement.spacedBy(Space.SM)) {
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
        }
        Text(
            if (account.isYggdrasil) {
                strings.accountServerLine(
                    account.serverUrl.ifBlank { strings[UiText.ACCOUNT_ADDRESS_MISSING] },
                )
            } else {
                strings.accountMicrosoftLine(account.uuid)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            strings.accountLastLoginLine(formatLoginTime(account.lastLoginAt, strings), ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Space.XS),
            verticalArrangement = Arrangement.spacedBy(Space.XS),
        ) {
            if (!active) {
                TextButton(onClick = onUse, enabled = !busy) { Text(strings[UiText.ACCOUNT_USE_THIS]) }
            }
            // 外置账号不给「重新登录」：它的重新登录是重填那个服的账号密码，
            // 走微软设备码只会得到一个跟这行无关的微软号。
            if (!account.isYggdrasil) {
                TextButton(onClick = onRelogin, enabled = !busy) { Text(strings[UiText.ACCOUNT_RELOGIN]) }
            }
            // 移除只删本地令牌，账号本身没事；但点错了要重新走一遍设备码登录，
            // 而且那一行当场就从列表里消失，容易让人以为账号被注销。二次确认（ConfirmArm）。
            ArmedTextRemoveButton(
                targetKey = account.key,
                armedKey = armedRemoveKey,
                onArmedChange = onArmedRemoveChange,
                plainLabel = strings[UiText.ACCOUNT_REMOVE],
                enabled = !busy,
                onClick = onForget,
            )
        }
    }
}

/** 微软应用注册的入口地址。 */
private const val PORTAL_URL =
    "https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade"

/** 把失败原因拼成一句话：先说要紧的，再补一句该怎么办。用不到 hint 的时候就只说原因。 */
private fun failureText(reason: FailureReason): String {
    val message = reason.message.trim()
    val hint = reason.hint?.trim().orEmpty()
    return if (hint.isNotEmpty()) message + " " + hint else message
}

/** 把毫秒时间戳写成「2026-11-14 18:02」；0 表示没记录过。 */
private fun formatLoginTime(millis: Long, strings: UiStrings = UiStringsZhCn): String {
    if (millis <= 0L) return strings[UiText.ACCOUNT_NO_RECORD]
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}