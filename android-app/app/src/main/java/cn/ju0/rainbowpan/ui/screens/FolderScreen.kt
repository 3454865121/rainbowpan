package cn.ju0.rainbowpan.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.ui.components.FileRow
import cn.ju0.rainbowpan.ui.components.RowDivider
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 文件夹浏览（资料库）。
 * 支持进入子文件夹、新建文件夹、返回上级。文件可点开，长按出菜单。
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun FolderScreen(
    onOpen: (FileItem) -> Unit,
    onLongPress: (FileItem) -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    // 路径栈：(id, name)
    val stack = remember { mutableStateListOf(0L to "我的文件") }
    var folders by remember { mutableStateOf<List<LibraryApi.FolderEntry>>(emptyList()) }
    var files by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var shareFolder by remember { mutableStateOf<LibraryApi.FolderEntry?>(null) }
    var actionFolder by remember { mutableStateOf<LibraryApi.FolderEntry?>(null) }
    var renameTarget by remember { mutableStateOf<LibraryApi.FolderEntry?>(null) }
    var renameText by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }

    val currentId = stack.last().first

    fun reload() {
        loading = true
        error = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) { LibraryApi.listLibrary(currentId) }
            loading = false
            if (r.ok) {
                folders = r.folders.filter { it.parentId == currentId || currentId == 0L }
                files = r.files
            } else {
                error = r.error
                folders = emptyList()
                files = emptyList()
            }
        }
    }

    LaunchedEffect(currentId) { reload() }

    Column(Modifier.fillMaxSize()) {
        // 顶栏
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (stack.size > 1) {
                IconButton(onClick = { stack.removeAt(stack.lastIndex) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack, "返回上级",
                        tint = p.ink, modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stack.last().second,
                    fontSize = if (stack.size > 1) 18.sp else 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (stack.size > 1) {
                    Text(
                        stack.drop(1).joinToString(" / ") { it.second },
                        fontSize = 10.5.sp, color = p.inkDim3,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = { showCreate = true }) {
                Icon(
                    Icons.Default.CreateNewFolder, "新建文件夹",
                    tint = p.inkDim, modifier = Modifier.size(22.dp)
                )
            }
            IconButton(onClick = { reload() }) {
                Icon(
                    Icons.Default.Refresh, "刷新",
                    tint = p.inkDim, modifier = Modifier.size(22.dp)
                )
            }
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("加载中…", fontSize = 12.5.sp, color = p.inkDim3)
            }
        } else if (error.isNotEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error, fontSize = 12.5.sp, color = p.inkDim3)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "点击重试", fontSize = 12.sp, color = p.accent,
                        modifier = Modifier.clickable { reload() }
                    )
                }
            }
        } else if (folders.isEmpty() && files.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Folder, null,
                        tint = p.inkDim3, modifier = Modifier.size(46.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("这里还是空的", fontSize = 13.sp, color = p.inkDim3)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (folders.isNotEmpty()) {
                    item {
                        SurfaceCard(Modifier.fillMaxWidth(), corner = 16.dp) {
                            Column {
                                folders.forEachIndexed { idx, f ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = { stack.add(f.id to f.name) },
                                                onLongClick = { actionFolder = f }
                                            )
                                            .padding(horizontal = 14.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Folder, null,
                                            tint = p.accent, modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            f.name, fontSize = 14.sp, color = p.ink,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { shareFolder = f }) {
                                            Icon(
                                                Icons.Default.Share, "分享文件夹",
                                                tint = p.inkDim3,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text("›", fontSize = 15.sp, color = p.inkDim3)
                                    }
                                    if (idx != folders.lastIndex) RowDivider(indent = 48.dp)
                                }
                            }
                        }
                    }
                }

                if (files.isNotEmpty()) {
                    item {
                        SurfaceCard(Modifier.fillMaxWidth(), corner = 16.dp) {
                            Column {
                                files.forEachIndexed { idx, f ->
                                    FileRow(
                                        item = f,
                                        onClick = { onOpen(f) },
                                        onLongClick = { onLongPress(f) },
                                        onMore = { onLongPress(f) }
                                    )
                                    if (idx != files.lastIndex) RowDivider(indent = 64.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 文件夹操作菜单
    actionFolder?.let { f ->
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { actionFolder = null },
            containerColor = p.card
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
                Text(
                    f.name, fontSize = 14.sp, color = p.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp)
                )
                FolderAction("打开", Icons.Default.Folder) {
                    actionFolder = null
                    stack.add(f.id to f.name)
                }
                FolderAction("重命名", Icons.Default.Edit) {
                    actionFolder = null
                    renameText = f.name
                    renameTarget = f
                }
                FolderAction("分享文件夹", Icons.Default.Share) {
                    actionFolder = null
                    shareFolder = f
                }
                FolderAction("删除", Icons.Default.Delete, danger = true) {
                    actionFolder = null
                    scope.launch {
                        val (ok, msg) = withContext(Dispatchers.IO) {
                            LibraryApi.deleteFolder(f.id)
                        }
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        if (ok) reload()
                    }
                }
            }
        }
    }

    // 重命名弹窗
    renameTarget?.let { f ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = p.card,
            shape = RoundedCornerShape(20.dp),
            title = { Text("重命名文件夹", fontSize = 16.sp, color = p.ink) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    placeholder = { Text("文件夹名称", fontSize = 13.sp) },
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
            },
            confirmButton = {
                Button(
                    enabled = renameText.isNotBlank(),
                    onClick = {
                        val name = renameText.trim()
                        renameTarget = null
                        scope.launch {
                            val (ok, msg) = withContext(Dispatchers.IO) {
                                LibraryApi.renameFolder(f.id, name)
                            }
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            if (ok) reload()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("保存", fontSize = 13.sp) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("取消", fontSize = 13.sp) }
            }
        )
    }

    shareFolder?.let { f ->
        cn.ju0.rainbowpan.ui.components.FolderShareDialog(
            folderId = f.id,
            folderName = f.name,
            onDismiss = { shareFolder = null }
        )
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = p.card,
            shape = RoundedCornerShape(20.dp),
            title = { Text("新建文件夹", fontSize = 16.sp, color = p.ink) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("文件夹名称", fontSize = 13.sp) },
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
            },
            confirmButton = {
                Button(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        val name = newName.trim()
                        showCreate = false
                        newName = ""
                        scope.launch {
                            val (ok, msg) = withContext(Dispatchers.IO) {
                                LibraryApi.createFolder(name, currentId)
                            }
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            if (ok) reload()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("创建", fontSize = 13.sp) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("取消", fontSize = 13.sp) }
            }
        )
    }
}

/** 文件夹操作菜单项 */
@Composable
private fun FolderAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = if (danger) p.danger else p.accent,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            label, fontSize = 13.5.sp,
            color = if (danger) p.danger else p.ink
        )
    }
}
