package com.multicomix.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.multicomix.android.R
import com.multicomix.uicore.model.UiCredentialField

/**
 * 登录表单（从 `MainActivity` 抽出）。
 *
 * 字段、标签与是否密文全部来自中间 UI 层的 [UiCredentialField]，
 * 界面不再按源名判断「Pica 用邮箱、其他用用户名」。状态由调用方持有。
 */
@Composable
fun LoginForm(
    fields: List<UiCredentialField>,
    values: Map<String, String>,
    busy: Boolean,
    canLogin: Boolean,
    status: String,
    onValueChange: (String, String) -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
) {
    Column {
        fields.forEach { field ->
            val label = when (field.key) {
                "username" -> stringResource(R.string.auth_username)
                "password" -> stringResource(R.string.auth_password)
                "email" -> stringResource(R.string.auth_email)
                else -> field.label
            }
            OutlinedTextField(
                value = values[field.key].orEmpty(),
                onValueChange = { onValueChange(field.key, it) },
                label = { Text(label) },
                singleLine = true,
                visualTransformation = if (field.secret) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy && canLogin, onClick = onLogin) {
                Text(stringResource(R.string.auth_login))
            }
            Button(enabled = !busy, onClick = onLogout) {
                Text(stringResource(R.string.mc_logout))
            }
        }
        if (status.isNotBlank()) {
            Text(status, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
