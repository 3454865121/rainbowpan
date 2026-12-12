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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.ui.components.Chip
import cn.ju0.rainbowpan.ui.components.FileRow
import cn.ju0.rainbowpan.ui.components.RowDivider
import cn.ju0.rainbowpan.ui.components.SkeletonRow
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.theme.LocalPalette

/** 文件页：全部 / 我的，分页 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    items: List<FileItem>,
    loading: Boolean,
    error: String,
    page: Int,
    pages: Int,
    mine: Boolean,
    onToggleMine: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (FileItem) -> Unit,
    onLongPress: (FileItem) -> Unit = {},
    onMore: (FileItem) -> Unit = {},
    onSearch: () -> Unit = {},
    selection: Set<String>? = null,
    onToggleSelect: (FileItem) -> Unit = {}
) {
    val p = LocalPalette.current

    PullToRefreshBox(
        isRefreshing = loading && items.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "文件",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.ink,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onSearch) {
                        Icon(
                            Icons.Default.Search, "搜索",
                            tint = p.inkDim, modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(
                            Icons.Default.Refresh, "刷新",
                            tint = p.inkDim, modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 筛选
            item {
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Chip(selected = !mine, onClick = { if (mine) onToggleMine() }) {
                        Text(
                            "全部", fontSize = 12.5.sp,
                            color = if (!mine) p.accent else p.inkDim
                        )
                    }
                    Chip(selected = mine, onClick = { if (!mine) onToggleMine() }) {
                        Text(
                            "我的", fontSize = 12.5.sp,
                            color = if (mine) p.accent else p.inkDim
                        )
                    }
                }
            }

            when {
                loading && items.isEmpty() -> items(6) { SkeletonRow() }

                items.isEmpty() -> item {
                    Box(
                        Modifier.fillMaxWidth().padding(top = 80.dp),
                        Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.FolderOpen, null,
                                tint = p.inkDim3, modifier = Modifier.size(46.dp)
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                error.ifEmpty { "这里还是空的" },
                                fontSize = 13.5.sp, color = p.inkDim
                            )
                        }
                    }
                }

                else -> {
                    item {
                        SurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            corner = 16.dp
                        ) {
                            Column {
                                items.forEachIndexed { idx, f ->
                                    FileRow(
                                        item = f,
                                        onClick = {
                                            if (selection != null) onToggleSelect(f) else onOpen(f)
                                        },
                                        onLongClick = { onLongPress(f) },
                                        onMore = { onMore(f) },
                                        selected = selection?.let { f.hash in it }
                                    )
                                    if (idx != items.lastIndex) RowDivider(indent = 64.dp)
                                }
                            }
                        }
                    }
                    // 分页
                    if (pages > 1) {
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(20.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Chip(onClick = onPrev) {
                                    Text("上一页", fontSize = 12.5.sp, color = p.inkDim)
                                }
                                Spacer(Modifier.size(16.dp))
                                Text(
                                    "$page / $pages",
                                    fontSize = 13.sp, color = p.inkDim3
                                )
                                Spacer(Modifier.size(16.dp))
                                Chip(onClick = onNext) {
                                    Text("下一页", fontSize = 12.5.sp, color = p.inkDim)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
