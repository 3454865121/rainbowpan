package cn.ju0.rainbowpan.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Auth
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 邮箱登录 / 注册。
 * 本站只提供邮箱登录（按要求去掉了网页 OAuth 入口），
 * 注册需要邮箱验证码，后端是 email_auth.php。
 */
@Composable
fun EmailAuthDialog(
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var registerMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var countdown by remember { mutableStateOf(0) }

    fun run(action: suspend () -> Pair<Boolean, String>) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            val (ok, msg) = withContext(Dispatchers.IO) { action() }
            busy = false
            message = msg
            if (ok) onSuccess(email)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = p.bg,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                if (registerMode) "邮箱注册" else "邮箱登录",
                fontSize = 17.sp, color = p.ink
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim() },
                    label = { Text("QQ 邮箱") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                if (registerMode) {
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("昵称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.trim() },
                        label = { Text("邮箱验证码") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = {
                            TextButton(
                                enabled = countdown == 0 && !busy && email.isNotEmpty(),
                                onClick = {
                                    if (countdown > 0) return@TextButton
                                    busy = true
                                    scope.launch {
                                        val (ok, msg) = withContext(Dispatchers.IO) {
                                            Auth.sendCode(email)
                                        }
                                        busy = false
                                        message = msg
                                        if (ok) countdown = 60
                                    }
                                }
                            ) {
                                Text(
                                    if (countdown > 0) "${countdown}s" else "获取",
                                    fontSize = 12.sp
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                if (message.isNotEmpty()) {
                    Text(message, fontSize = 11.5.sp, color = p.inkDim3)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && email.isNotEmpty() && password.isNotEmpty() &&
                    (!registerMode || code.isNotEmpty()),
                onClick = {
                    if (registerMode) {
                        run { Auth.register(email, code, nickname.ifEmpty { email.substringBefore('@') }, password) }
                    } else {
                        run { Auth.login(email, password) }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = p.accent)
            ) {
                Text(if (busy) "请稍候…" else if (registerMode) "注册" else "登录")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    registerMode = !registerMode
                    message = ""
                }) {
                    Text(if (registerMode) "已有账号" else "去注册", fontSize = 12.sp)
                }
                TextButton(onClick = { if (!busy) onDismiss() }) {
                    Text("取消", fontSize = 12.sp)
                }
            }
        }
    )

    // 倒计时
    if (countdown > 0) {
        androidx.compose.runtime.LaunchedEffect(countdown) {
            kotlinx.coroutines.delay(1000)
            countdown -= 1
        }
    }
}