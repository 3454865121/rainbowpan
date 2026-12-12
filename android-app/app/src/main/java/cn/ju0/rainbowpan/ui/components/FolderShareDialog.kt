package cn.ju0.rainbowpan.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import cn.ju0.rainbowpan.util.Qr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 生成文件夹分享链接 + 二维码 */
@Composable
fun FolderShareDialog(
    folderId: Long,
    folderName: String,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var days by remember { mutableStateOf(7) }
    var busy by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf<LibraryApi.FolderShare?>(null) }
    var error by remember { mutableStateOf("") }

    fun copy(text: String, tip: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("链接", text))
        Toast.makeText(ctx, tip, Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = p.card,
        shape = RoundedCornerShape(20.dp),
        title = { Text("分享文件夹", fontSize = 16.sp, color = p.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    folderName, fontSize = 12.5.sp, color = p.inkDim3,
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
                        Text(error, fontSize = 11.5.sp, color = p.danger)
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
                    val bmp = remember(s.url) { Qr.encode(s.url, 600) }
                    if (bmp != null) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "分享二维码",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(androidx.compose.ui.graphics.Color.White)
                                    .padding(6.dp)
                            )
                        }
                    }
                    Text(
                        s.url, fontSize = 10.5.sp, color = p.inkDim3,
                        maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (s.expiresAt.isNotEmpty()) "到期：${s.expiresAt}" else "长期有效",
                        fontSize = 10.5.sp, color = p.inkDim3
                    )
                    TextButton(onClick = { copy(s.url, "分享链接已复制") }) {
                        Text("复制链接", fontSize = 12.sp)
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
                                LibraryApi.createFolderShare(folderId, days)
                            }
                            busy = false
                            if (r.ok) share = r else {
                                error = r.error
                                Toast.makeText(ctx, r.error, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                    shape = RoundedCornerShape(10.dp)
                ) { Text(if (busy) "生成中…" else "生成链接", fontSize = 13.sp) }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("完成", fontSize = 13.sp) }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!busy) onDismiss() }) { Text("关闭", fontSize = 13.sp) }
        }
    )
}
