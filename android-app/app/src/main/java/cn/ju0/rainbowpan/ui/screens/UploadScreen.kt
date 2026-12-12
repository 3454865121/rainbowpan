package cn.ju0.rainbowpan.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Uploader
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import cn.ju0.rainbowpan.ui.components.Chip
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 上传页：选文件 → 上传 → 显示进度与结果 */
@Composable
fun UploadScreen(onUploaded: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var picking by remember { mutableStateOf(false) }
    var percent by remember { mutableStateOf(0) }
    var stage by remember { mutableStateOf("") }
    var resultMsg by remember { mutableStateOf("") }
    var resultOk by remember { mutableStateOf<Boolean?>(null) }
    var fileName by remember { mutableStateOf("") }
    // 访问权限：0 公开 1 隐藏 2 加密
    var mode by remember { mutableStateOf(0) }
    var pwd by remember { mutableStateOf("") }

    fun start(uri: Uri) {
        scope.launch {
            picking = true
            percent = 0
            resultMsg = ""
            resultOk = null
            val r = withContext(Dispatchers.IO) {
                val (n, sz) = Uploader.queryMeta(ctx, uri)
                fileName = n

                // 优先走 OSS 直传（大文件不经过服务器，不会撞 PHP 超时）
                val direct = cn.ju0.rainbowpan.data.OssUploader.upload(
                    ctx, uri, n, sz,
                    hide = mode == 1,
                    password = if (mode == 2) pwd else ""
                ) { pc, st ->
                    percent = pc
                    stage = st
                }

                if (direct.ok) {
                    Uploader.Result(true, direct.message, direct.hash, direct.id, direct.exists)
                } else {
                    // 直传不可用时回退到分块上传
                    stage = "直传不可用，改用分块上传…"
                    percent = 0
                    Uploader.upload(
                        ctx, uri,
                        hide = mode == 1,
                        password = if (mode == 2) pwd else ""
                    ) { pc, st ->
                        percent = pc
                        stage = st
                    }
                }
            }
            picking = false
            resultOk = r.ok
            resultMsg = r.message
            if (r.ok) onUploaded()
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) start(uri)
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("上传", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)

        SurfaceCard(Modifier.fillMaxWidth(), corner = 22.dp) {
            Column(
                Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.CloudUpload, null,
                    tint = p.accent, modifier = Modifier.size(52.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "选择文件上传到网盘",
                    fontSize = 14.sp, color = p.ink, fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "支持任意格式，自动分块续传",
                    fontSize = 11.5.sp, color = p.inkDim3
                )
                Spacer(Modifier.height(18.dp))

                // 访问权限
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp,
                        Alignment.CenterHorizontally)
                ) {
                    listOf(0 to "公开", 1 to "隐藏", 2 to "加密").forEach { (m, label) ->
                        Chip(selected = mode == m, onClick = { mode = m }) {
                            Text(
                                label, fontSize = 12.5.sp,
                                color = if (mode == m) p.accent else p.inkDim
                            )
                        }
                    }
                }

                if (mode == 1) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "隐藏后不出现在公开列表，仅自己可见",
                        fontSize = 10.5.sp, color = p.inkDim3
                    )
                }

                if (mode == 2) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it.filter { c -> c.isLetterOrDigit() } },
                        placeholder = { Text("设置密码（仅字母数字）", fontSize = 12.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.accent,
                            unfocusedBorderColor = p.line,
                            focusedTextColor = p.ink,
                            unfocusedTextColor = p.ink
                        ),
                        modifier = Modifier.fillMaxWidth(0.8f)
                    )
                    if (pwd.isNotEmpty() && pwd.length < 4) {
                        Text(
                            "密码至少 4 位", fontSize = 10.5.sp, color = p.danger
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    enabled = !picking && (mode != 2 || pwd.length >= 4),
                    onClick = { picker.launch(arrayOf("*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                ) {
                    Text(if (picking) "上传中…" else "选择文件")
                }
            }
        }

        if (picking || resultOk != null) {
            SurfaceCard(Modifier.fillMaxWidth(), corner = 18.dp) {
                Column(Modifier.padding(18.dp)) {
                    if (fileName.isNotEmpty()) {
                        Text(
                            fileName, fontSize = 12.5.sp, color = p.ink,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (picking) {
                        LinearProgressIndicator(
                            progress = { percent / 100f },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = p.accent
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = p.accent, strokeWidth = 1.5.dp,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stage.ifEmpty { "上传中" } + "  $percent%",
                                fontSize = 11.5.sp, color = p.inkDim
                            )
                        }
                    } else {
                        Text(
                            resultMsg,
                            fontSize = 12.5.sp,
                            color = if (resultOk == true) p.accent
                            else androidx.compose.ui.graphics.Color(0xFFEF4444)
                        )
                    }
                }
            }
        }

        Box(Modifier.fillMaxWidth()) {
            Text(
                "提示：上传的文件默认公开可见；如需私密或加密，请在网页端设置。",
                fontSize = 10.5.sp, color = p.inkDim3
            )
        }
    }
}