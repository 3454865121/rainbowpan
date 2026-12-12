package cn.ju0.rainbowpan.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.ui.theme.LocalPalette

/**
 * 加密文件解锁弹窗。
 * 用户输入文件密码，确认后回调，由调用方拿 pwd 重新请求详情。
 */
@Composable
fun PasswordDialog(
    title: String = "该文件需要密码",
    errorText: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val p = LocalPalette.current
    var pwd by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, fontSize = 16.sp, color = p.ink) },
        text = {
            Column {
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    placeholder = { Text("输入访问密码", fontSize = 13.sp) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.line,
                        focusedTextColor = p.ink,
                        unfocusedTextColor = p.ink
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorText, fontSize = 11.5.sp, color = p.danger)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = pwd.isNotEmpty(),
                onClick = { onConfirm(pwd) },
                colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                shape = RoundedCornerShape(10.dp)
            ) { Text("确定", fontSize = 13.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", fontSize = 13.sp) }
        }
    )
}
