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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import cn.ju0.rainbowpan.ui.theme.RainbowTheme
import cn.ju0.rainbowpan.util.humanSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

/**
 * 压缩包浏览。
 *
 * 先把压缩包下载到缓存目录，再用 java.util.zip 读条目列表。
 * 只支持 zip（含 apk / jar / docx 这类 zip 容器）；rar / 7z 标准库读不了，
 * 会提示改用下载后交给其他应用。
 */
class ArchiveActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val hash = intent.getStringExtra(EXTRA_HASH) ?: run { finish(); return }
        val name = intent.getStringExtra(EXTRA_NAME) ?: "压缩包"
        val type = intent.getStringExtra(EXTRA_TYPE) ?: "zip"
        setContent { RainbowTheme { ArchivePage(hash, name, type) { finish() } } }
    }

    companion object {
        const val EXTRA_HASH = "hash"
        const val EXTRA_NAME = "name"
        const val EXTRA_TYPE = "type"
    }
}

private data class Entry(val name: String, val size: Long, val isDir: Boolean)

@Composable
private fun ArchivePage(hash: String, archiveName: String, type: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var entries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var progress by remember { mutableStateOf(0f) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(hash) {
        val result = withContext(Dispatchers.IO) {
            try {
                if (type.lowercase() !in setOf("zip", "apk", "jar", "docx", "xlsx", "pptx")) {
                    return@withContext Triple(
                        emptyList<Entry>(),
                        "该格式不支持浏览（仅支持 zip 系）",
                        ""
                    )
                }
                val dir = File(ctx.cacheDir, "archives").apply { mkdirs() }
                val out = File(dir, hash + "." + type)
                if (!out.exists() || out.length() == 0L) {
                    val url = Config.site + "down.php/" + hash + "." + type
                    val r = Http.get(url)
                    if (!r.ok) return@withContext Triple(emptyList<Entry>(), "下载失败：${r.error}", "")
                    // Http.get 取的是文本，二进制要单独走流
                    val bin = cn.ju0.rainbowpan.net.Http.downloadTo(url, out)
                    if (!bin.first) return@withContext Triple(emptyList<Entry>(), bin.second, "")
                }
                val list = ArrayList<Entry>()
                ZipFile(out).use { zf ->
                    val en = zf.entries()
                    while (en.hasMoreElements()) {
                        val e = en.nextElement()
                        list.add(Entry(e.name, e.size.coerceAtLeast(0), e.isDirectory))
                    }
                }
                list.sortWith(compareBy({ !it.isDir }, { it.name }))
                Triple(list, "", out.absolutePath)
            } catch (e: Exception) {
                Triple(emptyList<Entry>(), "${e.javaClass.simpleName}: ${e.message}", "")
            }
        }
        entries = result.first
        error = result.second
        loading = false
        if (result.third.isNotEmpty()) {
            // 有本地文件即可，不需要额外动作
        }
    }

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
                Column(Modifier.weight(1f)) {
                    Text(
                        archiveName, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                        color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (entries.isNotEmpty()) {
                        Text("${entries.count { !it.isDir }} 个文件", fontSize = 10.5.sp, color = p.inkDim3)
                    }
                }
            }

            when {
                loading -> Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = p.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.height(12.dp))
                    Text("正在下载并解析…", fontSize = 12.sp, color = p.inkDim3)
                }
                error.isNotEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error, fontSize = 12.5.sp, color = p.inkDim3)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "改为下载", fontSize = 12.sp, color = p.accent,
                            modifier = Modifier.clickable {
                                cn.ju0.rainbowpan.util.Downloader.start(
                                    ctx, Config.site + "down.php/" + hash + "." + type,
                                    archiveName, "application/octet-stream"
                                )
                            }
                        )
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(entries) { e ->
                        SurfaceCard(Modifier.fillMaxWidth(), corner = 14.dp) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (e.isDir) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                    null, tint = p.inkDim3, modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    e.name, fontSize = 12.sp, color = p.ink,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!e.isDir) {
                                    Text(humanSize(e.size), fontSize = 10.sp, color = p.inkDim3)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}