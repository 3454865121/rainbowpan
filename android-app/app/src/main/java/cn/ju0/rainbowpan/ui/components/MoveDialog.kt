package cn.ju0.rainbowpan.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Auth
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 移动到文件夹。
 *
 * 列出资料库里的全部文件夹（含根目录），选一个确认即可移动。
 * 移动接口只对资料库内的文件有效（需要 file id 且属于当前登录用户）。
 */
@Composable
fun MoveDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onMoved: () -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var folders by remember { mutableStateOf<List<LibraryApi.FolderEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf("") }
    var actionError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.IO) { LibraryApi.listLibrary(0) }
        loading = false
        if (r.ok) {
            folders = r.folders
        } else {
            loadError = r.error.ifEmpty { "加载文件夹失败" }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = p.card,
        shape = RoundedCornerShape(20.dp),
        title = { Text("移动到文件夹", fontSize = 16.sp, color = p.ink) },
        text = {
            Column {
                Text(
                    item.name, fontSize = 12.5.sp, color = p.inkDim3,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (!Auth.isLoggedIn(ctx)) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "移动需要登录，请先在「我的」里登录",
                        fontSize = 11.5.sp, color = p.danger
                    )
                }
                Spacer(Modifier.height(12.dp))

                when {
                    loading -> Row(
                        Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = p.accent, strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    else -> Column(
                        Modifier
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // 根目录
                        FolderRow(
                            name = "根目录（我的文件）",
                            selected = target == 0L,
                            isRoot = true,
                            onClick = { target = 0L }
                        )
                        folders.forEach { f ->
                            FolderRow(
                                name = f.name,
                                selected = target == f.id,
                                isRoot = false,
                                onClick = { target = f.id }
                            )
                        }
                        if (folders.isEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (loadError.isNotEmpty()) loadError
                                else "还没有文件夹，先在「文件夹」页新建一个",
                                fontSize = 11.5.sp,
                                color = if (loadError.isNotEmpty()) p.danger else p.inkDim3
                            )
                        }
                    }
                }

                if (actionError.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(actionError, fontSize = 11.5.sp, color = p.danger)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && !loading,
                onClick = {
                    busy = true
                    scope.launch {
                        val (ok, msg) = withContext(Dispatchers.IO) {
                            // 优先用接口直接返回的 id（对已在子文件夹里的文件同样有效）
                            var fid = item.id
                            if (fid <= 0) {
                                val info = cn.ju0.rainbowpan.data.Api.accessInfo(item.hash)
                                if (info.ok) fid = info.id
                            }
                            if (fid <= 0) {
                                val alt = LibraryApi.findIdByHash(item.hash)
                                if (alt > 0) fid = alt
                            }
                            if (fid <= 0) {
                                false to "无法识别该文件，请确认已登录且文件属于你"
                            } else {
                                LibraryApi.moveFiles(listOf(fid), target)
                            }
                        }
                        busy = false
                        if (ok) {
                            Toast.makeText(ctx, "已移动", Toast.LENGTH_SHORT).show()
                            onMoved()
                            onDismiss()
                        } else {
                            actionError = msg.ifEmpty { "移动失败" }
                            Toast.makeText(ctx, actionError, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                shape = RoundedCornerShape(10.dp)
            ) { Text(if (busy) "移动中…" else "移动到此处", fontSize = 13.sp) }
        },
        dismissButton = {
            TextButton(onClick = { if (!busy) onDismiss() }) { Text("取消", fontSize = 13.sp) }
        }
    )
}

@Composable
private fun FolderRow(
    name: String,
    selected: Boolean,
    isRoot: Boolean,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = p.accent)
        )
        Icon(
            if (isRoot) Icons.Default.Home else Icons.Default.Folder,
            null,
            tint = if (selected) p.accent else p.inkDim3,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            name, fontSize = 13.sp,
            color = if (selected) p.ink else p.inkDim,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}
