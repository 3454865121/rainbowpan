package cn.ju0.rainbowpan.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 修改文件访问权限。
 * 公开 / 隐藏 / 加密 三选一，加密需填密码。
 */
@Composable
fun AccessDialog(
    item: FileItem,
    currentHide: Boolean,
    currentPwd: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var mode by remember {
        mutableStateOf(if (currentPwd.isNotEmpty()) 2 else if (currentHide) 1 else 0)
    }
    var pwd by remember { mutableStateOf(currentPwd) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = p.card,
        shape = RoundedCornerShape(20.dp),
        title = { Text("访问权限", fontSize = 16.sp, color = p.ink) },
        text = {
            Column {
                Text(
                    item.name, fontSize = 12.5.sp, color = p.inkDim3,
                    maxLines = 1
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "公开", 1 to "隐藏", 2 to "加密").forEach { (m, label) ->
                        Chip(selected = mode == m, onClick = { mode = m }) {
                            Text(
                                label, fontSize = 12.5.sp,
                                color = if (mode == m) p.accent else p.inkDim
                            )
                        }
                    }
                }
                if (mode == 2) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it.filter { c -> c.isLetterOrDigit() }.take(32) },
                        placeholder = { Text("密码（字母数字）", fontSize = 12.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.accent,
                            unfocusedBorderColor = p.line,
                            focusedTextColor = p.ink,
                            unfocusedTextColor = p.ink
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (currentPwd.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "当前密码：$currentPwd",
                        fontSize = 11.5.sp, color = p.inkDim
                    )
                }
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, fontSize = 11.5.sp, color = p.danger)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && (mode != 2 || pwd.length >= 4),
                onClick = {
                    busy = true
                    error = ""
                    scope.launch {
                        val (ok, msg) = withContext(Dispatchers.IO) {
                            Api.setFileAccess(
                                item.hash,
                                hide = mode == 1,
                                pwd = if (mode == 2) pwd else null
                            )
                        }
                        busy = false
                        if (ok) {
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            onSaved()
                            onDismiss()
                        } else {
                            error = msg
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                shape = RoundedCornerShape(10.dp)
            ) { Text(if (busy) "保存中…" else "保存", fontSize = 13.sp) }
        },
        dismissButton = {
            TextButton(onClick = { if (!busy) onDismiss() }) { Text("取消", fontSize = 13.sp) }
        }
    )
}
