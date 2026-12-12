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
import androidx.compose.material.icons.filled.CloudOff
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
import cn.ju0.rainbowpan.ui.components.FileRow
import cn.ju0.rainbowpan.ui.components.RowDivider
import cn.ju0.rainbowpan.ui.components.SkeletonRow
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.theme.LocalPalette

/**
 * 首页：最新文件。
 *
 * 布局：大标题 + 右侧图标；文件列表整组包在一张卡里，行之间用分隔线。
 * 加载时显示骨架，不是空白转圈。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    items: List<FileItem>,
    loading: Boolean,
    error: String,
    total: Int,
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
            // 标题栏
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "彩虹云盘",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.ink
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (total > 0) "$total 个文件" else "让文件分享更简单",
                            fontSize = 12.sp,
                            color = p.inkDim3
                        )
                    }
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

            when {
                // 首次加载：骨架屏
                loading && items.isEmpty() -> items(6) {
                    SkeletonRow()
                }

                error.isNotEmpty() && items.isEmpty() -> item {
                    EmptyBlock(
                        icon = Icons.Default.CloudOff,
                        title = error,
                        hint = "下拉重试"
                    )
                }

                items.isEmpty() -> item {
                    EmptyBlock(
                        icon = Icons.Default.CloudOff,
                        title = "还没有文件",
                        hint = "上传第一个文件试试"
                    )
                }

                else -> item {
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
            }
        }
    }
}

@Composable
private fun EmptyBlock(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    hint: String
) {
    val p = LocalPalette.current
    Box(
        Modifier.fillMaxWidth().padding(top = 90.dp),
        Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = p.inkDim3, modifier = Modifier.size(46.dp))
            Spacer(Modifier.height(14.dp))
            Text(title, fontSize = 13.5.sp, color = p.inkDim)
            Spacer(Modifier.height(6.dp))
            Text(hint, fontSize = 11.5.sp, color = p.inkDim3)
        }
    }
}
