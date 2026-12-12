package cn.ju0.rainbowpan.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Records
import cn.ju0.rainbowpan.ui.components.FileRow
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import cn.ju0.rainbowpan.ui.theme.RainbowTheme

/** 浏览记录 / 我的收藏 */
class RecordsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val fav = intent.getBooleanExtra(EXTRA_FAVORITE, false)
        setContent { RainbowTheme { RecordsPage(fav) { finish() } } }
    }

    companion object {
        const val EXTRA_FAVORITE = "favorite"
    }
}

@Composable
private fun RecordsPage(favoritesMode: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current

    var entries by remember {
        mutableStateOf(
            if (favoritesMode) Records.favorites(ctx) else Records.history(ctx)
        )
    }

    fun reload() {
        entries = if (favoritesMode) Records.favorites(ctx) else Records.history(ctx)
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
                Text(
                    if (favoritesMode) "我的收藏" else "浏览记录",
                    fontSize = 17.sp, fontWeight = FontWeight.Medium, color = p.ink,
                    modifier = Modifier.weight(1f)
                )
                if (!favoritesMode && entries.isNotEmpty()) {
                    TextButton(onClick = {
                        Records.clearHistory(ctx)
                        reload()
                    }) {
                        Text("清空", fontSize = 12.sp)
                    }
                }
            }

            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (favoritesMode) Icons.Default.Star else Icons.Default.History,
                            null, tint = p.inkDim3, modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (favoritesMode) "还没有收藏" else "还没有浏览记录",
                            fontSize = 13.sp, color = p.inkDim3
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(entries, key = { it.hash }) { e ->
                        SurfaceCard(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            corner = 16.dp
                        ) {
                            FileRow(
                                item = Records.toItem(e),
                                onClick = {
                                    ctx.startActivity(
                                        android.content.Intent(
                                            ctx, DetailActivity::class.java
                                        ).putExtra(DetailActivity.EXTRA_HASH, e.hash)
                                    )
                                },
                                onLongClick = {
                                    Records.remove(
                                        ctx,
                                        if (favoritesMode) "favorite" else "history",
                                        e.hash
                                    )
                                    reload()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}