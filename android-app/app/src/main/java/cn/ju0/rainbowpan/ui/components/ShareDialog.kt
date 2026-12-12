package cn.ju0.rainbowpan.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import cn.ju0.rainbowpan.util.Qr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 分享对话框：选有效期 → 生成链接 → 显示二维码 + 复制。
 * 分享接口在 library_api.php，需要登录且文件属于自己。
 */
@Composable
fun ShareDialog(item: FileItem, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var days by remember { mutableStateOf(7) }
    var busy by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf<LibraryApi.Share?>(null) }
    var error by remember { mutableStateOf("") }

    fun copy(text: String, tip: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("链接", text))
        Toast.makeText(ctx, tip, Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = p.bg,
        shape = RoundedCornerShape(22.dp),
        title = { Text("分享文件", fontSize = 17.sp, color = p.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    item.name, fontSize = 12.5.sp, color = p.inkDim,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )

                val s = share
                if (s == null) {
                    Text("有效期", fontSize = 12.sp, color = p.inkDim3)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "永久", 1 to "1 天", 7 to "7 天", 30 to "30 天").forEach { (d, label) ->
                            Chip(selected = days == d, onClick = { days = d }) {
                                Text(
                                    label, fontSize = 11.5.sp,
                                    color = if (days == d) p.accent else p.inkDim
                                )
                            }
                        }
                    }
                    if (error.isNotEmpty()) {
                        Text(error, fontSize = 11.5.sp, color = androidx.compose.ui.graphics.Color(0xFFEF4444))
                    }
                    if (busy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = p.accent, strokeWidth = 1.5.dp,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text("正在生成…", fontSize = 11.5.sp, color = p.inkDim3)
                        }
                    }
                } else {
                    // 二维码
                    val bmp = remember(s.pageUrl) { Qr.encode(s.pageUrl, 600) }
                    if (bmp != null) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "分享二维码",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(androidx.compose.ui.graphics.Color.White)
                                    .padding(6.dp)
                            )
                        }
                    }
                    Text(
                        s.pageUrl, fontSize = 10.5.sp, color = p.inkDim3,
                        maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                    if (s.expiresAt.isNotEmpty()) {
                        Text("到期：${s.expiresAt}", fontSize = 10.5.sp, color = p.inkDim3)
                    } else {
                        Text("长期有效", fontSize = 10.5.sp, color = p.inkDim3)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { copy(s.pageUrl, "分享链接已复制") }) {
                            Text("复制链接", fontSize = 12.sp)
                        }
                        TextButton(onClick = { copy(s.downUrl, "直链已复制") }) {
                            Text("复制直链", fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (share == null) {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        error = ""
                        scope.launch {
                            val r = withContext(Dispatchers.IO) {
                                LibraryApi.createShare(item.hash, days)
                            }
                            busy = false
                            if (r.ok) share = r else error = r.error
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                ) { Text(if (busy) "生成中…" else "生成链接") }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                ) { Text("完成") }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!busy) onDismiss() }) { Text("关闭", fontSize = 12.sp) }
        }
    )
}