package io.github.huang404yan.platypus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.huang404yan.platypus.core.engine.i18n.UiText

/** 启动页与账号设置共用的外置登录表单，读写的外部状态由 [ExternalLoginState] 持有。 */
@Composable
internal fun ExternalLoginForm(
    state: ExternalLoginState,
    busy: Boolean,
    title: String?,
    hint: String?,
    onLogin: () -> Unit,
) {
    val strings = LocalUiStrings.current
    val locked = busy || state.externalBusy
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.SM)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = state.serverText,
            onValueChange = { state.updateServer(it, strings) },
            label = { Text(strings[UiText.ACCOUNT_SERVER_URL_LABEL]) },
            placeholder = { Text("https://littleskin.cn/api/yggdrasil") },
            singleLine = true,
            enabled = !locked,
            isError = state.serverProblem != null,
            supportingText = {
                Text(
                    state.serverProblem ?: strings[UiText.ACCOUNT_SERVER_URL_HINT],
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.serverProblem != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.externalUser,
            onValueChange = state::updateUser,
            label = { Text(strings[UiText.ACCOUNT_USER_LABEL]) },
            singleLine = true,
            enabled = !locked,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.externalPassword,
            onValueChange = state::updatePassword,
            label = { Text(strings[UiText.ACCOUNT_PASSWORD_LABEL]) },
            singleLine = true,
            enabled = !locked,
            visualTransformation = PasswordVisualTransformation('●'),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = onLogin,
            enabled = !locked,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (state.externalBusy) {
                    state.externalStep.ifBlank { strings[UiText.ACCOUNT_SIGNING_IN] }
                } else {
                    strings[UiText.ACCOUNT_SIGN_IN_SERVER]
                },
            )
        }
        if (state.externalMessage.isNotBlank()) {
            Text(
                state.externalMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.externalError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
    }
}