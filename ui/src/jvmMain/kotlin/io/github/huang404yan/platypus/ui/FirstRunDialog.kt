package io.github.huang404yan.platypus.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.edition.FirstRun
import io.github.huang404yan.platypus.core.engine.edition.FirstRunState
import io.github.huang404yan.platypus.core.engine.runCancellableCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 首次启动时挡在最前面的那个弹窗。
 *
 * 两件事它都要做：
 * - 孵化版（开源版）：只弹一次，然后放行。这一版不强制登录 —— 源码是公开的，
 *   强制登录对着源码改一行就绕过去了，只会挡住想先看看界面的人。
 *   正文分两种：有完整服务端的讲「想用正版账号得自己申请一个应用 ID」；
 *   空壳包（-Pplatypus.shell）改讲「这个包要你填一个镜像根地址，去设置 → 下载设置」。
 * - 正式版：没有正版账号时**不让关**，只能去「设置 → 账号」登录。
 *
 * 「该拦还是该放」的判定全在 core 的 [FirstRunState] 里，这里只负责画与落盘，
 * 不写第二份 if —— 两处各写一份判断，迟早会出现「界面放行了但内部当没走完」。
 */
@Composable
internal fun FirstRunGate(
    backend: LauncherBackend?,
    /** 点「去登录」时切到「设置 → 账号」。 */
    onGoAccount: () -> Unit,
    /** 这扇门走完了（不管是被放行还是被关掉）：后面的「选择怎么看」靠它才知道该问了。 */
    onFinished: () -> Unit = {},
) {
    val repository = backend?.settings
    val accounts = backend?.accounts
    val scope = rememberCoroutineScope()
    val strings = LocalUiStrings.current

    // null = 还没读出来（第一帧）。读出来之前不画任何东西：画一个「欢迎」再画一个「先登录」，
    // 用户会看到字在跳。
    var state by remember { mutableStateOf<FirstRunState?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(repository, accounts) {
        if (repository == null) return@LaunchedEffect
        val settings = runCancellableCatching { repository.load() }.getOrNull() ?: return@LaunchedEffect
        // 账号只在真的要判的时候才读：孵化版根本用不上，多一次磁盘读只是拖慢启动。
        val edition = io.github.huang404yan.platypus.core.engine.edition.Edition.current()
        var signedIn = false
        var ownsGame = false
        var loaded = true
        if (edition == io.github.huang404yan.platypus.core.engine.edition.Edition.FORMAL) {
            val list = withContext(Dispatchers.IO) {
                runCancellableCatching { accounts?.list() }.getOrNull()
            }
            // null 表示读失败（仓库没装配或文件坏了）：当成「还不知道」而不是「没有账号」，
            // 免得把一句读盘错误变成一堵登录墙。
            loaded = list != null
            val active = list.orEmpty().firstOrNull {
                it.kind == StoredAccount.KIND_MICROSOFT && settings.activeAccountUuid.isNotBlank() &&
                    it.uuid.equals(settings.activeAccountUuid.trim(), ignoreCase = true)
            }
            signedIn = active != null
            // 所有权校验的结果记在账号自己身上（登录时 GET /entitlements/mcstore 过了才有那个时间戳），
            // 这里只读它，不再发一次网络请求。
            ownsGame = active?.ownsGame == true
        }
        state = FirstRun.state(
            settings,
            edition,
            signedIn = signedIn,
            accountsLoaded = loaded,
            accountOwnsGame = ownsGame,
            strings = strings,
        )
    }

    val current = state ?: return
    if (!current.show) return

    fun finish() {
        if (busy) return
        busy = true
        scope.launch {
            // 落盘失败也把弹窗收掉：一个写不进去的设置文件不该让程序停在欢迎页。
            // 代价是下次启动还会弹一次，比「打不开」好。
            runCancellableCatching {
                val store = repository ?: return@runCancellableCatching
                // 只有「还没记过」才写：已经记过的别把时间戳往后推，
                // 那会让「首次运行是什么时候」变成「最后一次有人点过这里」。
                store.edit { current ->
                    if (current.firstRunAt > FirstRun.NOT_DONE) return@edit current
                    current.copy(firstRunAt = FirstRun.doneAt(System.currentTimeMillis()))
                }
            }
            state = current.copy(needed = false)
            onFinished()
        }
    }

    AlertDialog(
        // 只有按钮能关掉这扇门：点外面、按 Esc 一律不生效。曾经孵化版点空白就算「先随便看看」，
        // 用户手滑一下这页就没了、也不知道自己点了什么（2026-11-22 用户口径：「点击空白可跳过
        // 应点击按钮才对」）。想跳过的人右下角那个按钮一直摆着，不算刁难。
        onDismissRequest = {},
        title = { Text(current.title(strings)) },
        text = { Text(current.body(strings), style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = {
                // 已经合格的（孵化版，或正式版选着一个验过的号）直接收掉弹窗，
                // 不再把人往登录页赶 —— 从老版本升上来的正是这种情形。
                if (current.canProceed) {
                    finish()
                } else {
                    // 去登录这条路不写 firstRunAt：登录成功后弹窗自己会被放行，
                    // 没登录成功则下次启动继续拦。
                    onGoAccount()
                }
            }) {
                Text(current.primaryLabel(strings))
            }
        },
        dismissButton = current.secondaryLabel(strings)?.let { label ->
            { TextButton(onClick = { finish() }) { Text(label) } }
        },
    )
}
