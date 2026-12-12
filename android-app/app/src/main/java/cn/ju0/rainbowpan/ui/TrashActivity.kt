package cn.ju0.rainbowpan.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.components.iconForType
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import cn.ju0.rainbowpan.ui.theme.RainbowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 回收站：30 天内可恢复 */
class TrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RainbowTheme { TrashPage { finish() } } }
    }
}

@Composable
private fun TrashPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun reload() {
        loading = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { LibraryApi.trash() }
            items = r.items
            error = if (r.ok) "" else r.error
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack, "返回",
                        tint = p.ink, modifier = Modifier.size(22.dp)
                    )
                }
                Text("回收站", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = p.ink)
                Spacer(Modifier.size(10.dp))
                if (items.isNotEmpty()) {
                    Text("${items.size} 项", fontSize = 12.sp, color = p.inkDim3)
                }
            }

            when {
                loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = p.accent, strokeWidth = 2.dp)
                }
                error.isNotEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error, fontSize = 12.5.sp, color = p.inkDim3)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "点击重试", fontSize = 12.sp, color = p.accent,
                            modifier = Modifier.clickable { reload() }
                        )
                    }
                }
                items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("回收站是空的", fontSize = 13.sp, color = p.inkDim3)
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items, key = { it.id }) { f ->
                        SurfaceCard(
                            Modifier.fillMaxWidth(), corner = 16.dp
                        ) {
                            Column {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        iconForType(f.type), null,
                                        tint = p.inkDim3, modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.size(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            f.name, fontSize = 13.sp, color = p.ink,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${f.sizeText} · 删除于 ${f.time}",
                                            fontSize = 10.5.sp, color = p.inkDim3
                                        )
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ActionChip("恢复", Icons.Default.Restore, enabled = !busy) {
                                        busy = true
                                        scope.launch {
                                            val (ok, msg) = withContext(Dispatchers.IO) {
                                                LibraryApi.restore(listOf(f.id))
                                            }
                                            busy = false
                                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) reload()
                                        }
                                    }
                                    ActionChip("彻底删除", Icons.Default.DeleteForever, enabled = !busy) {
                                        busy = true
                                        scope.launch {
                                            val (ok, msg) = withContext(Dispatchers.IO) {
                                                LibraryApi.purge(listOf(f.id))
                                            }
                                            busy = false
                                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) reload()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = if (enabled) p.accent else p.inkDim3,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.size(5.dp))
        Text(
            text, fontSize = 12.sp,
            color = if (enabled) p.inkDim else p.inkDim3
        )
    }
}