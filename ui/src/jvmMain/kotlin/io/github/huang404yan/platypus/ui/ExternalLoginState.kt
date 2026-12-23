package io.github.huang404yan.platypus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.auth.StoredAccount
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilAccountAuth
import io.github.huang404yan.platypus.core.engine.auth.YggdrasilClient
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 启动页与设置账号页共用的一份外置登录草稿和进行中任务。 */
class ExternalLoginState {
    var serverText by mutableStateOf("")
        private set
    var serverProblem by mutableStateOf<String?>(null)
        private set
    var externalUser by mutableStateOf("")
        private set
    var externalPassword by mutableStateOf("")
        private set
    var externalBusy by mutableStateOf(false)
        private set
    var externalStep by mutableStateOf("")
        private set
    var externalMessage by mutableStateOf("")
        private set
    var externalError by mutableStateOf(false)
        private set
    private var job: Job? = null

    fun updateServer(value: String, strings: UiStrings) {
        serverText = value
        serverProblem = YggdrasilClient.apiRootProblem(value, strings)
        clearFeedback()
    }

    fun updateUser(value: String) {
        externalUser = value
        clearFeedback()
    }

    fun updatePassword(value: String) {
        externalPassword = value
        clearFeedback()
    }

    fun clearFeedback() {
        externalMessage = ""
        externalError = false
    }

    fun signIn(
        scope: CoroutineScope,
        service: YggdrasilAccountAuth?,
        strings: UiStrings,
        describeFailure: (FailureReason) -> String,
        onSuccess: suspend (StoredAccount) -> Unit,
    ) {
        if (externalBusy) return
        if (service == null) {
            externalError = true
            externalMessage = strings[UiText.ACCOUNT_NO_BACKEND_EXTERNAL]
            return
        }
        val problem = YggdrasilClient.apiRootProblem(serverText, strings)
        serverProblem = problem
        if (problem != null) {
            externalMessage = ""
            externalError = true
            return
        }
        if (externalUser.isBlank() || externalPassword.isBlank()) {
            externalError = true
            externalMessage = strings[UiText.ACCOUNT_EXTERNAL_NEED_FIELDS]
            return
        }
        externalMessage = ""
        externalError = false
        externalBusy = true
        externalStep = strings[UiText.ACCOUNT_EXTERNAL_STEP_START]
        job = scope.launch {
            try {
                when (val done = service.login(
                    serverUrl = serverText,
                    username = externalUser.trim(),
                    password = externalPassword,
                    strings = strings,
                    onProgress = { step -> externalStep = step },
                )) {
                    is Outcome.Ok -> {
                        externalPassword = ""
                        onSuccess(done.value)
                        externalError = false
                        externalMessage = strings.accountExternalLoginDone(done.value.name)
                    }
                    is Outcome.Failed -> {
                        externalError = true
                        externalMessage = strings.accountExternalLoginFailed(describeFailure(done.reason))
                    }
                    Outcome.Cancelled -> {
                        externalError = false
                        externalMessage = strings[UiText.ACCOUNT_EXTERNAL_CANCELLED]
                    }
                }
            } catch (e: CancellationException) {
                externalError = false
                externalMessage = strings[UiText.ACCOUNT_EXTERNAL_CANCELLED]
                throw e
            } catch (e: Exception) {
                externalError = true
                externalMessage = strings.accountExternalLoginFailed(e.message ?: e.javaClass.simpleName)
            } finally {
                externalBusy = false
                externalStep = ""
                job = null
            }
        }
    }
}
