package cn.ju0.rainbowpan.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.ui.components.FileRow
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 搜索页：按文件名搜索全站文件 */
@Composable
fun SearchScreen(onOpen: (FileItem) -> Unit, onLongPress: (FileItem) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var kw by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var total by remember { mutableStateOf(0) }

    fun doSearch() {
        val q = kw.trim()
        if (q.isEmpty()) return
        loading = true
        error = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) { Api.list(1, false, q) }
            loading = false
            searched = true
            if (r.ok) {
                items = r.items
                total = r.total
            } else {
                items = emptyList()
                error = r.error
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("搜索", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
        }

        OutlinedTextField(
            value = kw,
            onValueChange = { kw = it },
            placeholder = { Text("输入文件名关键字", fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { doSearch() }),
            trailingIcon = {
                IconButton(onClick = { doSearch() }) {
                    Icon(Icons.Default.Search, "搜索", tint = p.accent)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = p.accent,
                unfocusedBorderColor = p.line,
                focusedTextColor = p.ink,
                unfocusedTextColor = p.ink
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)
        )

        Spacer(Modifier.height(12.dp))

        when {
            loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = p.accent, strokeWidth = 2.dp)
            }
            !searched -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("输入关键字后回车搜索", fontSize = 12.5.sp, color = p.inkDim3)
            }
            error.isNotEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(error, fontSize = 12.5.sp, color = p.inkDim3)
            }
            items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("没有找到匹配的文件", fontSize = 13.sp, color = p.inkDim3)
            }
            else -> {
                Text(
                    "找到 $total 个文件",
                    fontSize = 11.5.sp, color = p.inkDim3,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(items, key = { it.hash.ifEmpty { it.name + it.time } }) { f ->
                        SurfaceCard(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            corner = 16.dp
                        ) {
                            FileRow(
                                item = f,
                                onClick = { onOpen(f) },
                                onLongClick = { onLongPress(f) }
                            )
                        }
                    }
                }
            }
        }
    }
}