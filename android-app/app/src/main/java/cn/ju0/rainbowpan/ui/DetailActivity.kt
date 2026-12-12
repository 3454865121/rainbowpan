package cn.ju0.rainbowpan.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.Detail
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.components.RowDivider
import cn.ju0.rainbowpan.ui.components.iconForType
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import cn.ju0.rainbowpan.ui.theme.RainbowTheme
import cn.ju0.rainbowpan.util.Downloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DetailActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val hash = intent.getStringExtra(EXTRA_HASH) ?: ""
        setContent { RainbowTheme { DetailPage(hash) { finish() } } }
    }

    companion object {
        const val EXTRA_HASH = "hash"
    }
}

@Composable
private fun DetailPage(hash: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var detail by remember { mutableStateOf(Detail()) }
    var loading by remember { mutableStateOf(true) }
    var fav by remember { mutableStateOf(false) }

    LaunchedEffect(hash) {
        val d = withContext(Dispatchers.IO) { Api.detail(hash) }
        detail = d
        loading = false
        if (d.hash.isNotEmpty()) {
            fav = cn.ju0.rainbowpan.data.Records.isFavorite(ctx, d.hash)
        }
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        ) {
            // 顶栏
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
                Text(
                    "文件详情", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = p.ink
                )
            }

            if (loading) {
                Box(Modifier.fillMaxSize().height(260.dp), Alignment.Center) {
                    CircularProgressIndicator(color = p.accent, strokeWidth = 2.dp)
                }
            } else if (!detail.ok) {
                Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) {
                    Text(
                        detail.error.ifEmpty { "文件不存在" },
                        fontSize = 13.sp, color = p.inkDim3
                    )
                }
            } else {
                // 主信息卡
                SurfaceCard(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    corner = 22.dp
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                iconForType(detail.type), null,
                                tint = p.accent, modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.size(12.dp))
                            Text(
                                detail.name.ifEmpty { "未命名" },
                                fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                color = p.ink, maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        InfoLine("大小", detail.sizeText)
                        InfoLine("类型", detail.type.ifEmpty { "未知" }.uppercase())
                        InfoLine("上传时间", detail.time.ifEmpty { "—" })
                        InfoLine("下载次数", "${detail.count} 次")
                        if (detail.ip.isNotEmpty()) InfoLine("上传者 IP", detail.ip)
                        if (detail.blocked) {
                            Spacer(Modifier.height(10.dp))
                            Text("该文件已被冻结", fontSize = 12.sp, color = Color(0xFFEF4444))
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 主操作：实心按钮 + 描边按钮
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            ctx.startActivity(
                                Intent(ctx, PreviewActivity::class.java)
                                    .putExtra(PreviewActivity.EXTRA_HASH, detail.hash)
                                    .putExtra(PreviewActivity.EXTRA_TYPE, detail.type)
                                    .putExtra(PreviewActivity.EXTRA_NAME, detail.name)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("打开", fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val name = detail.name.ifEmpty { detail.hash + "." + detail.type }
                            Downloader.start(
                                ctx, detail.downloadUrl, name,
                                Downloader.mimeOf(detail.type.ifEmpty { Downloader.extOf(name) })
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, p.line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = p.ink),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("下载", fontSize = 14.sp)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 次要操作：一行图标
                SurfaceCard(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    corner = 16.dp
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconAction(
                            if (fav) Icons.Default.Star else Icons.Default.StarBorder,
                            if (fav) "已收藏" else "收藏"
                        ) {
                            val added = cn.ju0.rainbowpan.data.Records.toggleFavorite(
                                ctx,
                                cn.ju0.rainbowpan.data.FileItem(
                                    hash = detail.hash,
                                    name = detail.name,
                                    type = detail.type,
                                    size = detail.size
                                )
                            )
                            fav = added
                            Toast.makeText(
                                ctx,
                                if (added) "已收藏" else "已取消收藏",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        IconAction(Icons.Default.Link, "复制链接") {
                            copyToClipboard(ctx, detail.downloadUrl, "链接已复制")
                        }
                        IconAction(Icons.Default.OpenInNew, "浏览器") {
                            try {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(detail.downloadUrl))
                                )
                            } catch (_: Exception) {
                            }
                        }
                        if (detail.canManage) {
                            IconAction(Icons.Default.Delete, "删除", danger = true) {
                                Thread {
                                    val (ok, msg) = Api.delete(detail.hash)
                                    (ctx as? ComponentActivity)?.runOnUiThread {
                                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                        if (ok) onBack()
                                    }
                                }.start()
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 评论区（内嵌）
                cn.ju0.rainbowpan.ui.components.CommentsSection(hash = detail.hash)

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, fontSize = 12.sp, color = p.inkDim3, modifier = Modifier.width(82.dp))
        Text(value, fontSize = 12.sp, color = p.inkDim)
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.size(14.dp))
        Text(label, fontSize = 13.5.sp, color = p.ink)
    }
}

private fun copyToClipboard(ctx: Context, text: String, toast: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("链接", text))
    Toast.makeText(ctx, toast, Toast.LENGTH_SHORT).show()
}

/** 次要操作：图标 + 小字，竖排 */
@Composable
private fun IconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Column(
        Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon, label,
            tint = if (danger) p.danger else p.inkDim,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.height(5.dp))
        Text(
            label, fontSize = 11.sp,
            color = if (danger) p.danger else p.inkDim3
        )
    }
}